# Quills

Items `quill_tier0/1/2` and `quill_creative`.

Part of the design notes. Read [`DESIGN.md`](../../DESIGN.md) first for direction, naming, tiers and style.
Quill numbers are in `quills.json`: see [`balance.md`](../systems/balance.md).

## Quill on books

Author's design, 2026-11-16 (since 2026-11-22 any plain book tier, trimmed to its cap; see "Book tiers"): with a quill in the main hand and books in the other hand, a right click (in the air, or on a block that does not take the click) spends the player's experience levels and turns one book into an enchanted book. The enchants are rolled by vanilla (`EnchantmentHelper.enchantItem` with the enchanting table's enchantments). What the quill does is its `EnchantQuill.BookRite(power, xpLevels)`, read through `bookRite(stack)` so a custom enchant on the quill can change it later. First guesses: tier 0 power 10 for 3 levels, tier 1 power 20 for 6, tier 2 power 30 for 10. The quill is not worn. Creative players pay nothing and keep the book. Not tried in game.

## Creative quill

**Creative quill** (author, 2026-12-05): item `quill_creative` (Creative Quill), creative tab only, in the `quills` tag so it works as any quill (book rite power 30 at 0 levels, no durability, enchanted glint, tier 2 quill texture until it gets its own). Shift and right click an unformed sphere core with it: every cell of the structure gets the block it needs, and the core forms at once. Whatever stood in a cell is replaced without drops (author, 2026-12-06; it first left blocked cells alone); only the structure's own cells are touched, so an altar inside the sphere is safe. Nothing is taken from the inventory. `GuidedCoreBlockEntity.use`, with each core's `blueprint`.
