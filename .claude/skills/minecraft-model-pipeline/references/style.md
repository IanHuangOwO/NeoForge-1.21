# Style

A project keeps its look in a `style_<project>.md` file next to its scripts. Make one with the user on the first model, then read it before every later model. It holds:

- palette ramps
- glow colours
- materials and what each part is made of
- light direction
- texture density
- shape language
- what the user liked and disliked

## Palette

`Palette` maps a material name to a ramp: dark, mid, light (three colours; more are fine).

- **Glow colours** are separate, and no ramp may use them: `assert_no_glow()` enforces it.
- **Few ramps.** Three to eight ramps keep a model readable. A hero model can add one accent ramp.
- **Presets.** `Palette.preset("neutral")` is a plain start. `Palette.preset("arcane_clockwork")` is the fantasy brass, copper and wood set with indigo glow that this pipeline was built on. Override single ramps with keyword arguments.

## Light and shading

- **Painted light** comes from the top-left in 2D and from above and +x / +z in 3D. In `lib.metal(ramp)`, the top is light, the bottom and -x / -z are dark, and the rest is mid.
- **No baked shadows** in 3D textures beyond these edge tones. The game shades faces itself.
- **Large faces get structure:** seams, rivets, grain, carved marks. They don't get noise alone.

## Density

- **Block models:** 16 px per block, so painted texels match vanilla blocks.
- **Detailed items and centrepieces:** 32 px per block (`UNIT = 32`). Say so to the user, because the texel size then differs from the blocks around it.
- **Size reference.** A 1 px rib at 16 px per block is the thinnest part that still reads in game.

## Materials as painters

| Look | Painter |
|---|---|
| metal plate | `bevel(ramp)`, or `metal(ramp)` as a box spec |
| stone, basalt | `speckle(ramp, seed)` |
| wood | `grain(ramp, along, seed)` |
| carved runes, sigils, marks | `glyph(rows, colour)` on the base, plus a matching glow decal |
| channels of light | `stripes(GI, GI2)` on glow faces only |

## Shape language: how to brief and judge

Agree on these words with the user and record them:

- **Chunky or fine:** minimum part thickness.
- **Symmetry:** mirrored, radial, or broken on purpose.
- **Silhouette:** what the model must read as from 10 blocks away.
- **Density gradient:** for example many small parts inside and few large ones outside.
- **Breakage:** how worn, broken or open the outer parts are, where, and how much. `n3` noise gives patches, not single holes.

## Feedback the user gave on earlier work

Record lines like these in the style file, so later models start where the last one ended:

- "too blocky": more segments on round parts, bevels.
- "toy-like" or "low poly": higher texture density, painted detail, more layered parts.
- "bird nest mess": fewer, thicker, sparser parts outside.
- "plain": add one focal detail (a crystal, a dial, carved marks), not general noise.
