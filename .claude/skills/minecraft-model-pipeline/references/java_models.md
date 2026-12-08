# Java entity-style models (`mdl/javamodel.py`)

Use a Java model when parts must turn in code with their own pivots: book covers and pages, lids, levers, limbs. Use OBJ for everything still or turning as a whole.

## What gets delivered

- `<Class>.java`: `LAYER`, `createLayer()`, one `ModelPart` field per part, the animation methods, `renderToBuffer`.
- Textures in `textures/entity/<name>/`, one per tier or variant, all on the same UV layout.
- A registration snippet for `EntityRenderersEvent.RegisterLayerDefinitions`.
- The README with part sizes, pivots, the UV map (every cube's face rectangles), and how to pick a texture.

**The Java is not compiled here.** The script checks part names, braces and UV use only. Say so in every delivery.

## Conventions (vanilla `ModelPart`)

- **Units.** Model px, 1/16 block. A cube is `origin` (min corner) + `size`; a part has a `pivot` (`PartPose.offset`) and a rotation in radians, applied Z * Y * X.
- **Y points down** in entity model space. Renderers flip it. The face called `down` is at min y, which is the visual top after the flip. The preview flips y so it shows the model upright.
- **Box UV layout** for a cube of size (w, h, d) at `texOffs(u, v)`: top row `down` at (u + d, v) and `up` at (u + d + w, v), each w x d; second row at v + d, height h: `west` (d wide), `north` (w), `east` (d), `south` (w). Faces thinner than 1 px get no texels (vanilla's 0.005 px covers).
- **Drop-in replacements.** When a model replaces a vanilla one (for example `BookModel`), copy the vanilla origin, pivots, part poses and `setupAnim` signature exactly, so the existing translate, rotate and scale code still fits. State which vanilla numbers were copied and from where (memory or source), and that they need a look against the real class.

## Workflow notes

- **One description, three outputs.** Parts and cubes are written once in Python; texture layout, Java text and preview all come from it.
- **Animation is written twice.** The Java method bodies are text you write; the preview needs the same pose as a Python function. Keep them side by side in the generator and change both together.
- **Tiers.** Painters may take a fifth argument `variant`; `M.paint(variant)` then gives one texture per tier on the same layout.
- **Tinting.** When code tints the whole model (a glow colour over it), keep textures light and low in saturation, and say which areas stay plain (for example a page a quill writes on).
- **Parts only some tiers have** (a clasp, spine bands): build them as their own parts and add a `setTier(int)` method that sets `visible`. Hide the same parts in the preview.
- **Thin decoration cubes** (under 1 px in a direction) get no texels for their thin faces. Give them a `texOffs` on a plain patch painted with `M.patch(u, v, w, h, painter)`.
- **Z-fighting.** Run `M.overlaps(tex, pose, skip)` at the rest pose and an open pose. Vanilla's book has the spine and the pages' inner edge in one plane when closed; a copy inherits that. Shift the added or copied cube by 0.005 px and say so, or skip parts that share a plane on purpose (two flip pages lying together).
- **Shared UV rects** between cubes are reported as a note. They are right only when meant (vanilla's two flip pages share one).

## Checks

- UV rects inside the sheet; shared rects listed.
- Required part names exist (the names the request fixed).
- Animation text refers only to existing part fields; braces balance.
- Preview sheet: rest pose, each end of every animation value, and the texture enlarged with the layout visible.
