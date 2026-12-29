"""Build 極簡聽書 with the local Google SDK/NDK and JDK 21 on Windows.
Run python build.py for the local 0.9 APK. Pass --bundle to also build a test AAB.
"""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED, ZIP_STORED
import hashlib, json, os, secrets, shutil, subprocess, sys

root=Path(__file__).resolve().parent
os.chdir(root)
sdk=Path(".build/sdk")
bt=sdk/"android-15"
platform=sdk/"android-36/android.jar"
bundletool=Path(".build/bundletool-all-1.18.2.jar")
clang=sdk/"android-ndk-r28c/toolchains/llvm/prebuilt/windows-x86_64/bin/clang.exe"
java=Path("app/src/main/java")
main=java.parent
abi="arm64-v8a"
native=Path("engine/optimized")/abi/"yomi"
pdf=Path("engine/pdf")
aar=pdf/"pdfbox-android-2.0.27.0.aar"
pdfhashes={
    aar.name:"30277F879CFD571DB2A137582C95516A0D4EA6778E945519BC58CA93D57D88C7",
    "bcprov-jdk15to18-1.72.jar":"EA66EA8A450810B2193E8BF9A7AD3E46307C9896224C0F407D1B7D96BA1221CC",
    "bcpkix-jdk15to18-1.72.jar":"D9B97477B72499BCEE02F5A906510810257FF36A94BF69FBCA0B1E65E7FFDB6E",
    "bcutil-jdk15to18-1.72.jar":"D92184BDEB3105A11AD9E36ACBD66B5F8EED091B08B9C8F3E2549E42B7F131F1"}
out=Path(".build/package")
out.mkdir(parents=True,exist_ok=True)
def run(*args):
    subprocess.run([str(x) for x in args], check=True)
def digest(p):
    return hashlib.sha256(Path(p).read_bytes()).hexdigest()
def require_hash(path, expected):
    if digest(path).upper()!=expected.upper():
        raise ValueError("Unexpected checksum: "+str(path))
def collect_jars():
    # Use new directories on each compile so removed classes never leak into the package.
    d=out/("run-"+secrets.token_hex(6))
    d.mkdir()
    gen=d/"src"
    classes=d/"class"
    dex=d/"dex"
    for folder in [gen,classes,dex]:
        folder.mkdir()
    aapt=bt/"aapt2.exe"
    run(aapt,"compile","--dir",main/"res","-o",d/"compiled.zip")
    run(aapt,"link","--manifest",main/"AndroidManifest.xml","-I",platform,"--java",gen,
        "-o",d/"base.apk",d/"compiled.zip")
    run(aapt,"convert","--output-format","proto","-o",d/"proto.apk",d/"base.apk")
    sources=sorted(java.rglob("*.java"))+sorted(gen.rglob("*.java"))
    for name,h in pdfhashes.items():
        if digest(pdf/name).upper()!=h: raise ValueError("Unexpected PDF dependency: "+name)
    with ZipFile(aar) as a: (d/"pdf.jar").write_bytes(a.read("classes.jar"))
    libs=[d/"pdf.jar"]+[pdf/name for name in pdfhashes if name.endswith(".jar")]
    mp3=Path("engine/mp3/jump3r-1.0.5.jar")
    require_hash(mp3,"89A5894EEE514F9E86A61F01D59B2665AF6EDDCC25B01ACCC86514BAE16F0054")
    libs.append(mp3)
    run("javac","-J-Dfile.encoding=UTF-8","-encoding","UTF-8","-g:none","-source","8","-target","8",
        "-Xlint:-options","-bootclasspath",str(platform)+os.pathsep+str(bt/"core-lambda-stubs.jar"),
        "-classpath",os.pathsep.join(map(str,libs)),"-d",classes,*sources)
    with ZipFile(d/"app.jar","w") as z:
        for f in classes.rglob("*.class"): z.write(f,f.relative_to(classes).as_posix())
    run("java","-cp",bt/"lib/d8.jar","com.android.tools.r8.D8","--release","--min-api","29",
        "--lib",platform,"--output",dex,d/"app.jar",*libs)
    run(clang,"--target=aarch64-linux-android29","-fPIC","-O2","-fvisibility=hidden","-shared",
        "-Iengine/include","-Iengine/mili",main/"cpp/paper.c","-L"+str(native),"-lneutts","-llog",
        "-Wl,-soname,libpaper.so,-z,max-page-size=16384,-z,now,-z,relro,--no-undefined,--strip-all",
        "-o",d/"libpaper.so")
    run(clang,"--target=aarch64-linux-android29","-fPIC","-O2","-fvisibility=hidden","-shared",
        "-Iengine/mili","-Iengine/include",main/"cpp/mili.c","engine/mili/libchibi_tts_ffi.a",
        "-Wl,-soname,libmili.so,-z,max-page-size=16384,-z,now,-z,relro,--no-undefined,--strip-all",
        "-Wl,--exclude-libs,ALL,--gc-sections","-llog","-ldl","-lm","-o",d/"libmili.so")
    return d

def tree(z,local,dest):
    for f in sorted(Path(local).rglob("*")):
        if f.is_file(): z.write(f,dest+"/"+f.relative_to(local).as_posix(),ZIP_DEFLATED,5)

def build():
    if "--bundle" in sys.argv:
        require_hash(bundletool,"378B5434CD1378BEF6B2BC527B8C7F0FF2584B273830335BCE54D6D0813C8584")
    d=collect_jars()
    expected={"neutts-voice-encoder-q8_0.gguf":"716fae94ff76eabd4dca162e6b07f37f4c8b020478bf67ee84dc0b7f9a7a4f08",
              "neutts-backbone-q8_0.gguf":"03385d49ed39ff33cb560cb996b4d687c2bd504d9f9cc4bc1e829ee6deb7c119",
              "neutts-decoder-q8_0.gguf":"3d08dd4dc9ba827b15aa14dc6e3f84bf5fee78d72f4e70ceb204090025bdc72d"}
    with ZipFile(d/"base.apk","a",strict_timestamps=False) as z:
        for f in sorted((d/"dex").glob("classes*.dex")): z.write(f,f.name,ZIP_DEFLATED)
        with ZipFile(aar) as a:
            for f in a.namelist():
                if f.startswith("assets/") and not f.endswith("/"): z.writestr(f,a.read(f),ZIP_DEFLATED)
        z.write("LICENSE","assets/licenses/PureTTS-MIT.txt",ZIP_DEFLATED)
        z.write(pdf/"NOTICE.txt","assets/licenses/pdf/NOTICE.txt",ZIP_DEFLATED)
        z.write("engine/mp3/LGPL-2.1.txt","assets/licenses/mp3/LGPL-2.1.txt",ZIP_DEFLATED)
        z.write("engine/mp3/jump3r-1.0.5-sources.jar","assets/licenses/mp3/jump3r-1.0.5-sources.jar",ZIP_DEFLATED)
        z.write("engine/mp3/NOTICE.md","assets/licenses/mp3/NOTICE.md",ZIP_DEFLATED)
        z.writestr("assets/licenses/mp3/NOTICE.txt",
            "jump3r 1.0.5, Java port of LAME, LGPL-2.1-or-later. "
            "Source: https://repo.maven.apache.org/maven2/de/sciss/jump3r/1.0.5/jump3r-1.0.5-sources.jar "
            "Project: https://git.iem.at/sciss/jump3r",ZIP_DEFLATED)
        z.write(d/"libpaper.so",f"lib/{abi}/libpaper.so",ZIP_STORED)
        z.write(native/"libneutts.so",f"lib/{abi}/libneutts.so",ZIP_STORED)
        z.write(d/"libmili.so",f"lib/{abi}/libmili.so",ZIP_STORED)
        for fn,sha in {
            "mili-tts-zh-suqing-q8_0.gguf":"4bb9cca9b5d9ebbce627920893adddd4f0a4cd34e7c550fa536871c3f342db2b",
            "mili-tts-zh-linxi-q8_0.gguf":"da0a7b9c4b30d4b363b5b02187fe316e71d80d660d1d8cbb46a58a53bbb7bc97",
            "mili-tts-zh-luchuan-q8_0.gguf":"52a472d3fd8bb9e5ace8933175054f165fe993551ee9b67573cf2f334b129ddc",
            "mili-yomi-zh-q8_0.gguf":"fb2c694ef77499d2764ba3dc23f904cedc418f1d611543b41b36e54754bfa476"
        }.items():
            path=Path("models/mili")/fn
            require_hash(path,sha)
            z.write(path,"assets/mili/"+fn,ZIP_DEFLATED,1)
        for fn in ["LICENSE","NOTICE.txt","THIRD_PARTY.txt"]:
            z.write(Path("engine/mili")/fn,"assets/licenses/mili/"+fn,ZIP_DEFLATED)
        tree(z,main/"assets","assets")
        tree(z,"engine/neutts-data","assets/tts/neutts-data")
        tree(z,"engine/licenses","assets/licenses/runtime")
        voices=Path("engine/voices")
        catalog=json.loads((voices/"voices.json").read_text(encoding="utf-8"))
        for name in ("mei","wei","amelia","oscar","minji","junho"):
            z.write(voices/(name+".mtv"),"assets/tts/"+name+".mtv",ZIP_DEFLATED)
            z.writestr("assets/tts/"+name+".txt",catalog[name]["transcript"],ZIP_DEFLATED)
        for fn,sha in expected.items():
            path=Path("models")/fn
            if digest(path)!=sha: raise ValueError("Unexpected model checksum: "+fn)
            z.write(path,"assets/tts/"+fn,ZIP_DEFLATED,1)
        for fn in ["LICENSE","THIRD_PARTY_NOTICES.md","THIRD_PARTY_NOTICES.hf-model-repo.md","Apache-2.0.txt"]:
            z.write(Path("models")/fn,"assets/licenses/model/"+fn,ZIP_DEFLATED)
        z.write("engine/THIRD_PARTY_NOTICES.md","assets/licenses/THIRD_PARTY_NOTICES.md",ZIP_DEFLATED)
        z.write("engine/BUILD.md","assets/licenses/runtime/BUILD.md",ZIP_DEFLATED)
        z.writestr("assets/licenses/CHANGES.txt",
            "Android build for PureTTS: Offline Voice Reader. NeuTTS v2.0.0 from Neuphonic. "
            "The build embeds upstream ICU 78.3 data, disables Japanese and telemetry, "
            "and selects an ARM64 CPU backend. Original model files are unmodified. "
            "Includes original Mei, Wei, Amelia, Oscar, Minji and Junho voices, see runtime/VOICES.md. "
            "Qwen3-TTS voice encoder under Apache 2.0. PDFBox Android and Bouncy Castle: pdf/NOTICE.txt. "
            "Noto Serif TC is bundled with assets/OFL.txt.")
    run(bt/"zipalign.exe","-P","16","-f","4",d/"base.apk",d/"aligned.apk")
    keys=Path(".build/signing")
    pw=keys/"pass"
    key=keys/"reader.p12"
    if not pw.is_file() or not key.is_file():
        raise FileNotFoundError("Original signing key and password are required in .build/signing/")
    os.environ["BOOK_SIGNING_PASSWORD"]=pw.read_text(encoding="ascii").strip()
    signer=["java","-jar",bt/"lib/apksigner.jar"]
    run(*signer,"sign","--ks",key,"--ks-key-alias","reader","--ks-pass","env:BOOK_SIGNING_PASSWORD",
        "--v4-signing-enabled","false","--out",d/"reader.apk",d/"aligned.apk")
    run(*signer,"verify","--verbose",d/"reader.apk")
    run(bt/"zipalign.exe","-c","-P","16","4",d/"reader.apk")
    apk=Path("PureTTS-0.9-yomi-test.apk")
    shutil.copyfile(d/"reader.apk",apk)
    print(apk,apk.stat().st_size,digest(apk))
    if "--bundle" not in sys.argv: return
    # A base module uses aapt2's protobuf manifest/resources and the same
    # dex, native libraries and assets as the APK.
    module=d/"base-module.zip"
    with ZipFile(d/"proto.apk") as proto, ZipFile(d/"base.apk") as source, ZipFile(module,"w") as dest:
        for item in proto.infolist():
            name=item.filename
            if item.is_dir(): continue
            if name=="AndroidManifest.xml": name="manifest/AndroidManifest.xml"
            dest.writestr(name,proto.read(item),ZIP_DEFLATED)
        for item in source.infolist():
            name=item.filename
            if not item.is_dir() and (name.startswith(("assets/","lib/")) or
                                      (name.startswith("classes") and name.endswith(".dex"))):
                target="dex/"+name if name.startswith("classes") and name.endswith(".dex") else name
                with source.open(item) as src, dest.open(target,"w") as dst:
                    shutil.copyfileobj(src,dst,1024*1024)
    config=d/"BundleConfig.json"
    config.write_text(json.dumps({"optimizations":{"uncompressNativeLibraries":{
        "enabled":True,"alignment":"PAGE_ALIGNMENT_16K"}}}),encoding="utf-8")
    bundle=[ "java","-jar",bundletool ]
    run(*bundle,"build-bundle","--modules="+str(module),"--config="+str(config),
        "--output="+str(d/"unsigned.aab"))
    run("jarsigner","-keystore",key,"-storepass:env","BOOK_SIGNING_PASSWORD",
        "-keypass:env","BOOK_SIGNING_PASSWORD","-signedjar",d/"signed.aab",d/"unsigned.aab","reader")
    run("jarsigner","-verify",d/"signed.aab")
    run(*bundle,"validate","--bundle="+str(d/"signed.aab"))
    # Ask bundletool for the estimated compressed download across configurations.
    apks=d/"size-check.apks"
    run(*bundle,"build-apks","--bundle="+str(d/"signed.aab"),"--output="+str(apks),
        "--ks="+str(key),"--ks-key-alias=reader","--ks-pass=file:"+str(pw),
        "--key-pass=file:"+str(pw))
    sizes=subprocess.run([str(x) for x in [*bundle,"get-size","total","--apks="+str(apks)]],
                         check=True,capture_output=True,text=True).stdout
    print(sizes)
    import csv, io
    rows=list(csv.DictReader(io.StringIO(sizes)))
    if not rows or max(int(row["MAX"]) for row in rows)>200_000_000:
        raise ValueError("Estimated Play download exceeds 200 MB or size check failed")
    aab=Path("PureTTS-0.9-yomi-test.aab")
    shutil.copyfile(d/"signed.aab",aab)
    print(aab,aab.stat().st_size,digest(aab))

if __name__=="__main__": build()
