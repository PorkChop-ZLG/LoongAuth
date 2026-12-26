"""Draw LoongAuth's icon from a 64 x 64 pixel grid. Requires Python 3 and Pillow.

Run python tools/draw_icon.py to rebuild the native and packaged PNGs.
Use --preview DIR to write only the native sprite and size previews.
"""
import argparse
from pathlib import Path

from PIL import Image, ImageColor

ROOT = Path(__file__).resolve().parents[1]
NATIVE = ROOT / "docs/images/loongauth-64.png"
ICON = ROOT / "src/main/resources/loongauth.png"

# Pixels are opaque or empty. No outlines are antialiased.
PALETTE = {
    "k": "#0d0d14", "f": "#17161c", "v": "#29262b",
    "s": "#363946", "m": "#575e6c", "a": "#788491", "l": "#99a6af", "h": "#bdc7cb",
    "u": "#57351f", "r": "#93602a", "o": "#c78b35", "g": "#efb944", "y": "#ffda72",
    "x": "#09090e",
}

COLORS = {key: ImageColor.getcolor(rgb, "RGBA") for key, rgb in PALETTE.items()}

# Silver-grey steel shackle. The last two rows shade the metal inside the sockets.
SHACKLE = """
...........kkkkkkkkkk...........
........kkkallllllllmkkk........
......kkalhhhhhhlllllaamkk......
.....kalhhhlllaaaaaaaaaammk.....
....kalhlllaaammmmmmmmaaammk....
...kalhllaammssssssssmmmaaamk...
..kalhllaamsskkkkkkssmmmaaammk..
..kalhlamskkk......kkksmmaaamk..
.kalhlamskk..........kksmaaammk.
.kalhlamsk............ksmmaaamk.
.kalhlmsk..............ksmaalmk.
kalhlmsk................ksmaalmk
kalhlmsk................ksmaalmk
kalhlmsk................ksmaalmk
kalhlmsk................ksmaalmk
kalhlmsk................ksmaalmk
kallamsk................ksmaalmk
kmllmssk................ksmaammk
ksmmmssk................kssmmmsk
""".strip()

SOCKET = """
.kkkkkkkk.
kyggoooork
krrooouuuk
kkkkkkkkkk
""".strip()

# Gold inlay. Dots leave the enamel showing through the design.
DRAGON = """
.................yyy...yy.................
...................gg...gg................
...........yyyyy....gggg..g...............
..............yyygg...gggg.gg.............
.......yyyyyy.....gggg..gggggg............
.....yyyyggggggg.....gggggyyyyyg..........
...........yyyggggggggggggggg..gg...yyy...
.......yyyyyyygggggggggggggggg..gggggggg..
....yyyyyggggggggooooo...gggggggggggg.gg..
..yyggg..ggggggoooo....ggggggggggggggggg..
.gg....yyyyggooo..........ogg....g..ogo...
.....yyyggggoo.............gggg...g.......
....yygggggoo.................ooggg.......
..yyyggggoo.....................gg........
.yygggggoo....................ooo.........
yygg.gggo.................................
gg..yyggo.........................yyyy....
...yygggo.......................yyggggg...
...yygggo......................yg...yygg..
..yyggggg......................g.....ygg..
..gggggggg...........................gggo.
..gggggggg..........................gggoo.
..ogg.ggggg.......................ggggooo.
...oo..ggggg....................gggggooo..
....o...gggggg................gggggooo....
.........gggggggg..........ggggggooo......
...........oggggggggggggggggggooo.........
..........ggggg....ggggggggooo............
.........gggg..gg.....ooooo...............
..........oog...gg........................
............ggggo.........................
""".strip()

KEYHOLE = """
....yyyy....
..yyxxxxyy..
.yyxxxxxxgy.
.gxxxxxxxxg.
ygxxxxxxxxgg
ygxxxxxxxxgg
.gxxxxxxxxg.
..ggxxxxgg..
...gxxxxg...
...gxxxxg...
..ggxxxxgg..
..gxxxxxxg..
..gggggggg..
""".strip()


def stamp(canvas, x, y, pattern):
    rows = pattern.splitlines()
    for dy, row in enumerate(rows):
        assert len(row) == len(rows[0]), (dy, row)
        for dx, color in enumerate(row):
            if color != ".":
                canvas[x + dx, y + dy] = COLORS[color]


def sprite():
    image = Image.new("RGBA", (64, 64))
    pixels = image.load()

    def line(y, start, end, color):
        for x in range(start, end + 1):
            pixels[x, y] = COLORS[color]

    stamp(pixels, 16, 2, SHACKLE)
    for x in (15, 39):
        stamp(pixels, x, 20, SOCKET)

    # Stack cut-corner plates to leave a one-pixel lip around the black face.
    def plate(x, top, bottom, cut, color):
        for y in range(top, bottom + 1):
            inset = max(0, cut - min(y - top, bottom - y))
            line(y, x + inset, 63 - x - inset, color)

    plate(7, 23, 61, 5, "k")
    plate(8, 24, 60, 4, "u")
    plate(9, 24, 59, 4, "o")
    plate(10, 26, 58, 3, "f")
    line(58, 13, 50, "v")
    line(24, 13, 50, "y")
    line(25, 13, 50, "g")
    for i in range(4):
        pixels[12 - i, 25 + i] = COLORS["y"]
        pixels[51 + i, 25 + i] = COLORS["g"]
    for y in range(29, 56):
        pixels[9, y] = COLORS["g" if y < 43 else "o"]
        pixels[53, y] = COLORS["v"]
    for x in (15, 39):
        line(24, x, x + 9, "g")

    stamp(pixels, 11, 27, DRAGON)
    stamp(pixels, 26, 39, KEYHOLE)
    return image


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--preview", type=Path)
    args = parser.parse_args()
    art = sprite()
    if args.preview:
        args.preview.mkdir(parents=True, exist_ok=True)
        for size in (64, 128, 512):
            art.resize((size, size), Image.Resampling.NEAREST).save(args.preview / f"{size}.png")
    else:
        NATIVE.parent.mkdir(parents=True, exist_ok=True)
        art.save(NATIVE)
        art.resize((512, 512), Image.Resampling.NEAREST).save(ICON)


if __name__ == "__main__":
    main()
