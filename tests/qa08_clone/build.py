from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import os
import subprocess

root = Path(__file__).resolve().parents[2]
os.chdir(root)
src = root / 'tests/qa08_clone'
out = root / '.build/qa08/clone-probe'
sdk = root / '.build/sdk'
bt = sdk / 'android-15'
platform = sdk / 'android-35/android.jar'
for sub in ('class', 'dex'):
    (out / sub).mkdir(parents=True, exist_ok=True)


def run(*args):
    subprocess.run([str(a) for a in args], check=True)


run(bt / 'aapt2.exe', 'link', '--manifest', src / 'AndroidManifest.xml',
    '-I', platform, '-o', out / 'base.apk')
run('javac', '-encoding', 'UTF-8', '-g:none', '-source', '8', '-target', '8',
    '-Xlint:-options', '-bootclasspath', str(platform) + os.pathsep + str(bt / 'core-lambda-stubs.jar'),
    '-d', out / 'class', src / 'CloneProbe.java')
with ZipFile(out / 'classes.jar', 'w') as z:
    for file in (out / 'class').rglob('*.class'):
        z.write(file, file.relative_to(out / 'class').as_posix())
run('java', '-cp', bt / 'lib/d8.jar', 'com.android.tools.r8.D8',
    '--release', '--min-api', '29', '--lib', platform, '--output', out / 'dex', out / 'classes.jar')
with ZipFile(out / 'base.apk', 'a') as z:
    for file in (out / 'dex').glob('classes*.dex'):
        z.write(file, file.name, ZIP_DEFLATED)
run(bt / 'zipalign.exe', '-f', '4', out / 'base.apk', out / 'aligned.apk')
os.environ['QA08_SIGN_PASSWORD'] = (root / '.build/signing/pass').read_text(encoding='ascii').strip()
run('java', '-jar', bt / 'lib/apksigner.jar', 'sign',
    '--ks', root / '.build/signing/reader.p12', '--ks-key-alias', 'reader',
    '--ks-pass', 'env:QA08_SIGN_PASSWORD', '--v4-signing-enabled', 'false',
    '--out', out / 'probe.apk', out / 'aligned.apk')
run('java', '-jar', bt / 'lib/apksigner.jar', 'verify', out / 'probe.apk')
