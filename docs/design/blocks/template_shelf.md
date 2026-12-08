# Template Shelf

Block `template_shelf`: stores six enchant templates.

Part of the design notes. Read [`DESIGN.md`](../../DESIGN.md) first for direction, naming, tiers and style.

## Template shelf, printing press and enchant cubes (built 2026-11-15, not yet tried in game)

Author's design, answers on 2026-11-15: **Template shelf** (`press/TemplateShelfBlock`): six templates stacked in a column, slot 0 at the top (changed from side by side by the author, 2026-11-16); click the strip of the front face at the height you point at; pointing at a full strip shows that template's tooltip beside the crosshair (the block entity syncs its contents to clients). Art (Fable pack, 2026-11-16): dark wood frame with brass runners, six flat gold-copper cards 13 x 1.9 x 12 px at the click heights, one 64x64 sheet; the template item is a gold-copper plate (`textures/item/scribing/enchant_template.png`); the shelf block is `noOcclusion()` because its front is open to put one in or take it out (chiseled bookshelf style); the block state `slot_0` to `slot_5` shows which are full (multipart model, placeholder look).
