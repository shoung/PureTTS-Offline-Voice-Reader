"""Rebuild jump3r from an extracted, optionally modified source JAR using a desktop JDK.

Usage: python build_mp3.py <directory containing de/sciss/jump3r>
Output: .build/mp3-rebuilt.jar
"""
from pathlib import Path
import subprocess
import sys
import tempfile
from zipfile import ZipFile


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    source = Path(sys.argv[1]).resolve()
    files = sorted((source / "de" / "sciss" / "jump3r").rglob("*.java"))
    if not files:
        raise SystemExit("No jump3r Java sources found")
    build = Path(__file__).resolve().parent / ".build"
    build.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=build) as temporary:
        classes = Path(temporary) / "classes"
        classes.mkdir()
        subprocess.run(["javac", "-encoding", "UTF-8", "-source", "8", "-target", "8",
                        "-d", str(classes), *map(str, files)], check=True)
        with ZipFile(build / "mp3-rebuilt.jar", "w") as jar:
            for file in sorted(classes.rglob("*.class")):
                jar.write(file, file.relative_to(classes).as_posix())


if __name__ == "__main__":
    main()
