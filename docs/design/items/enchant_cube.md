# Enchant Cubes

Items `enchant_cube_tier0/1/2`: carry pressed enchant chances to the pedestal.

Part of the design notes. Read [`DESIGN.md`](../../DESIGN.md) first for direction, naming, tiers and style.

## Template shelf, printing press and enchant cubes (built 2026-11-15, not yet tried in game)

Author's design, answers on 2026-11-15: **Enchant cubes** (`items/cube`): tier 0, 1 and 2 hold 1, 3 and 6 templates' worth of pressing ("etc." for later tiers); a cube carries `CubeContents`: for each enchantment the chance of each level. **A cube that already carries enchants is refused by the press** (author, 2026-11-16); a pressed cube alone in a grindstone comes out blank, for no experience (`items/cube/CubeGrindstone`, the cube says `canGrindstoneRepair` once pressed). **The altar now takes an enchant cube instead of a template** and rolls its chances; the cube is used up by a fixation, worked or not (author, 2026-11-15; kept only when nothing in it fits the item).
