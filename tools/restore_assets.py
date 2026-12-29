"""Recover the exact 0.8 runtime data and GGUF files from the signed release.
Run python tools/restore_assets.py path/to/PureTTS-0.8.apk. No credentials are needed.
"""
from pathlib import Path
import hashlib
import sys
import zipfile

root = Path(__file__).resolve().parents[1]
release = "8d0f59f619937d1a473d29d1d1508a3bf14a2c8d0581df15807fa567f0da14ff"

def sha256(file):
    h = hashlib.sha256()
    with file.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()

if len(sys.argv) != 2:
    raise SystemExit("Usage: python tools/restore_assets.py PureTTS-0.8.apk")
apk = Path(sys.argv[1])
if sha256(apk) != release:
    raise SystemExit("Use the unmodified PureTTS-0.8.apk from the GitHub release.")
with zipfile.ZipFile(apk) as src:
    files = {"lib/arm64-v8a/libneutts.so": "engine/optimized/arm64-v8a/libneutts.so"}
    for entry in src.namelist():
        if entry.startswith("assets/tts/neutts-data/") and not entry.endswith("/"):
            files[entry] = "engine/" + entry[len("assets/tts/"):]
        elif entry.startswith("assets/tts/neutts-") and entry.endswith(".gguf"):
            files[entry] = "models/" + Path(entry).name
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
