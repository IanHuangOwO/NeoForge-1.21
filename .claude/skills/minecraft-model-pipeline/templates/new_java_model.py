"""TEMPLATE for a Java entity-style model (parts that turn in code): a small hinged box with a lid.
Writes <Class>.java, the texture(s), a registration snippet, checks, and a preview of two poses. Copy as gen_<name>_java.py next to `mdl`.
The pose functions below must say the same as the Java animation text: change both together."""
import math
from mdl.lib import Palette, bevel, speckle
from mdl.javamodel import JavaModel, write
from mdl.check import Report
from mdl import render as RD

NS, OUT = "examplemod", "example_java_pack"
P = Palette.preset("arcane_clockwork")
M = JavaModel("HingedBoxModel", "com.example.examplemod.client", NS, "hinged_box", 64, 32)
wood, brass = speckle(P["wood"], 2, 3), bevel(P["brass"])
M.part("base").box((0, 0), (-4, -4, -3), (8, 4, 6), wood)                                     # origin (min corner), size
M.part("lid", pivot=(0, -4, 3)).box((0, 10), (-4, -2, -6), (8, 2, 6), {"*": wood, "down": brass})   # hinge line at the back top edge
M.part("clasp", parent="lid").box((28, 0), (-1, -1, -7), (2, 2, 1), brass)

ANIM = '''    /** open: 0 = closed, 1 = fully open (lid turned back 100 degrees). */
    public void setupAnim(float open) {
        this.lid.xRot = -open * 1.7453F;
    }'''


def pose(open_):                                           # the same numbers as setupAnim
    return {"lid": {"rot": (-open_ * 1.7453, 0, 0)}}


src = M.java(ANIM, javadoc="Hinged box with a lid.")
write(f"{OUT}/java/{M.cls}.java", src)
write(f"{OUT}/java/registration_snippet.java", f'''// in a client-side mod-bus event subscriber
@SubscribeEvent
public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {{
    event.registerLayerDefinition({M.cls}.LAYER, {M.cls}::createLayer);
}}
''')
tex = M.paint()
tp = f"{OUT}/assets/{NS}/textures/entity/hinged_box/hinged_box.png"
write(tp, "")
tex.save(tp)
R = Report()
M.check(R, src, required=("base", "lid"))
flip = lambda fs: [(v * (1, -1, 1), uv, t, g) for v, uv, t, g in fs]       # model y points down: flip for an upright preview
v = dict(centre=(0, 4, 0), scale=28, yaw=-150)
RD.sheet([dict(faces=flip(M.faces(tex, pose(0.0))), label="closed", **v), dict(faces=flip(M.faces(tex, pose(1.0))), label="open = 1", **v)], cols=2, size=420, path="example_java_preview.png")
tex.resize((tex.width * 8, tex.height * 8), 0).save("example_java_texture_x8.png")
R.finish()
