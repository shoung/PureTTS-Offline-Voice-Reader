"""Build Mili Mandarin as a static Rust archive for the private Android JNI library."""
from pathlib import Path
import io, os, re, shutil, subprocess, zipfile, sys
root=Path(__file__).resolve().parents[1]
os.chdir(root)
base=Path('.build/mili09').resolve()
out=Path('engine/mili')
revs={'chibi':'603bd7f6deac8b6293ca0bb72f99b167b2fcd5a0',
      'mili-tts':'a99a6c7405bf063d47b5ae8d4765e6f239dc392d'}
for name,rev in revs.items():
    repo=base/name
    if not (repo/'.git').is_dir():
        subprocess.run(['git','clone','https://github.com/kevinzhow/'+('chibi_tts_flutter' if name=='chibi' else name)+'.git',repo],check=True)
    path='rust' if name=='chibi' else 'zh_frontend'
    archive=subprocess.check_output(['git','-C',repo,'archive','--format=zip',rev,path,'LICENSE','NOTICE'])
    with zipfile.ZipFile(io.BytesIO(archive)) as z:
        for entry in z.namelist():
            if entry.startswith(path+'/'):
                z.extract(entry,base/'src')
        (out/(name+'-NOTICE')).write_bytes(z.read('NOTICE'))
        if name=='mili-tts': (out/'LICENSE').write_bytes(z.read('LICENSE'))
src=base/'src/rust'
def replace(path,pattern,sub):
    text,count=re.subn(pattern,sub,path.read_text(encoding='utf8'),flags=re.M)
    if count!=1: raise ValueError(path)
    path.write_text(text,encoding='utf8')
replace(src/'Cargo.toml',r'^zh_frontend = .+$','zh_frontend = { path = "../zh_frontend", features = ["neural-yomi"] }')
replace(src/'Cargo.toml',r'^crate-type = .+$','crate-type = ["staticlib"]')
replace(src/'../zh_frontend/Cargo.toml',r'^chibi-core = .+$','chibi-core = { path = "../rust/crates/core", optional = true }')
replace(src/'Cargo.lock',r'^source = "git\+https://github.com/kevinzhow/mili-tts\.git.*\n','')
with (src/'src/ffi.rs').open('a',encoding='utf8') as f:
    f.write('\n'+(out/'diagnostic.rs').read_text(encoding='utf8'))
    f.write('\n'+(out/'correction.rs').read_text(encoding='utf8'))
shutil.copyfile(src/'include/chibi_tts_ffi.h',out/'chibi_tts_ffi.h')
if '--prepare-only' in sys.argv:
    sys.exit(0)
os.environ['CARGO_TARGET_DIR']=str(base/'target')
subprocess.run(['cargo','build','--locked','--release','--target','aarch64-linux-android','--lib','-p','chibi_tts_ffi'],cwd=src,check=True)
shutil.copyfile(base/'target/aarch64-linux-android/release/libchibi_tts_ffi.a',out/'libchibi_tts_ffi.a')
