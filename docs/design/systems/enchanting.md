# Enchant model

Runes, hierarchy, forecast and the data-driven rune and enchant files.

Part of the design notes. Read [`DESIGN.md`](../../DESIGN.md) first for direction, naming, tiers and style.

## Blueprint mini-game direction: circuit routing (author's idea, 2026-11-13, proposed)

Design principle: small simple rules that give a large logical setup, like AE2's limited channels and cellular automata. Rejected so far: heavy maths (GF(2) stacking, knapsack, matrix products) as too complex; cellular-automaton stability was one option but the author preferred this one.

The player lays out an enchant blueprint like a chip or circuit board:

- Characters are components on a grid. They are connected by lines (traces).
- **Neighbour rule:** characters cannot sit side by side. If allowed, adjacency reduces the enchant's strength (**TBD** which).
- **Crossing rule:** lines cannot cross on the same sheet. A crossing needs a different sheet, so components and lines move between stacked layers of paper.
- **Length and stability rule:** the longer a line, the less stable it is. Stability feeds into the altar's fixation chance.
- **Stabilizers:** dropped for now (author, 2026-11-13). Revisit only if line length alone is not enough.
- Sheets are layers; higher tiers allow more characters or more layers per item (tier and item limit rules above still apply).

Why it works: the goal "fit the desired enchant into the smallest, most stable layout" has many good answers, so there is no single best pattern, and skill shows in short routes and clever layer use. Real concepts behind it: circuit layout and routing, planar graphs, vias between layers, wire length, signal repeaters.

## Character hierarchy (author, 2026-11-13, proposed)

- Each character is one enchantment. Example: character 1 means Efficiency I.
- Characters have tiers. Low-tier (basic) characters work alone.
- A higher-tier character needs supporting characters of lower tiers connected to it by lines before it activates. The design is nested: higher tiers lean on lower ones.
- Different higher-tier characters can share the same supporting characters.
- The effect of a higher-tier character depends on which supporting characters it is connected to. Some characters have a strict requirement for how many supporting characters they need.
- Layout rules above (lines, no crossing per sheet, line length and stability) decide how these connections can be drawn.

Why it works: it is a dependency graph. Sharing supports saves weight and space, so players are rewarded for building one compact network that powers many enchants rather than one layout per enchant.

## Hierarchy and altar rules, round two (author, 2026-11-13, proposed)

- **Support chains:** support passes through. A character may connect directly to its supporters and also through chains (A needs B, B needs its own supporters).
- **Mixing:** a character connected to several supporters mixes their effects. Example: A connected to B and D gets an effect from the mix of B and D. B and D need their own supporters. A can also connect to C to boost or alter the effect of A.
- **Sharing limit:** a cap on how many characters one supporter can feed (AE2-style) is **left out of the first version**. Add it if the first design turns out too easy.
- **Unlocking higher tiers:** its own discussion, later.
- **Strict requirements:** as in the hierarchy section above (some characters need a set number of supporters).
- **Lines can break at the altar.** Each line has a chance to disconnect during fixation, for example 10%. A player can lay several parallel lines between the same two characters, so all of them must break for the link to fail (three lines at 10% each is about 0.1%). Characters have different sizes, which gives larger characters more places to attach lines.
- **When a link is lost:** a supporter that disconnects or deactivates weakens the effect or stops it from activating, depending on how important the supporter is (a major supporter stops it, a minor one weakens it).
- **Interaction with the earlier rule:** longer lines are less stable, so the break chance should rise with line length. Redundant lines use up room on the sheet and cannot cross on the same sheet, so reliability costs space and layers.

**Decided (author, 2026-11-13):**
- Break chance rises with line length (longer is less stable).
- Whether a supporter is major or minor depends on how it is connected, not on the character alone.
- Lines may attach on any side of a character (no fixed attachment points).
- Break checks are rolled at the altar and shown as an animation: enchanting power floods from the lowest tier characters up to the highest. A broken line or deactivated supporter stops the flood at that point, so the player sees which part of the network failed.

**Still open:**
- ~~No success preview~~ **Reversed (author, 2026-11-13):** the enchant template's tooltip shows the enchants the blueprint makes and the exact chance of each level, always visible for now. A later unlock (such as a scanning lens) may gate it. Numbers: see "Forecast model" below.
- The author leaves the exact numbers (break formula, major and minor weights) to Claude to decide, then tune in play.

## Runes, enchant cores and utility runes (author's idea, Claude's suggestion, 2026-11-13, proposed)

The author changed the model: a single character is not an enchant. Characters are **runes** (the Elder Futhark: Berkana, Mannaz, Dagaz and so on), and an **enchant core** is a group of connected runes that decides the enchant type.

### Rules

1. **Core:** a group of connected core runes that matches a row of the core table. A single rune can be a core (Berkana = Efficiency); a pair or triple of connected runes forms rarer cores.
2. **Boost runes:** a utility rune connected to a core adds levels. Suggested: Uruz (strength), +1 level per connected Uruz.
3. **Stabilizer runes:** high levels need them or the core is unstable. Suggested: Mannaz is needed from level 5, Dagaz from level 10 (assumption, the author's wording was loose: confirm).
4. **Utility runes are never part of a core**, so a core can always be read without ambiguity. Utility set for now: Uruz (boost), Mannaz (stabilizer 1), Dagaz (stabilizer 2).
5. **Sharing:** one rune may belong to two cores. Each shared rune raises the line break chance of every core that uses it (suggested +25% of the base per extra core). The more you share, the less stable.
6. **Matching:** a connected group of core runes must match a table row exactly. Unmatched groups do nothing. If two rows could match, the larger one wins.
7. Lines, layers, no crossing on one sheet, and break chance rising with length stay as above. Failure drops the level step by step; losing the core rune itself means no enchant.

### Core table (first draft, meanings from the runes' traditional names)

Rune meanings: Berkana growth, Isa ice or stillness, Fehu wealth, Jera year or renewal, Tiwaz victory (Tyr), Thurisaz thorn or force, Kenaz torch or fire, Sowilo sun, Algiz protection, Hagalaz hail, Laguz water, Ehwaz horse or movement, Ansuz breath or speech, Eihwaz yew (bows), Raidho journey, Gebo gift, Perthro hidden lot, Nauthiz need.

| Enchant | Core runes | Reason |
|---|---|---|
| Efficiency | Berkana | growth of speed (author's choice) |
| Unbreaking | Isa | stillness, holds its shape |
| Fortune | Fehu | wealth |
| Mending | Jera | renewal over time |
| Silk Touch | Gebo + Isa | a gift taken whole, unchanged |
| Sharpness | Tiwaz | victory, the spear god |
| Smite | Tiwaz + Sowilo | victory plus sun (holy) |
| Bane of Arthropods | Tiwaz + Thurisaz | victory plus thorn |
| Knockback | Thurisaz | force |
| Fire Aspect | Kenaz | torch |
| Looting | Tiwaz + Fehu | victory plus wealth |
| Sweeping Edge | Tiwaz + Ehwaz | victory plus movement |
| Protection | Algiz | protection |
| Fire Protection | Algiz + Kenaz | ward against torch |
| Blast Protection | Algiz + Hagalaz | ward against hail |
| Feather Falling | Algiz + Ansuz | ward plus breath |
| Respiration | Algiz + Laguz | ward plus water |
| Thorns | Algiz + Thurisaz | ward plus thorn |
| Depth Strider | Laguz + Ehwaz | water plus movement |
| Frost Walker | Laguz + Isa | water plus stillness |
| Soul Speed | Ehwaz + Nauthiz | movement plus need |
| Swift Sneak | Ehwaz + Perthro | movement plus hidden |
| Power | Eihwaz | yew, the bow |
| Flame | Eihwaz + Kenaz | bow plus torch |
| Punch | Eihwaz + Thurisaz | bow plus force |
| Infinity | Eihwaz + Jera | bow plus renewal |

The rest of the vanilla list (Lure, Luck of the Sea, Impaling, Riptide, Loyalty, Channeling, Multishot, Piercing, Quick Charge, Aqua Affinity, Density, Breach, Wind Burst) follows the same pattern and is filled in later. Possible first-wave build: Efficiency, Unbreaking, Fortune, Sharpness, Protection (all single-rune).

**Open:**
1. Confirm the stabilizer thresholds (Mannaz from level 5, Dagaz from level 10) and the enchant level caps (above vanilla, up to X and beyond).
2. Which runes the player knows at the start and how they are discovered is its own discussion (deferred).

**Decided (author, 2026-11-13):** a boost rune works when connected to any rune in a multi-rune core, not only a main one. The stabilizer thresholds (Mannaz from level 5, Dagaz from level 10) were not contradicted and stand as the working assumption; enchant levels have **no explicit cap** (author, 2026-11-13): the paper (layers, space) and the line breaks decide how high a level gets. Consequence: the evaluator must handle any level, and past level 10 the stabilizer rule needs a decision (suggested: each further 10 levels needs one more Dagaz).

## Forecast model (built 2026-11-13, numbers are Claude's defaults, change freely)

`EnchantForecast` (pure code, unit tested) reads a blueprint. A group of core runes joined by lines that matches a core table row exactly is an enchant (the table is the 26 enchant JSON files, see "Data-driven runes and enchants"). Each Uruz joined to any rune of the group adds one level on top of level 1. Mannaz is needed from level 5, Dagaz from level 10 and one more Dagaz for each further 10 levels, or the level stops below the threshold. A line breaks with 4% plus 1% per path cell (at most 95%); a link between two runes breaks only when all its parallel lines do. If the link inside a two-rune core breaks, the enchant fails. The chances are exact, worked out over every combination of surviving links. Shown in the template item's tooltip (`EnchantTemplate`). Rune sharing between cores is still left out.

## Data-driven runes and enchants

Runes, enchant rows and the forecast numbers are JSON in data packs (author, 2026-11-15), so they can be changed, or added by another mod or a data pack, without code. Files live under `data/<namespace>/enchantmod/scribing/`; the shipped ones are in `data/enchantmod/enchantmod/scribing/` (moved from `enchantmod/` on 2026-11-17 when the data folders were grouped by feature). Loading is in `enchanting/DefinitionLoader` (runs on data load and `/reload`), parsing and checking is `enchanting/DefinitionParser`, and the result is held by `enchanting/Definitions`. The server sends the raw files to each client when it joins or data reloads (`DefinitionsPayload`); the client parses them the same way. An entry that is wrong in any way is dropped with a warning in the log and the rest still load.

**`rune/<name>.json`** (id `namespace:name`):
- `glyph`: exactly one character.
- `size`: 1, 2 or 3 (grid cells per side; board textures exist for those sizes only).
- `role`: `core` (makes up an enchant), `boost` or `stabilizer`.
- `order`: position in the palette and handbook, then by id (optional, default 0).
- boost: `levels` added by each one joined to a core (default 1).
- stabilizer: `unlock_level` (2 or more: levels from there up need at least one joined) and `extra_levels` (further levels allowed by each copy after the first, default 0). Shipped: Mannaz unlocks level 5; Dagaz unlocks 10 and each extra Dagaz adds 10.

**`enchant/<name>.json`** (id `namespace:name`):
- `enchantment`: the enchantment made, `namespace:path` (a bare id means `minecraft`). Its namespace picks the handbook tab.
- `runes`: one to three different core rune ids (a bare id means `enchantmod`).
- `category`: `general`, `tools`, `weapons`, `armor` or `bows` (the scribing table's tool tabs); anything else is `general`.
- `order`: position in the handbook (optional).
- Two rows with the same runes: the earlier one in order keeps them.

**`forecast.json`**: `line_break` with `base`, `per_cell` and `max` (a line breaks with `base + per_cell * length`, at most `max`; shipped 0.04, 0.01, 0.95). The highest-priority pack wins. Missing or wrong means the shipped numbers.

**Texts stay in lang files**, keyed by id: `rune.<namespace>.<name>` (the name), `.meaning` (the short story) and `.desc` (the role of a boost or stabilizer); `research.<namespace>.<name>` (what the enchant does) and `.why` (why those runes make it) for an enchant row; the enchantment's own name is the usual `enchantment.<namespace>.<path>`. A missing text shows the key.

Saved templates store rune ids; a bare id such as `berkana` means `enchantmod:berkana`, so templates made before runes had namespaces still work. The forecast computes whether the core stays joined exactly for rows of up to three runes.

Decisions by Claude (change freely): the handbook pages are now ordered by `order` then id (they were in the old table order, kept by the shipped `order` values); a data pack cannot yet change the grid size, the ink cost or the line cap. **Not verified in game:** the reload listener, the sync and the client receipt are only compile-checked; check once by opening the handbook, running `/reload` and reading the log for `Enchant definitions (server|client): 24 runes, 26 enchants`.
