"""Writes a resource-pack style folder: OBJ models + NeoForge JSON wrappers, the shared .mtl, textures, tables, README, zip.

Layout (namespace ns):
  <out>/assets/<ns>/models/<kind>/<sub>/<name>.obj + <name>.json + <mtl>
  <out>/assets/<ns>/textures/<kind>/<sub>/<texture>.png
  <out>/tables/*.json, <out>/README.md
"""
import json
import os
import shutil
import zipfile
import numpy as np

MTL = """# shared by every model in this folder. m_0 = normal (texture slot #0). m_1 = glow (Ka 1 1 1, texture slot #%d)

newmtl m_0
map_Kd #0

newmtl m_1
Ka 1 1 1
map_Kd #%d
"""


def display_for(r_blocks, gui=0.5, ground=0.28, fixed=0.5, hand=0.3):
    """item display transforms that fit a model reaching r_blocks from (0.5, 0.5, 0.5) into the slot / hand / ground"""
    def s(target):
        v = round(min(4.0, target / max(r_blocks, 1e-6)), 3)
        return [v, v, v]
    return {"gui": {"rotation": [25, 215, 0], "translation": [0, 0, 0], "scale": s(gui)},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": s(ground)},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": s(fixed)},
            "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": s(hand)},
            "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": s(hand)},
            "firstperson_righthand": {"rotation": [0, 35, 0], "translation": [0, 3, 0], "scale": s(hand)},
            "firstperson_lefthand": {"rotation": [0, 35, 0], "translation": [0, 3, 0], "scale": s(hand)}}


# vanilla block-item transforms (minecraft:block/block), for item JSONs that must state them
BLOCK_DISPLAY = {"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
                 "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
                 "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
                 "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
                 "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
                 "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]}}


class Pack:
    def __init__(self, out, namespace, texture, kind="block", sub="", unit=16, mtl="model.mtl", clean=True, glow_texture=None):
        """texture = base name of the atlas png. kind = 'block' or 'item'. unit = px per block. clean = delete `out` first.
        glow_texture = base name of a second sheet: two-sheet mode (m_1 faces read slot #1; JSON gets textures "0" and "1")"""
        self.out, self.ns, self.texture, self.kind, self.sub, self.unit, self.mtl = out, namespace, texture, kind, sub.strip("/"), unit, mtl
        self.glow_texture = glow_texture
        if clean and os.path.exists(out):
            shutil.rmtree(out)
        self.A = f"{out}/assets/{namespace}"
        self.mdir = f"{self.A}/models/{kind}" + (f"/{self.sub}" if self.sub else "")
        self.tdir = f"{self.A}/textures/{kind}" + (f"/{self.sub}" if self.sub else "")
        os.makedirs(self.mdir, exist_ok=True)
        os.makedirs(self.tdir, exist_ok=True)
        with open(f"{self.mdir}/{mtl}", "w") as fh:
            fh.write(MTL % ((1, 1) if glow_texture else (0, 0)))
        self.written = []

    def ref(self, name):
        """resource location of a model in this pack: ns:block/sub/name"""
        return f"{self.ns}:{self.kind}/" + (f"{self.sub}/" if self.sub else "") + name

    def tex_ref(self):
        return f"{self.ns}:{self.kind}/" + (f"{self.sub}/" if self.sub else "") + self.texture

    def write_obj(self, mesh, atlas_size=None, header=None):
        vi, ti, lv, lt, out = {}, {}, [], [], {}
        for mat, pts, uvs, _ in mesh.faces:
            assert len(pts) in (3, 4), f"{mesh.name}: faces must be triangles or quads"
            atlas_size = mesh.atlas_for(mat).size                    # each material is scaled by its own sheet
            ref = []
            for (x, y, z), (u, v) in zip(pts, uvs):
                kv = (round(x / self.unit, 5) + 0.0, round(y / self.unit, 5) + 0.0, round(z / self.unit, 5) + 0.0)
                kt = (round(u / atlas_size, 6) + 0.0, round(1 - v / atlas_size, 6) + 0.0)
                if kv not in vi:
                    vi[kv] = len(vi) + 1
                    lv.append("v %.5f %.5f %.5f" % kv)
                if kt not in ti:
                    ti[kt] = len(ti) + 1
                    lt.append("vt %.6f %.6f" % kt)
                ref.append(f"{vi[kv]}/{ti[kt]}")
            out.setdefault(mat, []).append("f " + " ".join(ref))
        with open(f"{self.mdir}/{mesh.name}.obj", "w") as fh:
            fh.write((header or f"# {mesh.name}: 1 unit = 1 block, {len(mesh.faces)} faces") + f"\nmtllib {self.mtl}\no {mesh.name}\n" + "\n".join(lv) + "\n" + "\n".join(lt) + "\n")
            for mat in sorted(out):
                fh.write(f"usemtl {mat}\n" + "\n".join(out[mat]) + "\n")

    def write_model(self, mesh, atlas_size=None, render_type="minecraft:cutout", parent=None, display=None, overrides=None, extra=None, header=None):
        """OBJ + its NeoForge JSON wrapper. Item models get parent item/generated-style transforms through `display`. header = first comment line of the OBJ"""
        self.write_obj(mesh, header=header)
        j = {"parent": parent or ("minecraft:block/block" if self.kind == "block" else "minecraft:item/generated"), "loader": "neoforge:obj", "flip_v": True,
             "automatic_culling": False, "model": f"{self.ns}:models/{self.kind}/" + (f"{self.sub}/" if self.sub else "") + f"{mesh.name}.obj",
             "render_type": render_type, "textures": {"0": self.tex_ref(), "particle": self.tex_ref()}}
        if self.glow_texture:
            j["textures"] = {"0": self.tex_ref(), "1": self.tex_ref()[:-len(self.texture)] + self.glow_texture, "particle": self.tex_ref()}
        if self.kind == "block":
            j["ambientocclusion"] = False
        if display:
            j["display"] = display
        if overrides:
            j["overrides"] = overrides
        if extra:
            j.update(extra)
        self.json(f"{self.mdir}/{mesh.name}.json", j)
        self.written.append((mesh.name, len(mesh.faces)))

    def write_texture(self, atlas_or_img, name=None):
        img = getattr(atlas_or_img, "img", atlas_or_img)
        img.save(f"{self.tdir}/{name or self.texture}.png")

    def json(self, path, obj):
        os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
        with open(path, "w") as fh:
            json.dump(obj, fh, indent="\t" if path.startswith(self.A) else 1, default=lambda o: o.tolist() if isinstance(o, np.ndarray) else str(o))

    def item_from_block(self, item_name, block_model, display=None):
        """models/item/<item_name>.json that shows a block model (the block's own display transforms apply unless `display` is given)"""
        j = {"parent": self.ref(block_model)}
        if display:
            j["display"] = display
        self.json(f"{self.A}/models/item/{item_name}.json", j)

    def blockstate(self, block_name, block_model):
        """single-variant blockstate. Only on request: blockstates are normally the mod author's"""
        self.json(f"{self.A}/blockstates/{block_name}.json", {"variants": {"": {"model": self.ref(block_model)}}})

    def table(self, name, obj):
        """animation / placement table at <out>/tables/<name>.json (not part of the game assets; your renderer reads the numbers)"""
        self.json(f"{self.out}/tables/{name}.json", obj)

    def readme(self, text):
        with open(f"{self.out}/README.md", "w") as fh:
            fh.write(text)

    def zip(self, path=None):
        path = path or self.out.rstrip("/") + ".zip"
        if os.path.exists(path):
            os.remove(path)
        with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
            for root, _, files in os.walk(self.out):
                for f in sorted(files):
                    full = os.path.join(root, f)
                    z.write(full, os.path.relpath(full, os.path.dirname(self.out.rstrip("/")) or "."))
        return path
