"""Exercise the real in-app locale picker and check the settings heading."""
import time
from qa08_ui import adb, hierarchy, tap_label, OUT

cases = [
    ('繁體中文', '設定', '介面語言'),
    ('简体中文', '设置', '界面语言'),
    ('日本語', '設定', '表示言語'),
    ('한국어', '설정', '화면 언어'),
    ('Tiếng Việt', 'Cài đặt', 'Ngôn ngữ giao diện'),
    ('English', 'Settings', 'Interface Language'),
]
tap_label('Settings')
time.sleep(2)
tap_label('Interface Language')
results = []
for choice, heading, row in cases:
    tap_label(choice)
    time.sleep(3)
    texts = {n.attrib.get('text', '') for n in hierarchy().iter('node')}
    if heading not in texts or row not in texts:
        raise AssertionError((choice, heading, row, sorted(texts)))
    results.append('PASS ' + choice + ' / ' + heading + ' / ' + row)
    if choice != 'English':
        tap_label(row)
        time.sleep(1)
(OUT / 'locales.log').write_text('\n'.join(results) + '\n', encoding='utf-8')
print('\n'.join(results))
