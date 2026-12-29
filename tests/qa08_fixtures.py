from pathlib import Path

OUT = Path(__file__).resolve().parents[1] / '.build' / 'qa08' / 'books'
OUT.mkdir(parents=True, exist_ok=True)
BOOKS = {
    '山間慢行.txt': '''山間慢行

天剛亮，山徑上的露水還沒有散去。風從杉樹之間穿過，帶來一點泥土的氣味。旅人把外套攏緊，沿著石階慢慢往上走。每走一步，遠處的河聲便清楚一些。

轉過彎，村落露出了屋頂。幾縷炊煙在淡藍色的天空下輕輕散開，窗邊的茶杯盛著剛煮好的熱茶。有人推開木門，向清晨打了一聲招呼。

午後的光落在溪邊，碎成細小的金色。旅人坐在平坦的石頭上，聽水繞過圓石，流向看不見的地方。此刻沒有需要趕赴的約定，只有一條安靜延伸的路。

傍晚回程時，山的輪廓漸漸融進薄霧。遠處亮起第一盞燈，像有人在窗前留下一封尚未拆開的信。旅人繼續走著，把這一天的聲音收進心裡。
''',
    'The Quiet Shore.txt': '''The Quiet Shore

At dawn, the shore lay silver beneath a pale sky. Small waves folded over the sand and slipped away, leaving delicate lines of foam. A traveler walked beside the water, listening to the gentle rhythm of the tide.

Beyond the dunes, a little house caught the first light. Its blue door stood open, and the scent of warm bread drifted along the path. A gull lifted from the fence and traced a slow circle above the bay.

By afternoon, the sea had turned the color of deep glass. The traveler sat on a smooth stone and watched the sunlight move across the water. Far out, a sail seemed to pause between the sky and the horizon.

As evening came, a lamp appeared in the window of the house. The wind softened, and the beach grew quiet again. The traveler followed the path home, carrying the sound of the waves into the gathering dark.
''',
}
for name, content in BOOKS.items():
    (OUT / name).write_text(content, encoding='utf-8')
