"""Checks that read the written pack back from disk. Everything here works on the files, not on the generator's memory.

Typical use in a model's check script:
    R = Report()
    M = load_pack("my_pack", glow=PALETTE.glow, report=R)      # every neoforge:obj model, format-checked
    R.expect(overlaps(M["thing"].faces + M["thing_glow"].faces) == 0, "coplanar overlaps in thing")
    ...
    R.finish()
"""
import glob
import json
import math
import os
import sys
import numpy as np
from PIL import Image
from .lib import rot_y, qrot, TAU
from . import gears as G


class Report:
    def __init__(self):
        self.ok, self.lines = True, []

    def info(self, msg):
        print(msg)
        self.lines.append(msg)

    def fail(self, msg):
        self.ok = False
        self.info("FAIL: " + msg)

    def expect(self, cond, msg):
        if not cond:
            self.fail(msg)
        return cond

    def finish(self):
        self.info("ALL CHECKS PASSED" if self.ok else "CHECKS FAILED")
        sys.exit(0 if self.ok else 1)


class Model:
    def __init__(self, name, faces, tex, unit, json_path, texs=None):
        self.name, self.faces, self.tex, self.unit, self.json_path = name, faces, tex, unit, json_path
        self.texs = texs or {}                                     # material -> texture, when it differs from .tex (two-sheet mode: m_1)

    def points(self):
        return np.vstack([v for _, v, _ in self.faces]) if self.faces else np.zeros((0, 3))


_TEX = {}


def _texture(path):
    if path not in _TEX:
        _TEX[path] = np.array(Image.open(path).convert("RGBA"))
    return _TEX[path]


def load_model(json_path, unit=16, glow=None, report=None, assets_root=None):
    """read a neoforge:obj wrapper, its OBJ and its texture. Faces come back in px: (material, verts (n,3), uvs in texture px (n,2)).
    With `glow` (set of RGB) and a report: tris/quads only, UVs inside the texture, glow faces only on glow texels, normal faces never on them."""
    j = json.load(open(json_path))
    name = os.path.splitext(os.path.basename(json_path))[0]
    R = report or Report()
    assert j.get("loader") == "neoforge:obj", f"{json_path} is not an OBJ wrapper"
    root = assets_root or json_path[:json_path.index("/assets/") + len("/assets/")]
    ns, rel = j["model"].split(":", 1)
    obj_path = f"{root}{ns}/{rel}"
    tns, trel = j["textures"]["0"].split(":", 1)
    tex_path = f"{root}{tns}/textures/{trel}.png"
    R.expect(j.get("flip_v") is True, f"{name}: flip_v must be true for this pipeline's UVs")
    R.expect(os.path.exists(obj_path), f"{name}: missing {obj_path}")
    R.expect(os.path.exists(tex_path), f"{name}: missing texture {tex_path}")
    tex = _texture(tex_path)
    S = tex.shape[0]
    texs = {}
    if "1" in j["textures"]:                                       # two-sheet mode: glow faces read slot 1
        gns, grel = j["textures"]["1"].split(":", 1)
        gpath = f"{root}{gns}/textures/{grel}.png"
        if R.expect(os.path.exists(gpath), f"{name}: missing glow texture {gpath}"):
            texs["m_1"] = _texture(gpath)
            mtl = open(os.path.join(os.path.dirname(obj_path), [l.split()[1] for l in open(obj_path) if l.startswith("mtllib")][0])).read()
            R.expect("map_Kd #1" in mtl.split("newmtl m_1")[-1], f"{name}: JSON has texture 1 but m_1 in the .mtl does not read #1")
    vs, vts, F, mat = [], [], [], None
    for ln in open(obj_path):
        t = ln.split()
        if not t:
            continue
        if t[0] == "mtllib":
            R.expect(os.path.exists(os.path.join(os.path.dirname(obj_path), t[1])), f"{name}: missing {t[1]}")
        elif t[0] == "v":
            vs.append([float(c) * unit for c in t[1:4]])
        elif t[0] == "vt":
            vts.append([float(t[1]), 1 - float(t[2])])
        elif t[0] == "usemtl":
            mat = t[1]
        elif t[0] == "f":
            idx = [tuple(int(q) for q in p.split("/")[:2]) for p in t[1:]]
            if not R.expect(len(idx) in (3, 4), f"{name}: face with {len(idx)} corners"):
                continue
            F.append((mat, np.array([vs[a - 1] for a, _ in idx]), np.array([vts[b - 1] for _, b in idx]) * texs.get(mat, tex).shape[0]))
    g = np.linspace(0.03, 0.97, 32)
    ga, gb = (x.ravel()[:, None] for x in np.meshgrid(g, g))
    bad = {"uv": 0, "degenerate": 0, "transparent": 0, "glow_on_normal": 0, "normal_on_glow": 0}
    for m, v, t in F:
        tex_m = texs.get(m, tex)
        S = tex_m.shape[0]
        if t.min() < -1e-3 or t.max() > S + 1e-3:
            bad["uv"] += 1
        if np.linalg.norm(np.cross(v[1] - v[0], v[2] - v[0])) < 1e-6:
            bad["degenerate"] += 1
        if glow is None:
            continue
        q = t if len(t) == 4 else np.vstack([t, t[-1]])
        u = (1 - ga) * (1 - gb) * q[0] + ga * (1 - gb) * q[1] + ga * gb * q[2] + (1 - ga) * gb * q[3]
        px = tex_m[np.clip(u[:, 1].astype(int), 0, S - 1), np.clip(u[:, 0].astype(int), 0, S - 1)]
        cols = {tuple(int(c) for c in p[:3]) for p in np.unique(px[px[:, 3] > 0], axis=0)}
        if not cols:
            bad["transparent"] += 1
        elif m == "m_0" and cols & glow:
            bad["glow_on_normal"] += 1
        elif m == "m_1" and not cols <= glow:
            bad["normal_on_glow"] += 1
    msgs = {"uv": "texture coordinates outside the sheet", "degenerate": "degenerate faces", "transparent": "faces that sample only transparent texels",
            "glow_on_normal": "normal faces on glow colours", "normal_on_glow": "glow faces on non-glow colours"}
    for k, n in bad.items():
        R.expect(n == 0, f"{name}: {n} {msgs[k]}")
    return Model(name, F, tex, unit, json_path, texs)


def load_pack(out, unit=16, glow=None, report=None):
    """every OBJ wrapper under out/assets/*/models, keyed by model name"""
    R = report or Report()
    M = {}
    for p in sorted(glob.glob(f"{out}/assets/*/models/**/*.json", recursive=True)):
        try:
            j = json.load(open(p))
        except Exception as e:
            R.fail(f"{p}: bad JSON ({e})")
            continue
        if j.get("loader") == "neoforge:obj":
            m = load_model(p, unit, glow, R)
            M[m.name] = m
    R.info(f"{len(M)} OBJ models read back from {out}" + (": tris/quads only, UVs inside the sheet, glow faces only on glow texels, normal faces never on them" if glow else ""))
    return M


def check_texture(path, report, size=None, cutout=True, glow=None, may_glow=False, only=None):
    """size check, cutout alpha (0 or 255 only), glow colours only where allowed. only = set of RGB: every opaque texel must be one of them (glow sheets)"""
    im = Image.open(path)
    report.expect(im.mode in ("RGBA", "RGB", "P"), f"{path}: mode {im.mode}")
    a = np.array(im.convert("RGBA"))
    if size:
        report.expect(tuple(a.shape[1::-1]) == tuple(size), f"{path}: size {a.shape[1]}x{a.shape[0]}, expected {size[0]}x{size[1]}")
    if cutout:
        report.expect(set(np.unique(a[..., 3])) <= {0, 255}, f"{path}: alpha other than 0 and 255 (cutout render type shows hard edges only)")
    if only is not None:
        cols = {tuple(int(c) for c in p[:3]) for p in a.reshape(-1, 4) if p[3]}
        report.expect(cols <= set(only), f"{path}: colours outside the allowed set: {sorted(cols - set(only))[:4]}")
    if glow and not may_glow:
        cols = {tuple(int(c) for c in p[:3]) for p in a.reshape(-1, 4) if p[3]}
        report.expect(not (cols & set(glow)), f"{path}: uses glow colours")


# ================================================================ geometry checks
def _plane_key(v):
    n = np.cross(v[1] - v[0], v[2] - v[0])
    n /= np.linalg.norm(n)
    return n, (tuple(np.round(n, 3) + 0.0), round(float(np.dot(n, v[0])), 2))


def area_overlap(P, Q):
    """area shared by two convex 2D polygons (Sutherland-Hodgman)"""
    def sarea(S):
        return 0.5 * sum(S[i][0] * S[(i + 1) % len(S)][1] - S[(i + 1) % len(S)][0] * S[i][1] for i in range(len(S)))
    if sarea(P) < 0:
        P = P[::-1]
    if sarea(Q) < 0:
        Q = Q[::-1]
    o = [tuple(q) for q in P]
    for k in range(len(Q)):
        a, c = Q[k], Q[(k + 1) % len(Q)]
        inp, o = o, []
        for j in range(len(inp)):
            p, q = inp[j], inp[(j + 1) % len(inp)]
            sp = (c[0] - a[0]) * (p[1] - a[1]) - (c[1] - a[1]) * (p[0] - a[0])
            sq = (c[0] - a[0]) * (q[1] - a[1]) - (c[1] - a[1]) * (q[0] - a[0])
            if sp >= 0:
                o.append(p)
            if (sp >= 0) != (sq >= 0):
                tt = sp / (sp - sq)
                o.append((p[0] + (q[0] - p[0]) * tt, p[1] + (q[1] - p[1]) * tt))
        if len(o) < 3:
            return 0.0
    return abs(sarea(o))


def overlaps(faces, show=3):
    """count pairs of same-facing faces in one plane that share area (z-fighting). Run it on every group drawn together (model + glow + parts)"""
    groups, bad = {}, 0
    for f in faces:
        v = f[1]
        _, k = _plane_key(v)
        groups.setdefault(k, []).append(v)
    for (nk, _), fs in groups.items():
        if len(fs) < 2:
            continue
        e1 = np.cross(nk, (0, 0, 1) if abs(nk[2]) < 0.9 else (1, 0, 0))
        e1 /= np.linalg.norm(e1)
        e2 = np.cross(nk, e1)
        P2 = [[(float(np.dot(q, e1)), float(np.dot(q, e2))) for q in f] for f in fs]
        for a in range(len(fs)):
            for c in range(a + 1, len(fs)):
                if area_overlap(P2[a], P2[c]) > 1e-3:
                    bad += 1
                    if bad <= show:
                        print("  overlap", nk, np.round(fs[a], 2).tolist(), np.round(fs[c], 2).tolist())
    return bad


def face_min_dist(v, c):
    """closest distance from point c to the polygon v"""
    c = np.array(c, float)
    n = np.cross(v[1] - v[0], v[2] - v[0])
    n /= np.linalg.norm(n)
    p = c - n * np.dot(c - v[0], n)
    sides = [np.dot(np.cross(v[(i + 1) % len(v)] - v[i], p - v[i]), n) for i in range(len(v))]
    if all(s >= -1e-9 for s in sides) or all(s <= 1e-9 for s in sides):
        return abs(np.dot(c - v[0], n))
    best = 1e9
    for i in range(len(v)):
        a, b = v[i], v[(i + 1) % len(v)]
        t = max(0.0, min(1.0, np.dot(c - a, b - a) / np.dot(b - a, b - a)))
        best = min(best, np.linalg.norm(c - (a + (b - a) * t)))
    return best


def radial_range(faces, c):
    """(nearest, farthest) distance of a face set from point c: use it for nested parts that turn about c"""
    return min(face_min_dist(v, c) for _, v, _ in faces), max(np.linalg.norm(v - np.array(c), axis=1).max() for _, v, _ in faces)


def bounds(faces):
    P = np.vstack([v for _, v, _ in faces])
    return P.min(0), P.max(0)


# ================================================================ tables
def from_row(row, faces, unit=16, ang=0.0):
    """what the renderer does for one table row: translate(pos) * rotate(quat) * rotateY(phase + ratio * ang)"""
    pos = np.array(row["pos"]) * unit
    ph = row.get("phase", 0.0) + row.get("ratio", 0.0) * ang
    return [(m, np.array([pos + qrot(row["quat"], rot_y(p, ph)) for p in v]), t) for m, v, t in faces]


def table_matches_baked(rows, M, baked, report, unit=16, suffix=""):
    """rows rebuild the baked model exactly (same faces in the same order)"""
    built = [f for r in rows for f in from_row(r, M[r["model"].split("/")[-1] + suffix].faces, unit)]
    bk = M[baked + suffix].faces
    if not report.expect(len(built) == len(bk), f"{baked}{suffix}: table has {len(built)} faces, baked model {len(bk)}"):
        return
    d = max(np.abs(a[1] - b[1]).max() for a, b in zip(built, bk)) if bk else 0.0
    report.expect(d < 0.01, f"{baked}{suffix}: table differs from baked model by {d:.4f} px")


def _frame(row, unit):
    q = row["quat"]
    return np.array(row["pos"]) * unit, qrot(q, (1, 0, 0)), qrot(q, (0, 1, 0)), qrot(q, (0, 0, 1))


def _to_world(row, p, ang, unit):
    O, ex, ey, ez = _frame(row, unit)
    r = rot_y(p, row["phase"] + row["ratio"] * ang)
    return O + ex * r[0] + ey * r[1] + ez * r[2]


def _to_local(row, P, ang, unit):
    O, ex, ey, ez = _frame(row, unit)
    d = np.array(P) - O
    return rot_y(np.array((np.dot(d, ex), np.dot(d, ey), np.dot(d, ez))), -(row["phase"] + row["ratio"] * ang))


def _gear_spec(row):
    g = row["gear"]
    return G.spec(g["teeth"], g["module_px"], g["thickness_px"])


def mesh_interference(ra, rb, unit=16, periods=2, steps=25):
    """sample the teeth of two meshing gears (table rows with a 'gear' entry) through `periods` tooth periods of the first.
    Returns the count of tooth samples found inside the other gear: 0 means they mesh without touching."""
    sa, sb = _gear_spec(ra), _gear_spec(rb)
    Oa, Ob = _frame(ra, unit)[0], _frame(rb, unit)[0]

    def pts(sp):
        out = []
        N, k = sp["teeth"], sp["module"] / 1.25
        for j in range(N):
            a = TAU * j / N
            for rd in np.linspace(sp["root"] + 0.1 * k, sp["tip"] - 0.05 * k, 4):
                for tn in np.linspace(-0.93, 0.93, 5) * sp["tooth_half_width"]:
                    for y in np.linspace(0.05, sp["thickness"] - 0.05, 3):
                        out.append(np.array((rd * math.cos(a) - tn * math.sin(a), y, rd * math.sin(a) + tn * math.cos(a))))
        return out
    ta, tb = pts(sa), pts(sb)
    period = TAU / sa["teeth"] / max(abs(ra["ratio"]), 1e-9)
    near = sa["tip"] + sb["tip"]
    hits = 0
    for ang in np.linspace(0, periods * period, steps):
        for p in ta:
            w = _to_world(ra, p, ang, unit)
            if np.linalg.norm(w - Ob) < near and G.solid(sb, *_to_local(rb, w, ang, unit)):
                hits += 1
        for p in tb:
            w = _to_world(rb, p, ang, unit)
            if np.linalg.norm(w - Oa) < near and G.solid(sa, *_to_local(ra, w, ang, unit)):
                hits += 1
    return hits


def meshing_sensitive(ra, rb, unit=16):
    """the check must FAIL when the second gear is turned half a tooth: proves the test can see a bad phase"""
    sb = _gear_spec(rb)
    shifted = dict(rb, phase=rb["phase"] + math.pi / sb["teeth"])
    return mesh_interference(ra, shifted, unit, periods=1, steps=7) > 0


def sweep_points(row, unit=16, rings=9, seg=72):
    """points filling the volume a table gear sweeps in a full turn (for collision tests against boxes or other parts)"""
    sp = _gear_spec(row)
    out = []
    for rad in np.linspace(1.0, sp["tip"], rings):
        for a in np.linspace(0, TAU, seg, endpoint=False):
            for y in (0.0, sp["thickness"] / 2, sp["thickness"]):
                out.append(_to_world(row, (rad * math.cos(a), y, rad * math.sin(a)), 0.0, unit))
    return np.array(out)


def points_in_boxes(P, boxes, eps=0.03):
    """boxes: list of (x0, x1, y0, y1, z0, z1) in px. Returns indices of boxes hit"""
    B = np.array(boxes, float)
    hit = ((P[:, None, 0] > B[None, :, 0] + eps) & (P[:, None, 0] < B[None, :, 1] - eps) & (P[:, None, 1] > B[None, :, 2] + eps) & (P[:, None, 1] < B[None, :, 3] - eps)
           & (P[:, None, 2] > B[None, :, 4] + eps) & (P[:, None, 2] < B[None, :, 5] - eps))
    return sorted(set(np.nonzero(hit.any(0))[0].tolist()))


def gears_clash(ra, rb, unit=16):
    """True if two gears that are NOT meant to mesh share space anywhere in their sweeps"""
    sa, sb = _gear_spec(ra), _gear_spec(rb)
    for r1, r2, s2 in ((ra, rb, sb), (rb, ra, sa)):
        for p in sweep_points(r1, unit, 7, 48):
            q = _to_local(r2, p, 0.0, unit)
            if -0.01 < q[1] < s2["thickness"] * 1.5 + 0.01 and math.hypot(q[0], q[2]) < s2["tip"]:
                return True
    return False


def sample_points(faces, n=5):
    """points spread over each face (corners, edges, inside), for collision tests that must see more than vertices"""
    out = []
    g = np.linspace(0, 1, n)
    for _, v, _ in faces:
        q = v if len(v) == 4 else np.vstack([v, v[-1]])
        for a in g:
            for b in g:
                out.append((1 - a) * (1 - b) * q[0] + a * (1 - b) * q[1] + a * b * q[2] + (1 - a) * b * q[3])
    return np.array(out)


def sweep_profile(faces, pivot, axis=(0, 1, 0), step=0.25):
    """a part that turns about `axis` through `pivot` sweeps a solid of revolution: returns {height bin: largest radius}"""
    a = np.array(axis, float) / np.linalg.norm(axis)
    prof = {}
    for p in sample_points(faces, 7):
        d = p - np.array(pivot, float)
        h = float(np.dot(d, a))
        r = float(np.linalg.norm(d - a * h))
        k = int(math.floor(h / step))
        prof[k] = max(prof.get(k, 0.0), r)
    return prof, step, a


def profile_hits(profile, points, pivot, margin=0.2):
    """how many points lie inside a swept profile (with margin): static parts must give 0"""
    prof, step, a = profile
    hits = 0
    for p in points:
        d = p - np.array(pivot, float)
        h = float(np.dot(d, a))
        r = float(np.linalg.norm(d - a * h))
        k = int(math.floor(h / step))
        rmax = max([prof.get(j, -1.0) for j in (k - 1, k, k + 1)])
        if rmax >= 0 and r < rmax + margin:
            hits += 1
    return hits


def inside_gear_sweep(row, points, unit=16, margin=0.1):
    """how many points lie inside the cylinder a table gear sweeps (body, teeth and boss)"""
    sp = _gear_spec(row)
    hits = 0
    for p in points:
        q = _to_local(row, p, 0.0, unit)
        if -margin < q[1] < sp["thickness"] * 1.5 + margin and math.hypot(q[0], q[2]) < sp["tip"] + margin:
            hits += 1
    return hits


def face_counts(M, names):
    return {n: len(M[n].faces) for n in names}
