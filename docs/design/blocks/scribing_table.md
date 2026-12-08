# Scribing Table

Block `scribing_table`: draws rune blueprints onto enchant templates.

Part of the design notes. Read [`DESIGN.md`](../../DESIGN.md) first for direction, naming, tiers and style.
The rune rules it checks are in [`enchanting.md`](../systems/enchanting.md).

## Scribing table UI, first version (built 2026-11-13, not yet tried in game)

What exists (package `scribing`):
- The table's left half holds a block entity with three slots: inkwell (tag `inkwells`), quill (tag `quills`) and an **enchant template** (new item `enchant_template`, paper look, stack of 1, creative tab only, no recipe yet). The right half forwards clicks. Contents drop when the table breaks.
- The layout is stored on the template item as the data component `enchantmod:blueprint` (runes plus lines), so it travels with the item.
- Screen: a 7 x 7 grid (shrunk from 15 x 11 to 9 x 9 and then 7 x 7 on 2026-11-15 at the author's request), a palette of all 24 Elder Futhark runes at the side (drawn as Unicode glyphs, no textures yet). Drag a rune from the palette onto the grid. Click a placed rune to start a line: it follows the cursor one cell at a time, orthogonal steps only, and stops at anything occupied; moving back over it retracts it. Click another rune next to the line's end to connect; right-click cancels. Right-click a rune erases it with all its lines; right-click a line cell erases that line (Claude's addition). A line cell is occupied, so nothing else can be placed on it, and lines can never cross on a sheet.
- Editing needs an inkwell, a quill and a template in the table. **Ink (author, 2026-11-13):** every grid cell drawn costs one durability of the inkwell: a core rune 9, a stabilizer 4, a boost rune 1, a line its length in cells. Erasing is free and gives nothing back (Claude's default). The inkwell never breaks: at 0 durability left nothing more can be drawn. The quill is not used up yet.
- Every edit is a packet; the server validates it with `BlueprintRules` (unit tested) before changing the item.

**Decided (author, 2026-11-13):** runes have a size on the grid. Core runes cover 3x3 cells, the stabilizers (Mannaz, Dagaz) 2x2, the boost rune (Uruz) 1x1. Runes may never touch, not even at a corner. Lines run along the outside of runes and start and end at a rune's edge, never over it. Lines are half a pixel thick and the colour of the rune glyphs. Hovering a rune shows its meaning and role.

Decisions made by Claude (change freely): grid size now 7 x 7 (was 9 x 9, 15 x 11, earlier 12 x 8; 3x3 runes need room; the 3D model's 12 x 8 inlay is now only decoration); a 2x2 rune is anchored at the top left of its middle; the first-version "Click another rune next to the line's end" now means next to any cell of that rune; one layer only; the palette shows all runes because "discovered runes" does not exist yet (`shortcut:` to replace when discovery is designed); parallel lines allowed; a template is not a vanilla paper.

Not built: layers, ink and quill use, the rune and core rules (core table, boost and stabilizer runes, break chances), the altar, discovery, saving templates to the research handbook.
