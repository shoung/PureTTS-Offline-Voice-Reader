"""將六份測試 MP3 與診斷紀錄存到 QA 暫存目錄。"""
from pathlib import Path
import re
import subprocess
root=Path(__file__).resolve().parents[2]
out=root/'.build/qa09b'
adb=[str(root/'.build/sdk/platform-tools/adb.exe'),'-s','emulator-5582']
text=(out/'probe-result.txt').read_text(encoding='utf-8-sig')
for name,size in re.findall(r'MP3 ([a-z0-9-]+) bytes=(\d+)',text):
    data=subprocess.check_output(adb+['exec-out','content','read','--uri','content://tw.listen.pocket.qa09b.output/'+name])
    if len(data)!=int(size): raise RuntimeError(f'{name}: {len(data)} != {size}')
    (out/(name+'.mp3')).write_bytes(data)
    print(name,len(data),data[:4].hex())
log=subprocess.check_output(adb+['logcat','-d','-s','PureTTS-Yomi:D','PureTTS-Mili:I','AndroidRuntime:E'])
(out/'native-log.txt').write_bytes(log)
