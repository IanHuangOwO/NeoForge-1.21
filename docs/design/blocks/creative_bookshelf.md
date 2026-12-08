# Creative Bookshelf

Block `creative_bookshelf`: endless power, for debugging.

Part of the design notes. Read [`DESIGN.md`](../../DESIGN.md) first for direction, naming, tiers and style.

## The altar (was the sphere) and the enchanting pedestal (was the altar) (author, 2026-12-06; built, not yet tried in game)

- **Creative bookshelf** (author, 2026-12-06, for debugging): `creative_bookshelf` (`blocks/shelf/`), creative tab only, chiseled bookshelf textures, faces the placer. An altar's scan links it like a chiseled bookshelf; any shelf list holding it has endless power (shown as ∞). The pedestal picks it as `books_per_shelf` books (one per slot, for the ribbons) that never drain. It holds no books, so allays and the Yggdrasil skip it.
