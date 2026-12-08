---
name: make-model
description: EnchantMod's end-to-end pipeline for a new or changed 3D model, Java entity model or texture - brief from the design notes and code, Fable concept and questions, user answers, Fable build with checks and previews, then integration into the mod and docs. Use when the user asks to make, model, redesign or texture a block, item, book or GUI.
---

# Make a model (main session)

The art is built by the `model-maker` agent (Fable 5.2) with the `minecraft-model-pipeline` skill. This session briefs it, asks the user, reviews, and integrates. Track the stages in the task list.

## 1. Brief

0. For a change to an existing model, find its generator in `docs/art/INDEX.md` and name it in the brief. If the index says the generator does not reproduce the mod's files, say so in the brief: rebuilding would replace the integrated version.
1. Read `docs/DESIGN.md`, the block or item's design note, and `docs/art/style_enchantmod.md`.
2. Read the code that fixes geometry: block shape (`Block.box`), renderer constants (where it draws things, clear zones, scales, tilts), block properties (facing or not), what the renderer draws instead of the model.
3. Write `docs/art/<name>/brief.md` from `.claude/skills/minecraft-model-pipeline/references/brief.md` (the minimal request template). Turn every code fact into a geometric consequence: "an open book lies in the middle" becomes "keep the middle 10 x 10 px flat and clear". Name fixed deliverables (paths, sheet sizes, glow storage, item JSON, blockstate) exactly. List what must not be modelled.
4. For a Java model replacing a vanilla one, quote the vanilla class from `build/moddev/artifacts/neoforge-21.1.265-sources.jar` in the brief, so Fable copies real numbers, not memory.

## 2. Concept and questions (Fable stage A)

Spawn `model-maker` with: "Stage A for `docs/art/<name>/brief.md`." Wait for its reply. Then:

1. Read the concept sheet PNG yourself, and give the user its absolute path.
2. Ask with `AskUserQuestion`: which concept option, plus Fable's questions (at most 4 in one call; merge or drop the weakest). Ask also whether they have reference images.
3. Write the answers into `docs/art/<name>/brief.md` under "Answers".

The user saying "no questions, just build" skips this stage.

## 3. Build (Fable stage B)

Send the answers to the same agent with `SendMessage` ("Stage B: <answers>"). When it returns:

1. Read every preview sheet. Compare with the concept and the brief. Send fixes back as iterations until it looks right.
2. Show the user the preview paths and the agent's numbers; ask for changes before integrating.

## 4. Integrate

1. Copy `docs/art/<name>/<name>_pack/assets/enchantmod/.` into `src/main/resources/assets/enchantmod/`. Look at each file it overwrites first.
2. Java models: copy the class into the package the brief named, register its layer (`EntityRenderersEvent.RegisterLayerDefinitions`), use it in the renderer. Compare its base with the vanilla class if it is a drop-in.
3. Glow in OBJ models: the `.mtl` glow material carries `Ka 1 1 1` (full brightness), as in the workbench and scribing table.
4. Things the README says the renderer must draw (an item on a strip, a clear zone) go into the renderer.
5. `./gradlew compileJava test`. Then ask the user to check in game with `./gradlew runClient`; nothing is verified in game until they do.

## 5. Record

1. The design note of the block or item: what the model is (one line, Fable pack and date), parts and sizes the code relies on.
2. `docs/art/style_enchantmod.md`: style decisions and user feedback.
3. The skill itself: Fable's "For the skill" notes and anything found during integration go into `.claude/skills/minecraft-model-pipeline/references/` (`pitfalls.md`, `conventions.md`, `brief.md`). The skill is meant to grow with each model.
4. Do not commit unless asked.
