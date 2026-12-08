"""Core helpers for procedural Minecraft models: noise, palettes, painters, texture atlas, meshes, primitives, curves, frames.

Units are px. A block is `unit` px (16 for block models, 32 for detailed items); the writer divides by it.
A painter is f(u, v, w, h) -> (r, g, b) or None (transparent); u, v count texels from the tile's top-left corner.
A face is (material, [points], [uvs in atlas px], tag). Material "m_0" = normal, "m_1" = glow.
"""
import math
import numpy as np
from PIL import Image

X, Y, Z = np.array((1.0, 0, 0)), np.array((0, 1.0, 0)), np.array((0, 0, 1.0))
AXES = (X, Y, Z)
TAU = 2 * math.pi


def unit(v):
    v = np.array(v, float)
    n = np.linalg.norm(v)
    assert n > 1e-12, "zero vector"
    return v / n


# ================================================================ noise
def hn(x, y, s=0):
    """hash noise in 0..1 for integer inputs; same inputs, same value"""
    return ((int(x) * 73856093) ^ (int(y) * 19349663) ^ (int(s) * 83492791)) % 997 / 997


def vnoise(u, v, seed=0, cell=5.0, period=None):
    """smooth 2D value noise in 0..1, blobs about `cell` texels wide. period (texels, a multiple of cell) makes it tile: block textures use 16"""
    fx, fy = u / cell, v / cell
    x0, y0 = math.floor(fx), math.floor(fy)
    tx, ty = fx - x0, fy - y0
    tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
    n = max(1, round(period / cell)) if period else None
    g = lambda a, b: hn((a % n if n else a) * 7 + 3, (b % n if n else b) * 13 + 5, seed + 40)
    return (g(x0, y0) * (1 - tx) + g(x0 + 1, y0) * tx) * (1 - ty) + (g(x0, y0 + 1) * (1 - tx) + g(x0 + 1, y0 + 1) * tx) * ty


def n3(p, seed=0):
    """smooth 3D value noise in 0..1 (p in any units; one cell per unit). Use it to decide breakage or variation by position, so holes come in patches"""
    p = np.array(p, float)
    i0 = np.floor(p).astype(int)
    f = p - i0
    f = f * f * (3 - 2 * f)
    v = 0.0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (f[0] if dx else 1 - f[0]) * (f[1] if dy else 1 - f[1]) * (f[2] if dz else 1 - f[2])
                v += w * hn((i0[0] + dx) * 31 + (i0[1] + dy) * 17, i0[2] + dz, seed)
    return v


# ================================================================ palettes: named ramps (dark, mid, light) plus glow colours
PRESETS = {
    # warm brass/copper/wood with indigo glow (fantasy clockwork library)
    "arcane_clockwork": {
        "brass": [(118, 92, 48), (170, 136, 68), (210, 178, 98)],
        "copper": [(98, 58, 46), (138, 84, 60), (168, 108, 76)],
        "bronze": [(98, 72, 50), (134, 100, 66), (168, 132, 90)],
        "wood": [(50, 35, 28), (70, 49, 38), (96, 70, 53)],
        "basalt": [(58, 58, 64), (72, 72, 78), (86, 86, 92)],
        "stone": [(36, 34, 44), (50, 48, 60), (66, 64, 78)],
        "verdigris": [(44, 104, 98), (66, 142, 126), (104, 178, 156)],
        "indigo": [(30, 30, 84), (46, 48, 126), (64, 70, 170)],
        "outline": [(40, 26, 22)],
        "carve": [(30, 30, 36)],
        "glow": [(104, 122, 255), (176, 190, 255)],
    },
    # plain neutral set to start from when a project has no style yet
    "neutral": {
        "metal": [(96, 98, 104), (140, 142, 150), (190, 192, 200)],
        "wood": [(74, 52, 34), (104, 76, 50), (140, 106, 70)],
        "stone": [(84, 84, 84), (116, 116, 116), (150, 150, 150)],
        "outline": [(30, 30, 30)],
        "glow": [(255, 214, 110), (255, 240, 180)],
    },
}


class Palette(dict):
    """palette["brass"] -> [dark, mid, light]; palette.glow -> set of glow colours (only glow faces may use them)"""

    def __init__(self, ramps):
        super().__init__({k: [tuple(c) for c in v] for k, v in ramps.items()})
        self.glow = set(self["glow"])

    @staticmethod
    def preset(name, **overrides):
        d = {k: list(v) for k, v in PRESETS[name].items()}
        d.update(overrides)
        return Palette(d)

    def assert_no_glow(self):
        """no normal ramp may contain a glow colour, or the glow check cannot tell them apart"""
        for k, v in self.items():
            if k != "glow":
                assert not (set(v) & self.glow), f"ramp {k} uses a glow colour"


# ================================================================ painters
def flat(c):
    """a flat colour: Mesh.quad accepts the tuple directly and maps it to a 2 x 2 tile"""
    return tuple(c)


def bevel(ramp):
    """lit top/left edge, shaded bottom/right edge, mid fill"""
    lo, mid, hi = ramp[0], ramp[len(ramp) // 2], ramp[-1]

    def f(u, v, w, h):
        if u == 0 or v == 0:
            return hi
        if u == w - 1 or v == h - 1:
            return lo
        return mid
    return f


def speckle(ramp, seed=0, cell=5.0, spots=0.05, period=None):
    """blotchy stone or metal: smooth noise picks the two middle shades, rare dark and light spots. period: see vnoise (tiling)"""
    def f(u, v, w, h):
        sp = hn(u, v, seed + 7)
        if sp < spots:
            return ramp[0]
        if sp > 1 - spots:
            return ramp[-1]
        n = vnoise(u, v, seed, cell, period)
        return ramp[1] if n < 0.5 or len(ramp) < 3 else ramp[min(2, len(ramp) - 1) if n > 0.75 else 1]
    return f


def grain(ramp, along="u", seed=0, period=4):
    """wood: lines across the grain every `period` texels, short streaks"""
    def f(u, v, w, h):
        p, q = (v, u) if along == "u" else (u, v)
        if p % period == period - 1:
            return ramp[0]
        return ramp[2] if hn(p, q // 3, seed) > 0.85 else ramp[1]
    return f


def glyph(rows, on, off=None, alt=None):
    """pattern from strings: '#' = on colour (alt on a diagonal stripe, if given), anything else = off (None = transparent)"""
    def f(u, v, w, h):
        if v < len(rows) and u < len(rows[v]) and rows[v][u] == "#":
            return alt if (alt and (u + v) % 4 == 0) else on
        return off
    return f


def stripes(c0, c1, every=5):
    return lambda u, v, w, h: c1 if (u + v) % every == 0 else c0


def over(top, base):
    """top painter where it is not None, base elsewhere"""
    def f(u, v, w, h):
        c = top(u, v, w, h)
        return c if c is not None else base(u, v, w, h)
    return f


# ================================================================ texture atlas (shelf packer)
class Atlas:
    def __init__(self, size=256, fill=None):
        assert size & (size - 1) == 0, "atlas size must be a power of two"
        self.size = size
        self.img = Image.new("RGBA", (size, size), tuple(fill) + (255,) if fill else (0, 0, 0, 0))
        self.reg, self.x, self.y, self.rowh = {}, 0, 0, 0

    def get(self, key, w, h, painter):
        """tile for `key`, painted once. Reusing a key needs w, h no larger than the first request: register the largest size first"""
        w, h = int(w), int(h)
        if key in self.reg:
            U, V, rw, rh = self.reg[key]
            assert w <= rw and h <= rh, f"atlas key {key!r} first registered {rw}x{rh}, now asked for {w}x{h}: use a new key or register the big size first"
            return U, V
        assert w <= self.size and h <= self.size, f"tile {key!r} {w}x{h} is larger than the {self.size} atlas"
        if self.x + w > self.size:
            self.x, self.y, self.rowh = 0, self.y + self.rowh, 0
        assert self.y + h <= self.size, f"atlas full at {key!r}: use a bigger atlas (512) or fewer unique tiles"
        U, V = self.x, self.y
        px = self.img.load()
        for j in range(h):
            for i in range(w):
                c = painter(i, j, w, h)
                px[U + i, V + j] = (tuple(int(t) for t in c) + (255,)) if c is not None else (0, 0, 0, 0)
        self.reg[key] = (U, V, w, h)
        self.x += w
        self.rowh = max(self.rowh, h)
        return U, V

    def rows_used(self):
        return self.y + self.rowh


# ================================================================ meshes
class Mesh:
    def __init__(self, name, atlas, glow_atlas=None):
        """glow_atlas: a second sheet for "m_1" faces (two-sheet mode: one OBJ, main sheet in slot 0, glow sheet in slot 1)"""
        self.name, self.atlas, self.faces = name, atlas, []
        self.atlases = {"m_1": glow_atlas} if glow_atlas is not None else {}

    def atlas_for(self, mat):
        return self.atlases.get(mat, self.atlas)

    def quad(self, mat, pts, key, painter, hint, uax, vax, tag=""):
        """tri or quad. Winding is flipped so the normal agrees with `hint`. Texture: 1 texel per px along uax / vax from the face's min corner.
        painter = tuple -> flat colour (key ignored)."""
        pts = [np.array(p, float) for p in pts]
        assert len(pts) in (3, 4), "faces must be triangles or quads"
        n = np.cross(pts[1] - pts[0], pts[2] - pts[0])
        assert np.linalg.norm(n) > 1e-9, f"degenerate face in {self.name} ({tag or key})"
        if np.dot(n, hint) < 0:
            pts = pts[::-1]
        if isinstance(painter, tuple):
            col = painter
            U, V = self.atlas_for(mat).get("flat_%d_%d_%d" % col[:3], 2, 2, lambda u, v, w, h: col)
            uvs = [(U + 0.5, V + 0.5), (U + 1.5, V + 0.5), (U + 1.5, V + 1.5), (U + 0.5, V + 1.5)][:len(pts)]
        else:
            s = np.array([np.dot(p, uax) for p in pts])
            t = np.array([np.dot(p, vax) for p in pts])
            s, t = s - s.min(), t - t.min()
            w, h = max(1, math.ceil(s.max() - 1e-6)), max(1, math.ceil(t.max() - 1e-6))
            U, V = self.atlas_for(mat).get(key, w, h, painter)
            uvs = [(U + a, V + b) for a, b in zip(s, t)]
        self.faces.append((mat, pts, [np.array(u, float) for u in uvs], tag or self.name))

    def poly(self, mat, pts, uvs, hint, tag=""):
        """tri or quad with explicit texture coordinates (atlas px)"""
        pts = [np.array(p, float) for p in pts]
        uvs = [np.array(u, float) for u in uvs]
        if np.dot(np.cross(pts[1] - pts[0], pts[2] - pts[0]), hint) < 0:
            pts, uvs = pts[::-1], uvs[::-1]
        self.faces.append((mat, pts, uvs, tag or self.name))

    def transform(self, f):
        """apply f(point) -> point to every vertex, in place"""
        self.faces = [(m, [np.array(f(p), float) for p in pts], uvs, t) for m, pts, uvs, t in self.faces]
        return self

    def copy(self, name):
        o = Mesh(name, self.atlas)
        o.atlases = dict(self.atlases)
        o.faces = [(m, [p.copy() for p in pts], [u.copy() for u in uvs], t) for m, pts, uvs, t in self.faces]
        return o

    def bounds(self):
        P = np.array([p for f in self.faces for p in f[1]])
        return P.min(0), P.max(0)


# ================================================================ face specs for boxes
def metal(ramp):
    """box spec lit from above / +x / +z: top light, bottom and -x/-z dark, rest mid"""
    lo, mid, hi = ramp[0], ramp[len(ramp) // 2], ramp[-1]
    return {"*": ("", mid), "+y": ("", hi), "-y": ("", lo), "-x": ("", lo), "-z": ("", lo)}


def skin(key, painter, **faces):
    """box spec: one painted tile on every face, optional per-face overrides: skin('post', p, py=('', c))"""
    d = {"*": (key, painter)}
    for k, v in faces.items():
        d[("+" if k[0] == "p" else "-") + k[1]] = v
    return d


# ================================================================ primitives
def box(m, c, ex, ey, ez, spec, skip=(), mat="m_0", tag=""):
    """oriented box: centre c, half-axis vectors ex, ey, ez. spec[face] = (key, painter), faces '+x' '-x' '+y' '-y' '+z' '-z', '*' = default"""
    c, ex, ey, ez = (np.array(v, float) for v in (c, ex, ey, ez))
    ux, uy, uz = unit(ex), unit(ey), unit(ez)
    F = {"+z": (ez, ex, ey, ux, -uy), "-z": (-ez, ex, ey, -ux, -uy), "+x": (ex, ez, ey, -uz, -uy), "-x": (-ex, ez, ey, uz, -uy),
         "+y": (ey, ex, ez, ux, uz), "-y": (-ey, ex, ez, ux, -uz)}
    for name, (nrm, a, b, uax, vax) in F.items():
        if name in skip:
            continue
        key, painter = spec.get(name, spec.get("*"))
        m.quad(mat, [c + nrm - a + b, c + nrm + a + b, c + nrm + a - b, c + nrm - a - b], key, painter, nrm, uax, vax, tag)


def abox(m, x0, x1, y0, y1, z0, z1, spec, skip=(), mat="m_0", tag=""):
    """axis-aligned box from min/max corners"""
    box(m, ((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2), ((x1 - x0) / 2, 0, 0), (0, (y1 - y0) / 2, 0), (0, 0, (z1 - z0) / 2), spec, skip, mat, tag)


def frame(n):
    """two unit vectors square to n and to each other (e1, e2), stable near the poles"""
    n = unit(n)
    e1 = np.cross(Y, n) if abs(n[1]) <= 0.99 else X - n * n[0]
    e1 = unit(e1)
    return e1, np.cross(e1, n)


def ngon(c, axis, r, n, phase=0.0, e1=None):
    """n points on a circle about c in the plane square to axis"""
    a = unit(axis)
    e1 = unit(e1) if e1 is not None else frame(a)[0]
    e2 = np.cross(a, e1)
    return [np.array(c, float) + (e1 * math.cos(phase + TAU * k / n) + e2 * math.sin(phase + TAU * k / n)) * r for k in range(n)]


def cap(m, P, hint, key, painter, mat="m_0", tag="", planar=None):
    """fill a convex ring of points with a fan of quads. planar=(centre, e1, e2, U, V, r) maps one shared round tile across the whole cap"""
    n = len(P)
    cen = sum(P) / n
    e1 = unit(P[0] - cen)
    e2 = unit(np.cross(np.cross(P[1] - P[0], P[2] - P[0]), e1))
    idx = [(0, j, j + 1, j + 2) if j + 2 < n else (0, j, j + 1) for j in range(1, n - 1, 2)]
    for ix in idx:
        pts = [P[i] for i in ix]
        if planar:
            c0, a1, a2, U, V, r = planar
            m.poly(mat, pts, [(U + r + np.dot(p - c0, a1), V + r + np.dot(p - c0, a2)) for p in pts], hint, tag)
        else:
            m.quad(mat, pts, key, painter, hint, e1, e2, tag)


def prism(m, c, axis, r, n, h0, h1, side, top=None, bottom=None, phase=0.0, mat="m_0", tag="", round_top=None):
    """n-gon cylinder along axis from c + axis*h0 to c + axis*h1. side/top/bottom = (key, painter) or None.
    round_top = (key, painter): paint the top with one round tile of diameter 2r (dials, gear faces)"""
    a = unit(axis)
    P0 = ngon(np.array(c) + a * h0, a, r, n, phase)
    P1 = ngon(np.array(c) + a * h1, a, r, n, phase)
    cen = np.array(c, float)
    for k in range(n):
        p, q = P0[k], P0[(k + 1) % n]
        m.quad(mat, [p, q, P1[(k + 1) % n], P1[k]], side[0], side[1], (p + q) / 2 - cen - a * np.dot((p + q) / 2 - cen, a), unit(q - p), a, tag)
    if round_top:
        e1, e2 = frame(a)
        d = math.ceil(2 * r)
        U, V = m.atlas_for(mat).get(round_top[0], d, d, round_top[1])
        cap(m, P1, a, None, None, mat, tag, planar=(np.array(c) + a * h1, e1, e2, U, V, r))
    elif top:
        cap(m, P1, a, top[0], top[1], mat, tag)
    if bottom:
        cap(m, P0, -a, bottom[0], bottom[1], mat, tag)


def ring(m, c, axis, r_in, r_out, h0, h1, n, top, bottom, outer, inner, a0=0.0, a1=TAU, mat="m_0", tag=""):
    """annulus (or arc of one, a0..a1 radians) extruded along axis. Each spec (key, painter) or None to skip that side"""
    a = unit(axis)
    e1, e2 = frame(a)
    c = np.array(c, float)
    full = abs(a1 - a0 - TAU) < 1e-9
    for k in range(n):
        t0, t1 = a0 + (a1 - a0) * k / n, a0 + (a1 - a0) * (k + 1) / n
        u0, u1 = e1 * math.cos(t0) + e2 * math.sin(t0), e1 * math.cos(t1) + e2 * math.sin(t1)
        mid, along = unit(u0 + u1), unit(u1 - u0)
        for h, sp, hint in ((h1, top, a), (h0, bottom, -a)):
            if sp:
                m.quad(mat, [c + a * h + u0 * r_in, c + a * h + u0 * r_out, c + a * h + u1 * r_out, c + a * h + u1 * r_in], sp[0], sp[1], hint, along, mid, tag)
        for r, sp, hint in ((r_out, outer, mid), (r_in, inner, -mid)):
            if sp:
                m.quad(mat, [c + a * h1 + u0 * r, c + a * h1 + u1 * r, c + a * h0 + u1 * r, c + a * h0 + u0 * r], sp[0], sp[1], hint, along, -a, tag)
    if not full:
        for t, s in ((a0, -1), (a1, 1)):
            u = e1 * math.cos(t) + e2 * math.sin(t)
            tn = np.cross(a, u) * s
            sp = outer or top
            m.quad(mat, [c + a * h0 + u * r_in, c + a * h0 + u * r_out, c + a * h1 + u * r_out, c + a * h1 + u * r_in], sp[0], sp[1], tn, u, a, tag)


def frustum(m, P0, P1, key, painter, mat="m_0", tag=""):
    """side faces between ring P0 and ring P1 (same count), or ring P0 and a tip [p]"""
    n = len(P0)
    tip = len(P1) == 1
    cen = (sum(P0) + sum(P1) * (n if tip else 1)) / (2 * n)
    for k in range(n):
        a, b = P0[k], P0[(k + 1) % n]
        pts = [P1[0], b, a] if tip else [P1[k], P1[(k + 1) % n], b, a]
        uax = unit(b - a)
        dv = a - pts[0]
        m.quad(mat, pts, key, painter, sum(pts) / len(pts) - cen, uax, unit(dv - uax * np.dot(dv, uax)), tag)


def tube(m, pts, radii, n, key, painter, mat="m_0", tag="", cap_start=False, cap_end=True):
    """tube swept along a polyline (branches, pipes, cables). radii: list per point, or f(i, k) for fluted sections. Returns the rings"""
    pts = [np.array(p, float) for p in pts]
    nrm, rings = None, []
    for i in range(len(pts)):
        t = unit(pts[min(i + 1, len(pts) - 1)] - pts[max(i - 1, 0)])
        if nrm is None:
            nrm = np.cross(t, Z if abs(t[2]) < 0.9 else X)
        nrm = unit(nrm - t * np.dot(nrm, t))                       # parallel transport: no twisting
        b = np.cross(t, nrm)
        rings.append([pts[i] + (nrm * math.cos(TAU * k / n) + b * math.sin(TAU * k / n)) * (radii(i, k) if callable(radii) else radii[i]) for k in range(n)])
    for i in range(len(pts) - 1):
        frustum(m, rings[i], rings[i + 1], key, painter, mat, tag)
    if cap_end:
        cap(m, rings[-1], pts[-1] - pts[-2], key, painter, mat, tag)
    if cap_start:
        cap(m, rings[0], pts[0] - pts[1], key, painter, mat, tag)
    return rings


def gem(m, c, r, ry=None, cols=((64, 70, 170), (30, 30, 84)), mat="m_0", tag="gem", sides=4):
    """double pyramid (octahedron for sides=4): crystals, planets, floating shards. ry = half height"""
    c = np.array(c, float)
    ry = ry or r
    k = 0
    for sy in (1, -1):
        for q in range(sides):
            a0, a1 = TAU * q / sides + math.pi / 4, TAU * (q + 1) / sides + math.pi / 4
            p0, p1 = c + np.array((math.cos(a0), 0, math.sin(a0))) * r, c + np.array((math.cos(a1), 0, math.sin(a1))) * r
            top = c + Y * ry * sy
            m.quad(mat, [p0, p1, top], "", tuple(cols[k % len(cols)]), (p0 + p1 + top) / 3 - c, X, Z, tag)
            k += 1


def card(m, c, nrm, e1, w, h, key, painter, mat="m_0", tag="card", both=True, lift=0.0):
    """flat cutout plane (leaves, flames, banners, rune sigils), drawn on both sides by default"""
    c, nrm, e1 = np.array(c, float), unit(nrm), unit(e1)
    e2 = np.cross(nrm, e1)
    q = [c - e1 * w / 2 - e2 * h / 2, c + e1 * w / 2 - e2 * h / 2, c + e1 * w / 2 + e2 * h / 2, c - e1 * w / 2 + e2 * h / 2]
    for sg in ((1, -1) if both else (1,)):
        m.quad(mat, [p + nrm * sg * lift for p in q], key, painter, nrm * sg, e1, e2, tag)


def decal(g, pts, hint, key, painter, lift=0.05, uax=None, vax=None, tag="glow"):
    """glow (or detail) face copied onto a surface and lifted along its normal, so it never shares a plane with it"""
    pts = [np.array(p, float) for p in pts]
    n = unit(hint)
    uax = unit(uax) if uax is not None else unit(pts[1] - pts[0])
    vax = unit(vax) if vax is not None else np.cross(n, uax)
    g.quad("m_1", [p + n * lift for p in pts], key, painter, n, uax, vax, tag)


# ================================================================ curves
def catmull(P, t):
    """Catmull-Rom through points P, t in 0..1 over the whole curve"""
    P = [np.array(p, float) for p in P]
    n = len(P) - 1
    x = min(max(t, 0.0), 1.0) * n
    i = min(int(x), n - 1)
    f = x - i
    p0, p1, p2, p3 = P[max(i - 1, 0)], P[i], P[i + 1], P[min(i + 2, n)]
    return 0.5 * (2 * p1 + (p2 - p0) * f + (2 * p0 - 5 * p1 + 4 * p2 - p3) * f * f + (3 * p1 - p0 - 3 * p2 + p3) * f ** 3)


def bezier(p0, c1, c2, p3, t):
    p0, c1, c2, p3 = (np.array(p, float) for p in (p0, c1, c2, p3))
    return (1 - t) ** 3 * p0 + 3 * t * (1 - t) ** 2 * c1 + 3 * t * t * (1 - t) * c2 + t ** 3 * p3


def keys(K, t):
    """piecewise linear lookup in [(t0, v0), (t1, v1), ...]"""
    for (t0, v0), (t1, v1) in zip(K, K[1:]):
        if t <= t1:
            return v0 + (v1 - v0) * (t - t0) / (t1 - t0)
    return K[-1][1]


# ================================================================ rotations (JOML conventions)
def rot_y(p, phi):
    """JOML rotateY(phi) applied to p (right-handed, +Y up)"""
    return np.array((p[0] * math.cos(phi) + p[2] * math.sin(phi), p[1], -p[0] * math.sin(phi) + p[2] * math.cos(phi)))


def rot_axis(p, axis, ang):
    """Rodrigues rotation of p about a unit axis through the origin, ang in radians"""
    a = unit(axis)
    p = np.array(p, float)
    return p * math.cos(ang) + np.cross(a, p) * math.sin(ang) + a * np.dot(a, p) * (1 - math.cos(ang))


def quat(ex, ey, ez):
    """rotation with model X->ex, Y->ey, Z->ez as quaternion (x, y, z, w). Exact for half turns too"""
    mtx = np.stack([ex, ey, ez], 1)
    t = [mtx[0, 0] + mtx[1, 1] + mtx[2, 2], mtx[0, 0] - mtx[1, 1] - mtx[2, 2], -mtx[0, 0] + mtx[1, 1] - mtx[2, 2], -mtx[0, 0] - mtx[1, 1] + mtx[2, 2]]
    i = int(np.argmax(t))
    q = math.sqrt(1 + t[i]) / 2
    if i == 0:
        return ((mtx[2, 1] - mtx[1, 2]) / (4 * q), (mtx[0, 2] - mtx[2, 0]) / (4 * q), (mtx[1, 0] - mtx[0, 1]) / (4 * q), q)
    if i == 1:
        return (q, (mtx[0, 1] + mtx[1, 0]) / (4 * q), (mtx[0, 2] + mtx[2, 0]) / (4 * q), (mtx[2, 1] - mtx[1, 2]) / (4 * q))
    if i == 2:
        return ((mtx[0, 1] + mtx[1, 0]) / (4 * q), q, (mtx[1, 2] + mtx[2, 1]) / (4 * q), (mtx[0, 2] - mtx[2, 0]) / (4 * q))
    return ((mtx[0, 2] + mtx[2, 0]) / (4 * q), (mtx[1, 2] + mtx[2, 1]) / (4 * q), q, (mtx[1, 0] - mtx[0, 1]) / (4 * q))


def qrot(q, p):
    x, y, z, w = q
    u = np.array((x, y, z))
    p = np.array(p, float)
    return p + 2 * np.cross(u, np.cross(u, p) + w * p)


def r5(v):
    return [round(float(a), 5) + 0.0 for a in v]
