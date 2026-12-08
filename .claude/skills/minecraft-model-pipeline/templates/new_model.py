"""TEMPLATE generator for one 3D model pack. Copy it as gen_<name>.py next to a copy of the `mdl` folder, then replace the BUILD section.

This example builds a small "clockwork lantern" block: stone foot, four brass posts, a cap with a round dial, a pair of meshing gears
(one baked still model + a table so the renderer can spin them), and a floating crystal that turns. It shows every common piece:
painted tiles, flat colours, boxes, prisms, rings, a tube, gears, glow decals, a moving part with a pivot, tables, README.
Units: px, 16 px = 1 block. Origin = the block's minimum corner, so the block centre is (8, 8, 8).
"""
import json
import math
import numpy as np
from mdl.lib import (Atlas, Mesh, Palette, X, Y, Z, unit, abox, box, prism, ring, tube, gem, decal, metal, skin, speckle, grain, glyph, bevel, stripes, r5)
from mdl import gears as G
from mdl.pack import Pack

# ================================================================ settings
NS = "examplemod"                  # mod namespace
NAME = "clockwork_lantern"         # base name for models, texture and tables
OUT = f"{NAME}_pack"
UNIT = 16                          # px per block (32 for detailed items)
P = Palette.preset("arcane_clockwork")
P.assert_no_glow()
GLOW = tuple(P["glow"])
AT = Atlas(128)                    # power of two; 256 or 512 for big models
C = np.array((8.0, 8.0, 8.0))      # block centre

# ================================================================ tiles (register the largest size of a key first)
STONE = speckle(P["basalt"], seed=3)
POST = lambda u, v, w, h: P["brass"][0] if u == w - 1 else (P["brass"][2] if u == 0 else (P["brass"][1] if v % 6 else P["brass"][0]))
RUNE = ["#..#", "#.#.", "##.#", "#.#.", "##..", "#..."]   # any 4 x 6 sigil
AT.get("foot", 14, 3, STONE)
AT.get("post", 2, 12, POST)

# ================================================================ BUILD: static body
body, body_g = Mesh(f"{NAME}", AT), Mesh(f"{NAME}_glow", AT)
abox(body, 1, 15, 0, 3, 1, 15, skin("foot", STONE, py=("", P["basalt"][2])), skip=("-y",), tag="foot")
decal(body_g, [(6, 2.5, 15), (10, 2.5, 15), (10, 0.5, 15), (6, 0.5, 15)], Z, "", GLOW[0], lift=0.05, uax=X, vax=-Y, tag="foot glow line")
for sx in (3, 13):
    for sz in (3, 13):
        abox(body, sx - 1, sx + 1, 3, 13, sz - 1, sz + 1, skin("post", POST), skip=("+y", "-y"), tag="post")
abox(body, 1, 15, 13, 15, 1, 15, metal(P["copper"]), tag="cap")
DIAL = lambda u, v, w, h: (P["wood"][0] if math.hypot(u + 0.5 - w / 2, v + 0.5 - h / 2) < w / 2 - 1.5 else P["brass"][1])
prism(body, (8, 15, 8), Y, 4.5, 12, 0, 0.8, ("", P["brass"][1]), round_top=("dial", DIAL), tag="dial")
ring(body, C, Y, 3.8, 4.8, -5.0, -4.2, 16, ("", P["copper"][2]), ("", P["copper"][0]), ("", P["copper"][1]), ("", P["copper"][0]), tag="collar")
tube(body, [(3, 10, 3), (8, 11, 2.5), (13, 10, 3)], [0.6, 0.6, 0.6], 6, "", P["copper"][1], tag="pipe", cap_end=False)   # a bent pipe between two posts

# ================================================================ BUILD: gears on the +z face (one drives the other)
GT = {"small": G.make_gear(AT, f"{NAME}_gear_small", 6, P["brass"], P["copper"], GLOW, module=0.5, th=0.6),
      "large": G.make_gear(AT, f"{NAME}_gear_large", 8, P["copper"], P["brass"], GLOW, module=0.5, th=0.6, spokes=4, holes=True)}
L, S = GT["large"]["spec"], GT["small"]["spec"]
ZF = 15.1                          # gear underside, just off the foot's +z face (z 15)
drive = G.place(GT["large"], (5, 8, ZF), Z, e1=X, phase=0.0, ratio=1.0, angle="gearAngle", name="drive")
follow = G.place(GT["small"], (5 + L["pitch"] + S["pitch"], 8, ZF), Z, e1=X, name="follower")
G.mesh_pair(drive, follow, (5 + L["pitch"], 8, ZF))   # pitch point: on the line between the centres
PLACED = [drive, follow]
gears_baked, gears_baked_g = Mesh(f"{NAME}_gears", AT), Mesh(f"{NAME}_gears_glow", AT)
for p in PLACED:
    gears_baked.faces += G.bake(p, "mesh")
    gears_baked_g.faces += G.bake(p, "glow")

# ================================================================ BUILD: a moving part with its own pivot (floating crystal)
cry, cry_g = Mesh(f"{NAME}_crystal", AT), Mesh(f"{NAME}_crystal_glow", AT)
gem(cry, (8, 8, 8), 2.2, 3.4, cols=(P["indigo"][2], P["indigo"][0], P["indigo"][1]), tag="crystal")
gem(cry_g, (8, 8, 8), 2.4, 3.7, cols=GLOW, mat="m_1", tag="crystal glow")

MESHES = [body, body_g, gears_baked, gears_baked_g, cry, cry_g] + [GT[k][w] for k in GT for w in ("mesh", "glow")]

# ================================================================ WRITE
pk = Pack(OUT, NS, NAME, kind="block", unit=UNIT, mtl=f"{NAME}.mtl")
for m in MESHES:
    pk.write_model(m)
pk.write_texture(AT)
pk.table(f"{NAME}_parts", {
    "comment": "Units: blocks, relative to the block's minimum corner. Gear: translate(pos), rotate(quat x y z w), rotateY(phase + ratio * <angle>), draw model. "
               "Crystal: translate(pivot), rotateY(speed * time), translate(-pivot), draw model; add bob_blocks * sin(2 pi t / bob_period_s) to y.",
    "angles": {"gearAngle": {"suggested_deg_per_s": 30}},
    "gears": [G.row(p, pk.ref(p["gm"]["mesh"].name), UNIT) for p in PLACED],
    "meshing": [["drive", "follower"]], "baked": f"{NAME}_gears",
    "crystal": {"model": pk.ref(cry.name), "pivot": r5(C / UNIT), "speed_deg_per_s": 20, "bob_blocks": 0.05, "bob_period_s": 5}})
json.dump({"atlas_rows_used": AT.rows_used(), "atlas": AT.size, "unit": UNIT, "ns": NS, "name": NAME}, open(f"{NAME}_info.json", "w"))
print(f"written {OUT}: {len(MESHES)} models, atlas rows {AT.rows_used()} of {AT.size}")
for m in MESHES:
    print(f"  {m.name}: {len(m.faces)} faces")
