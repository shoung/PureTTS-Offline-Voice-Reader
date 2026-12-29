"""僅操作 QA09 模擬器。"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ADB = [str(ROOT / '.build/sdk/platform-tools/adb.exe'), '-s', 'emulator-5582']

def adb(*args):
    return subprocess.check_output(ADB + list(args))

def nodes():
    adb('shell', 'uiautomator', 'dump', '/data/local/tmp/qa09.xml')
    raw = adb('exec-out', 'cat', '/data/local/tmp/qa09.xml').decode('utf8', 'replace')
    return ET.fromstring(raw[raw.index('<?xml'):raw.rindex('</hierarchy>')+12]).iter('node')

def tap(label):
    for node in nodes():
        d = node.attrib
        if label in (d.get('text'), d.get('content-desc')):
            x,y,xx,yy = map(int, re.findall(r'\d+', d['bounds']))
            adb('shell','input','tap',str((x+xx)//2),str((y+yy)//2))
            time.sleep(1)
            return
    raise ValueError('找不到 ' + label)

if __name__ == '__main__':
    if sys.argv[1] == 'ui':
        for n in nodes():
            d=n.attrib
            if d.get('text') or d.get('content-desc'):
                print(d.get('text'), '|', d.get('content-desc'), '|', d.get('bounds'))
    elif sys.argv[1] == 'tap': tap(' '.join(sys.argv[2:]))
    elif sys.argv[1] == 'shot':
        out=ROOT/'.build/qa09/screens';out.mkdir(parents=True,exist_ok=True)
        (out/Path(sys.argv[2]).name).write_bytes(adb('exec-out','screencap','-p'))
    else: print(adb(*sys.argv[1:]).decode('utf8','replace'))
