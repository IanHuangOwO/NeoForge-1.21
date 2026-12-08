# Allay Capsule

Item `allay_capsule`, and the allays it binds.

Part of the design notes. Read [`DESIGN.md`](../../DESIGN.md) first for direction, naming, tiers and style.

## Allay capsule and bound allays (built 2026-11-23, not yet tried in game)

Author's design (2026-11-23; bound to a sphere instead of the altar since 2026-12-06, see "The sphere is the altar's frame"): a glass capsule catches an allay; bound to an altar, the allay carries dropped books to the altar's shelves. Package `mobs/allay/`.
- **Capsule** (`allay_capsule`, Allay Capsule; vanilla glass bottle texture for now, glints when full, creative tab only): use on an allay to catch it (the whole allay, held items included, is saved in the capsule). Use on a block to let it out there, free. Sneak-use on an altar to let it out bound to that altar (author: release at the altar, the capsule is reused). A plain use on the altar puts the capsule on the altar like any item.
- **Bound allay:** picks up dropped books, plain or enchanted, every tier, one at a time, inside the altar's current scan area, and puts each in a random shelf (author, 2026-11-23), picked once per trip from the shelves the altar linked at its last scan that have a free slot. With nothing to do, or no free shelf, it stays within 8 blocks of the altar. It ignores players it liked. It is steered through its brain's walk target, so vanilla flying and wandering still run. The binding is saved on the allay (attachment `enchantmod:bound_pedestal`) and is dropped when the altar is gone.
- **How many per altar:** `max_allays` in `pedestal/pedestal.json`, -1 = no limit (author: configurable, no limit for now). The count only sees bound allays that are loaded.

## The altar (was the sphere) and the enchanting pedestal (was the altar) (author, 2026-12-06; built, not yet tried in game)

- **Allays** are bound to an altar: sneak-use a full capsule on a formed altar (core or part); the allay is let out on the clicked side, serves the altar's shelves in its area and stays near the altar (attachment `enchantmod:bound_altar`, was `bound_pedestal`).
