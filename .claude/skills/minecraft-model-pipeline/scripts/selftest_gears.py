"""Self-test for mdl/gears.py and quaternions: flat and crossed-axle (crown) pairs must mesh cleanly and the meshing test must notice a half-tooth error.
Run from a folder that holds a copy of `mdl`: python3 selftest_gears.py"""
import numpy as np, math
from mdl.lib import Atlas, Palette, X, Y, Z, quat, qrot, unit
from mdl import gears as G
from mdl import check as K
P = Palette.preset("arcane_clockwork"); AT = Atlas(256)
gm = {n: G.make_gear(AT, f"g{n}", n, P["brass"], P["copper"], tuple(P["glow"]), module=1.25, th=1.5) for n in (6, 8, 12, 5, 16)}
ok = True
def pair(a, b, P):
    global ok
    G.mesh_pair(a, b, P)
    ra, rb = G.row(a, "x"), G.row(b, "x")
    h = K.mesh_interference(ra, rb); s = K.meshing_sensitive(ra, rb)
    print(f"  {a['name']}->{b['name']}: hits {h}, sensitive {s}, ratio {b['ratio']:.3f}")
    ok &= h == 0 and s
# flat pair, various tooth counts and phases
for na, nb, ph in ((8, 6, 0.3), (12, 8, 1.1), (16, 5, -0.4), (5, 6, 0.0)):
    a = G.place(gm[na], (0, 0, 0), Y, phase=ph, ratio=1.0, name=f"f{na}")
    d = 1.25 * (na + nb)
    b = G.place(gm[nb], (d * 0.6, 0, d * 0.8), Y, name=f"f{nb}")
    pair(a, b, (1.25 * na * 0.6, 0, 1.25 * na * 0.8))
# crown pair: flat 8T driving 6T on a horizontal axle (as in the altar pylon)
th = 1.5
a = G.place(gm[8], (0, 24, 0), Y, ratio=-1.0, name="crownA", phase=0.2)
b = G.place(gm[6], (0, 24 + th / 2 + 7.5, 10 - th / 2), Z, name="crownB")
pair(a, b, (0, 24 + th / 2, 10))
# gear on -X axle (half-turn frames)
b2 = G.place(gm[6], (-(10 - th / 2), 24 + th / 2 + 7.5, 0), -X, name="crownC")
pair(a, b2, (-10, 24 + th / 2, 0))
# quaternion round trip incl. half turns
for ex, ey in ((X, Y), (-X, -Y), (X, -Y), (-Z, X), (Y, -X), (unit((1, 1, 0)), unit((-1, 1, 0)))):
    ez = np.cross(ex, ey); q = quat(ex, ey, ez)
    err = max(np.abs(qrot(q, X) - ex).max(), np.abs(qrot(q, Y) - ey).max())
    ok &= err < 1e-9
print("quaternions exact for half turns too")
print("GEAR TESTS PASSED" if ok else "GEAR TESTS FAILED")
