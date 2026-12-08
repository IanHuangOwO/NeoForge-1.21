"""Small software renderer for preview sheets: textured, two-sided (like a no-cull cutout render type), z-buffered,
simple sun shading, glow faces full bright. Night mode darkens everything except glow. It is a preview, not Minecraft's lighting.

Faces for the renderer: (verts (4,3) px, uvs (4,2) texture px, texture array HxWx4, emissive bool).
"""
import math
import numpy as np
from PIL import Image, ImageDraw


def faces_of(model_or_faces, tex=None, xf=None, glow_mats=("m_1",)):
    """convert check.Model (or a list of (mat, verts, uvs) with tex given) to renderer faces; xf(point) -> point moves them"""
    fs = getattr(model_or_faces, "faces", model_or_faces)
    tex = getattr(model_or_faces, "tex", tex)
    if tex is None and hasattr(model_or_faces, "atlas"):          # an in-memory lib.Mesh (concepts, quick looks before writing)
        tex = np.array(model_or_faces.atlas.img.convert("RGBA"))
    out = []
    texs = dict(getattr(model_or_faces, "texs", {}))
    for mat, at in getattr(model_or_faces, "atlases", {}).items():
        texs[mat] = np.array(at.img.convert("RGBA"))
    base = tex
    for f in fs:
        m, v, t = f[0], f[1], f[2]
        tex = texs.get(m, base)
        v = np.array([xf(p) for p in v]) if xf else np.array(v, float)
        t = np.array(t, float)
        if len(v) == 3:
            v, t = np.vstack([v, v[-1]]), np.vstack([t, t[-1]])
        out.append((v, t, tex, m in glow_mats))
    return out


def flat_quad(pts, colour):
    """an untextured quad (floors, stand-ins, concept blockouts)"""
    t = np.zeros((2, 2, 4), np.uint8)
    t[..., :3], t[..., 3] = colour, 255
    return (np.array(pts, float), np.array([(0.5, 0.5)] * len(pts)), t, False)


def floor(c, half, y, colours=((52, 44, 40), (60, 50, 44)), cell=16):
    """checkerboard floor of (2*half/cell)^2 cells centred on c (x, z) at height y"""
    out = []
    n = int(2 * half / cell)
    for i in range(n):
        for j in range(n):
            x0, z0 = c[0] - half + cell * i, c[1] - half + cell * j
            out.append(flat_quad([(x0, y, z0), (x0 + cell, y, z0), (x0 + cell, y, z0 + cell), (x0, y, z0 + cell)], colours[(i + j) % 2]))
    return out


def render(faces, yaw=-35, pitch=22, size=560, scale=3.0, centre=(8, 8, 8), night=False, bg=None, sun=(0.35, 0.85, 0.4)):
    """yaw/pitch in degrees; scale = screen px per model px; centre = model point at the image centre"""
    bgc = bg or ((12, 12, 18) if night else (134, 152, 172))
    img = np.zeros((size, size, 3), float) + bgc
    zb = np.full((size, size), -1e9)
    cy, sy, cp, sp = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)), math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    sun = np.array(sun) / np.linalg.norm(sun)

    def cam(q):
        x1 = q[:, 0] * cy + q[:, 2] * sy
        z1 = -q[:, 0] * sy + q[:, 2] * cy
        return x1, q[:, 1] * cp - z1 * sp, q[:, 1] * sp + z1 * cp
    for v, uv, t, emis in faces:
        n = np.cross(v[1] - v[0], v[2] - v[0])
        nn = np.linalg.norm(n)
        if nn < 1e-12:
            continue
        n = n / nn
        if cam(n[None])[2][0] <= 0:
            n = -n
        shade = 0.55 + 0.45 * max(0.0, float(np.dot(n, sun)))
        lum = 1.0 if emis else shade * (0.22 if night else 1.0)
        x1, y1, dz = cam(v - np.array(centre))
        sx, syy = size / 2 + x1 * scale, size / 2 - y1 * scale
        for tri in ((0, 1, 2), (0, 2, 3)):
            Xs, Ys, Zs, U = sx[list(tri)], syy[list(tri)], dz[list(tri)], uv[list(tri)]
            x0, x1b = max(int(Xs.min()), 0), min(int(Xs.max()) + 1, size - 1)
            y0, y1b = max(int(Ys.min()), 0), min(int(Ys.max()) + 1, size - 1)
            den = (Ys[1] - Ys[2]) * (Xs[0] - Xs[2]) + (Xs[2] - Xs[1]) * (Ys[0] - Ys[2])
            if x0 > x1b or y0 > y1b or abs(den) < 1e-9:
                continue
            gx, gy = np.meshgrid(np.arange(x0, x1b + 1) + 0.5, np.arange(y0, y1b + 1) + 0.5)
            a = ((Ys[1] - Ys[2]) * (gx - Xs[2]) + (Xs[2] - Xs[1]) * (gy - Ys[2])) / den
            c = ((Ys[2] - Ys[0]) * (gx - Xs[2]) + (Xs[0] - Xs[2]) * (gy - Ys[2])) / den
            e = 1 - a - c
            z = a * Zs[0] + c * Zs[1] + e * Zs[2]
            uu = np.clip(np.floor(a * U[0, 0] + c * U[1, 0] + e * U[2, 0]).astype(int), 0, t.shape[1] - 1)
            vv = np.clip(np.floor(a * U[0, 1] + c * U[1, 1] + e * U[2, 1]).astype(int), 0, t.shape[0] - 1)
            px = t[vv, uu]
            okm = (a >= -1e-6) & (c >= -1e-6) & (e >= -1e-6) & (px[..., 3] > 127) & (z > zb[y0:y1b + 1, x0:x1b + 1])
            img[y0:y1b + 1, x0:x1b + 1][okm] = px[okm][:, :3] * lum
            zb[y0:y1b + 1, x0:x1b + 1][okm] = z[okm]
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))


def fit(faces, size=560, margin=0.9, yaw=-35, pitch=22):
    """centre and scale that fit the faces into the image (for a first view; set them by hand for detail views)"""
    P = np.vstack([f[0] for f in faces])
    c = (P.min(0) + P.max(0)) / 2
    r = np.linalg.norm(P - c, axis=1).max()
    return {"centre": tuple(c), "scale": size * margin / (2 * r), "yaw": yaw, "pitch": pitch}


def sheet(views, cols=4, size=560, path=None, small=None):
    """views: list of dict(faces=..., label=..., night=..., yaw, pitch, scale, centre). Every panel gets its own label (top-left),
    so labels can never be mixed up by camera angle. Saves `path` and a downsized `small` copy if given."""
    rows = math.ceil(len(views) / cols)
    out = Image.new("RGB", (cols * size, rows * size))
    for k, v in enumerate(views):
        kw = {x: v[x] for x in ("yaw", "pitch", "scale", "centre", "night", "bg") if x in v}
        im = render(v["faces"], size=size, **kw)
        if v.get("label"):
            d = ImageDraw.Draw(im)
            d.rectangle((6, 6, 14 + 7 * len(v["label"]), 24), fill=(20, 20, 26))
            d.text((10, 9), v["label"], fill=(236, 236, 240))
        out.paste(im, ((k % cols) * size, (k // cols) * size))
    if path:
        out.save(path)
    if small:
        w = min(2048, out.width)
        out.resize((w, round(out.height * w / out.width)), Image.LANCZOS).save(small)
    return out
