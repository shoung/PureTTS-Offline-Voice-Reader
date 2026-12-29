from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED, ZIP_STORED
import subprocess
import sys

def run(*args): subprocess.run([str(x) for x in args],check=True)
tests=Path(__file__).resolve().parent
d=Path('.build/qa09/seed'); sdk=Path('.build/sdk'); bt=sdk/'android-15'; platform=sdk/'android-35/android.jar'
for sub in ['class','dex']: (d/sub).mkdir(parents=True,exist_ok=True)
run(bt/'aapt2.exe','link','--manifest',tests/'AndroidManifest.xml','-I',platform,'-o',d/'base.apk')
src=Path('app/src/main/java/tw/listen/pocket')
run('javac','-J-Dfile.encoding=UTF-8','-encoding','UTF-8','-g:none','-source','8','-target','8','-Xlint:-options','-bootclasspath',str(platform)+';'+str(bt/'core-lambda-stubs.jar'),'-d',d/'class',src/'Narrator.java',src/'SystemNarrator.java',tests/'Seed.java',tests/'SpeechCheck.java')
with ZipFile(d/'app.jar','w') as z:
    for f in (d/'class').rglob('*.class'): z.write(f,f.relative_to(d/'class').as_posix())
run('java','-cp',bt/'lib/d8.jar','com.android.tools.r8.D8','--release','--min-api','29','--lib',platform,'--output',d/'dex',d/'app.jar')
with ZipFile(d/'base.apk','a') as out, ZipFile('PureTTS-0.9-test.apk' if '--mili' in sys.argv else '極簡聽書.apk') as srczip:
    for f in (d/'dex').glob('classes*.dex'): out.write(f,f.name,ZIP_DEFLATED)
    for name in srczip.namelist():
        if name.startswith('lib/') or name.startswith('assets/tts/') or name.startswith('assets/mili/'):
            out.writestr(name,srczip.read(name),ZIP_STORED if name.startswith('lib/') else ZIP_DEFLATED,compresslevel=1)
run(bt/'zipalign.exe','-P','16','-f','4',d/'base.apk',d/'aligned.apk')
if not (d/'debug.p12').exists():
    run('keytool','-genkeypair','-storetype','PKCS12','-keystore',d/'debug.p12','-alias','qa','-keyalg','RSA','-keysize','2048','-validity','365','-dname','CN=QA09','-storepass','android','-keypass','android','-noprompt')
run('java','-jar',bt/'lib/apksigner.jar','sign','--ks',d/'debug.p12','--ks-key-alias','qa','--ks-pass','pass:android','--v4-signing-enabled','false','--out',d/'seed.apk',d/'aligned.apk')
