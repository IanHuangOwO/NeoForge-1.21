# EnchantMod design notes

Living reference for direction, style and decisions. Read it before adding a function or concept, then the feature file below for the part you touch; update them when a decision changes. Items marked **TBD** are open and need the author's input.

## What the mod is

A magic mod centred on enchanting. Mod id `enchantmod`, package `com.mamechin.enchantmod`, NeoForge 21.1.265 for Minecraft 1.21.1, JDK 21. Code layout (author, 2026-11-15, revised): code is grouped by feature. `enchanting/` (top level, author 2026-11-23, was `scribing/rules/`) is the mod's enchant model, pure with no Minecraft except its loader and payload: `Rune`, `Enchant`, `Definitions`, `DefinitionParser`, `DefinitionLoader` and `DefinitionsPayload` for the JSON-driven runes and enchants, `Blueprint`, `BlueprintRules`, `EnchantForecast`, `ForecastRules`, `EnchantGroups` for the category order, `LineRouting` for how a line leaves a rune and follows the cursor, `CubeContents`; the scribing table, press, cube, template and altar all use it. `scribing/` holds the scribing table: block, menu, block entity, payloads and `client/` (the table's screen). The research handbook is `items/handbook/` (the item, its map, pages and screens); the enchant template item and its forecast tooltip are `items/template/`. `client/gui/` holds the GUI drawing the screens share (`GuiArt`: texture paths and rune glyphs; `NineSlice`). Each feature registers its own client parts (renderers, models, screens, overlays) in a `*Client` class in its `client/` folder (author 2026-11-23); `EnchantModClient` only adds the config screen. Shared item tags are in `registry/ModTags` (`QUILLS`, `INKWELLS`); the multiblocks' `formed` property is `multiblock/Multiblock.FORMED`. `cauldron/` holds the cauldron block, block entity, the enchant fluids (`EnchantFluid`), heat and capability, with `action/`, `brewing/`, `client/`. The four work stations' folders `pedestal/`, `cauldron/`, `press/` and `scribing/` sit under `blocks/` (author, 2026-11-23: `blocks/pedestal/`, and so on; folder names below are relative to it; the data folders `pedestal/`, `press/`, `cauldron/`, `scribing/` under `data/` did not move). Regrouped by the author on 2026-11-23 (the old `blocks/` of block classes, `guide/`, `particle/`, `fluid/`, `shelf/` folders are gone): each feature folder holds its own block classes. `pedestal/` the altar block, block entity, power, spin and the drain glyph path and particle. `multiblock/` the build guide (`GuidedCoreBlockEntity`, `client/GhostBlocks`), `AreaScan` (block entities in a scan cylinder) and `altar/` (the sphere's tree slot menu too; `wheel/` was removed 2026-12-06). `press/` the printing press and the template shelf, with `PressLayout` and `PressAnimation`. `scribing/ScribingTableBlock` with the table. `registry/` holds the shared registers: `ModBlocks`, `ModBlockEntities`, `ModItems`, `ModDataComponents`, `ModMenus`, `ModNetwork`, `ModCreativeTabs`, `ModFluids`, `ModParticles`. `items/` holds the items, with `items/inkwell/`, `items/quill/`, `items/cube/`, `items/books/` and `items/yggdrasil/`. `mobs/allay/` holds the allay capsule and bound allays; `balance/` is its own feature. Resources follow the same features where Minecraft allows a subfolder: `models/block/<feature>/`, `textures/block/<feature>/`, `textures/item/<feature>/`, `textures/gui/<feature>/`, `models/item/yggdrasil/` (the stage models); blockstates, item models, loot tables, tags and lang must stay at the paths Minecraft looks for. The altar and sphere OBJs each have their own copy of the wheel's material file (`pedestal.mtl`, `altar.mtl`). Class names for items carry no `Item` suffix.

The core loop: brew ink in cauldrons, store it in inkwells, write with quills at a Scribing Table.

## Vision (the author's words, recorded 2026-11-12)

- **Goal:** expand and modify Minecraft's enchanting system. The author finds vanilla enchanting not fun. This is the author's claim and has **not** been researched or checked yet; collect the concrete problems (see "Open questions") before designing against them.
- **Setting:** fantasy, built on runes and the power of ancient characters (writing as magic). The place where words are most common is a huge library, so the world feel is a labyrinth library.
- **Colour direction:** golden and coppery, labyrinth-library. Many mods share this palette, so the mod needs something of its own that sets it apart. **TBD:** what that distinguishing element is (a second accent colour, a shape language, a material or texture motif).
- **Inspirations:** Thaumcraft 5, Applied Energistics 2, and "Ars Nuevo" (read as Ars Nouveau; the feature wanted is that players create their own spells). **TBD:** which parts of each to take. From the roadmap so far, the guess is: Thaumcraft for research and discovery, AE2 for crafting and networks, Ars Nouveau for player-built spells.

## Direction answers (2026-11-12)

- **Problem with vanilla:** it is boring. Once a player reaches a stable level 30 enchant there is one best pattern of enchantments and it no longer feels magical. Design goal: enchanting stays a choice with many good answers and feels magical. (Author's view, not yet researched.)
- **Thaumcraft 5:** wants the tone and discovery, but not a copy. Exact use **TBD**, to be explored later.
- **Applied Energistics 2:** wants the clean look and the unique logic that pulls a player in as they explore its possibilities (systems with depth that reward experimenting).
- **Ars Nouveau:** only a concept so far: the player builds their own enchants. Not a defined feature yet.
- **Library:** a visual theme, and possibly the altar setup the author imagines (**TBD**, details not described yet).
- **Core gameplay:** not decided yet. The author has no clear picture of it; this is the main thing to work out next.
- **Look and feel:** the fantasy-magic version of Create: lots of player freedom, with gears and some steampunk blended into the magic. Combined with the golden-copper library palette, this is the distinguishing element (gears, brass machinery and written runes together).

## Tentative core loop (author's brief thoughts, "a grain of salt", 2026-11-12)

Status: **tentative**. Not final design; use it to guide, not to constrain.

- **Collecting:** the player does not gather piles of items into chests. Like Thaumcraft's scanning glass, the player explores the world, finds ancient characters (runes) around and collects them by scanning. They are stored in a research handbook, not in inventory.
- **Record keeping:** the author likes the Thaumonomicon idea (the Thaumcraft research book): one book-like item that stores and records all progress. Here that is the research handbook.
- **Making enchants as a game:** pair enchant making with mini-games like Thaumcraft's research puzzle, and similar games the author named (artifact and relic mods, Ars Nouveau).
- **Slots by tier:** the higher the tier, the more characters can be written onto an item.
- **Item limit and risk:** every item can only withstand so many characters. The more characters added, the lower the chance that the fixation of the enchant succeeds at the altar. Risk grows with load, which is the answer to the "one best pattern" problem (the best enchant is a gamble, not a formula).
- **Altar:** where fixation happens (the final step that makes the written characters bind to the item).

Resulting loop in one line: explore and scan characters, record them in the research handbook, write them with quill and ink, then fix them on an item at the altar, with success depending on tier and character load.

## Decisions from the second round (2026-11-12)

- **Scanning, first version:** very simple. Shift-click on certain blocks (spawners, stone, ores and the like) to scan them. Later, world generation will add blocks that carry characters; scanning will extend to those.
- **Failed fixation:** its own class of event, like the Thaumcraft altar's instability events, not a simple lose-the-item penalty. Details **deferred**.
- **Blueprint at the Scribing Table:** the player completes the blueprint of an enchantment at the Scribing Table. The finished template can be saved into the research handbook and reused. What the mini-game is will be a **separate discussion**.
- **How characters combine into an effect:** **deferred**, its own discussion.
- **Character weight:** yes, characters have different weights, but **deferred**.
- **Item limit:** set by both the item's material and its rarity.
- **Altar:** a multiblock.
- **Items that progress:** the author likes artifact-style items that grow within the item (see the inspirations above). Fit with enchants **TBD**.

## Feature notes

One file per block and item, plus the systems they share. Read the file for whatever you touch.

**Blocks**

- [Altar](design/blocks/altar.md): Block family `altar_core_tier0/1/2` and `altar_part`: the tiered multiblock.
- [Creative Bookshelf](design/blocks/creative_bookshelf.md): Block `creative_bookshelf`: endless power, for debugging.
- [Enchanting Pedestal](design/blocks/pedestal.md): Block `pedestal`: holds the item and the enchant cube; a quill starts the enchanting.
- [Printing Press](design/blocks/printing_press.md): Block `printing_press`: presses templates into an enchant cube.
- [Scribing Table](design/blocks/scribing_table.md): Block `scribing_table`: draws rune blueprints onto enchant templates.
- [Small Cauldron](design/blocks/small_cauldron.md): Block `small_cauldron`: brews the enchant fluids.
- [Template Shelf](design/blocks/template_shelf.md): Block `template_shelf`: stores six enchant templates.

**Items**

- [Allay Capsule](design/items/allay_capsule.md): Item `allay_capsule`, and the allays it binds.
- [Book tiers](design/items/books.md): Items `book_tier1/2` and `enchanted_book_tier1/2`, and the level cap on every enchanted book.
- [Enchant Cubes](design/items/enchant_cube.md): Items `enchant_cube_tier0/1/2`: carry pressed enchant chances to the pedestal.
- [Enchant Template](design/items/enchant_template.md): Item `enchant_template`: carries a rune blueprint; drawn at the scribing table.
- [Lapis Dust](design/items/lapis_dust.md): Item `lapis_dust`.
- [Quills](design/items/quill.md): Items `quill_tier0/1/2` and `quill_creative`.
- [Research Handbook](design/items/research_handbook.md): Item `research_handbook`.
- [Yggdrasil](design/items/yggdrasil.md): Item `yggdrasil`: the world tree seed.

**Systems**

- [Balance files](design/systems/balance.md): The tunable JSON numbers.
- [Enchant model](design/systems/enchanting.md): Runes, hierarchy, forecast and the data-driven rune and enchant files.
- [Superseded designs](design/systems/history.md): Earlier plans, kept for reference.

## Open discussions (each is its own topic, to take one at a time)

1. The blueprint mini-game at the Scribing Table (direction: circuit routing, see above).
2. How characters combine into effects, and character weights.
3. The altar event system (what can go wrong and how the player reacts).
4. World generation: character blocks and the library structures.
5. Research tablet contents and layout.
6. Create-like machines: are there gears, or only stations?
7. Whether items gain progression like artifact mods.

**TBD:** progression beyond tier 2, other systems.

## How we work

- Small incremental steps; one batch of work, then a commit.
- Commit messages end with the attribution lines the harness gives.
- Nothing is considered verified until it has run in the game; say so when it has not.
- Replies are terse (caveman and ponytail modes): smallest change that fully solves the task, report anything skipped or unchecked.

## Naming

- **Altar and pedestal** (author, 2026-12-06): the tiered multiblock that used to be the Armillary sphere is now the **altar** (blocks "Altar Core (Tier 0/1/2)", formed parts "Altar"; ids `altar_core_tier0/1/2`, `altar_part`, package `multiblock/altar/`, data `altar/`). The block that holds the item and the cube, the old altar, is now the **Enchanting Pedestal** (id `pedestal`, package `blocks/pedestal/`, data `pedestal/pedestal.json`). Everything was renamed: ids, lang keys, classes, files; old worlds lose both blocks. Fable's tier 2 art keeps its own `altar2_*` file names. **Notes written before this date use the old names in their prose** ("sphere" = today's altar, "altar" = today's pedestal); code names in backticks were updated.
- Ids are tiered and neutral: `ink_tier0/1/2`, `inkwell_tier0/1/2`, `quill_tier0/1/2`, `small_cauldron`. Renaming a tier later means a lang edit only.
- Display names use the material: Lapis Inkwell, Copper Quill, Copper Cauldron, Dragon Ink and similar.
- Enchant-related naming is preferred for new things.

## Tiers

Three tiers each for ink, inkwell, quill and cauldron.

| Tier | Ink | Recipe base | Min heat |
|------|-----|-------------|----------|
| 0 | ink_tier0 | ink sac | 1 |
| 1 | ink_tier1 (glowing lapis look) | glow ink sac | 3 |
| 2 | ink_tier2 (dragon breath, darker than tier 1) | dragon breath | 3 |

- Liquid of enchanting is brewed from water and lapis lazuli (heat 1) and is the base of every ink.
- **No crafting recipes** (author, 2026-11-17): every crafting-table recipe (altar, enchant cubes, printing press, quills, scribing table, template shelf) was removed to be designed later; everything is creative-tab only. The cauldron brewing recipes (inks, liquid of enchanting) stay.
- Cauldron tiers: only the small cauldron exists. The large cauldron was removed on 2026-11-15 because the author wants to rethink the concept; the earlier design (3x3x3 smooth basalt multiblock, 16000 mB, 32 slots, speed x2, OBJ model) is in git history before that commit.

## Style and art

- Textures start from vanilla textures with tints for development; custom art comes later.
- Glowing inks have no light border.
- 3D models: the inkwell 3D model and per-tier cauldron ink models are deferred ("we will get to that").
- Particles: small and quiet (half-size bubbles).

## Not built yet

- Scribing Table function and GUI (the two-block block exists, it does nothing yet).
- Cauldron tier 3.
- Per-tier cauldron ink models, inkwell 3D model.

## Technical gotchas

- `LevelChunk.setBlockState` has the new state in place before `onRemove(old, ..., newState)` runs; a block entity is reused only if its type is valid for the new block, hence one block entity type per cauldron size and an explicit `moveTo` transfer.
- Server particles with count 0 treat the offsets as a velocity.
- Build with `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew ...` from the project root.
