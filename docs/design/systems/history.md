# Superseded designs

Earlier plans, kept for reference.

Part of the design notes. Read [`DESIGN.md`](../../DESIGN.md) first for direction, naming, tiers and style.

## First enchant: Efficiency I to V (SUPERSEDED by the rune and core model below, 2026-11-13)

Efficiency is the first family to build. Each level is one character, and each character's tier equals its level.

| Character | Tier | Enchantment | Needs connected |
|-----------|------|-------------|-----------------|
| Efficiency I | 0 | Efficiency I | nothing |
| Efficiency II | 1 | Efficiency II | I |
| Efficiency III | 2 | Efficiency III | II and I |
| Efficiency IV | 3 | Efficiency IV | III and II |
| Efficiency V | 4 | Efficiency V | IV and III |

Each level connects to the two levels below it. One character of each level is enough, and the lower ones are shared: II feeds III, IV and V's chain, so a complete Efficiency V network is five characters and seven lines.

Failure behaviour: the item gets the highest level whose supporters are all still connected. If a line breaks, the effect drops down the chain (for example V loses the line to III and the result falls to IV). If the base character I fails, nothing activates. The altar animation floods from I upward and stops where a link is broken.

Known weakness: this layout is a flat strip with no crossings, so it does not use layers. Layers matter once enchants mix (a second family, or a booster character connected to several), which is for the next step.

## Altar, first version (built 2026-11-15, not yet tried in game; superseded by "Altar redesign" below)

`pedestal/PedestalBlock` and `pedestal/PedestalBlockEntity`: one block with two slots, the item to enchant and an enchant template (one of each). Right click with a template or any other item puts it on; an empty hand takes the template back, then the item; a quill (tag `enchantmod:quills`) starts the enchanting. Each enchant the template's forecast makes is rolled once (`EnchantForecast.roll`, same chances as the tooltip); an enchant the item cannot take, or that clashes with one it has, is skipped; a success upgrades to that level (never lowers a higher one). The result shows on the action bar. The template is kept and the quill is not worn, so both are `shortcut:` choices to revisit with the multiblock, the failure events and the animation described above. `pedestal/client/PedestalRenderer` shows the item turning and the template floating over it. Placeholder art (vanilla enchanting table model, cut copper texture) and a placeholder recipe.

## Spinning wheel, first step: blocks and forming (built 2026-11-17; REMOVED 2026-12-06, see "The sphere is the altar's frame")

Author's concept (2026-11-17): a new multiblock for the altar, a giant spinning wheel. The enchant cube goes in the wheel core; a pedestal stands in front of the wheel, 2 blocks away. Once activated the wheel spins up; at enough speed it pulls the enchanting power of the enchanted books in nearby chiseled bookshelves and spins it into the item on the pedestal, following the cube's patterns. The first version is a plain upright 9 x 9 x 1 structure that forms into one 3D model.

Built so far (package `multiblock/wheel/`; the pedestal of the first version was folded into the altar):
- **Wheel core** (`wheel_core`, `WheelCoreBlock`): faces the player who placed it. Holds nothing since the altar redesign (see below).
- **Wheel body** (`wheel_body`, `WheelBodyBlock`, display name Spinning Wheel Frame): 24 of them form an upright ring 7 across round the core (corners cut) plus straight beams from the ring to the core (author, 2026-11-17, grown from 5 across to fit Fable's 7-wide model), in the plane at right angles to the core's facing; the core is 3 blocks above the bottom row (`WheelLayout.PATTERN`, pure and tested; author, 2026-11-17, after trying 3 x 3 and 5 x 5, replacing the 9-wide ring below, which is kept for a later tier, likely the tier 3 altar). Front view, `#` frame, `C` core, `B` smooth basalt:

```
...###...
..#.#.#..
.#..#..#.
B###C###B
B#..#..#B
B.#.#.#.B
B..###..B
```

**Tier 3 candidate (author, 2026-11-17, not built):** a ring 9 across with 8 beams (44 frames) and two 5-block smooth basalt pillars, 11 wide, the shape the art was drawn for:

```
...###...
.##.#.##.
.##.#.##.
#..###..#
####C####
#..###..#
.##.#.##.
.##.#.##.
...###...
```

**Pillars** (author, 2026-11-17): a column of smooth basalt (`minecraft:smooth_basalt` only; corrected by the author the same day from plain basalt) standing on a gold block (the bottom block of each pillar, author 2026-11-17) on each side, one block out from the ring, from the bottom row up to the core's height (4 blocks each, 8 in all; 5 each on the 9-wide tier), so the structure is 9 wide. When the wheel forms, the smooth basalt is swapped for the invisible `wheel_pillar` block (`WheelPillarBlock`, state `base` for the gold bottom: no item, drops and pick-blocks what it was) so Fable's pillar model can be drawn there; when the wheel is released (core, frame or pillar broken) the pillar blocks turn back into smooth basalt and gold. Placing smooth basalt calls no code of ours, so an unformed core tries to form once a second (up to a second late); everything else forms or releases at once. Unforming clears the core first so the parts it changes find no owner and do not release it twice. 
- **Pedestal:** removed on 2026-11-17; the altar stands in its place (see "Altar redesign" below).
- **Forming:** a core forms when both pillars stand and all 24 frame positions hold body blocks that are not already formed (so two wheels cannot share blocks); placing the core or the last body block forms it, and breaking the core or any formed body releases the whole wheel. Block state `formed` on core and body.

Decisions by Claude (change freely): the core's facing is the front, and the altar's spot is on the bottom row (the ground), centred under the core, 4 blocks out on the front side (`WheelLayout.PEDESTAL_DISTANCE`: 2 at first, 3 with the altar redesign, 4 from 2026-11-17 by the author). The altar now stands on that spot (see "Altar redesign"). Superseded 2026-11-22: the altar links a wheel anywhere in its tier 0 area.

**Later idea (author, 2026-11-17, not designed yet):** upgraded altar tiers get a bigger wheel built as a circle (the blocks placed in a ring, not a square), with 8 support beams joining the rim to the core. The 9-wide ring with 8 beams above is the first such candidate (tier 3); the current wheel is the 7-wide one. The model is round (Create-style 16-gon).

**Art (Fable pack, 2026-11-17):** no stand; the wheel is one free part (`wheel_rotor.obj`: hub with the cube cradle, 8 spokes, a wooden gear ring, a 16-segment round rim with a different rune carved dark on each segment (third pack, 2026-11-17: the runes, rim groove and spoke channels glow only while the wheel is active, through the separate `wheel_rotor_glow.obj` drawn at full brightness), radius 3.97 blocks, 256x256 sheet `spinning_wheel.png`). It is authored facing north in the floating pose, axis through the core's centre; at rest it stands on its rim half a block lower and may land at any angle. Second pack (2026-11-17): the wheel floats a whole block, from lift -0.5 (resting) to +0.5 (spinning) about the authored pose, ending level with the pillar crystals. Planned animation (Fable's suggestion): rise 1 block, spin up, hold, spin down, stop, sink. **Pillar models:** `wheel_pillar.obj` (1 x 5.5 x 1 blocks: copper foundation, a smooth-basalt-style stone shaft with 20 carved runes, brass rings and a crystal on the face toward the wheel, so it stands half a block above the core row) drawn twice, the east one turned round; `wheel_pillar_glow.obj` is a glow layer to draw over it only while the wheel is active (copied in, not drawn yet). Beam points for later (full-size model frame; scale them with the wheel): crystal tips at (-4.0125, 1.0, 0.5) and (5.0125, 1.0, 0.5), hub centre floating at (0.5, 1.0, 0.5), all from the core's corner, north-facing. The cube sits in an 8 px socket just in front of the hub (0.5, 0.5, -0.25 from the core's corner, floating pose); the thread is to be drawn by code straight from the cube to the pedestal's eyelet at (0.5, -3.594, -1.181) (stale: given for the full-size model with the pedestal 2 out; recompute for the scaled wheel and the altar 3 out). The pedestal is Fable's one-block model (`pedestal.obj`, 64x64 `wheel_pedestal.png`, brass rest at 12 px, eyelet on its +Z side toward the wheel); the core's item model is `wheel_item.obj`. `wheel.mtl` is shared (`m_1` glows). Rendering: `WheelRenderer` draws Fable's 7-wide pack (`wheel_small_rotor`, `wheel_small_rotor_glow`, `wheel_small_pillar`, `wheel_small_pillar_glow`, sheet `spinning_wheel_small.png`; rebuilt at true pixel size, radius 2.97 blocks, pillars 4.5 blocks tall at 4 out, hub and socket unchanged) at true size (`SCALE` is 1; it rescales if the layout and model radius differ); the 9-wide models stay in the mod for the tier 3 candidate but are not drawn. Formed core and bodies use an empty block model and are `noOcclusion()`; `multiblock/wheel/client/WheelRenderer` draws the wheel (resting, or rising and spinning while its altar enchants), the altar's cube and both pillars, with a render box covering 11 x 9 round the core; the unformed core and frames use Fable's plain 16x16 textures (`wheel_frame.png` on all faces of a frame; `wheel_core_front`, `_side`, `_top` on the orientable core; 2026-11-17). Formed frames keep their full collision box, so the wheel's solid footprint is the ring and beams, not the model's exact shape.

Not built: the thread, bookshelf power draw. Activation, spinning and the enchanting are done through the altar (see "Altar redesign").

## Armillary sphere (glass sphere): tier 2 altar (built 2026-11-22, not yet tried in game; shape, tiers and linking superseded by "The sphere is the altar's frame", 2026-12-06)

Name (author, 2026-11-22): **Armillary Sphere**, core block **Armillary Core** (display names only; ids, classes and files stay `altar_*`). Called the glass sphere in older notes.

Author's design (2026-11-22): the parts of the final altar tier. A glass sphere covered in copper gears, with gears orbiting it as a ring (concept image ready for Fable). **Tier 2 = a formed spinning wheel and a formed glass sphere**, both linked by the altar's scan.
- **Shape** (`multiblock/altar/AltarLayout`, pure, tested): a core block (`altar_core`, Armillary Core) in the middle of a hollow shell of `minecraft:glass` at radius 4 (210 blocks) and three rings of `minecraft:waxed_copper_block` at radius 5, one in each axis plane (78 blocks; author 2026-11-22, shrunk from 5 and 6 the same day; the rings cross on the axes). A cell is on radius r when its distance from the core rounds to r. Strict blocks only (author): no stained or tinted glass, no other copper stage. The shell is closed face to face (diagonal gaps are normal for a block sphere). No facing. Fixed size.
- **Placement** (author): the wheel and the sphere can stand anywhere round the altar, any way round, as long as the wheel core is in the altar's tier 0 area (radius 8, rows -13 to +13) and the sphere core in its tier 1 area (radius 16, rows -15 to +15; author, 2026-11-22). The sphere is 11 across, so a core within 4 of the altar puts the altar inside it.
- **Forming:** like the wheel's pillars: an unformed core checks once a second (placing glass or copper calls no code of ours). When every cell holds the right block, they are swapped for the invisible `altar_part` block (state `ring`; no item, drops and pick-blocks what it was: glass or waxed copper, so formed glass drops without silk touch) and the core turns `formed`. Breaking the core or any part releases the sphere and turns the parts back into glass and copper.
- **Art (Fable pack, 2026-12-05, replacing the glass ball of 2026-11-22):** an open cage of nine great-circle brass ribs with bosses on the crossings, no glass, empty inside to 2.27 blocks from the centre; 32 meshing gears in 14 groups just inside the cage, in four sizes (xl new). Round it, seven outer cage layers (Fable pack of 2026-12-05 evening, replacing the three broken rings a, b, c): each has fewer great circles and wider ribs than the one inside it (6 circles of 2 px down to one broken ring of 6 px), with gaps here and there; brass, then copper, then dark tarnished metal; each keeps to its own radius (2.94 to 5.39 blocks), so they never touch, and all stay inside the 11-block box. Models `altar_shell`, `altar_layer_01` to `_07`, `altar_gear_xl/large/medium/small`, each with a `_glow` layer; one 256x256 sheet `spinning_altar.png`; gear placements in `assets/enchantmod/altar/gears.json` and layer axes and speeds in `assets/enchantmod/altar/layers.json` (resource packs can change them). The pack's baked `altar_shell_gears` model was left out (not needed with turning gears), and its blockstate (ours has `formed`). The multiblock is still built from glass and copper. Unformed core: `cube_column` with `altar_core_side`/`_top`; the item is Fable's `altar_core_item.obj`; the formed core is invisible.
- **Animation** (`multiblock/altar/client/AltarRenderer`, numbers from Fable's README; author 2026-11-22: always moving, each gear turns, clock tick): the shell turns about the vertical once a minute; every gear ticks one tooth a second with an eased snap (ratios 0.75 xl, 1 large, 1.5 medium, 2 small, the sign set per gear so meshing gears turn opposite ways); each outer layer turns about its own fixed axis, inner ones faster and neighbours in opposite senses (15 degrees a second on the first down to 5.4 on the last, Fable's `layers.json`). The core keeps one animation clock on the client (`AltarCoreBlockEntity`), advanced each tick at 0.5x at rest (author, 2026-11-22: half of Fable's speeds; so the shell turns once in two minutes and the gears tick a tooth every 2 s), up to 4x with the linked altar's spin speed (accumulated, so nothing jumps). Glow layers are drawn at full brightness while the altar enchants. Drawn with the block cutout shader and no back-face culling (own render type `altar_cutout_no_cull`) so the far ribs show through the cage; the entity no-cull type was tried first and shaded faces by normal, which made the sphere dark (2026-11-22). Lit by the brighter of the core's cell and the cell just above the top ring. About 7300 faces a frame, 8700 while glowing. The sphere follows the altar that linked it (the altar link now lives in `multiblock/GuidedCoreBlockEntity`, shared with the wheel) and only if that altar still links it back.
- Not built: the sphere showing the cube, glyph trails through the sphere (at tier 2 they still go shelf, wheel hub, altar), a recipe.

## Altar redesign: tier 0 altar and tier 1 spinning wheel (built 2026-11-17, not yet tried in game; the wheel and the altar's tiers are superseded by "The sphere is the altar's frame", 2026-12-06)

- **Tier 1** (author, 2026-11-17: the wheel altar is tier 1): a formed spinning wheel linked by the altar's scan. Since 2026-11-22 (author) the wheel can stand anywhere and face any way, as long as its core is in the altar's tier 0 area (see "Armillary sphere"); the fixed spot 4 blocks out in front (`PEDESTAL_DISTANCE`) is gone. The cube and the item stay in the altar; the cube is shown on the altar only (author, 2026-11-24: the mirror in the wheel's hub is gone), and the wheel rises (lift from resting to floating with the spin speed) and spins with the altar's timing; the pillar glow layer shows while it spins. Tier 1 also scans a larger cylinder for bookshelves (see "Altar enchant power").
- **The wheel core holds nothing** (author's choice): it has an empty block entity (`WheelCoreBlockEntity`) only so the wheel can be drawn; clicks on the core or the frames do nothing.
