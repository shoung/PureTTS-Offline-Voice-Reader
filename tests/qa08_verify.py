"""Verify release artifacts and run JVM regression tests in QA08 only."""
import argparse
import pathlib
import subprocess
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
OUT = ROOT / '.build/qa08'
SDK = ROOT / '.build/sdk'
SRC = ROOT / 'app/src/main/java/tw/listen/pocket'


def run(*args):
    subprocess.run([str(a) for a in args], cwd=ROOT, check=True)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--apk', type=pathlib.Path, required=True)
    p.add_argument('--aab', type=pathlib.Path, required=True)
    a = p.parse_args()
    OUT.mkdir(parents=True, exist_ok=True)
    run('java', '-jar', SDK / 'android-15/lib/apksigner.jar', 'verify',
        '--verbose', '--print-certs', a.apk.resolve())
    run('jarsigner', '-verify', '-verbose', '-certs', a.aab.resolve())
    for artifact in (a.apk, a.aab):
        with zipfile.ZipFile(artifact) as z:
            if z.testzip():
                raise RuntimeError('封存檔損毀：' + str(artifact))
    run(SDK / 'android-15/aapt2.exe', 'dump', 'badging', a.apk.resolve())
    classes = OUT / 'jvm'
    classes.mkdir(exist_ok=True)
    run('python', '-X', 'utf8', ROOT / 'tests/qa12/fixtures.py', OUT / 'fixtures')
    stubs = sorted((ROOT / 'tests/external').rglob('*.java'))
    epub_tests = sorted((ROOT / 'tests/qa12').glob('*.java'))
    run('javac', '-encoding', 'UTF-8', '-d', classes, SRC / 'BookText.java',
        SRC / 'Book.java', SRC / 'IncomingBook.java', SRC / 'BookDocument.java',
        SRC / 'EpubReader.java', *epub_tests,
        ROOT / 'tests/BookTextQa.java', ROOT / 'tests/ParagraphQa.java',
        ROOT / 'tests/ItalicQa.java', *stubs)
    for suite in ('BookTextQa', 'tw.listen.pocket.ParagraphQa', 'ItalicQa',
                  'tw.listen.pocket.IncomingQa'):
        run('java', '-cp', classes, suite, classes / 'data')
    run('java', '-cp', classes, 'tw.listen.pocket.EpubQa', OUT / 'fixtures')


if __name__ == '__main__':
    main()
