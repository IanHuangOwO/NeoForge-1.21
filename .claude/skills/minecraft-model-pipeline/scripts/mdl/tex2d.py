"""2D pixel art: block textures, item icons, GUI screens, particle sprites, animated textures, plus their checks and previews.

Rules kept by every helper: alpha is 0 or 255 only (cutout), light comes from the top-left, colours come from a palette.
Painters are the same f(u, v, w, h) as in lib, so a texture painted for a 3D model can be reused flat.
"""
import json
import math
import os
from PIL import Image, ImageDraw
from .lib import hn

T = (0, 0, 0, 0)


class Canvas:
    def __init__(self, w, h, fill=None):
        self.w, self.h = w, h
        self.img = Image.new("RGBA", (w, h), tuple(fill) + (255,) if fill else T)
        self.p = self.img.load()

    # ---------------------------------------------------------------- pixels
    def px(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.p[x, y] = T if c is None else tuple(int(t) for t in c[:3]) + (255,)

    def get(self, x, y):
        r, g, b, a = self.p[x, y]
        return (r, g, b) if a else None

    def paint(self, x, y, w, h, painter):
        """fill a rectangle with a painter f(u, v, w, h); None leaves the pixel as it is"""
        for j in range(h):
            for i in range(w):
                c = painter(i, j, w, h)
                if c is not None:
                    self.px(x + i, y + j, c)

    def rect(self, x, y, w, h, c):
        self.paint(x, y, w, h, lambda u, v, ww, hh: c)

    def clear(self, x, y, w, h):
        for j in range(h):
            for i in range(w):
                self.px(x + i, y + j, None)

    def line(self, x0, y0, x1, y1, c):
        dx, dy = abs(x1 - x0), -abs(y1 - y0)
        sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
        err = dx + dy
        while True:
            self.px(x0, y0, c)
            if x0 == x1 and y0 == y1:
                break
            e2 = 2 * err
            if e2 >= dy:
                err += dy
                x0 += sx
            if e2 <= dx:
                err += dx
                y0 += sy

    def circle(self, cx, cy, r, c, fill=True):
        for y in range(int(cy - r - 1), int(cy + r + 2)):
            for x in range(int(cx - r - 1), int(cx + r + 2)):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                if d <= r and (fill or d > r - 1):
                    self.px(x, y, c)

    def glyph(self, x, y, rows, c, alt=None):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch == "#":
                    self.px(x + i, y + j, alt if (alt and (i + j) % 4 == 0) else c)

    # ---------------------------------------------------------------- shapes with light from the top-left
    def bevel_rect(self, x, y, w, h, ramp, border=1, fill=True):
        """raised plate: light top/left border, dark bottom/right border"""
        lo, mid, hi = ramp[0], ramp[len(ramp) // 2], ramp[-1]
        for j in range(h):
            for i in range(w):
                d = min(i, j, w - 1 - i, h - 1 - j)
                if d < border:
                    self.px(x + i, y + j, hi if min(i, j) <= min(w - 1 - i, h - 1 - j) and (i < border or j < border) else lo)
                elif fill:
                    self.px(x + i, y + j, mid)

    def frame(self, x, y, w, h, lit, shade):
        """ring frame drawn by distance from the outside: lit[d] on the top/left half, shade[d] on the bottom/right (None = skip)"""
        n = len(lit)
        for j in range(h):
            for i in range(w):
                d = min(i, j, w - 1 - i, h - 1 - j)
                if d < n:
                    a, b = min(i, j), min(w - 1 - i, h - 1 - j)
                    c = (lit if (a < b or (a == b and i + j < (w + h) / 2 - 1)) else shade)[d]
                    if c is not None:
                        self.px(x + i, y + j, c)

    def outline(self, c, diagonal=False):
        """draw `c` on every transparent pixel that touches an opaque one (item icons)"""
        nb = [(1, 0), (-1, 0), (0, 1), (0, -1)] + ([(1, 1), (1, -1), (-1, 1), (-1, -1)] if diagonal else [])
        todo = [(x, y) for y in range(self.h) for x in range(self.w)
                if self.p[x, y][3] == 0 and any(0 <= x + dx < self.w and 0 <= y + dy < self.h and self.p[x + dx, y + dy][3] for dx, dy in nb)]
        for x, y in todo:
            self.px(x, y, c)

    def shade_edges(self, light, dark):
        """inside an opaque shape: top-left edge pixels -> light, bottom-right edge pixels -> dark (gives volume to icons)"""
        op = lambda x, y: 0 <= x < self.w and 0 <= y < self.h and self.p[x, y][3] > 0
        hi = [(x, y) for y in range(self.h) for x in range(self.w) if op(x, y) and (not op(x - 1, y) or not op(x, y - 1))]
        lo = [(x, y) for y in range(self.h) for x in range(self.w) if op(x, y) and (not op(x + 1, y) or not op(x, y + 1))]
        for x, y in lo:
            self.px(x, y, dark)
        for x, y in hi:
            self.px(x, y, light)

    def blit(self, other, x, y):
        self.img.alpha_composite(other.img, (x, y))

    def save(self, path):
        os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
        self.img.save(path)


def noise_fill(ramp, seed=0, cell=4.0, period=16):
    """block-texture fill: two middle shades by smooth noise, rare light and dark texels. Tiles every `period` texels (None = no tiling)"""
    from .lib import speckle
    return speckle(ramp, seed, cell, period=period)


# ================================================================ GUI screens
class Gui:
    """container screen on a 256 x 256 sheet. Slot (x, y) = the first pixel of the 16 x 16 item area, the same numbers Java's Slot(x, y) takes.
    Extra sprites (progress fills, buttons, hover states) are packed to the right of the panel and recorded in the layout."""

    def __init__(self, w=176, h=166, sheet=256):
        assert w <= sheet and h <= sheet
        self.w, self.h, self.sheet = w, h, sheet
        self.c = Canvas(sheet, sheet)
        self.slots, self.sprites, self.marks = [], {}, {}
        self._sx, self._sy, self._row = w, 0, 0

    def panel(self, painter):
        self.c.paint(0, 0, self.w, self.h, painter)

    def slot(self, x, y, role="slot", ramp=None, size=18):
        """sunken slot frame: shade on top/left, light on bottom/right (Minecraft convention). size 18 = normal, 26 = big output slot"""
        sh, inn, hi = ramp or ((28, 18, 18), (46, 34, 34), (196, 160, 92))
        o = (size - 16) // 2
        for j in range(size):
            for i in range(size):
                c = inn
                if i == 0 or j == 0:
                    c = sh
                if i == size - 1 or j == size - 1:
                    c = hi
                if (i, j) in ((size - 1, 0), (0, size - 1)):
                    c = inn
                self.c.px(x - o + i, y - o + j, c)
        self.slots.append({"role": role, "x": x, "y": y, "frame": size})

    def player_inventory(self, x=8, y=84, ramp=None, hotbar_gap=4):
        """3 x 9 inventory, then the hotbar 58 px below the first row (vanilla spacing with a 4 px gap)"""
        for r in range(3):
            for k in range(9):
                self.slot(x + 18 * k, y + 18 * r, "inventory", ramp)
        for k in range(9):
            self.slot(x + 18 * k, y + 54 + hotbar_gap, "hotbar", ramp)

    def mark(self, name, x, y, w=0, h=0):
        """record where Java draws something (title, labels, progress bar) without painting it"""
        self.marks[name] = {"x": x, "y": y, "w": w, "h": h}

    def sprite(self, name, w, h, painter=None, canvas=None):
        """pack a sprite in the free sheet area right of the panel (then below it). Returns (u, v)"""
        if self._sx + w > self.sheet:
            self._sx, self._sy, self._row = self.w, self._sy + self._row, 0
        if self._sy + h > self.sheet:                               # right column is full: continue under the panel
            raise AssertionError(f"no room for sprite {name}: make the panel narrower or move sprites to separate files")
        u, v = self._sx, self._sy
        if canvas:
            self.c.blit(canvas, u, v)
        else:
            self.c.paint(u, v, w, h, painter)
        self.sprites[name] = {"u": u, "v": v, "w": w, "h": h}
        self._sx += w
        self._row = max(self._row, h)
        return u, v

    def layout(self, name):
        return {"texture": name, "image_width": self.w, "image_height": self.h, "texture_size": self.sheet,
                "slots": self.slots, "sprites": self.sprites, "marks": self.marks,
                "note": "slot x, y = first pixel of the 16 x 16 item area (Java Slot(x, y)); frame = drawn frame size (18 normal, 26 big); sprites: blit from (u, v) size (w, h); marks: where Java draws text or progress"}


def arrow(w=24, h=16, body=(140, 140, 140), edge=(60, 60, 60)):
    """right-pointing progress arrow painter (shaft + head) for empty and full variants"""
    def f(u, v, ww, hh):
        cy = hh / 2 - 0.5
        head = ww * 0.42
        if u < ww - head:
            inside = abs(v - cy) <= hh * 0.18
        else:
            inside = abs(v - cy) <= (ww - 1 - u) * (hh / 2) / head
        if not inside:
            return None
        border = abs(v - cy) > hh * 0.18 - 1 if u < ww - head else abs(v - cy) > (ww - 2 - u) * (hh / 2) / head
        return edge if (border or u == 0) else body
    return f


# ================================================================ writing
class Pack2D:
    def __init__(self, out, namespace):
        self.out, self.ns = out, namespace
        self.A = f"{out}/assets/{namespace}"
        self.list = []

    def _json(self, path, obj, indent="\t"):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w") as fh:
            json.dump(obj, fh, indent=indent)

    def block_texture(self, name, canvas, model=True, frames=None, frametime=4):
        """textures/block/<name>.png (+ cube_all block model). frames = list of Canvas for an animated texture (stacked + .mcmeta)"""
        path = f"{self.A}/textures/block/{name}.png"
        self._save(path, canvas, frames, frametime)
        if model:
            self._json(f"{self.A}/models/block/{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{self.ns}:block/{name}"}})
        self.list.append(("block", name, path))

    def item_icon(self, name, canvas, frames=None, frametime=4, model=True):
        path = f"{self.A}/textures/item/{name}.png"
        self._save(path, canvas, frames, frametime)
        if model:
            self._json(f"{self.A}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{self.ns}:item/{name}"}})
        self.list.append(("item", name, path))

    def gui(self, name, gui, folder="container"):
        path = f"{self.A}/textures/gui/{folder}/{name}.png"
        gui.c.save(path)
        self._json(f"{self.out}/tables/gui_{name}.json", gui.layout(f"{self.ns}:textures/gui/{folder}/{name}.png"), indent=1)
        self.list.append(("gui", name, path))

    def particle(self, name, frames):
        refs = []
        for i, fr in enumerate(frames):
            p = f"{self.A}/textures/particle/{name}_{i}.png"
            fr.save(p)
            refs.append(f"{self.ns}:{name}_{i}")
            self.list.append(("particle", f"{name}_{i}", p))
        self._json(f"{self.A}/particles/{name}.json", {"textures": refs})

    def _save(self, path, canvas, frames, frametime):
        if frames:
            w, h = frames[0].w, frames[0].h
            st = Canvas(w, h * len(frames))
            for i, fr in enumerate(frames):
                st.blit(fr, 0, i * h)
            st.save(path)
            self._json(path + ".mcmeta", {"animation": {"frametime": frametime}})
        else:
            canvas.save(path)


# ================================================================ checks and previews
def check_2d(pack, report, glow=(), glow_ok=("particle",), sizes=None):
    """alpha 0/255, power-of-two square block/item textures (animated: height = n x width), glow colours only where allowed,
    GUI slots inside the panel and not overlapping, particle JSON names existing textures"""
    from PIL import Image as _I
    sizes = sizes or {}
    for kind, name, path in pack.list:
        im = _I.open(path).convert("RGBA")
        w, h = im.size
        a = set(im.getdata(3))
        report.expect(a <= {0, 255}, f"{name}: alpha other than 0 and 255")
        if kind == "block" and w == h:
            import numpy as _np
            px = _np.array(im)[..., :3].astype(int)
            edge = (_np.abs(px[:, 0] - px[:, -1]).mean() + _np.abs(px[0] - px[-1]).mean()) / 2
            inner = (_np.abs(px[:, 1:] - px[:, :-1]).mean() + _np.abs(px[1:] - px[:-1]).mean()) / 2
            if edge > 2 * inner + 4:
                report.info(f"  note: {name} may show seams when tiled (edge difference {edge:.1f}, inside {inner:.1f}); look at the 3 x 3 preview")
        if kind in ("block", "item"):
            want = sizes.get(name, 16)
            report.expect(w == want and h % w == 0, f"{name}: {w}x{h}, expected {want} wide and a multiple of it tall")
            if h > w:
                report.expect(os.path.exists(path + ".mcmeta"), f"{name}: stacked frames without .mcmeta")
        if glow and kind not in glow_ok:
            cols = {px[:3] for px in im.getdata() if px[3]}
            report.expect(not (cols & set(glow)), f"{name}: glow colour in a {kind} texture (allowed only in {glow_ok}; or give it an emissive layer)")
    for p in sorted(os.listdir(f"{pack.out}/tables")) if os.path.isdir(f"{pack.out}/tables") else []:
        if p.startswith("gui_"):
            L = json.load(open(f"{pack.out}/tables/{p}"))
            rects = [(s["x"] - (s.get("frame", 18) - 16) // 2, s["y"] - (s.get("frame", 18) - 16) // 2, s["x"] - (s.get("frame", 18) - 16) // 2 + s.get("frame", 18), s["y"] - (s.get("frame", 18) - 16) // 2 + s.get("frame", 18)) for s in L["slots"]]
            for i, r in enumerate(rects):
                report.expect(r[0] >= 0 and r[1] >= 0 and r[2] <= L["image_width"] and r[3] <= L["image_height"], f"{p}: slot {i} leaves the panel")
                for q in rects[i + 1:]:
                    report.expect(not (r[0] < q[2] and q[0] < r[2] and r[1] < q[3] and q[1] < r[3]), f"{p}: slots overlap at {r[:2]} and {q[:2]}")
            for n, s in L["sprites"].items():
                report.expect(s["u"] + s["w"] <= L["texture_size"] and s["v"] + s["h"] <= L["texture_size"], f"{p}: sprite {n} leaves the sheet")
                report.expect(s["u"] >= L["image_width"] or s["v"] >= L["image_height"], f"{p}: sprite {n} overlaps the panel")
    pdir = f"{pack.A}/particles"
    if os.path.isdir(pdir):
        for f in os.listdir(pdir):
            for ref in json.load(open(f"{pdir}/{f}"))["textures"]:
                ns, n = ref.split(":")
                report.expect(os.path.exists(f"{pack.out}/assets/{ns}/textures/particle/{n}.png"), f"particle {f}: missing texture {ref}")
    report.info(f"2D: {len(pack.list)} textures checked (alpha, sizes, glow use, GUI slot layout, particle references)")


def upscale(img, k, grid=None):
    """nearest-neighbour enlargement, optional faint pixel grid colour"""
    im = img.resize((img.width * k, img.height * k), Image.NEAREST)
    if grid and k >= 6:
        d = ImageDraw.Draw(im)
        for x in range(0, im.width, k):
            d.line((x, 0, x, im.height), fill=grid)
        for y in range(0, im.height, k):
            d.line((0, y, im.width, y), fill=grid)
    return im


def preview_2d(pack, path, bg=(134, 152, 172), tile=3, k=8, gui_k=3, show_slots=True):
    """one sheet: block textures tiled 3 x 3 (seams show), item icons and particles enlarged, GUIs at gui_k with slot outlines"""
    panels = []
    for kind, name, p in pack.list:
        im = Image.open(p).convert("RGBA")
        if kind == "block":
            w = im.width
            im = im.crop((0, 0, w, w))
            t = Image.new("RGBA", (w * tile, w * tile))
            for i in range(tile):
                for j in range(tile):
                    t.paste(im, (i * w, j * w))
            im = upscale(t, max(1, 128 // w))
        elif kind == "gui":
            L = json.load(open(f"{pack.out}/tables/gui_{name}.json"))
            im = upscale(im.crop((0, 0, L["texture_size"], L["texture_size"])), gui_k)
            if show_slots:
                d = ImageDraw.Draw(im)
                for s in L["slots"]:
                    d.rectangle((s["x"] * gui_k, s["y"] * gui_k, (s["x"] + 16) * gui_k - 1, (s["y"] + 16) * gui_k - 1), outline=(255, 60, 200))
        else:
            im = upscale(im.crop((0, 0, im.width, im.width)), k)
        panels.append((f"{kind}: {name}", im))
    W = max(1200, max(im.width for _, im in panels) + 20)
    x = y = 10
    rowh = 0
    pos = []
    for lab, im in panels:
        pw = max(im.width, 6 * len(lab) + 4)
        if x + pw > W - 10:
            x, y, rowh = 10, y + rowh + 30, 0
        pos.append((lab, im, x, y))
        x += pw + 16
        rowh = max(rowh, im.height)
    out = Image.new("RGB", (W, y + rowh + 40), bg)
    d = ImageDraw.Draw(out)
    for lab, im, x, y in pos:
        out.paste(im, (x, y + 16), im)
        d.text((x, y), lab, fill=(20, 20, 26))
    out.save(path)
    return out
