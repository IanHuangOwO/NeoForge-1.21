"""TEMPLATE for a 2D set: block texture (plus an animated one), item icon, container GUI with its slot layout, particle frames.
Copy as gen_<name>_textures.py next to a copy of the `mdl` folder and replace the PAINT section. It writes, checks and previews in one run.
"""
import math
from mdl.lib import Palette, hn, vnoise
from mdl.tex2d import Canvas, Gui, Pack2D, arrow, noise_fill, check_2d, preview_2d
from mdl.check import Report

NS = "examplemod"
OUT = "example_textures_pack"
P = Palette.preset("arcane_clockwork")
GLOW = P["glow"]
OL = P["outline"][0]
pk = Pack2D(OUT, NS)

# ================================================================ PAINT: block texture, 16 x 16, must tile without seams
brass = Canvas(16, 16)
brass.paint(0, 0, 16, 16, noise_fill(P["brass"], seed=4))
for x in range(16):                                   # plate seams every 8 px, lit from the top-left
    brass.px(x, 7, P["brass"][0]), brass.px(x, 8, P["brass"][2])
for y in range(16):
    brass.px(7, y, P["brass"][0]), brass.px(8, y, P["brass"][2])
for cx, cy in ((3, 3), (11, 3), (3, 11), (11, 11)):  # rivets
    brass.px(cx, cy, P["brass"][2]), brass.px(cx + 1, cy + 1, P["brass"][0])
pk.block_texture("brass_plate", brass)

# animated: a carved rune that pulses (8 frames stacked vertically + .mcmeta). Glow colours are allowed here only if the block renders it emissive;
# this one stays in normal colours so it is safe on any render type.
RUNE = ["..#.", ".##.", "#.#.", "..#.", "..#.", ".###"]
frames = []
for f in range(8):
    c = Canvas(16, 16)
    c.paint(0, 0, 16, 16, noise_fill(P["stone"], seed=9))
    k = 0.5 + 0.5 * math.sin(math.tau * f / 8)
    col = P["indigo"][2] if k > 0.6 else (P["indigo"][1] if k > 0.25 else P["indigo"][0])
    c.glyph(6, 5, RUNE, col)
    frames.append(c)
pk.block_texture("rune_stone", frames[0], frames=frames, frametime=3)

# ================================================================ PAINT: item icon, 16 x 16, outline + light/dark edges
icon = Canvas(16, 16)
for y in range(2, 14):                               # a crystal shard: diamond shape
    half = 3 - abs(y - 7.5) * 0.45
    for x in range(16):
        if abs(x - 7.5) <= half:
            icon.px(x, y, P["indigo"][1])
icon.shade_edges(P["indigo"][2], P["indigo"][0])
icon.px(6, 5, (200, 210, 255)), icon.px(6, 6, (200, 210, 255))     # glint (not a glow colour)
icon.outline(OL)
pk.item_icon("crystal_shard", icon)

# ================================================================ PAINT: container GUI 176 x 166 (two inputs, one big output, progress arrow)
g = Gui(176, 166)


def plate(u, v, w, h):
    d = min(u, v, w - 1 - u, h - 1 - v)
    lit = min(u, v) <= min(w - 1 - u, h - 1 - v)
    if d == 0:
        return OL
    if d == 1:
        return P["brass"][2] if lit else P["brass"][0]
    if d == 2:
        return P["brass"][1]
    n = hn(u, v, 3)
    return P["copper"][2] if n < 0.03 else (P["copper"][0] if n > 0.965 else P["copper"][1])


g.panel(plate)
for x, y in ((0, 0), (175, 0), (0, 165), (175, 165)):
    g.c.px(x, y, None)                               # rounded corners
g.slot(44, 26, "input_a")
g.slot(44, 48, "input_b")
g.slot(116, 37, "output", size=26)
g.c.paint(79, 37, 24, 16, arrow(body=P["copper"][0], edge=OL))                   # empty arrow drawn on the panel
g.sprite("arrow_full", 24, 16, arrow(body=P["brass"][2], edge=OL))               # Java blits this over it, clipped by progress
g.mark("progress", 79, 37, 24, 16)
g.mark("title", 8, 6)
g.mark("inventory_label", 8, 72)
g.player_inventory(8, 84)
pk.gui("example_machine", g)

# ================================================================ PAINT: particle, 8 x 8, four frames (sparkle that fades)
pf = []
for f in range(4):
    c = Canvas(8, 8)
    r = 3 - f * 0.7
    for i in range(8):
        for j in range(8):
            d = abs(i - 3.5) + abs(j - 3.5)
            if d <= r:
                c.px(i, j, GLOW[1] if d < r - 1.2 else GLOW[0])
    pf.append(c)
pk.particle("rune_spark", pf)

# ================================================================ CHECK + PREVIEW
R = Report()
check_2d(pk, R, glow=GLOW, glow_ok=("particle",))
preview_2d(pk, "example_textures_preview.png")
R.finish()
