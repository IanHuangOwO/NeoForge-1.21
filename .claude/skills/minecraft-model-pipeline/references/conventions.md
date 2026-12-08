# Conventions

## Units and coordinates

- **Units.** The generator works in px. One block is `UNIT` px: 16 for block models, 32 for detailed items. `Pack` divides by `UNIT` when it writes the OBJ, so one OBJ unit is one block.
- **Origin.** The minimum corner of the block the model belongs to. A block's centre is (8, 8, 8) at 16 px per block.
- **Axes.** Minecraft's: +Y up, +X east, +Z south. Right-handed.
- **Multiblocks.** Every part is written in the core block's coordinates, even parts that sit far away, such as a pillar 6 blocks off. Then all parts share one origin, and the renderer translates once.
- **Repeated parts.** For four identical pillars, write the model once for one corner. Say in the README how to rotate it about the core's vertical line for the other three. For anything that repeats with a different transform, give a table.

## Pack layout

```
<name>_pack/
  assets/<ns>/models/<block|item>/<sub>/<model>.obj
  assets/<ns>/models/<block|item>/<sub>/<model>.json      NeoForge wrapper
  assets/<ns>/models/<block|item>/<sub>/<name>.mtl        shared by the folder
  assets/<ns>/textures/<block|item>/<sub>/<texture>.png   one atlas per pack
  tables/*.json                                           numbers for the user's renderer (not a game asset)
  README.md
```

2D packs (from `tex2d.Pack2D`) use the vanilla folders instead:

- `textures/block/`, `textures/item/`, `textures/gui/container/`, `textures/particle/`
- `models/block/<name>.json` with parent `cube_all`
- `models/item/<name>.json` with parent `item/generated`
- `particles/<name>.json`

## OBJ wrapper JSON

```json
{"parent": "minecraft:block/block", "loader": "neoforge:obj", "flip_v": true, "automatic_culling": false,
 "model": "<ns>:models/block/<model>.obj", "render_type": "minecraft:cutout", "ambientocclusion": false,
 "textures": {"0": "<ns>:block/<texture>", "particle": "<ns>:block/<texture>"}}
```

- **flip_v.** `Pack` writes `vt = (u / size, 1 - v / size)` from the atlas pixel (u, v) and sets `flip_v: true`. If textures show upside down in game, this pair is the first thing to look at.
- **automatic_culling false.** Models are open frames and cutouts, so both sides of a face must draw. The check and the renderer treat every face as two-sided.
- **render_type cutout.** Alpha is 0 or 255 only; the checks enforce it. Use `minecraft:translucent` only for real glass, and say that sorting can show artefacts.
- **ambientocclusion false.** Thin parts and floating parts darken badly with vanilla AO.
- **Item that shows a block model.** `Pack.item_from_block(item, block_model, display)` writes `models/item/<item>.json` with the block model as parent; `pack.BLOCK_DISPLAY` holds vanilla's block transforms when the request wants them stated.
- **Blockstate.** Only on request: `Pack.blockstate(block, block_model)` writes a single-variant file.
- **OBJ header.** `write_model(mesh, header="# ...")` sets the first comment line when the request fixes it.
- **Item models** take a `display` block. `pack.display_for(r_blocks)` scales a model that reaches `r_blocks` from the block centre into the GUI slot, hand and ground. Stage variants use `overrides` with a predicate the mod registers.

## Materials and glow

The shared `.mtl` has two materials, both reading texture slot `#0`:

```
newmtl m_0
map_Kd #0

newmtl m_1
Ka 1 1 1
map_Kd #0
```

- **What glows.** Glow parts are separate `<model>_glow` models made only of `m_1` faces painted only in the palette's glow colours. The user's renderer draws them full bright (light 15728880) when the glow is on, or every frame for always-on glow.
- **Ka 1 1 1.** `m_1` sets the ambient colour to 1 1 1. NeoForge's OBJ loader has an `emissive_ambient` option meant to treat such materials as emissive. This pipeline has not verified that in game; separate glow models drawn full bright are the method that does not depend on it.
- **Two-sheet mode.** Some renderers want one OBJ and a second, glow-only sheet. `Mesh(name, atlas, glow_atlas=AG)` paints `m_1` faces on `AG`; `Pack(..., glow_texture="<name>_glow")` writes `m_1` with `map_Kd #1` and the JSON with textures `0`, `1` and `particle`. The checker reads each material from its own sheet. Check the glow sheet with `check_texture(path, R, only=palette.glow)`: transparent except glow colours. `make_gear` does not support this mode (its glow goes to the main sheet).
- **Decals.** A glow face that lies on a surface is a copy lifted 0.04 to 0.06 px along the normal (`lib.decal`). It never shares the plane.
- **Colour rules.** Glow colours must not appear on normal faces, and glow faces must not sample other colours. The checker samples every face's texels and enforces both. That keeps glow and base cleanly separable, and it is why `Palette.assert_no_glow()` exists.

## Limits

- **JSON element models** are limited to -16..32 px on every axis. OBJ models have no such limit, but a model larger than its block needs a block entity renderer with a render bounding box that covers the whole model. Otherwise it disappears when the block leaves the screen.
- **The space the model may use** is a brief item (block, footprint, structure size). Check it with `check.bounds` or `radial_range`, and report any overshoot in px and blocks.
- **Face budget.** Count what is drawn per frame, normal and glow separately. Unplaced gear models and baked stand-ins are not drawn together with their table copies; count only what the renderer draws.

## Names

- Models: `<name>`, `<name>_glow`, `<name>_<part>`, `<name>_<part>_glow`. Layers or stages get numbers: `<name>_layer_01`.
- Angles in tables: short names that say who drives them, for example `pylonAngle`, `ringAngle`, `sphereAngle`. One angle per speed group, so the user tunes one number per group.
- Keep names stable across iterations. Every rename goes in the reply.

## Versions

Written for Minecraft 1.21.1 with NeoForge. In 1.21.4 and later, items also need an item definition in `assets/<ns>/items/<name>.json`. The pipeline does not write it; ask for the target version and add it if needed.

## Facing blocks (EnchantMod, 2026-12-08)

- Model facing north: the front is the -z side, where the player stands. The blockstate turns it: `facing=north` none, `east` `y` 90, `south` `y` 180, `west` `y` 270 (clockwise seen from above).
- Report every point the renderer needs (where it draws items, the clear area) in px facing north; the renderer turns them with the table.
- An n-sided opening of width d across the flats needs radius `d / 2 / cos(pi / n)`.

