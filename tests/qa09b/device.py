"""僅操作 emulator-5582，保留畫面與匯出紀錄。"""
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[2]
out=root/'.build/qa09b'
adb=[str(root/'.build/sdk/platform-tools/adb.exe'),'-s','emulator-5582']
def run(*args):
    return subprocess.check_output(adb+list(args))
if sys.argv[1]=='shot':
    (out/(Path(sys.argv[2]).name+'.png')).write_bytes(run('exec-out','screencap','-p'))
elif sys.argv[1]=='ui':
    run('shell','uiautomator','dump','/data/local/tmp/qa09b.xml')
    raw=run('exec-out','cat','/data/local/tmp/qa09b.xml').decode('utf8','replace')
    tree=ET.fromstring(raw[raw.index('<?xml'):raw.rindex('</hierarchy>')+12])
    for n in tree.iter('node'):
        a=n.attrib
        if a.get('text') or a.get('content-desc'):
            print(a.get('text'),a.get('content-desc'),a.get('bounds'))
elif sys.argv[1]=='mp3':
    name=sys.argv[2]
    if not all(c in 'abcdefghijklmnopqrstuvwxyz0123456789-' for c in name): raise ValueError(name)
    (out/(name+'.mp3')).write_bytes(run('exec-out','content','read','--uri','content://tw.listen.pocket.qa09b.output/'+name))
else:
    print(run(*sys.argv[1:]).decode('utf8','replace'))
