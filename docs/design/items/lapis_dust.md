# Lapis Dust

Item `lapis_dust`.

Part of the design notes. Read [`DESIGN.md`](../../DESIGN.md) first for direction, naming, tiers and style.

## Lapis dust

- **Lapis Dust** (author, 2026-12-08): item `lapis_dust`, smelted from lapis lazuli in a furnace, 200 ticks and 0.15 experience like oak log to charcoal (`recipe/lapis_dust.json`; furnace only, no blast furnace). Texture is vanilla redstone dust recoloured blue. Used on a vanilla cauldron (author, 2026-12-08; the item was Claude's reading of the request) it turns it into the small cauldron and is used up (not in creative). The dust is thrown in first (one burst of 80 lapis grains, custom particle `lapis_sprinkle`, in an arc from the hand of the player who used it into the bowl, with a sand sound; from above the cauldron if that player is gone; author asked for a burst, not a stream), settles, and at 2 s the enchant sound and particles play and the cauldron changes; a change still pending when the server stops is lost with its dust. An empty cauldron gives an empty one, a water cauldron keeps its water at a third of 1000 ml per level; lava and powder snow cauldrons are left alone (`blocks/cauldron/CauldronUpgrade`). Earlier guesses, such as the tier 2 quill from obsidian plus ender eye and the cubes from copper block plus lapis, are in git history.
