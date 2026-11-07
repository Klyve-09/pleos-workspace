"""klyve logo: a mountain split by a crack (Old Norse kljúfa = to split; klyve = to climb).
Run: python3 build.py  -> regenerates PNG, SVG, Android resources, and JSON sources."""
from pathlib import Path
import json
from PIL import Image
from build_android import build_android

OUT = Path(__file__).resolve().parent
# Pleos Connect Static Color (theme-independent): Static Dark = basic_900 light,
# Static Light = basic_00 light. See pleos/designsystem/docs/design-tokens.md.
PALETTE = {'ink': '#131417', 'paper': '#FFFFFF'}
def rgba(h): h = h.lstrip('#'); return tuple(int(h[i:i+2], 16) for i in (0, 2, 4)) + (255,)
INK, PAPER, CLEAR = rgba(PALETTE['ink']), rgba(PALETTE['paper']), (0, 0, 0, 0)

# 16x16 mark. Steep mountain (2 rows per step), split by a 1px crack that jogs once.
MARK = [
'................',
'.......#........',
'......#.#.......',
'......#.#.......',
'.....##.##......',
'.....##.##......',
'....###.###.....',
'....###.###.....',
'...#####.###....',
'...#####.###....',
'..######.####...',
'..######.####...',
'.#######.#####..',
'.#######.#####..',
'................',
'................',
]

# Bold pixel font, 6x8 cells, 2px stems, 2px letter gap.
FONT = {
'K': ['11..11', '11.11.', '1111..', '111...', '111...', '1111..', '11.11.', '11..11'],
'L': ['11....', '11....', '11....', '11....', '11....', '11....', '111111', '111111'],
'Y': ['11..11', '11..11', '11..11', '.1111.', '..11..', '..11..', '..11..', '..11..'],
'V': ['11..11', '11..11', '11..11', '11..11', '11..11', '.1111.', '.1111.', '..11..'],
'E': ['111111', '111111', '11....', '11111.', '11111.', '11....', '111111', '111111'],
}
GAP = 2


def mark_img(fg, bg=None):
    im = Image.new('RGBA', (16, 16), CLEAR); p = im.load()
    if bg:
        r = 2
        for y in range(16):
            for x in range(16):
                dx = max(0, r - x, x - 15 + r); dy = max(0, r - y, y - 15 + r)
                if dx * dx + dy * dy <= r * r + 1: p[x, y] = bg
    for y, row in enumerate(MARK):
        for x, c in enumerate(row):
            if c == '#': p[x, y] = fg
    return im


def word_img(fg, text='KLYVE'):
    w = len(text) * 6 + (len(text) - 1) * GAP
    im = Image.new('RGBA', (w, 8), CLEAR); p = im.load()
    for i, ch in enumerate(text):
        for y, row in enumerate(FONT[ch]):
            for x, c in enumerate(row):
                if c == '1': p[i * (6 + GAP) + x, y] = fg
    return im


def up(im, k): return im.resize((im.width * k, im.height * k), Image.Resampling.NEAREST)


def lockup(fg):
    # Mark occupies rows 1..13; the 8px wordmark sits on the mountain's base line (row 13).
    m, w = mark_img(fg), word_img(fg)
    im = Image.new('RGBA', (16 + 3 + w.width + 1, 16), CLEAR)
    im.alpha_composite(m, (0, 0)); im.alpha_composite(w, (19, 6))
    return im


def stacked(fg):
    m, w = mark_img(fg), word_img(fg)
    W = w.width + 4
    im = Image.new('RGBA', (W, 16 + 2 + 8 + 2), CLEAR)
    im.alpha_composite(m, ((W - 16) // 2, 0)); im.alpha_composite(w, (2, 17))
    return im


up(mark_img(INK), 32).save(OUT / 'mark.png')
up(mark_img(INK, PAPER), 32).save(OUT / 'mark-badge.png')
up(mark_img(PAPER, INK), 32).save(OUT / 'mark-dark.png')
mark_img(INK, PAPER).save(OUT / 'mark-16.png')
up(mark_img(INK, PAPER), 2).save(OUT / 'mark-32.png')
up(mark_img(PAPER, INK), 2).save(OUT / 'mark-dark-32.png')
up(lockup(INK), 24).save(OUT / 'lockup.png')
up(lockup(PAPER), 24).save(OUT / 'lockup-light.png')
up(stacked(INK), 16).save(OUT / 'stacked.png')

# --- exports -------------------------------------------------------------
EXP = OUT / 'export'; EXP.mkdir(exist_ok=True)

def svg(im, path, bg=None):
    """One <rect> per pixel run on each row; crispEdges keeps it pixel-sharp at any size."""
    px = im.load(); w, h = im.size; out = []
    for y in range(h):
        x = 0
        while x < w:
            c = px[x, y]
            if c[3] == 0: x += 1; continue
            x0 = x
            while x < w and px[x, y] == c: x += 1
            out.append(f'<rect x="{x0}" y="{y}" width="{x - x0}" height="1" fill="#{c[0]:02X}{c[1]:02X}{c[2]:02X}"/>')
    path.write_text(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" '
                    f'shape-rendering="crispEdges">{"".join(out)}</svg>\n')

svg(mark_img(INK), EXP / 'mark.svg')
svg(mark_img(INK, PAPER), EXP / 'mark-badge.svg')
svg(mark_img(PAPER, INK), EXP / 'mark-dark.svg')
svg(lockup(INK), EXP / 'lockup.svg')
svg(lockup(PAPER), EXP / 'lockup-light.svg')
svg(stacked(INK), EXP / 'stacked.svg')

# Favicon: 16/32/48 frames, each an integer scale where possible.
badge = mark_img(INK, PAPER)
up(badge, 3).save(EXP / 'favicon.ico', sizes=[(16, 16), (32, 32), (48, 48)],
                  append_images=[badge, up(badge, 2)])
# Avatar / app-icon sizes (all integer multiples of the 16 grid).
for k in (4, 8, 16, 32, 64):
    up(badge, k).save(EXP / f'avatar-{16 * k}.png')
    up(mark_img(PAPER, INK), k).save(EXP / f'avatar-dark-{16 * k}.png')

# Android Adaptive Icon layers (Pleos App Icon guide: separate Foreground and Background).
# 108dp canvas at xxxhdpi = 432px; the 16-grid mark at 16x = 256px sits inside the 66dp
# (264px) safe zone, centred at offset 88.
ADA = EXP / 'adaptive-icon'; ADA.mkdir(exist_ok=True)
for name, fg, bg in (('light', INK, PAPER), ('dark', PAPER, INK)):
    fore = Image.new('RGBA', (432, 432), CLEAR)
    fore.alpha_composite(up(mark_img(fg), 16), (88, 88))
    fore.save(ADA / f'ic_launcher_foreground-{name}.png')
    Image.new('RGBA', (432, 432), bg).save(ADA / f'ic_launcher_background-{name}.png')
    preview = Image.new('RGBA', (432, 432), bg); preview.alpha_composite(fore)
    preview.save(ADA / f'preview-{name}.png')

(OUT / 'mark.json').write_text(json.dumps({'grid': 16, 'palette': PALETTE, 'rows': MARK}, indent=2) + '\n')
(OUT / 'font.json').write_text(json.dumps({'cell': [6, 8], 'gap': GAP, 'glyphs': FONT}, indent=2) + '\n')

build_android()

if __name__ == '__main__':
    for f in sorted(OUT.glob('*.png')):
        im = Image.open(f).convert('RGBA')
        cols = {color for _, color in im.getcolors() if color[3]}
        print(f'{f.name:20s} {im.size} opaque colors={len(cols)}')
    print('\n'.join(MARK))
