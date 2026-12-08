# EnchantMod

Read `docs/DESIGN.md` before adding a function or concept: it holds the mod's direction, naming, style, tiers and open questions, and lists the design notes in `docs/design/`: one file per block (`blocks/`), one per item (`items/`), and the shared systems (`systems/`: the enchant model, balance files, superseded designs). Then read the file for the block or item you touch (for example `docs/design/blocks/small_cauldron.md`). Update the right file when a decision changes; a new block or item gets its own file, listed in `DESIGN.md`. Superseded designs go to `docs/design/systems/history.md`.

Models and textures (3D, Java entity models, block, item and GUI art) go through the `make-model` skill: the main session briefs, the `model-maker` agent (Fable 5.2) builds with the `minecraft-model-pipeline` skill, the main session integrates. Work files live in `docs/art/`; the project style is `docs/art/style_enchantmod.md`.
