"""TEMPLATE check + preview for one 3D model pack (pairs with new_model.py). Copy as check_<name>.py and adapt the MODEL-SPECIFIC section.
Reads the written files back; exits 1 if anything fails. Preview sheets: <name>_preview.png (+ _small).
"""
import json
import math
import sys
import numpy as np
from mdl.lib import Palette, rot_y
from mdl import check as K
from mdl import render as RD

INFO = json.load(open(sys.argv[1] if len(sys.argv) > 1 else "clockwork_lantern_info.json"))
NAME, UNIT = INFO["name"], INFO["unit"]
OUT = f"{NAME}_pack"
P = Palette.preset("arcane_clockwork")
LIMIT = {"min": (0, 0, 0), "max": (16, 16, 16)}       # px, the space the model may use (here: its own block)
BUDGET = 1500                                          # faces drawn per frame, idle

R = K.Report()
M = K.load_pack(OUT, UNIT, P.glow, R)
TB = json.load(open(f"{OUT}/tables/{NAME}_parts.json"))

# ---------------------------------------------------------------- generic checks
for name in [n for n in M if not n.endswith("_glow")]:
    group = M[name].faces + (M[name + "_glow"].faces if name + "_glow" in M else [])
    n = K.overlaps(group)
    R.expect(n == 0, f"{name}: {n} coplanar overlaps (with its glow)")
lo, hi = K.bounds([f for n in M for f in M[n].faces if not n.endswith(("_small", "_large", "_small_glow", "_large_glow"))])
R.info(f"bounds of placed parts: {np.round(lo, 2).tolist()} .. {np.round(hi, 2).tolist()} px")
R.expect(all(lo >= np.array(LIMIT["min"]) - 1e-3) and all(hi <= np.array(LIMIT["max"]) + 1e-3), "model leaves its allowed space")

# ---------------------------------------------------------------- tables: rebuild the baked gears, meshing, sensitivity
for suf in ("", "_glow"):
    K.table_matches_baked(TB["gears"], M, TB["baked"], R, UNIT, suf)
rows = {r["name"]: r for r in TB["gears"]}
for a, b in TB["meshing"]:
    hits = K.mesh_interference(rows[a], rows[b], UNIT)
    R.expect(hits == 0, f"{a}/{b}: {hits} tooth samples inside the other gear")
    R.expect(K.meshing_sensitive(rows[a], rows[b], UNIT), f"{a}/{b}: meshing test does not notice a half-tooth error")
R.info(f"gears: table rebuilds the baked model; {len(TB['meshing'])} meshing pairs clean through two tooth periods, and the test fails on a half-tooth shift")

# ---------------------------------------------------------------- MODEL-SPECIFIC: moving parts must not hit the body
body_pts = K.sample_points(M[NAME].faces + M[NAME + "_glow"].faces)
cr = TB["crystal"]
c = np.array(cr["pivot"]) * UNIT
bob = cr["bob_blocks"] * UNIT
for dy in (-bob, 0.0, bob):                               # the crystal bobs: test its sweep at both ends and the middle
    piv = c + np.array((0, dy, 0))
    prof = K.sweep_profile([(m, v + np.array((0, dy, 0)), t) for m, v, t in M[NAME + "_crystal"].faces + M[NAME + "_crystal_glow"].faces], piv)
    n = K.profile_hits(prof, body_pts, piv)
    R.expect(n == 0, f"crystal sweep (bob {dy:+.1f} px) touches the body at {n} sample points")
for r in TB["gears"]:
    n = K.inside_gear_sweep(r, body_pts, UNIT)
    R.expect(n == 0, f"gear {r['name']} sweeps through the body at {n} sample points")
R.info("moving parts: crystal sweep (with bob) and gear sweeps tested against the body")

# ---------------------------------------------------------------- face budget
idle = sum(len(M[n].faces) for n in (NAME, NAME + "_gears", NAME + "_crystal"))
glow = sum(len(M[n].faces) for n in (NAME + "_glow", NAME + "_gears_glow", NAME + "_crystal_glow"))
R.info(f"faces per frame: idle {idle}, glow adds {glow} (budget {BUDGET})")
R.expect(idle <= BUDGET, "over the face budget")

# ---------------------------------------------------------------- preview: day, night (glow), back, and an animation pose
def scene(glow, ang=0.0, t=0.0):
    fs = RD.faces_of(M[NAME]) + RD.faces_of(M[NAME + "_crystal"], xf=lambda p: c + rot_y(p - c, math.radians(cr["speed_deg_per_s"] * t)))
    for r in TB["gears"]:
        nm = r["model"].split("/")[-1]
        fs += RD.faces_of(K.from_row(r, M[nm].faces, UNIT, ang), M[nm].tex)
        if glow:
            fs += RD.faces_of(K.from_row(r, M[nm + "_glow"].faces, UNIT, ang), M[nm].tex)
    if glow:
        fs += RD.faces_of(M[NAME + "_glow"]) + RD.faces_of(M[NAME + "_crystal_glow"], xf=lambda p: c + rot_y(p - c, math.radians(cr["speed_deg_per_s"] * t)))
    return fs + RD.floor((8, 8), 24, 0)


view = dict(centre=(8, 8, 8), scale=14)
RD.sheet([dict(faces=scene(False), label="day", **view), dict(faces=scene(True), label="night, glow", night=True, **view),
          dict(faces=scene(False), label="back", yaw=145, **view), dict(faces=scene(False, ang=0.7, t=2), label="gears turned 0.7 rad", yaw=-10, pitch=8, **view)],
         cols=4, size=480, path=f"{NAME}_preview.png", small=f"{NAME}_preview_small.png")
json.dump({"idle": idle, "glow": glow, "models": {n: len(M[n].faces) for n in M}}, open(f"{NAME}_check.json", "w"))
R.finish()
