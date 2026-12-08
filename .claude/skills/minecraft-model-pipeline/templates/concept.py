"""TEMPLATE concept sheet: quick flat-colour blockouts of 2-4 options, rendered side by side with a label on every panel.
Nothing is written to the pack. Show the sheet, ask which option, then build the real model. Copy as concept_<name>.py next to `mdl`."""
from mdl.lib import Atlas, Mesh, Palette, Y, abox, prism, ring, gem, metal
from mdl import render as RD

P = Palette.preset("arcane_clockwork")
AT = Atlas(64)                                    # flat colours only: a small atlas is enough


def option_a():                                   # A: tall column with a floating gem
    m = Mesh("a", AT)
    abox(m, 3, 13, 0, 3, 3, 13, metal(P["basalt"]))
    prism(m, (8, 3, 8), Y, 2.5, 8, 0, 9, ("", P["brass"][1]), top=("", P["brass"][2]))
    gem(m, (8, 16, 8), 2, 3, cols=P["indigo"][::-1])
    return m


def option_b():                                   # B: low drum with a ring
    m = Mesh("b", AT)
    prism(m, (8, 0, 8), Y, 6, 12, 0, 5, ("", P["copper"][1]), top=("", P["copper"][2]))
    ring(m, (8, 0, 8), Y, 6.5, 7.5, 7, 8, 16, ("", P["brass"][2]), ("", P["brass"][0]), ("", P["brass"][1]), ("", P["brass"][0]))
    return m


OPTIONS = [("A  column + floating gem", option_a()), ("B  drum + ring", option_b())]
views = [dict(faces=RD.faces_of(m) + RD.floor((8, 8), 24, 0), label=lab, centre=(8, 9, 8), scale=12) for lab, m in OPTIONS]
RD.sheet(views, cols=len(views), size=480, path="concept.png")
print("concept.png written:", ", ".join(l for l, _ in OPTIONS))
