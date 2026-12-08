# 2D textures

All 2D art is painted by code on a `tex2d.Canvas`.

- **Alpha:** 0 or 255 only.
- **Light:** from the top-left.
- **Colours:** from the project palette.
- **Painters:** the same `f(u, v, w, h)` as in 3D, so a material can be shared between a model and a block texture.

`Pack2D` writes the files in vanilla folders. `check_2d` checks them, and `preview_2d` draws one sheet: block textures tiled 3 x 3, icons enlarged, GUIs with slot outlines.

## Block textures

- **Size.** 16 x 16 by default. 32 x 32 only when the whole project uses it.
- **Tiling.** The texture must tile. Use `noise_fill(ramp, seed)`, which tiles every 16 px, and look at the 3 x 3 tile in the preview. `check_2d` prints a note when the edges differ much more than the inside.
- **Structure.** Seams, rivets, grain and carvings give a surface its character. Keep detail at 1 px; avoid single stray pixels of extreme colour.
- **Sides.** Directional blocks need `_side`, `_top`, `_front` textures. Write a block model JSON for each layout the mod needs, or leave models to the user.
- **Animation.** Pass `frames=[...]` and `frametime`. `Pack2D` stacks the frames vertically and writes `.png.mcmeta` with `{"animation": {"frametime": n}}`.
- **Glow.** Glow colours are for emissive use only. A plain block texture should not contain them; `check_2d` flags it unless the kind is allowed.

## Item icons

- **Size and placement.** 16 x 16, the shape centred, about 1 px of margin.
- **Volume.** `shade_edges(light, dark)` lights the top-left edge pixels and darkens the bottom-right ones. Then `outline(colour)` draws the dark outline on the transparent pixels around the shape, the same as vanilla icons.
- **Glints** are a lighter tone of the base colour, 1 to 3 pixels, never a glow colour.
- **Model.** `Pack2D.item_icon` writes the `item/generated` model JSON.

## GUI screens

- **Sheet.** The background is a 256 x 256 texture in `textures/gui/container/<name>.png`. The panel uses the top-left `image_width x image_height` (176 x 166 is the vanilla chest size).
- **Slots.** `Gui.slot(x, y)` takes the same x, y as Java's `Slot(x, y)`: the first pixel of the 16 x 16 item area. Normal slot frames are 18 x 18 starting at (x - 1, y - 1). Use `size=26` for a big output slot.
- **Slot shading.** Shade on the top and left, light on the bottom and right: a sunken slot, as in vanilla.
- **Player inventory.** `player_inventory(8, 84)` draws the 3 x 9 inventory and the hotbar 58 px below its first row (vanilla spacing). Move it down when the machine part is taller, and give the new y in the layout.
- **Sprites.** Progress fills, hover states and buttons go in the free sheet area right of the panel via `Gui.sprite`. Their (u, v, w, h) are recorded. Draw the empty state on the panel itself.
- **Marks.** Positions where Java draws text or progress are recorded with `Gui.mark` (title, inventory label, progress bar). They are not painted.
- **Layout file.** `tables/gui_<name>.json` holds slots, sprites and marks. The user's screen and menu classes copy these numbers; the README lists them too.
- **Slot positions** must come from the user's menu class when it exists. When they are guessed, say so in the README and in the reply.
- **Sprite atlas.** Minecraft 1.20.2 and later can also draw widgets from the GUI sprite atlas (`textures/gui/sprites/...`). This pipeline keeps sprites in the screen's own sheet unless the user asks otherwise.

## Particles

- **Size.** 8 x 8 by default (16 x 16 for large ones). One PNG per frame in `textures/particle/<name>_<i>.png`.
- **Definition.** `particles/<name>.json` lists the frames: `{"textures": ["<ns>:<name>_0", ...]}`. The particle type itself is registered in Java.
- **Glow.** Particles may use glow colours. Most magic particles are drawn full bright by their particle class anyway.

## Checks (`check_2d`)

- Alpha is 0 or 255 only.
- Block and item textures are the expected width; animated ones are a whole number of frames tall and have a `.mcmeta`.
- Glow colours appear only in the allowed kinds.
- GUI slots stay inside the panel and do not overlap (big slots counted at their real frame size), and sprites stay on the sheet and off the panel.
- Every particle JSON names textures that exist.
