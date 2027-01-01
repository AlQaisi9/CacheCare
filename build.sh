#!/data/data/com.termux/files/usr/bin/bash
set -eu
cd "$(dirname "$0")"
tool=$HOME/native-installer/.toolchain
jar=$tool/android.jar
b=$(mktemp -d "$TMPDIR/cachecare.XXXXXX")
mkdir "$b/classes"
export LD_LIBRARY_PATH="$tool/aapt-runtime$PREFIX/lib:$PREFIX/lib"
aapt2 compile --dir res -o "$b/res.zip"
aapt2 link -I "$jar" -o "$b/app.apk" --manifest AndroidManifest.xml --java "$b" "$b/res.zip"
javac --release 8 -classpath "$jar" -d "$b/classes" *.java "$b/com/alqaisi9/cachecare/R.java"
jar cf "$b/program.jar" -C "$b/classes" .
java -Xmx768m -cp "$tool/r8.jar" com.android.tools.r8.D8 --min-api 31 --lib "$jar" --output "$b" "$b/program.jar"
python -c 'import zipfile,sys; p=sys.argv[1]; zipfile.ZipFile(p+"/app.apk","a",8).write(p+"/classes.dex","classes.dex")' "$b"
umask 077
k=$HOME/.cachecare-sign
mkdir -p "$k"
if [ ! -f "$k/key.p12" ]; then
 python -c 'import secrets;print(secrets.token_hex(24))' > "$k/pass"
 keytool -genkeypair -keystore "$k/key.p12" -storepass:file "$k/pass" -alias cachecare -keyalg RSA -keysize 3072 -validity 10000 -dname CN=CacheCare
fi
apksigner sign --ks "$k/key.p12" --ks-pass file:"$k/pass" --out CacheCare.apk "$b/app.apk"
apksigner verify --verbose CacheCare.apk
aapt2 dump badging CacheCare.apk | head -15
