# Balance files

The tunable JSON numbers.

Part of the design notes. Read [`DESIGN.md`](../../DESIGN.md) first for direction, naming, tiers and style.

## Balance files (built 2026-11-17, not yet tried in game)

Author's request (2026-11-17): the tunable numbers are JSON. Package `balance/`: `Balance` (pure, tested) parses, `BalanceLoader` reads on data load and `/reload`, `BalancePayload` sends the merged files to clients (the client animates with them and shows cube numbers). Files are grouped by feature (author, 2026-11-17): `data/enchantmod/enchantmod/pedestal/pedestal.json`, `items/cubes.json`, `items/quills.json`, `press/press.json`, `cauldron/heat.json` (the namespace is always `enchantmod`: a pack overrides them by putting its copy at the same path); every pack's copy is merged key by key in load order (objects merge, anything else, arrays too, is replaced), so a pack can change one value. A wrong value is dropped with a warning in the log and the shipped default stays. Shipped values equal the earlier hard-coded ones.
- **`pedestal.json`:** `spin` (`ramp_up_ticks` 60, `ramp_down_ticks` 40), `drain_ticks_per_book` (100; charge time per book paying into an enchant; replaced `power_per_second` on 2026-11-24), `max_charge_ticks` (1200; the longest one enchant charges), `cost.power_per_level` (2, was 1 until 2026-11-24) and `cost.level_growth` (1.19, at least 1; 1 is linear) (an enchant needs level x rarity weight x growth^(level - 1) x power per level; the up-front check uses each fitting enchant's highest level), `books_per_shelf` (6, was 1 until 2026-12-04), `altar_search` (the area the altar's scan looks for a sphere core in: `radius`, `min_y`, `max_y`; radius capped at 32; 2026-12-06, replacing `scan` and `max_allays`, which moved to `altar/altar.json`), and the book weights (`rarities`, `default_rarity`, `enchantments`; replaces `pedestal_power.json`).
- **`altar/altar.json`** (2026-12-06): `tiers` (index = tier, a higher tier uses the last: `scan`) and `max_allays`; **`altar/tier0.json` to `tier2.json`**: the structures. See "The sphere is the altar's frame".
- **`cubes.json`:** by item id, `capacity` (templates the press presses into it, 1 to 6) and `max_level` (cap on one enchantment's level). Shipped: tier 0 1/5, tier 1 3/10, tier 2 6/25 (was 20 until 2026-12-04). An unlisted cube keeps its class's numbers.
- **`quills.json`:** by item id, `power` (vanilla enchanting power of the book rite) and `xp_levels` (its cost). Shipped: 10/3, 20/6, 30/10. An unlisted quill keeps its class's numbers.
- **`press.json`:** `ticks_per_template` (20); the stroke animation (`PressAnimation`, 20 ticks) is played faster or slower to fit.
- **`cauldron/heat.json`:** block id to `tier` (1 or more) and `requires_lit` (only for blocks with a LIT property). Shipped: torches 1, lit campfires 2, lava 3.
- Kept in code on purpose: item durability (fixed at registration), screen layouts, colours and the 7 x 7 grid. (The sphere's shape rule was code until 2026-12-06; now pattern files.)
