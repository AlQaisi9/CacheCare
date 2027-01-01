package com.alqaisi9.cachecare;

import android.app.*;
import android.os.Bundle;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.text.format.Formatter;
import java.util.*;
import com.alqaisi9.cachecare.Engine.Entry;

public class Main extends Activity {
    static class State {
        Main screen;
        List<Entry> apps;
        boolean busy, root, checking, denied;
        String query="";
        String status="Check how much space your apps use for temporary files.";
        void update(String message) {
            status=message;
            if(screen!=null) screen.render();
        }
    }
    final String[] orders={"Largest first","Smallest first","Name A–Z","Name Z–A"};
    final List<Entry> matches=new ArrayList<>();
    LinearLayout controls, overview;
    EditText search;
    ImageButton clearQuery, sort;
    int order;

    ImageButton iconButton(int icon,String description){
        ImageButton b=new ImageButton(this);
        b.setImageResource(icon);
        b.setContentDescription(description);
        ripple(b,shape(panel,24,24));
        return b;
    }
    void addSearch(FrameLayout page){
        order=getPreferences(0).getInt("order",0);
        controls=box(false);
        controls.setBackgroundColor(getColor(R.color.page));
        controls.setPadding(dp(14),dp(6),dp(14),dp(6));
        LinearLayout field=box(false);
        field.setBackground(shape(panel,26,26));
        field.setPadding(dp(14),0,0,0);
        search=new EditText(this);
        search.setBackground(null);
        search.setPaddingRelative(0,0,0,0);
        search.setIncludeFontPadding(false);
        search.setMinHeight(0);
        search.setHint("Search apps");
        search.setTextSize(17);
        search.setSingleLine();
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setTextColor(ink);
        search.setHintTextColor(hint);
        search.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        search.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.search,0,0,0);
        search.setCompoundDrawablePadding(dp(10));
        search.setText(state.query);
        search.setSelection(state.query.length());
        search.setOnEditorActionListener((v,i,event)->{hideKeyboard();return true;});
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(android.text.Editable s){
                state.query=s.toString();
                filter();
                list.setSelectionFromTop(0,0);
            }
        });
        field.addView(search,new LinearLayout.LayoutParams(0,dp(48),1));
        clearQuery=iconButton(R.drawable.close,"Clear search");
        clearQuery.setOnClickListener(v->{search.setText("");hideKeyboard();});
        field.addView(clearQuery,dp(48),dp(48));
        controls.addView(field,new LinearLayout.LayoutParams(0,-2,1));
        sort=iconButton(R.drawable.sort,"Sort apps");
        sort.setOnClickListener(v->{
            hideKeyboard();
            PopupMenu menu=new PopupMenu(this,sort,Gravity.END);
            for(int i=0;i<orders.length;i++)menu.getMenu().add(1,i+1,i,orders[i]);
            menu.getMenu().setGroupCheckable(1,true,true);
            menu.getMenu().getItem(order).setChecked(true);
            menu.setOnMenuItemClickListener(item->{
                order=item.getItemId()-1;
                getPreferences(0).edit().putInt("order",order).apply();
                filter();
                list.setSelectionFromTop(0,overview.getVisibility()==View.VISIBLE?-overview.getHeight():0);
                return true;
            });
            menu.show();
        });
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(48),dp(48));
        p.setMarginStart(dp(8));
        controls.addView(sort,p);
        page.addView(controls,-1,-2);
    }
    // Use the platform back dispatcher on Android 13+, including gesture navigation.
    private static class BackApi33 {
        static void install(Main screen){
            screen.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,screen::navigateBack);
        }
    }
    @Override public void onBackPressed(){navigateBack();}
    private void navigateBack(){
        if(search.getRootWindowInsets()!=null && search.getRootWindowInsets().isVisible(WindowInsets.Type.ime())){
            hideKeyboard();
        }else if(!state.query.isEmpty()){
            search.setText("");
            hideKeyboard();
            list.setSelectionFromTop(0,0);
        }else if(!chosen().isEmpty()){
            for(Entry e:state.apps)e.checked=false;
            updateSelection();
        }else if(!state.busy && list.canScrollVertically(-1)){
            list.setSelectionFromTop(0,0);
        }else if(state.busy){
            moveTaskToBack(true);
        }else{
            super.onBackPressed();
        }
    }
    void hideKeyboard(){
        getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(),0);
        search.clearFocus();
    }
    void filter(){
        String q=state.query.trim().toLowerCase(Locale.ROOT);
        matches.clear();
        if(state.apps!=null)for(Entry e:state.apps){
            if(e.name.toLowerCase(Locale.ROOT).contains(q) ||
                e.info.packageName.toLowerCase(Locale.ROOT).contains(q))matches.add(e);
        }
        Comparator<Entry> bySize=Comparator.comparingLong(e->e.bytes);
        java.text.Collator collator=java.text.Collator.getInstance();
        collator.setStrength(java.text.Collator.PRIMARY);
        Comparator<Entry> byName=(a,b)->collator.compare(a.name,b.name);
        Comparator<Entry> cmp=order==0?bySize.reversed():order==1?bySize:order==2?byName:byName.reversed();
        matches.sort(cmp.thenComparing(e->e.info.packageName));
        boolean ready=state.apps!=null && !state.apps.isEmpty();
        controls.setVisibility(ready?View.VISIBLE:View.GONE);
        overview.setVisibility(ready && !q.isEmpty()?View.GONE:View.VISIBLE);
        clearQuery.setVisibility(state.query.isEmpty()?View.GONE:View.VISIBLE);
        sort.setContentDescription("Sort apps, "+orders[order]);
        updateSelection();
    }
    void updateSelection(){
        List<Entry> selected=chosen();
        int count=selected.size();
        bottom.setVisibility(count>0?View.VISIBLE:View.GONE);
        bottom.setText("Clear "+size(total(selected))+" · "+count+(count==1?" app":" apps"));
        boolean filtering=!state.query.trim().isEmpty();
        section.setText(filtering?matches.size()+(matches.size()==1?" result":" results"):count==0?orders[order]:count+" selected");
        all.setVisibility(matches.isEmpty()?View.GONE:View.VISIBLE);
        boolean full=matches.stream().allMatch(e->e.checked);
        all.setText(filtering?(full?"Deselect results":"Select results"):(full?"Deselect all":"Select all"));
        rows.notifyDataSetChanged();
    }
    State state;
    TextView value, caption, action, all, refresh, section, bottom;
    LinearLayout bar, graphic;
    LinearLayout warning;
    Switch includeSystem;
    ProgressBar progress;
    ListView list;
    Rows rows;
    int blue, ink, hint, panel;
    int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    LinearLayout box(boolean vertical) {
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(vertical?1:0);
        v.setGravity(Gravity.CENTER);
        return v;
    }
    TextView label(String text,int size,int color,boolean bold) {
        TextView t=new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if(bold)t.setTypeface(Typeface.create("sans-serif-medium",0));
        return t;
    }
    GradientDrawable shape(int color,int top,int bottom) {
        GradientDrawable g=new GradientDrawable();
        g.setColor(color);
        float a=dp(top), b=dp(bottom);
        g.setCornerRadii(new float[]{a,a,a,a,b,b,b,b});
        return g;
    }
    void ripple(View v,Drawable d){
        v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33888888),d,null));
        v.setFocusable(true);
    }
    TextView button(String text,boolean primary) {
        TextView t=label(text,primary?17:15,primary?Color.WHITE:blue,true);
        t.setPadding(dp(14),dp(9),dp(14),dp(9));
        t.setMinHeight(dp(48));
        ripple(t,shape(primary?0xff1262d8:0,26,26));
        return t;
    }
    final int[] palette={0xff4288ff,0xff23bca0,0xffffab44,0xff9c88ed};
    void legend(LinearLayout panel,int color,String name,String amount){
        LinearLayout line=box(false);
        View dot=new View(this);
        dot.setBackground(shape(color,8,8));
        line.addView(dot,dp(10),dp(10));
        TextView text=label(name,14,ink,false);
        text.setSingleLine();
        text.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.setGravity(Gravity.START);
        text.setPadding(dp(8),dp(4),dp(4),dp(4));
        line.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        line.addView(label(amount,14,hint,true));
        panel.addView(line,-1,-2);
    }
    void graphics(){
        graphic.removeAllViews();
        if(state.busy)return;
        boolean scanned=state.apps!=null && !state.apps.isEmpty();
        LinearLayout details=box(true);
        long[] data=new long[4];
        String center;
        if(!scanned){
            java.io.File f=android.os.Environment.getDataDirectory();
            long capacity=f.getTotalSpace();
            data[1]=f.getUsableSpace();
            data[0]=capacity-data[1];
            center=Math.round(100d*data[0]/Math.max(1,capacity))+"%";
            details.addView(label("Internal storage",16,ink,true));
            legend(details,palette[0],"Used",size(data[0]));
            legend(details,palette[1],"Free",size(data[1]));
        }else{
            long sum=total(state.apps);
            data[3]=sum;
            for(int i=0;i<Math.min(3,state.apps.size());i++){
                Entry e=state.apps.get(i);
                data[i]=e.bytes;
                data[3]-=e.bytes;
                legend(details,palette[i],e.name,size(e.bytes));
            }
            if(data[3]>0)legend(details,palette[3],"Others",size(data[3]));
            center=Math.round(100d*(sum-data[3])/sum)+"%";
        }
        Chart chart=new Chart(this,data,palette,center,ink);
        chart.setContentDescription(center+(scanned?" from the largest apps":" used"));
        graphic.addView(chart,dp(96),dp(96));
        details.setPadding(dp(14),0,0,0);
        graphic.addView(details,new LinearLayout.LayoutParams(0,-2,1));
    }
    String summary(List<Entry> entries,boolean system){
        long bytes=total(entries);
        android.content.SharedPreferences pref=getPreferences(0);
        String key="root"+(system?"_all":"");
        long last=pref.getLong(key,-1);
        pref.edit().putLong(key,bytes).apply();
        String result="";
        if(!entries.isEmpty()){
            int count=Math.min(3,entries.size());
            long big=entries.stream().filter(e->e.bytes>=100000000L).count();
            result="Top "+count+" account for "+Math.round(100d*total(entries.subList(0,count))/bytes)+"% of cache";
            if(big>0)result+="\n"+big+(big==1?" app":" apps")+" at 100 MB or more";
        }
        if(last>=0) result+="\n"+(last==bytes?"No change since last scan":size(Math.abs(bytes-last))+(bytes>last?" more":" less")+" since last scan");
        return result.trim();
    }
    static final String PROFILE="https://github.com/AlQaisi9";
    void showAbout(){
        LinearLayout content=box(true);
        content.setPadding(dp(20),dp(24),dp(20),dp(4));
        ImageView icon=new ImageView(this);
        icon.setImageResource(R.drawable.mark);
        content.addView(icon,dp(64),dp(64));
        TextView heading=label("Cache Care",23,ink,true);
        heading.setPadding(0,dp(12),0,dp(4));
        content.addView(heading);
        String version;
        try {version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(android.content.pm.PackageManager.NameNotFoundException e){version="1.0";}
        content.addView(label("Version "+version,15,hint,false));
        TextView author=label("Mahmood AlQaisi",17,ink,true);
        author.setPadding(0,dp(20),0,0);
        content.addView(author);
        TextView link=button("github.com/AlQaisi9",false);
        link.setOnClickListener(v->{
            try {startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(PROFILE)));}
            catch(android.content.ActivityNotFoundException e){Toast.makeText(this,"No browser available",Toast.LENGTH_SHORT).show();}
        });
        content.addView(link);
        new AlertDialog.Builder(this).setView(content).setPositiveButton("Done",null).show();
    }
    String size(long bytes){return Formatter.formatFileSize(this,bytes);}
    public Object onRetainNonConfigurationInstance(){return state;}
    protected void onDestroy(){if(state.screen==this)state.screen=null; super.onDestroy();}
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        state=(State)getLastNonConfigurationInstance();
        if(state==null)state=new State();
        state.screen=this;
        blue=getColor(R.color.blue); ink=getColor(R.color.ink);
        hint=getColor(R.color.hint); panel=getColor(R.color.panel);
        getWindow().setDecorFitsSystemWindows(false);
        boolean light=(getResources().getConfiguration().uiMode&48)!=32;
        getWindow().getDecorView().getWindowInsetsController().setSystemBarsAppearance(light?24:0,24);
        LinearLayout page=box(true);
        page.setOnApplyWindowInsetsListener((v,w)->{
            Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            int extra=Math.max(0,(v.getWidth()-dp(620))/2);
            v.setPadding(i.left+extra,i.top,i.right+extra,i.bottom);
            return w;
        });
        page.setFocusableInTouchMode(true);
        page.requestFocus();
        FrameLayout body=new FrameLayout(this);
        list=new ListView(this);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setPadding(dp(14),0,dp(14),dp(24));
        list.setClipToPadding(false);
        LinearLayout header=box(true);
        overview=box(true);
        header.addView(overview,-1,-2);
        TextView large=label("Cache Care",34,ink,true);
        large.setMinHeight(dp(getResources().getConfiguration().screenHeightDp<500?82:164));
        FrameLayout heading=new FrameLayout(this);
        heading.addView(large,-1,-2);
        ImageButton about=iconButton(R.drawable.info,"About Cache Care");
        ripple(about,shape(0,24,24));
        about.setOnClickListener(v->showAbout());
        heading.addView(about,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.END));
        large.setPadding(0,dp(30),0,dp(16));
        overview.addView(heading,-1,-2);
        warning=box(true);
        warning.setPadding(dp(18),dp(14),dp(18),dp(16));
        warning.setBackground(shape(0x24ed8621,24,24));
        warning.addView(label("Root access required",18,light?0xff964300:0xffffb86b,true));
        TextView detail=label("Allow Cache Care in your root manager, then return here to enable scanning and cleanup.",15,ink,false);
        detail.setPadding(0,dp(5),0,0);
        warning.addView(detail);
        LinearLayout.LayoutParams notice=new LinearLayout.LayoutParams(-1,-2);
        notice.bottomMargin=dp(12);
        overview.addView(warning,notice);
        LinearLayout card=box(true);
        card.setBackground(shape(panel,28,28));
        card.setPadding(dp(20),dp(24),dp(20),dp(24));
        graphic=box(false);
        card.addView(graphic,-1,-2);
        value=label("",32,blue,true);
        value.setPadding(0,dp(10),0,0);
        card.addView(value);
        caption=label("",15,hint,false);
        caption.setPadding(0,dp(4),0,dp(14));
        card.addView(caption);
        progress=new ProgressBar(this);
        card.addView(progress,dp(42),dp(42));
        action=button("",true);
        action.setMinWidth(dp(192));
        action.setOnClickListener(v->{
            if(state.apps==null || state.apps.isEmpty()) runJob(new ArrayList<>());
            else confirm();
        });
        card.addView(action);
        overview.addView(card,-1,-2);
        includeSystem=new Switch(this);
        includeSystem.setText("Include system apps");
        includeSystem.setTextSize(17);
        includeSystem.setTextColor(ink);
        includeSystem.setSwitchPadding(dp(12));
        includeSystem.setPadding(dp(20),dp(12),dp(20),dp(12));
        includeSystem.setMinHeight(dp(60));
        includeSystem.setBackground(shape(panel,24,24));
        includeSystem.setChecked(getPreferences(0).getBoolean("system",false));
        includeSystem.setOnCheckedChangeListener((v,checked)->{
            getPreferences(0).edit().putBoolean("system",checked).apply();
            if(state.apps!=null)runJob(new ArrayList<>());
        });
        LinearLayout.LayoutParams switchParams=new LinearLayout.LayoutParams(-1,-2);
        switchParams.topMargin=dp(12);
        overview.addView(includeSystem,switchParams);
        View searchSlot=new View(this);
        header.addView(searchSlot,-1,dp(60));
        bar=box(false);
        bar.setPadding(dp(10),dp(8),0,dp(4));
        section=label("",15,hint,true);
        section.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        bar.addView(section,new LinearLayout.LayoutParams(0,-2,1));
        all=button("Select all",false);
        all.setOnClickListener(v->{
            boolean select=matches.stream().anyMatch(e->!e.checked);
            for(Entry e:matches)e.checked=select;
            updateSelection();
        });
        bar.addView(all);
        refresh=button("Rescan",false);
        refresh.setOnClickListener(v->runJob(new ArrayList<>()));
        bar.addView(refresh);
        header.addView(bar,-1,-2);
        list.addHeaderView(header,null,false);
        list.setAdapter(rows=new Rows());
        list.setOnItemClickListener((p,v,i,id)->{
            Entry e=(Entry)p.getItemAtPosition(i);
            if(e!=null && state.root){e.checked=!e.checked;updateSelection();}
        });
        body.addView(list,-1,-1);
        addSearch(body);
        body.getViewTreeObserver().addOnPreDrawListener(()->{
            boolean ready=controls.getVisibility()==View.VISIBLE;
            int y=list.getFirstVisiblePosition()==0?header.getTop()+searchSlot.getTop():0;
            controls.setTranslationY(Math.max(0,y));
            int visible=ready?View.VISIBLE:View.GONE;
            if(searchSlot.getVisibility()!=visible)searchSlot.setVisibility(visible);
            return true;
        });
        search.setOnFocusChangeListener((v,focused)->{
            if(focused && overview.getVisibility()==View.VISIBLE)list.setSelectionFromTop(0,-overview.getHeight());
        });
        page.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        bottom=button("",true);
        bottom.setOnClickListener(v->confirm());
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
        params.setMargins(dp(32),dp(8),dp(32),dp(12));
        page.addView(bottom,params);
        setContentView(page);
        if(android.os.Build.VERSION.SDK_INT>=33)BackApi33.install(this);
        render();
    }
    List<Entry> chosen(){
        List<Entry> result=new ArrayList<>();
        if(state.apps!=null)for(Entry e:state.apps)if(e.checked)result.add(e);
        return result;
    }
    long total(List<Entry> entries){
        long n=0;
        for(Entry e:entries)n+=e.bytes;
        return n;
    }
    void render(){
        boolean enabled=state.root && !state.busy;
        warning.setVisibility(state.denied?View.VISIBLE:View.GONE);
        for(View v:new View[]{action,includeSystem,all,refresh,bottom,search,sort,clearQuery}){
            v.setEnabled(enabled);
            v.setAlpha(enabled?1f:0.42f);
        }
        boolean ready=state.apps!=null && !state.apps.isEmpty();
        if(graphic.getTag()!=state.apps || graphic.getChildCount()==0 || state.busy){
            graphics();
            graphic.setTag(state.apps);
        }


        value.setText(state.busy?"Please wait":ready?size(total(state.apps)):state.apps==null?"App cache":"All clear");
        caption.setText(ready?"Estimated cache across "+state.apps.size()+(state.apps.size()==1?" app":" apps")+
                (state.status.isEmpty()?"":"\n"+state.status):state.status);
        progress.setVisibility(state.busy?View.VISIBLE:View.GONE);
        action.setVisibility(state.busy || ready?View.GONE:View.VISIBLE);
        action.setText(state.checking && !state.root?"Checking root…":state.apps==null?"Scan apps":"Scan again");
        bar.setVisibility(ready?View.VISIBLE:View.GONE);
        filter();
    }
    void confirm(){
        List<Entry> selection=chosen();
        if(selection.isEmpty())return;
        String who=selection.size()==1?selection.get(0).name:selection.size()+" apps";
        long included=selection.stream().filter(Entry::system).count();
        String warning=included==0?"":"\n\nIncludes "+included+" system "+(included==1?"app":"apps")+". Some system features may be slower while caches rebuild.";
        long hidden=selection.stream().filter(e->!matches.contains(e)).count();
        if(hidden>0)warning+="\n\n"+hidden+" selected outside this search will also be cleared.";
        new AlertDialog.Builder(this).setTitle("Clear cache?")
            .setMessage("Remove about "+size(total(selection))+" of temporary files for "+who+
            "? Apps may need to download files again. Settings and sign-ins are kept."+warning)
            .setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,i)->runJob(selection)).show();
    }
    protected void onResume(){
        super.onResume();
        checkAccess();
    }
    void checkAccess(){
        if(state.busy || state.checking)return;
        state.checking=true;
        render();
        new Thread(()->{
            boolean granted=Engine.hasRoot();
            runOnUiThread(()->{
                state.checking=false;
                state.root=granted;
                state.denied=!granted;
                if(!granted){
                    state.apps=null;
                    state.status="Check how much space your apps use for temporary files.";
                }
                Main active=state.screen;
                if(active!=null){
                    if(!granted){
                        active.hideKeyboard();
                        active.search.setText("");
                        active.list.setSelectionFromTop(0,0);
                    }
                    active.render();
                }
            });
        },"root-check").start();
    }
    void runJob(List<Entry> selection){
        if(state.busy || !state.root)return;
        hideKeyboard();
        search.setText("");
        state.busy=true;

        state.apps=null;
        state.update(selection.isEmpty()?"Scanning app caches…":"Preparing to clear cache…");
        list.setSelection(0);
        boolean system=includeSystem.isChecked();
        int user=android.os.Process.myUid()/100000;
        new Thread(()->{
            String report="";
            try {
                if(!selection.isEmpty()){
                    int n=Engine.clean(selection,user,s->runOnUiThread(()->state.update(s)));
                    report="Cleared "+n+" of "+selection.size()+" selected"+
                        (n<selection.size()?". "+(selection.size()-n)+" failed.":"");
                    runOnUiThread(()->state.update("Checking remaining cache…"));
                }
                List<Entry> result=Engine.scan(getPackageManager(),user,system);
                report+="\n"+summary(result,system);
                String message=report+(result.isEmpty()?"\nNo cached files found.":"");
                runOnUiThread(()->{state.apps=result;state.busy=false;state.update(message.trim());});
            } catch(Exception e){
                String err=e instanceof java.io.IOException && e.getMessage()!=null?e.getMessage():"Check root access and try again.";
                String message=report+" "+err;
                runOnUiThread(()->{state.busy=false;state.update(message.trim());if(state.screen!=null)state.screen.checkAccess();});
            }
        }).start();
    }
    class Rows extends BaseAdapter {
        public int getCount(){return state.apps==null || state.apps.isEmpty()?0:Math.max(1,matches.size());}
        public Entry getItem(int i){return matches.isEmpty()?null:matches.get(i);}
        public long getItemId(int i){return i;}
        public View getView(int i,View old,ViewGroup parent){
            Entry e=getItem(i);
            if(e==null){
                TextView empty=label("No matching apps",17,hint,false);
                empty.setPadding(0,dp(40),0,dp(40));
                return empty;
            }
            LinearLayout row=box(false);
            row.setPadding(dp(18),dp(13),dp(12),dp(13));
            row.setBackground(shape(panel,i==0?24:0,i==getCount()-1?24:0));
            ImageView icon=new ImageView(Main.this);
            icon.setImageDrawable(e.info.loadIcon(getPackageManager()));
            row.addView(icon,dp(42),dp(42));
            LinearLayout words=box(true);
            words.setPadding(dp(14),0,dp(6),0);
            TextView name=label(e.name,17,ink,false), amount=label(size(e.bytes)+(e.system()?"  ·  System app":""),14,blue,false);
            name.setGravity(Gravity.START);amount.setGravity(Gravity.START);
            words.addView(name,-1,-2);words.addView(amount,-1,-2);
            row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
            CheckBox check=new CheckBox(Main.this);
            check.setChecked(e.checked);check.setClickable(false);check.setFocusable(false);
            row.addView(check);
            return row;
        }
    }
}
