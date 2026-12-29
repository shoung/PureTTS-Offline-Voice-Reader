"""ADB helpers for the isolated QA08 emulator. No microphone is used."""
import argparse
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / '.build' / 'qa08'
ADB = [str(ROOT / '.build/sdk/platform-tools/adb.exe'), '-s', 'emulator-5580']


def adb(*args):
    return subprocess.check_output(ADB + list(args))


def hierarchy():
    adb('shell', 'uiautomator', 'dump', '/data/local/tmp/qa08.xml')
    raw = adb('exec-out', 'cat', '/data/local/tmp/qa08.xml').decode('utf-8', 'replace')
    return ET.fromstring(raw[raw.index('<?xml'):raw.rindex('</hierarchy>') + 12])


def tap_label(label):
    for node in hierarchy().iter('node'):
        d = node.attrib
        if label in (d.get('text'), d.get('content-desc')):
            x, y, xx, yy = map(int, re.findall(r'\d+', d['bounds']))
            adb('shell', 'input', 'tap', str((x + xx) // 2), str((y + yy) // 2))
            return
    raise SystemExit('找不到項目：' + label)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('action', choices=['ui', 'tap', 'shot', 'shell', 'push', 'back'])
    p.add_argument('args', nargs='*')
    a = p.parse_args()
    if a.action == 'ui':
        for node in hierarchy().iter('node'):
            d = node.attrib
            if d.get('text') or d.get('content-desc'):
                print(d.get('text'), '|', d.get('content-desc'), '|', d.get('bounds'))
    elif a.action == 'tap':
        tap_label(' '.join(a.args))
    elif a.action == 'shot':
        name = Path(a.args[0]).name
        if not name.endswith('.png'):
            name += '.png'
        (OUT / 'screens').mkdir(parents=True, exist_ok=True)
        (OUT / 'screens' / name).write_bytes(adb('exec-out', 'screencap', '-p'))
    elif a.action == 'shell':
        print(adb('shell', *a.args).decode('utf-8', 'replace'))
    elif a.action == 'back':
        adb('shell', 'input', 'keyevent', '4')
    elif a.action == 'push':
        for book in (OUT / 'books').glob('*.txt'):
            dest = '/sdcard/Download/' + book.name
            print(adb('push', str(book), dest).decode('utf-8', 'replace'))
            adb('shell', 'am', 'broadcast', '-a', 'android.intent.action.MEDIA_SCANNER_SCAN_FILE',
                '-d', 'file://' + dest)


if __name__ == '__main__':
    main()
