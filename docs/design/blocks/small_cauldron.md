# Small Cauldron

Block `small_cauldron`: brews the enchant fluids.

Part of the design notes. Read [`DESIGN.md`](../../DESIGN.md) first for direction, naming, tiers and style.
A vanilla cauldron becomes one with lapis dust: see [`lapis_dust.md`](../items/lapis_dust.md).

## Cauldron

The cauldron has one brewing logic (`CauldronBlockEntity`); the numbers that differ by size live in `CauldronSize` (only small exists): fluid 4000 mB, 8 item slots, speed x1.

Brew rules:
- Model and art (Fable pack, 2026-11-16): a square hammered-copper tub on four brass feet, as an OBJ model with one 64x64 sheet (`textures/block/cauldron/small_cauldron.png`) and a liquid mask (`small_cauldron_liquid_mask.png`). The floor is at 3 px, the liquid levels stay 9, 12 and 15 px, the rim is at 16 px. The block's click and collision shape is still the vanilla cauldron's.
- The block class is `cauldron/CauldronTier0` (renamed from `SmallCauldronBlock`, the id stays `small_cauldron`); it has no crafting recipe for now (author, 2026-11-16), so it is creative-only until one is designed.
- Clicks (author, 2026-11-16): right click with an ingredient puts one in (thrown items still fall in); empty hand right click takes the first stored stack out; shift and right click with an empty hand starts the brew.
- A brew converts the whole tank.
- Each ingredient is needed exactly once per 1000 mB (rounded up). Too few or too many means no brew.
- Recipes are data: type `enchantmod:cauldron_brewing`, fields `ingredients`, `base_fluid`, `result_fluid`, `brew_ticks`, `min_heat`.
- Heat comes from the block directly below the core, listed in the balance file `cauldron/heat.json` (block id to `tier` and optional `requires_lit`; moved from the NeoForge data map `data_maps/block/cauldron_heat.json` on 2026-11-17 so all mod settings sit under `enchantmod/`; block tags as keys are not supported).
- Stored ingredients float above the cauldron; the liquid is drawn by the block entity renderer with eased height and colour, not a block model.
- Finish effect: a burst of small bubbles rising straight up (speed 0.015).
- Mining level and hardness match the vanilla cauldron.
- Idle cost matters: cached item list, no drawing when empty, tickers only while heated or brewing.
