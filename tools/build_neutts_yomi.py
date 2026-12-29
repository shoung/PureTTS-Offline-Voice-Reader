"""Rebuild just the Mandarin G2P object and relink the existing three-tier Android runtime.
The local upstream tree and the 0.8/0.9 reference library remain unchanged.
"""
from pathlib import Path
import subprocess
root=Path("Y:/")
if not (root/"build.py").samefile(Path(__file__).resolve().parents[1]/"build.py"):
    raise RuntimeError("Map Y: to this checkout first")
build=root/"native-build/android-ascii"
runtime=root/"native-build/neutts/runtime"
out=root/".build/neutts09b"
out.mkdir(exist_ok=True)
ndk=root/".build/sdk/android-ndk-r28c/toolchains/llvm/prebuilt/windows-x86_64/bin"
commands=subprocess.check_output([root/".build/sdk/cmake/bin/ninja.exe","-C",build,"-t","commands","neutts"],encoding="utf8").splitlines()
flags=next(x for x in commands if x.endswith("/zh_g2p.cpp")).split(" -MD ")[0].split()
code=(runtime/"src/runtime/text/src/frontend/zh_g2p.cpp").read_text(encoding="utf8")
def edit(old,new,n=1):
    global code
    if code.count(old)!=n: raise RuntimeError("Unsupported upstream revision at "+old)
    code=code.replace(old,new)
edit("Phrase(last_node, last_len, out);","Phrase(last_node, last_len, pos, out);",2)
edit("void Phrase(uint32_t node, size_t len, Out& out)","void Phrase(uint32_t node, size_t len, size_t at, Out& out)")
edit("out.Dict(d_.Syl(d_.phrase_syls[start + i]));","out.Dict(d_.Syl(d_.phrase_syls[start + i]), at+i);")
edit("out.Dict(d_.Syl(id));","out.Dict(d_.Syl(id),at);")
edit("void Dict(std::string_view syl) { out_.emplace_back(syl); }","void Dict(std::string_view syl, size_t) { out_.emplace_back(syl); }")
edit("class ListSink {",'#include "assisted_sink.inc"\nclass ListSink {')
edit("JoinSink sink(d, sc.cps.data(), out);","JoinSink base(d, sc.cps.data(), out);\n  AssistedSink sink(d,base,utf8,sc.cps.size());")
src=out/"zh_g2p.cpp"
src.write_text('// PureTTS modified NeuTTS G2P (see tools/build_neutts_yomi.py)\n#include "neutts_yomi.inc"\n'+code,encoding="utf8")
obj=out/"zh_g2p.o"
subprocess.run([*flags,"-IY:/engine/mili","-IY:/engine/include","-c",src,"-o",obj],cwd=build,check=True)
# Use only the compiler argv; do not execute the shell wrapper printed by Ninja.
link=commands[-1].split(" && ")[1].split()
if not link[0].endswith("clang++.exe") or "libneutts.so" not in link: raise RuntimeError("unexpected link command")
i=link.index("libneutts.so")
link[i:i+1]=[str(out/"libneutts.so"),str(obj)]
link=[("--dependency-file="+str(out/"link.d")) if s.startswith("--dependency-file=") else s for s in link]
subprocess.run(link,cwd=build,check=True)
dest=root/"engine/optimized/arm64-v8a/yomi"
dest.mkdir(exist_ok=True)
subprocess.run([ndk/"llvm-strip.exe","--strip-unneeded","-o",dest/"libneutts.so",out/"libneutts.so"],check=True)
exports=subprocess.check_output([ndk/"llvm-nm.exe","-D","--defined-only",dest/"libneutts.so"],encoding="utf8")
assert "neutts_synthesize_assisted" in exports
print("ARM64 assisted NeuTTS:",(dest/"libneutts.so").stat().st_size,"bytes")
