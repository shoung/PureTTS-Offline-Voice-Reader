from pathlib import Path
import subprocess,re,sys
root=Path.cwd()
if not str(root).isascii(): raise SystemExit('Run from an ASCII workspace path (Windows subst is supported).')
base=root/'native-build'
cm=root/'.build/sdk/cmake/bin/cmake.exe'
ninja=root/'.build/sdk/cmake/bin/ninja.exe'
ndk=root/'.build/sdk/android-ndk-r28c'
bin=ndk/'toolchains/llvm/prebuilt/windows-x86_64/bin'
src=base/'neutts/runtime'
icu=base/'icu-src/icu'
tiers=base/'tier-libs'
tiers.mkdir(exist_ok=True)
log=(base/'tiers-build.log').open('w',encoding='utf-8',buffering=1)
def run(args, capture=False):
    args=list(map(str,args))
    print('RUN',subprocess.list2cmdline(args),file=log,flush=True)
    if capture:
        return subprocess.check_output(args,stderr=log,encoding='utf-8',errors='replace')
    subprocess.run(args,stdout=log,stderr=subprocess.STDOUT,check=True)
def configure(build,arch):
    run([cm,'-S',src,'-B',build,'-G','Ninja',
         '-DCMAKE_MAKE_PROGRAM='+str(ninja),'-DCMAKE_TOOLCHAIN_FILE='+str(ndk/'build/cmake/android.toolchain.cmake'),
         '-DANDROID_ABI=arm64-v8a','-DANDROID_PLATFORM=android-24','-DANDROID_STL=c++_static',
         '-DFETCHCONTENT_SOURCE_DIR_NEUTTS_ICU='+str(icu),'-DCMAKE_DISABLE_FIND_PACKAGE_Git=TRUE',
         '-DNEUTTS_X86=FALSE','-DCMAKE_BUILD_TYPE=Release','-DNEUTTS_SHARED=ON','-DNEUTTS_CLI=OFF',
         '-DNEUTTS_JAPANESE=OFF','-DNEUTTS_CHINESE=ON','-DNEUTTS_TELEMETRY_DEFAULT=-1',
         '-DNEUTTS_TELEMETRY_URL=','-DGGML_CPU_ARM_ARCH='+arch])
def seal(lib,tier):
    nm=run([bin/'llvm-nm.exe','-g','--defined-only',lib],True)
    elf=run([bin/'llvm-readelf.exe','-g','-W',lib],True)
    symbols=set()
    for line in nm.splitlines():
        f=line.split()
        if len(f)==3:
            symbols.add(f[2])
    symbols.update(re.findall(r"^COMDAT group section \[\s*\d+\] `[^']*' \[(.*)\]",elf,re.M))
    syms=tiers/(tier+'.syms')
    syms.write_text(''.join(x+' '+x+'__'+tier+'\n' for x in sorted(symbols)),encoding='utf-8')
    sealed=tiers/('libggml-cpu-'+tier+'.a')
    run([bin/'llvm-objcopy.exe','--redefine-syms='+str(syms),lib,sealed])
    out=run([bin/'llvm-objdump.exe','-h',sealed],True)
    if re.search(r'\.(init_array|ctors)',out):
        raise RuntimeError('static constructors in '+tier)
    check=run([bin/'llvm-nm.exe','-g','--defined-only',sealed],True)
    for line in check.splitlines():
        f=line.split()
        if len(f)==3 and not f[2].endswith('__'+tier):
            raise RuntimeError('unsealed symbol '+f[2])
    print('SEALED',tier,len(symbols),file=log,flush=True)
    return sealed
libs=[]
for tier,arch in [('baseline',''),('a11','armv8.2-a+fp16'),('a13','armv8.2-a+fp16+dotprod')]:
    b=base/('cpu-'+tier)
    configure(b,arch)
    run([cm,'--build',b,'--target','ggml-cpu','--parallel','12'])
    found=list(b.rglob('libggml-cpu.a'))
    if len(found)!=1: raise RuntimeError('archive count '+str(found))
    libs.append(seal(found[0],tier))
b=base/'android-ascii'
configure(b,'')
run([cm,'-S',src,'-B',b,'-DNEUTTS_CPU_TIERS='+';'.join(map(str,libs))])
run([cm,'--build',b,'--target','neutts','--parallel','12'])
out=root/'engine/optimized/arm64-v8a'
out.mkdir(parents=True,exist_ok=True)
run([bin/'llvm-strip.exe','--strip-unneeded','-o',out/'libneutts.so',b/'libneutts.so'])
print('DONE',file=log,flush=True)
