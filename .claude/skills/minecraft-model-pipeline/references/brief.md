# The brief: what a request must say, and what it can leave out

Use this to read a request, to ask for what is missing, and to tell the user what they need not write next time.

## Must be in the request (the skill cannot guess these)

| Item | Example |
|---|---|
| Mod id and the thing's id | `enchantmod`, block `scribing_table` |
| What it is, in one or two lines | a one-block writing desk, an enchanting table refitted for scribing |
| Hard geometry from the code | fits one block; top surface at y = 12 px; middle 10 x 10 px of the top flat and clear; edge decorations up to 14 px |
| Facing | none (same from every side), or which side is the front |
| Named details | brass quill rest, sunk inkwell, lapis cloth top, brass corner caps |
| What must not be modelled | no books: the renderer draws them |
| Glow | what glows, how strong (faint, strong), always or only while working |
| Motion, only for parts of this model | which parts move, pivot, what drives them |
| Reference images, if any | sketches, screenshots, models already in the mod |
| Anything that departs from the defaults below | exact file names or folders, a fixed sheet size, glow on a second sheet in the same OBJ, an item JSON, a blockstate |

A project style file (`style_<project>.md`) replaces the style paragraph. Without one, the request needs materials and mood in one line.

## Can be left out (defaults the skill applies)

- **OBJ and wrapper format.** One unit = one block, origin at the block corner, y up, `neoforge:obj`, `flip_v` true, `automatic_culling` false, `render_type` cutout, `ambientocclusion` false, `particle` = main sheet.
- **Texture rules.** Pixel art at 16 texels per block, no smooth gradients, alpha 0 or 255, glow only in glow colours.
- **Version.** Minecraft 1.21.1 with NeoForge.
- **Paths.** `models/block/<name>/...` and `textures/block/<name>/...` when the pack is made with `sub=<name>`.
- **Notes for the code.** The README always lists sizes, pivots, faces, tables and limits.
- **Checks and previews.** Always run and sent.

## Context that helps, but only its consequences matter

How the game uses the model (what floats above it, what the renderer draws on it, timings, tints) matters only through the space it needs: a clear zone, a height, a pivot. One line per consequence is enough. Example: "an open book lies in the middle of the top" becomes "keep the middle 10 x 10 px flat and clear".

## Always asked anyway

Even a complete request gets one round of detail questions, a request for reference images, and a concept image with 2 to 4 options before anything is built. A reference image attached to the request, and a line saying which details are free to choose, make that round short.

## Outside this skill

- **Renderers, block entities, menus, registration** other than the model layer snippet.
- **Blockstates** (a single-variant one can be written on request).

Java entity-style models (`LayerDefinition` classes with their textures) are inside the skill; see `java_models.md`. Their Java is not compiled here.

## Minimal request, as a template

```
Mod <modid>, <block|item|multiblock|gui> <id>: <what it is in one or two lines>.
Size and limits: <fits one block | footprint and height | slot or sheet size>; <hard numbers from the code>.
Facing: <none | front = ...>.  Details: <named details>.  Do not model: <...>.
Glow: <what, how strong, when>.  Moving parts: <none | part, pivot, driver>.
Style: <style file | materials and mood>.  Budget: <faces>.
Different from defaults: <file names, sheet size, two-sheet glow, item JSON, blockstate, ...>.
```
