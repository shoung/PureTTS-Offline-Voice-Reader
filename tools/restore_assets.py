"""Recover runtime data and GGUF files from an approved 0.8 or 0.9 package.
Run python tools/restore_assets.py PureTTS-0.9.apk. No credentials are needed.
"""
from pathlib import Path
import hashlib
import sys
import zipfile

root = Path(__file__).resolve().parents[1]
release = "8d0f59f619937d1a473d29d1d1508a3bf14a2c8d0581df15807fa567f0da14ff"
test09 = "174f89204fb2675252849de90ca57177ba44853e4d306f05637d8577e98e78d4"
test09_yomi = "ee787cf8348973ed58ee7982c4b8e95dcc39b9bd2a6269bbf59d23575d0da76b"

def sha256(file):
    h = hashlib.sha256()
    with file.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()

if len(sys.argv) != 2:
    raise SystemExit("Usage: python tools/restore_assets.py PureTTS-0.9.apk")
apk = Path(sys.argv[1])
apk_hash=sha256(apk)
if apk_hash not in (release,test09,test09_yomi):
    raise SystemExit("Expected the original 0.8 release or an approved 0.9 package.")
with zipfile.ZipFile(apk) as src:
    subdir="yomi/" if apk_hash==test09_yomi else ""
    files = {"lib/arm64-v8a/libneutts.so": "engine/optimized/arm64-v8a/"+subdir+"libneutts.so"}
    for entry in src.namelist():
        if entry.startswith("assets/tts/neutts-data/") and not entry.endswith("/"):
            files[entry] = "engine/" + entry[len("assets/tts/"):]
        elif entry.startswith("assets/tts/neutts-") and entry.endswith(".gguf"):
            files[entry] = "models/" + Path(entry).name
        elif entry.startswith("assets/mili/") and entry.endswith(".gguf"):
            files[entry] = "models/mili/" + Path(entry).name
    for source, relative in files.items():
        target = (root / relative).resolve()
        if root not in target.parents:
            raise ValueError(relative)
        data = src.read(source)
        if target.exists():
            if sha256(target) != hashlib.sha256(data).hexdigest():
                raise SystemExit(f"Refusing to overwrite a different file: {relative}")
            continue
        target.parent.mkdir(parents=True, exist_ok=True)
        with target.open("xb") as out:
            out.write(data)
        print(relative)
