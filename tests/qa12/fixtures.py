from pathlib import Path
import zipfile, struct, zlib
import sys
D=Path(sys.argv[1]) if len(sys.argv)>1 else Path('.build/qa12/fixtures')
D.mkdir(exist_ok=True)
paragraph='清晨的山路沿著河岸延伸，旅人停下腳步，聽見遠處書店傳來翻頁的聲音。'
(D/'長篇測試.txt').write_text('\n\n'.join(f'第{i}段。'+paragraph*3 for i in range(1,151)),encoding='utf-8')
(D/'長篇測試.md').write_text('---\ntitle: 測試書\n---\n'+ '\n\n'.join(f'## 第{i}章\n\n**旅人** '+paragraph*3 for i in range(1,81)),encoding='utf-8')
def chunk(t,d):
 return struct.pack('>I',len(d))+t+d+struct.pack('>I',zlib.crc32(t+d)&0xffffffff)
w,h=300,450
pixels=b''.join(b'\0'+b''.join(bytes((30+x//3,55+y//4,100)) for x in range(w)) for y in range(h))
png=b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>2I5B',w,h,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(pixels))+chunk(b'IEND',b'')
for version in (2,3):
 with zipfile.ZipFile(D/f'章節測試EPUB{version}.epub','w') as z:
  z.writestr('mimetype','application/epub+zip')
  z.writestr('META-INF/container.xml','<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/book.opf" media-type="application/oebps-package+xml"/></rootfiles></container>')
  nav='<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>' if version==3 else '<item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>'
  z.writestr('OEBPS/book.opf',f'<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="{version}.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">qa{version}</dc:identifier><dc:title>山河旅記 {version}</dc:title><dc:creator>測試作者</dc:creator><dc:language>zh-TW</dc:language><meta name="cover" content="cover"/></metadata><manifest><item id="cover" href="cover.png" media-type="image/png"'+ (' properties="cover-image"' if version==3 else '') +f'/>{nav}'+''.join(f'<item id="c{i}" href="c{i}.xhtml" media-type="application/xhtml+xml"/>' for i in range(1,4))+'</manifest><spine'+(' toc="ncx"' if version==2 else '')+'>'+''.join(f'<itemref idref="c{i}"/>' for i in range(1,4))+'</spine></package>')
  z.writestr('OEBPS/cover.png',png)
  for i in range(1,4):
   z.writestr(f'OEBPS/c{i}.xhtml',f'<?xml version="1.0"?><html xmlns="http://www.w3.org/1999/xhtml"><head><title>第{i}章</title></head><body><h1>第{i}章</h1>'+''.join('<p>'+paragraph*2+'</p>' for _ in range(20))+'</body></html>')
  z.writestr('OEBPS/nav.xhtml','<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><body><nav epub:type="toc"><ol>'+''.join(f'<li><a href="c{i}.xhtml">第{i}章</a></li>' for i in range(1,4))+'</ol></nav></body></html>')
  z.writestr('OEBPS/toc.ncx','<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1"><head/><docTitle><text>山河旅記</text></docTitle><navMap>'+''.join(f'<navPoint id="c{i}" playOrder="{i}"><navLabel><text>第{i}章</text></navLabel><content src="c{i}.xhtml"/></navPoint>' for i in range(1,4))+'</navMap></ncx>')
objects=[b'<< /Type /Catalog /Pages 2 0 R >>',b'<< /Type /Pages /Kids [3 0 R] /Count 1 >>',b'<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>',b'<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>']
s=b'BT /F1 14 Tf 50 740 Td (Offline PDF reading test. The river flows through the valley.) Tj 0 -24 Td (Second paragraph for speech verification.) Tj ET'
objects.append(b'<< /Length '+str(len(s)).encode()+b' >>\nstream\n'+s+b'\nendstream')
out=b'%PDF-1.4\n'; offsets=[0]
for i,obj in enumerate(objects,1):
 offsets.append(len(out)); out+=f'{i} 0 obj\n'.encode()+obj+b'\nendobj\n'
pos=len(out); out+=f'xref\n0 {len(offsets)}\n0000000000 65535 f \n'.encode()
for offset in offsets[1:]: out+=f'{offset:010d} 00000 n \n'.encode()
out+=f'trailer\n<< /Size {len(offsets)} /Root 1 0 R >>\nstartxref\n{pos}\n%%EOF\n'.encode()
(D/'文字測試.pdf').write_bytes(out)
print('測試檔已建立')
