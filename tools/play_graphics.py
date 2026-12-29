from pathlib import Path
from playwright.sync_api import sync_playwright
from xml.etree import ElementTree as ET
import os,base64
base=Path(__file__).resolve().parents[1]
src=base/"app/src/main/res"
brand=src/"drawable-nodpi"
out=base/"GooglePlay"/"graphics"
out.mkdir(parents=True,exist_ok=True)
ns='{http://schemas.android.com/apk/res/android}'
paths=[]
for el in ET.parse(src/"drawable/book.xml").getroot():
    color=el.get(ns+'fillColor')
    attrs=f'fill="{color}"' if len(color)==7 else 'fill="none" stroke="#403F36" stroke-width="3.2" stroke-linecap="round"'
    paths.append('<path '+attrs+' d="'+el.get(ns+"pathData")+'"/>')
mark='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">'+''.join(paths)+'</svg>'
labels={'en-US':'Offline Voice Reader','zh-TW':'極簡聽書','zh-CN':'极简听书','ja-JP':'オフライン音声リーダー','ko-KR':'오프라인 음성 리더','vi':'Đọc sách ngoại tuyến'}
with sync_playwright() as lib:
    exe=Path(os.environ['ProgramFiles'])/'Google/Chrome/Application/chrome.exe'
    browser=lib.chromium.launch(executable_path=exe,headless=True)
    page=browser.new_page(viewport={"width":1024,"height":500})
    template=out/'render.html'
    template.write_text('<!doctype html><meta charset="utf-8">',encoding='utf8')
    page.goto(template.as_uri())
    page.set_content('<style>*{margin:0}svg{display:block;width:512px;height:512px}</style>'+mark)
    icon=page.evaluate("""async svg => {
        const c=document.createElement('canvas'); c.width=c.height=512;
        const img=new Image(); img.src='data:image/svg+xml;charset=utf-8,'+encodeURIComponent(svg);
        await img.decode(); c.getContext('2d',{alpha:true}).drawImage(img,0,0,512,512);
        return c.toDataURL('image/png').split(',')[1];
    }""",mark)
    (out/'icon-512.png').write_bytes(base64.b64decode(icon))
    for lang,subtitle in labels.items():
        title='<img class="logo" src="'+(brand/'wordmark.webp').as_uri()+'">' if lang=='zh-TW' else 'PureTTS'
        if lang=='zh-TW':subtitle='PureTTS'
        page.set_content(f"""<!doctype html><meta charset="UTF-8"><style>
        @font-face{{font-family:Paper;src:url("{(src.parent/'assets/NotoSerifTC.ttf').as_uri()}")}}
        *{{box-sizing:border-box;margin:0}}
        main{{width:1024px;height:500px;position:relative;overflow:hidden;background:#faefd8;color:#352f24}}
        img.land{{position:absolute;inset:-214px 0 auto;width:1024px;height:1250px}}
        .block{{position:absolute;top:66px;left:0;width:100%;text-align:center}}
        h1{{font:900 105px/125px Paper,Georgia,serif;letter-spacing:-5px;color:#302b23}}
        .logo{{width:386px;height:auto;display:block;margin:0 auto}}
        .caption{{display:flex;align-items:center;justify-content:center;gap:21px;margin-top:15px;color:#773d29;font:600 27px/1.25 Paper,serif;letter-spacing:2px}}
        .caption:before,.caption:after{{content:"";width:54px;height:1px;background:#99523e}}
        </style><main><img class="land" src="{(brand/'paper.png').as_uri()}">
        <div class="block"><h1>{title}</h1><div class="caption">{subtitle}</div></div></main>""")
        page.evaluate("document.fonts.ready")
        page.locator('main').screenshot(path=out/f"feature-{lang}.png")
    browser.close()
    template.unlink()
