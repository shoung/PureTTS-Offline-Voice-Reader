"""Keep the Rust GNU host linker on an ASCII sysroot in a Unicode workspace."""
import os
import subprocess
import sys

cmd = sys.argv[1:]
if "--crate-name" in cmd:
    root = os.environ["PURETTS_SYSROOT"]
    cmd += ["--sysroot", root]
    if "--target" not in cmd:
        cmd += ["-C", "link-self-contained=yes", "-L",
                "native="+root+"/lib/rustlib/x86_64-pc-windows-gnu/lib/self-contained"]
sys.exit(subprocess.run(cmd).returncode)
