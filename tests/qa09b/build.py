"""建置以正式簽章簽署的獨立 instrumentation 測試套件。"""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import os
import subprocess

root=Path(__file__).resolve().parents[2]
os.chdir(root)
src=root/'tests/qa09b'
out=root/'.build/qa09b/probe'
sdk=root/'.build/sdk'
bt=sdk/'android-15'
platform=sdk/'android-35/android.jar'
for part in ('class','dex'):
    (out/part).mkdir(parents=True,exist_ok=True)
def run(*args):
    subprocess.run([str(x) for x in args],check=True)
run(bt/'aapt2.exe','link','--manifest',src/'AndroidManifest.xml','-I',platform,'-o',out/'base.apk')
run('javac','-J-Dfile.encoding=UTF-8','-encoding','UTF-8','-g:none','-source','8','-target','8',
    '-Xlint:-options','-bootclasspath',str(platform)+os.pathsep+str(bt/'core-lambda-stubs.jar'),
    '-d',out/'class',src/'Probe.java',src/'Seed.java',src/'Baseline.java',src/'OutputProvider.java')
with ZipFile(out/'classes.jar','w') as z:
    for f in (out/'class').rglob('*.class'):
        z.write(f,f.relative_to(out/'class').as_posix())
run('java','-cp',bt/'lib/d8.jar','com.android.tools.r8.D8','--release','--min-api','29',
    '--lib',platform,'--output',out/'dex',out/'classes.jar')
with ZipFile(out/'base.apk','a') as z:
    for f in (out/'dex').glob('classes*.dex'):
        z.write(f,f.name,ZIP_DEFLATED)
run(bt/'zipalign.exe','-f','4',out/'base.apk',out/'aligned.apk')
os.environ['QA09B_SIGN_PASSWORD']=(root/'.build/signing/pass').read_text(encoding='ascii').strip()
run('java','-jar',bt/'lib/apksigner.jar','sign','--ks',root/'.build/signing/reader.p12',
    '--ks-key-alias','reader','--ks-pass','env:QA09B_SIGN_PASSWORD','--v4-signing-enabled','false',
    '--out',out/'probe.apk',out/'aligned.apk')
