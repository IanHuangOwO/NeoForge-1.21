# Enchant Template

Item `enchant_template`: carries a rune blueprint; drawn at the scribing table.

Part of the design notes. Read [`DESIGN.md`](../../DESIGN.md) first for direction, naming, tiers and style.
Its forecast tooltip follows the model in [`enchanting.md`](../systems/enchanting.md).

## Template renaming (built 2026-11-15, not yet tried in game)

The author dropped the template tiers (reverted: one `enchant_template` item, whole grid, no level cap). The scribing table has a name box on the parchment above the grid (dark wood with a copper rim, light text; grid cells are 12 px, 2026-11-15): typing sets the template's custom name (`RenameTemplatePayload`, sent on every change, 32 characters at most, empty removes it). A handbook store for templates (a saved list, then a chest with search and slots growing in steps of nine) was tried and dropped by the author on 2026-11-15; do not rebuild it unless asked.
