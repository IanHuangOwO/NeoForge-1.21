"""Java entity-style models (LayerDefinition / ModelPart): for parts that must turn in code (book covers, lids, limbs).

You describe parts and cubes once in Python. From that this module
  - lays the cubes out on the texture in vanilla's box-UV layout and paints them,
  - writes the Java class (LAYER, createLayer(), part fields, renderToBuffer; you supply the animation method bodies as Java text),
  - builds preview faces for any pose, and checks UV use and part names.
Units: model px (1/16 block), vanilla ModelPart conventions: cube origin + size, part pivot (PartPose.offset), rotations in radians, applied Z * Y * X.
The Java is NOT compiled here. Say so.
"""
import math
import os
import re
import numpy as np
from PIL import Image

FACES = ("east", "west", "down", "up", "north", "south")


class Cube:
    def __init__(self, tex, origin, size, paint, mirror=False):
        self.tex, self.origin, self.size, self.paint, self.mirror = tuple(tex), tuple(float(a) for a in origin), tuple(float(a) for a in size), paint, mirror

    def rects(self):
        """vanilla box layout: face -> (u, v, w, h) on the texture (floats; thin faces have ~0 size)"""
        (u, v), (w, h, d) = self.tex, self.size
        return {"down": (u + d, v, w, d), "up": (u + d + w, v, w, d), "west": (u, v + d, d, h), "north": (u + d, v + d, w, h),
                "east": (u + d + w, v + d, d, h), "south": (u + d + w + d, v + d, w, h)}


class Part:
    def __init__(self, name, parent=None, pivot=(0, 0, 0), rot=(0, 0, 0)):
        self.name, self.parent, self.pivot, self.rot, self.cubes = name, parent, tuple(float(a) for a in pivot), tuple(float(a) for a in rot), []

    def box(self, tex, origin, size, paint, mirror=False):
        """paint: painter f(u, v, w, h) for every face, or {face: painter, "*": painter}; faces east west down up north south"""
        self.cubes.append(Cube(tex, origin, size, paint, mirror))
        return self


class JavaModel:
    def __init__(self, class_name, package, layer_ns, layer_path, tex_w=64, tex_h=32):
        self.cls, self.pkg, self.ns, self.path, self.tw, self.th = class_name, package, layer_ns, layer_path, tex_w, tex_h
        self.parts, self.patches = {}, []

    def patch(self, u, v, w, h, painter):
        """paint a plain rectangle of the sheet. Use it under cubes thinner than 1 px (bands, clasps): their faces get no texels of their own and sample here"""
        self.patches.append((u, v, w, h, painter))

    def part(self, name, parent=None, pivot=(0, 0, 0), rot=(0, 0, 0)):
        assert name not in self.parts and (parent is None or parent in self.parts), f"part {name}: duplicate or unknown parent"
        self.parts[name] = Part(name, parent, pivot, rot)
        return self.parts[name]

    # ---------------------------------------------------------------- texture
    def paint(self, variant=None):
        """one texture image. Painters may take a 5th argument `variant` (for tiers that share the layout)"""
        img = Image.new("RGBA", (self.tw, self.th), (0, 0, 0, 0))
        px = img.load()
        for u, v, w, h, f in self.patches:
            for j in range(h):
                for i in range(w):
                    col = f(i, j, w, h, variant) if f.__code__.co_argcount >= 5 else f(i, j, w, h)
                    if col is not None:
                        px[u + i, v + j] = tuple(col[:3]) + (255,)
        for p in self.parts.values():
            for c in p.cubes:
                for face, (u, v, w, h) in c.rects().items():
                    w, h = round(w), round(h)
                    if w < 1 or h < 1:
                        continue
                    f = c.paint.get(face, c.paint.get("*")) if isinstance(c.paint, dict) else c.paint
                    if f is None:
                        continue
                    for j in range(h):
                        for i in range(w):
                            col = f(i, j, w, h, variant) if f.__code__.co_argcount >= 5 else f(i, j, w, h)
                            if col is not None and 0 <= round(u) + i < self.tw and 0 <= round(v) + j < self.th:
                                px[round(u) + i, round(v) + j] = tuple(col[:3]) + (255,)
        return img

    def uv_report(self):
        """(rects outside the sheet, overlapping rect pairs between different cubes). Shared rects are fine only when meant (vanilla's two flip pages)"""
        rs = []
        for p in self.parts.values():
            for k, c in enumerate(p.cubes):
                for face, (u, v, w, h) in c.rects().items():
                    if round(w) >= 1 and round(h) >= 1:
                        rs.append((f"{p.name}[{k}].{face}", round(u), round(v), round(w), round(h), (p.name, k)))
        out = [r[0] for r in rs if r[1] < 0 or r[2] < 0 or r[1] + r[3] > self.tw or r[2] + r[4] > self.th]
        ov = [(a[0], b[0]) for i, a in enumerate(rs) for b in rs[i + 1:] if a[5] != b[5] and a[1] < b[1] + b[3] and b[1] < a[1] + a[3] and a[2] < b[2] + b[4] and b[2] < a[2] + a[4]]
        return out, ov

    # ---------------------------------------------------------------- preview
    def overlaps(self, tex, pose=None, skip=()):
        """coplanar same-facing overlapping faces in a pose (z-fighting), leaving out the parts in `skip` (parts that share a plane on purpose)"""
        from .check import overlaps as _ov
        keep = dict(self.parts)
        for n in skip:
            self.parts.pop(n)
        fs = [("m_0", v, uv) for v, uv, _, _ in self.faces(tex, pose)]
        self.parts.clear()
        self.parts.update(keep)
        return _ov(fs)

    def faces(self, tex, pose=None, glow=False):
        """renderer faces in model px for a pose: {part: {"rot": (x, y, z), "pivot": (x, y, z)}} overrides (what setupAnim would set)"""
        pose = pose or {}
        T = np.array(tex.convert("RGBA")) if isinstance(tex, Image.Image) else tex

        def rmat(r):
            cx, sx, cy, sy, cz, sz = math.cos(r[0]), math.sin(r[0]), math.cos(r[1]), math.sin(r[1]), math.cos(r[2]), math.sin(r[2])
            Rx = np.array(((1, 0, 0), (0, cx, -sx), (0, sx, cx)))
            Ry = np.array(((cy, 0, sy), (0, 1, 0), (-sy, 0, cy)))
            Rz = np.array(((cz, -sz, 0), (sz, cz, 0), (0, 0, 1)))
            return Rz @ Ry @ Rx

        def world(name):
            p = self.parts[name]
            o = pose.get(name, {})
            R, t = rmat(o.get("rot", p.rot)), np.array(o.get("pivot", p.pivot), float)
            if p.parent:
                Rp, tp = world(p.parent)
                return Rp @ R, tp + Rp @ t
            return R, t
        out = []
        for p in self.parts.values():
            R, t = world(p.name)
            for c in p.cubes:
                (x, y, z), (w, h, d) = c.origin, c.size
                x1, y1, z1 = x + w, y + h, z + d
                quads = {"north": [(x1, y, z), (x, y, z), (x, y1, z), (x1, y1, z)], "south": [(x, y, z1), (x1, y, z1), (x1, y1, z1), (x, y1, z1)],
                         "west": [(x, y, z), (x, y, z1), (x, y1, z1), (x, y1, z)], "east": [(x1, y, z1), (x1, y, z), (x1, y1, z), (x1, y1, z1)],
                         "down": [(x1, y, z1), (x, y, z1), (x, y, z), (x1, y, z)], "up": [(x1, y1, z), (x, y1, z), (x, y1, z1), (x1, y1, z1)]}
                for face, (u, v, fw, fh) in c.rects().items():
                    if round(fw) < 1 or round(fh) < 1:
                        continue
                    q = quads[face]
                    uv = [(u + fw, v), (u, v), (u, v + fh), (u + fw, v + fh)]
                    if c.mirror:
                        uv = [uv[1], uv[0], uv[3], uv[2]]
                    out.append((np.array([t + R @ np.array(a) for a in q]), np.array(uv, float), T, glow))
        return out

    # ---------------------------------------------------------------- Java
    def java(self, anim_methods, imports=(), javadoc=""):
        """the class source. anim_methods = Java text of the animation methods (setupAnim etc.); they use the part fields (camelCase of the part names)"""
        def camel(n):
            s = re.sub(r"_(\w)", lambda m: m.group(1).upper(), n)
            return s

        def f(x):
            return (("%.4f" % x).rstrip("0").rstrip(".") or "0") + "F"
        L = [f"package {self.pkg};", "", "import com.mojang.blaze3d.vertex.PoseStack;", "import com.mojang.blaze3d.vertex.VertexConsumer;", "import net.minecraft.client.model.Model;",
             "import net.minecraft.client.model.geom.ModelLayerLocation;", "import net.minecraft.client.model.geom.ModelPart;", "import net.minecraft.client.model.geom.PartPose;",
             "import net.minecraft.client.model.geom.builders.CubeListBuilder;", "import net.minecraft.client.model.geom.builders.LayerDefinition;",
             "import net.minecraft.client.model.geom.builders.MeshDefinition;", "import net.minecraft.client.model.geom.builders.PartDefinition;",
             "import net.minecraft.client.renderer.RenderType;", "import net.minecraft.resources.ResourceLocation;", "import net.minecraft.util.Mth;"] + [f"import {i};" for i in imports]
        L += ["", f"/** {javadoc or self.cls} Generated: edit the generator, not this file. Units: model px (1/16 block). */", f"public class {self.cls} extends Model {{",
              f'    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("{self.ns}", "{self.path}"), "main");', ""]
        L += ["    private final ModelPart root;"] + [f"    private final ModelPart {camel(n)};" for n in self.parts] + [""]
        L += [f"    public {self.cls}(ModelPart root) {{", "        super(RenderType::entitySolid);", "        this.root = root;"]
        for n, p in self.parts.items():
            src = "root" if p.parent is None else f"this.{camel(p.parent)}"
            L.append(f'        this.{camel(n)} = {src}.getChild("{n}");')
        L += ["    }", "", "    public static LayerDefinition createLayer() {", "        MeshDefinition mesh = new MeshDefinition();", "        PartDefinition root = mesh.getRoot();"]
        for n, p in self.parts.items():
            cb = "CubeListBuilder.create()"
            for c in p.cubes:
                cb += (".mirror()" if c.mirror else "") + f".texOffs({c.tex[0]}, {c.tex[1]}).addBox({', '.join(f(a) for a in c.origin + c.size)})" + (".mirror(false)" if c.mirror else "")
            zr, zp = all(abs(a) < 1e-9 for a in p.rot), all(abs(a) < 1e-9 for a in p.pivot)
            pose = "PartPose.ZERO" if zr and zp else (f"PartPose.offset({', '.join(f(a) for a in p.pivot)})" if zr else (f"PartPose.rotation({', '.join(f(a) for a in p.rot)})" if zp
                                                      else f"PartPose.offsetAndRotation({', '.join(f(a) for a in p.pivot + p.rot)})"))
            par = "root" if p.parent is None else camel(p.parent) + "Def"
            L.append(f'        PartDefinition {camel(n)}Def = {par}.addOrReplaceChild("{n}", {cb}, {pose});')
        L += [f"        return LayerDefinition.create(mesh, {self.tw}, {self.th});", "    }", "", anim_methods.rstrip("\n"), "", "    @Override",
              "    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {",
              "        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);", "    }", "}", ""]
        return "\n".join(L)

    def check(self, report, java_src, required=()):
        out, ov = self.uv_report()
        report.expect(not out, f"{self.cls}: UV rects outside the {self.tw} x {self.th} sheet: {out[:4]}")
        if ov:
            report.info(f"  note: {len(ov)} UV rect pairs shared between cubes (fine only when meant): {ov[:3]}")
        for n in required:
            report.expect(n in self.parts, f"{self.cls}: required part {n} missing")
        report.expect(java_src.count("{") == java_src.count("}") and java_src.count("(") == java_src.count(")"), f"{self.cls}: unbalanced braces in the Java text")
        fields = {re.sub(r"_(\w)", lambda m: m.group(1).upper(), n) for n in self.parts} | {"root"}
        used = set(re.findall(r"this\.(\w+)\.(?:xRot|yRot|zRot|x|y|z|visible|render)\b", java_src))
        report.expect(used <= fields, f"{self.cls}: animation code uses unknown parts {sorted(used - fields)}")
        report.info(f"{self.cls}: {len(self.parts)} parts, {sum(len(p.cubes) for p in self.parts.values())} cubes, texture {self.tw} x {self.th}; Java text checked for names and braces only, NOT compiled")


def write(path, text):
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    with open(path, "w") as fh:
        fh.write(text)
