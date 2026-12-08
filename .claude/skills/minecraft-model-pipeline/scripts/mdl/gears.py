"""Spur gears: model builder, placement frames, meshing pairs, baking, table rows.

Gear model: flat in its own XZ plane, axle = +Y, body y 0..th, boss th..1.5 th, origin = centre of the underside.
Pitch radius = module * teeth, so any two gears with the same module mesh at centre distance module * (N1 + N2).
Spin convention: the renderer draws translate(pos) * rotate(quat) * rotateY(phase + ratio * angle) (JOML rotateY).
"""
import math
import numpy as np
from .lib import Mesh, X, Y, Z, TAU, unit, box, abox, frame, quat, rot_y, r5


def spec(N, module=1.25, th=2.0):
    """numbers that describe a gear's outline; the checker uses the same numbers"""
    k = module / 1.25
    return {"teeth": N, "module": module, "thickness": th, "pitch": module * N, "tip": module * N + 1.0 * k,
            "root": module * N - 1.25 * k, "tooth_half_width": 1.5 * k}


def _outline(sp):
    N, ra, TW = sp["teeth"], sp["root"], sp["tooth_half_width"]
    dirs = [(math.cos(TAU * j / N), math.sin(TAU * j / N)) for j in range(N)]
    gdirs = [(math.cos(TAU * (j + 0.5) / N), math.sin(TAU * (j + 0.5) / N)) for j in range(N)]
    gm = math.hypot(ra, TW) * math.cos(math.pi / N - math.atan2(TW, ra))     # centre to the flat between two teeth
    vs = []                                                                  # root outline: 2N-gon through the feet of the tooth flanks
    for a, b in dirs:
        vs += [(a * ra + b * TW, b * ra - a * TW), (a * ra - b * TW, b * ra + a * TW)]
    return dirs, gdirs, gm, vs


def solid(sp, x, y, z):
    """True if the model-space point (x, y, z) is inside the gear body or a tooth (boss ignored)"""
    if not (0 < y < sp["thickness"]):
        return False
    N, ra, R, TW = sp["teeth"], sp["root"], sp["tip"], sp["tooth_half_width"]
    th = math.atan2(z, x)
    a = round(th / (TAU / N)) * TAU / N
    rd, tn = x * math.cos(a) + z * math.sin(a), -x * math.sin(a) + z * math.cos(a)
    if ra <= rd < R and abs(tn) < TW:
        return True
    ag = (math.floor(th / (TAU / N)) + 0.5) * TAU / N
    gm = math.hypot(ra, TW) * math.cos(math.pi / N - math.atan2(TW, ra))
    return (rd < ra and abs(tn) <= TW) or (x * math.cos(ag) + z * math.sin(ag) < gm and math.hypot(x, z) < ra)


def make_gear(atlas, name, N, metal, hub, glow, module=1.25, th=2.0, spokes=0, holes=False):
    """returns {"mesh", "glow", "spec"}. metal/hub = ramps (dark, mid, light). glow = (glow colour, bright glow colour).
    spokes: number of spokes (0 = solid web); holes: cut the web between spokes (needs spokes)."""
    sp = spec(N, module, th)
    k = module / 1.25
    lo, mid, hi = metal[0], metal[len(metal) // 2], metal[-1]
    hl, hm, hh = hub[0], hub[len(hub) // 2], hub[-1]
    GI, GI2 = glow
    R, ra, TW = sp["tip"], sp["root"], sp["tooth_half_width"]
    dirs, gdirs, gm, vs = _outline(sp)
    hr = max(2.2 * k, min(6.0, (0.5 + 0.28 * N) * k))
    Rc = math.hypot(R, TW)                                                   # tile half size: reaches the tooth corners

    def edge(dx, dz):
        return min(ra - max(dx * a + dz * b for a, b in dirs), gm - max(dx * a + dz * b for a, b in gdirs))

    def p_cap(u, v, w, h):
        dx, dz = u + 0.5 - Rc, v + 0.5 - Rc
        rad, e = math.hypot(dx, dz), edge(dx, dz)
        lit = -(dx + dz) / (rad * 1.4142 + 1e-9)
        if e < 0:
            return hi if lit > 0.45 else (lo if lit < -0.45 else mid)
        if e < 2.4 * k:
            return lo if 0.9 * k <= e < 1.9 * k else (hi if lit > 0.3 and e < 0.9 * k else mid)
        if rad < hr:
            return hl if rad < 1.3 * k else (hh if lit > 0.3 else (hl if lit < -0.3 else hm))
        for s in range(max(spokes, 0)):
            a = TAU * s / max(spokes, 1)
            if abs(dx * math.sin(a) - dz * math.cos(a)) < 1.0 * k and dx * math.cos(a) + dz * math.sin(a) > 0:
                return mid if lit > -0.2 else lo
        return None if (holes and spokes) else lo

    def p_capglow(u, v, w, h):
        e = edge(u + 0.5 - Rc, v + 0.5 - Rc)
        return (GI2 if (u + v) % 4 == 0 else GI) if 0.9 * k <= e < 1.9 * k else None

    m, g = Mesh(name, atlas), Mesh(name + "_glow", atlas)
    D = math.ceil(2 * Rc - 1e-6)
    U, V = atlas.get("gcap_" + name, D, D, p_cap)
    UG, VG = atlas.get("gcapglow_" + name, D, D, p_capglow)

    def capq(pts, y, hint):
        m.poly("m_0", [(x, y, z) for x, z in pts], [(U + x + Rc, V + z + Rc) for x, z in pts], hint, "cap")
    for y, hint in ((th, Y), (0.0, -Y)):
        for j in range(N):
            capq([(0, 0), vs[2 * j], vs[2 * j + 1], vs[(2 * j + 2) % (2 * N)]], y, hint)
        for a, b in dirs:
            capq([(a * ra + b * TW, b * ra - a * TW), (a * R + b * TW, b * R - a * TW), (a * R - b * TW, b * R + a * TW), (a * ra - b * TW, b * ra + a * TW)], y, hint)
    for j, (a, b) in enumerate(dirs):
        v0, v1 = vs[2 * j + 1], vs[(2 * j + 2) % (2 * N)]
        rd, tn = np.array((a, 0, b)), np.array((-b, 0, a))
        gd = np.array((gdirs[j][0], 0, gdirs[j][1]))
        m.quad("m_0", [(v0[0], th, v0[1]), (v1[0], th, v1[1]), (v1[0], 0, v1[1]), (v0[0], 0, v0[1])], "", lo, gd, np.array((-gd[2], 0, gd[0])), -Y, "root flat")
        box(m, rd * (ra + R) / 2 + Y * th / 2, rd * (R - ra) / 2, Y * th / 2, tn * TW, {"+x": ("", mid), "+z": ("", lo), "-z": ("", lo)}, skip=("-x", "+y", "-y"), tag="tooth")
        t0, t1 = 0.15 * th, 0.85 * th
        g.quad("m_1", [rd * (R + 0.05) - tn * TW * 0.8 + Y * t1, rd * (R + 0.05) + tn * TW * 0.8 + Y * t1, rd * (R + 0.05) + tn * TW * 0.8 + Y * t0, rd * (R + 0.05) - tn * TW * 0.8 + Y * t0],
               "", GI, rd, tn, -Y, "tooth tip")
    bw = max(1.0, 1.5 * k)
    abox(m, -bw, bw, th, th * 1.5, -bw, bw, {"*": ("", hm), "+y": ("", hh), "-x": ("", hl), "-z": ("", hl)}, skip=("-y",), tag="boss")
    for j in range(N):                                                       # rim channel decal exactly over the root outline
        pts = [(0, 0), vs[2 * j], vs[2 * j + 1], vs[(2 * j + 2) % (2 * N)]]
        g.poly("m_1", [(x, th + 0.05, z) for x, z in pts], [(UG + x + Rc, VG + z + Rc) for x, z in pts], Y, "rim channel")
    return {"mesh": m, "glow": g, "spec": sp}


# ================================================================ placement
def place(gm, O, axis, e1=None, phase=0.0, ratio=1.0, angle="gearAngle", name=None):
    """a gear instance: origin O (px, in the model's coordinates), axle along `axis`. e1 fixes the in-plane frame (optional)"""
    ey = unit(axis)
    if e1 is None:
        e1, ez = frame(ey)
    else:
        e1 = unit(np.array(e1, float) - ey * np.dot(e1, ey))
        ez = np.cross(e1, ey)
    return {"gm": gm, "name": name, "O": np.array(O, float), "ex": e1, "ey": ey, "ez": ez, "phase": float(phase), "ratio": float(ratio), "angle": angle}


def mesh_pair(a, b, P):
    """make b mesh with a at pitch point P: sets b's phase, ratio and angle. a and b must share a module.
    Works for parallel axles (flat pairs) and for crossed axles where both pitch circles pass through P with parallel tangents (crown pairs)."""
    sa, sb = a["gm"]["spec"], b["gm"]["spec"]
    assert abs(sa["module"] - sb["module"]) < 1e-9, "meshing gears need the same module"
    P = np.array(P, float)
    da, db = P - a["O"], P - b["O"]
    ba = math.atan2(np.dot(da, a["ez"]), np.dot(da, a["ex"]))
    bb = math.atan2(np.dot(db, b["ez"]), np.dot(db, b["ex"]))
    ta = -math.sin(ba) * a["ex"] + math.cos(ba) * a["ez"]
    tb = -math.sin(bb) * b["ex"] + math.cos(bb) * b["ez"]
    assert abs(np.dot(ta, tb)) > 0.99, "pitch tangents at P must be parallel"
    s = 1.0 if np.dot(ta, tb) > 0 else -1.0
    ra, rb = sa["pitch"], sb["pitch"]
    circ = TAU * ra / sa["teeth"]                                            # tooth spacing along the pitch circle
    ph = s * (ba + a["phase"]) * ra / rb + (circ / 2) / rb - bb
    b["phase"] = math.remainder(ph, TAU / sb["teeth"])
    b["ratio"] = s * a["ratio"] * ra / rb
    b["angle"] = a["angle"]


def bake(p, which="mesh", ang=0.0):
    """faces of the placed gear (which = 'mesh' or 'glow'), turned by `ang` of its drive angle"""
    out = []
    for mat, pts, uvs, tag in p["gm"][which].faces:
        q = []
        for x in pts:
            r = rot_y(x, p["phase"] + p["ratio"] * ang)
            q.append(p["O"] + p["ex"] * r[0] + p["ey"] * r[1] + p["ez"] * r[2])
        out.append((mat, q, uvs, tag))
    return out


def row(p, model_ref, unit_px=16, **extra):
    """one JSON table row. pos in blocks; draw: translate(pos), rotate(quat), rotateY(phase + ratio * <angle>), model"""
    sp = p["gm"]["spec"]
    d = {"name": p["name"], "model": model_ref, "pos": r5(p["O"] / unit_px), "quat": r5(quat(p["ex"], p["ey"], p["ez"])),
         "phase": round(p["phase"], 5), "ratio": round(p["ratio"], 5), "angle": p["angle"],
         "gear": {"teeth": sp["teeth"], "module_px": sp["module"], "thickness_px": sp["thickness"]}}
    d.update(extra)
    return d
