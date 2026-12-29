"""檢查 APK 資產與 ELF PT_LOAD 對齊。"""
import hashlib, struct, zipfile
from pathlib import Path

with zipfile.ZipFile('PureTTS-0.9-test.apk') as z:
    for i in z.infolist():
        if i.filename.startswith('assets/mili/') and i.filename.endswith('.gguf'):
            with z.open(i) as f:
                head=f.read(4);h=hashlib.sha256(head)
                for block in iter(lambda:f.read(1048576),b''):h.update(block)
            assert head==b'GGUF'
            print('MODEL',i.filename,i.file_size,h.hexdigest())
        if i.filename.startswith('lib/') and i.filename.endswith('.so'):
            data=z.read(i);assert data[:5]==b'\x7fELF\x02'
            phoff=struct.unpack_from('<Q',data,32)[0]
            entsize,count=struct.unpack_from('<HH',data,54)
            aligns=[]
            for n in range(count):
                off=phoff+n*entsize
                if struct.unpack_from('<I',data,off)[0]==1:aligns.append(struct.unpack_from('<Q',data,off+48)[0])
            print('ELF',i.filename,aligns)
            assert aligns and all(x>=16384 for x in aligns)
    print('LICENSES',*[i.filename for i in z.infolist() if 'NOTICE' in i.filename.upper() or 'LICENSE' in i.filename.upper()][:35])
