package com.alqaisi9.cachecare;

import android.content.pm.*;
import java.util.*;
import java.io.*;

final class Engine {
    static class Entry {
        final ApplicationInfo info;
        final String name;
        boolean system(){return (info.flags & ApplicationInfo.FLAG_SYSTEM)!=0;}
        long bytes;
        boolean checked;
        Entry(ApplicationInfo i, PackageManager pm) {
            info=i;
            name=i.loadLabel(pm).toString();
        }
    }
    interface Progress { void show(String s); }
    static List<String> root(String script) throws IOException, InterruptedException {
        return root(script,false);
    }
    static List<String> root(String script,boolean global) throws IOException, InterruptedException {
        Process p;
        try {p=new ProcessBuilder(global?new String[]{"su","-M","-c",script}:new String[]{"su","-c",script}).redirectErrorStream(true).start();}
        catch(IOException ex){throw new IOException("Enable Superuser for Cache Care in your root manager, then scan again.");}
        List<String> lines=new ArrayList<>();
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            String line;
            while((line=reader.readLine())!=null) lines.add(line);
        }
        if(p.waitFor()!=0) throw new IOException("Root access is required. Allow Cache Care in your root manager, then try again.");
        return lines;
    }
    static boolean valid(String pkg) {return pkg.equals("android") || pkg.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+");}
    static List<Entry> scan(PackageManager pm, int user, boolean system) throws Exception {
        Map<String,Entry> apps=new HashMap<>();
        for(ApplicationInfo i:pm.getInstalledApplications(0)) {
            if((system || (i.flags & ApplicationInfo.FLAG_SYSTEM)==0) && valid(i.packageName)
                    && !i.packageName.equals("com.alqaisi9.cachecare"))
                apps.put(i.packageName,new Entry(i,pm));
        }
        String base="/data/user/"+user;
        String cmd="test \"$(id -u)\" = 0 && test -r "+base+" || exit 1; echo READY; "+
            "du -sk "+base+"/*/cache /data/user_de/"+user+"/*/cache /storage/emulated/"+user+
            "/Android/data/*/cache 2>/dev/null; echo DONE";
        List<String> output;
        try {output=root(cmd,true);}
        catch(IOException unavailable){output=root(cmd);}
        if(!output.contains("READY") || !output.contains("DONE")) throw new IOException("Couldn’t read cache folders.");
        int measured=0;
        for(String line:output) {
            String[] fields=line.split("\\s+",2);
            if(fields.length!=2 || !fields[0].matches("[0-9]+")) continue;
            String[] path=fields[1].split("/");
            if(path.length<2) continue;
            Entry e=apps.get(path[path.length-2]);
            if(e==null) continue;
            if(fields[1].startsWith(base+"/"))measured++;
            e.bytes+=Math.max(0,Long.parseLong(fields[0])-4)*1024;
        }
        if(measured==0 && !apps.isEmpty()) throw new IOException("Couldn’t measure app caches. Check root access and try again.");
        List<Entry> list=new ArrayList<>();
        for(Entry e:apps.values()) if(e.bytes>0) list.add(e);
        list.sort((a,b)->Long.compare(b.bytes,a.bytes));
        return list;
    }
    static boolean hasRoot(){
        Process p=null;
        try {
            p=new ProcessBuilder("su","-c","id -u").redirectErrorStream(true).start();
            if(!p.waitFor(45,java.util.concurrent.TimeUnit.SECONDS))return false;
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(p.getInputStream()))){
                String line;
                while((line=reader.readLine())!=null)
                    if("0".equals(line.trim()))return p.exitValue()==0;
            }
        }catch(IOException ignored){
        }catch(InterruptedException e){Thread.currentThread().interrupt();}
        finally{if(p!=null && p.isAlive())p.destroyForcibly();}
        return false;
    }
    static int clean(List<Entry> chosen,int user,Progress progress) throws Exception {
        int success=0;
        String prefix="pm clear --user "+user+" --cache-only ";
        if(!root("pm help | grep -- --cache-only; exit 0").toString().contains("--cache-only"))
            throw new IOException("This Android version doesn’t support cache-only cleanup.");
        for(int i=0;i<chosen.size();i++) {
            Entry e=chosen.get(i);
            progress.show("Clearing "+(i+1)+" of "+chosen.size()+"\n"+e.name);
            if(valid(e.info.packageName) && root(prefix+e.info.packageName+"; exit 0").contains("Success")) success++;
        }
        return success;
    }
}
