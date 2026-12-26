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
..........kkkkkkkk..........
.......kkkallllllmkkk.......
.....kkalhhhhlllllaamkk.....
....kalhhlllaaaaaaaammmk....
...kalhllaammmmmmmmmaaamk...
..kalhlamsskkkkkkssmmaaamk..
..kalhamskk......kksmaaamk..
.kalhlmsk..........ksmaaamk.
.kalhmsk............ksmaamk.
kalhlmsk............ksmalamk
kalhmsk..............ksmalmk
kalhmsk..............ksmalmk
kalhmsk..............ksmalmk
kalhmsk..............ksmalmk
kalhmsk..............ksmalmk
kalamsk..............ksmaamk
kmlamsk..............ksmaamk
ksmmssk..............kssmmsk
""".strip()

SOCKET = """
.kkkkkkk.
kyggooork
krroouuuk
kkkkkkkkk
""".strip()

# Gold inlay. Dots leave the enamel showing through the design.
DRAGON = """
............yyy...yy............
..............yg...gg...........
........yyyy...gg....g..........
..........yygg..gggg.gg.........
.....yyyy...ggg...ggg.g.........
...yyggggggg..ggg...gggg........
........yyggggggggggyyyyg...yy..
......yyyyyggggggggggg.gggygggg.
....yyyygggggggooggggg..ggggg.g.
..yygggg.ggggooo..ggggggggggggg.
.gg...yygggoo.......ogg.....go..
g....yyggoo..........ggg..g.....
....yygggo.............gggg.....
...yygggo...............go......
..yyggggo..............oo.......
.ygggggo........................
ygggggo.........................
ygg.ygo...................yyy...
gg.yggo.................yygggg..
g..yggo................yg...yyg.
..yyggg................g.....yg.
..ygggg......................gg.
..gggggg....................ggo.
..gg.ggg...................gggoo
..og.gggg.................gggoo.
...o..gggg..............ggggoo..
.......ggggg..........gggggoo...
........ggggggg....gggggggoo....
.........gggggggggggggggoo......
........gggg..gggggggooo........
.......ggg..gg...oooo...........
........ogg..gg.................
..........gggo..................
""".strip()

KEYHOLE = """
...yyyy...
.yyxxxxyy.
.yxxxxxxg.
ygxxxxxxgg
ygxxxxxxgg
ygxxxxxxgg
.gxxxxxxg.
..gxxxxg..
..gxxxxg..
..gxxxxg..
..gxxxxg..
.gxxxxxxg.
.gxxxxxxg.
.gggggggg.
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

    stamp(pixels, 18, 2, SHACKLE)
    for x in (17, 38):
        stamp(pixels, x, 19, SOCKET)

    # 42 x 40 case with a one-pixel lip around the black face.
    def plate(x, top, bottom, cut, color):
        for y in range(top, bottom + 1):
            inset = max(0, cut - min(y - top, bottom - y))
            line(y, x + inset, 63 - x - inset, color)

    plate(11, 22, 61, 5, "k")
    plate(12, 23, 60, 4, "u")
    plate(13, 23, 59, 4, "o")
    plate(14, 24, 58, 3, "f")
    line(58, 17, 46, "v")
    line(23, 17, 46, "y")
    for i in range(4):
        pixels[16 - i, 24 + i] = COLORS["y"]
        pixels[47 + i, 24 + i] = COLORS["g"]
    for y in range(28, 56):
        pixels[13, y] = COLORS["g" if y < 42 else "o"]
        pixels[49, y] = COLORS["v"]
    for x in (17, 38):
        line(23, x, x + 8, "g")

    # Keep the 32 x 33 inlay centered independently of the keyhole.
    stamp(pixels, 16, 25, DRAGON)
    stamp(pixels, 27, 36, KEYHOLE)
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
