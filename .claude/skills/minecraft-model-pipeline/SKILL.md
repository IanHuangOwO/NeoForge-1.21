---
name: minecraft-model-pipeline
description: Build Minecraft (NeoForge) 3D OBJ models, Java entity-style models and 2D textures (blocks, items, GUIs, particles) procedurally in Python. Always asks about details and reference images and shows a concept image first, then checks by script, renders previews, and delivers a zip with a README.
---

# Minecraft model and texture pipeline

Every model and texture is made by a Python script. Nothing is modelled or painted by hand. Then a second script reads the written files back and checks them, and a software renderer draws preview sheets. You deliver a zip in resource-pack layout, a README and the previews.

The scope is models, textures and the README: OBJ models, Java entity-style models (`LayerDefinition` classes for parts that turn in code, with their registration snippet), and 2D textures. Blockstates, renderers, block entities and other Java are out of scope unless the user asks for them.

**Nothing made this way has been loaded in the game by you.** Say so in every delivery. The previews come from a simple software renderer, not from Minecraft.

## In this project (EnchantMod)

- **Who runs this skill.** The `model-maker` agent (Fable 5.2, `.claude/agents/model-maker.md`). The main session runs the `make-model` skill, which briefs the agent, asks the user, and integrates the result.
- **Asking the user.** The agent cannot ask the user itself. Step 1 and step 2 end by **returning** the questions (at most 4, each with 2 to 4 options) and the concept sheet's absolute path; the main session asks and sends the answers back. Then continue from step 3.
- **Where files go.** Work in `docs/art/<name>/` in the repo: `brief.md` (from the main session), `gen_<name>.py`, `check_<name>.py`, previews, the `<name>_pack/` output and the zip. The templates write to the current directory, so run from inside that folder, with the library on the path instead of a copy (this overrides "next to a copy of `scripts/mdl`" in step 4 and in the template docstrings):
  ```
  cd /Users/cakie/Documents/NeoForge-1.21/docs/art/<name>
  PYTHONPATH=/Users/cakie/Documents/NeoForge-1.21/.claude/skills/minecraft-model-pipeline/scripts ../.venv/bin/python gen_<name>.py
  ```
  Python 3.9 with numpy and Pillow.
- **Glow storage for this mod.** One OBJ per model with glow faces on `m_1` and a glow sheet in a texture slot: two-sheet mode (`Mesh(name, atlas, glow_atlas=...)`, `Pack(..., glow_texture=...)`). The `new_model.py` template shows the default separate `<name>_glow` models; do not copy that part.
- **Templates are partial.** `new_model.py` and `new_java_model.py` write no README and no zip: add step 7 yourself (`references/readme_template.md`, `Pack.zip()`). `check_model.py` hardcodes the info file name, `OUT` and the palette: change them with the generator.
- **Style.** Read and extend `docs/art/style_enchantmod.md`; it is this project's style file.
- **Existing models.** `docs/art/INDEX.md` says which script makes each model already in the mod. A change to a model made before the skill starts from its script in `docs/art/legacy/scripts/` (run from that folder; scripts share code by reading each other, see `docs/art/legacy/INDEX_fable.md`), or is ported to `mdl` in its own `docs/art/<name>/` folder when the change is large. Old names in those scripts: sphere = altar, altar = enchanting pedestal, two-block scribing table = workbench.
- **Do not touch** `src/`, `docs/DESIGN.md` or `docs/design/`: integration and design notes are the main session's job. `docs/art/` is yours. `docs/` is a separate local git repo that is never pushed; the mod repo ignores it.

## Files in this skill

| Path | What it is |
|---|---|
| `scripts/mdl/` | The library. Elsewhere: copy the folder next to your generator scripts, then `import mdl`. In this project: put `scripts/` on `PYTHONPATH` instead (see above). |
| `scripts/mdl/lib.py` | Noise, palettes, painters, texture `Atlas`, `Mesh`, primitives (box, prism, ring, tube, gem, card, decal), curves, rotations. |
| `scripts/mdl/gears.py` | Spur gears that mesh: builder, placement, `mesh_pair`, baking, table rows. |
| `scripts/mdl/pack.py` | Writes OBJ + NeoForge JSON wrappers, the `.mtl`, textures, tables, README, zip. |
| `scripts/mdl/check.py` | Read-back checks: format, glow texels, overlaps, bounds, radius ranges, table rebuild, gear meshing, sweeps. |
| `scripts/mdl/render.py` | Software preview renderer and labelled sheets. |
| `scripts/mdl/tex2d.py` | 2D: `Canvas`, block textures, item icons, `Gui` screens with slot layout, particles, animated textures, 2D checks and preview. |
| `scripts/mdl/javamodel.py` | Java entity-style models: parts and cubes to box-UV textures, the Java class text, pose previews, checks. |
| `scripts/selftest_gears.py` | Run after any change to `gears.py` or `check.py`. |
| `templates/concept.py` | Labelled flat-colour blockouts of 2 to 4 options. |
| `templates/new_model.py` + `check_model.py` | A complete 3D example (body, glow, gears, moving part, tables) and its check and preview. |
| `templates/new_java_model.py` | A complete Java model example (hinged box): class, texture, registration snippet, check, pose preview. |
| `templates/new_textures.py` | A complete 2D example (block, animated block, item, GUI, particle) that writes, checks and previews. |
| `references/brief.md` | What a request must say, what it can leave out, what is outside the skill, and a minimal request template. |
| `references/conventions.md` | Units, origin, file layout, OBJ/JSON wrappers, render types, glow, item display, limits. **Read before the first build.** |
| `references/style.md` | How to set and record a project style: palette ramps, light, materials, detail density. |
| `references/animation.md` | Moving parts, pivots, tables, rotation conventions, gear maths, nested turning shells. |
| `references/checks.md` | Every check, what it proves, and how to add model-specific checks. |
| `references/twod.md` | Rules for block textures, item icons, GUIs, particles and animated textures. |
| `references/java_models.md` | Java entity-style models: conventions, box UV layout, drop-in replacements, checks. |
| `references/pitfalls.md` | Mistakes met before and their fixes. Read when a check fails. |
| `references/library.md` | Short API reference for `mdl`. |
| `references/readme_template.md` | The README every delivery carries. |

## Workflow

Track the stages in the task list. A small change to an existing model starts at step 4.

### 1. Brief: always ask before building

**Never build from the request alone, however complete it looks.** Before any model or texture is generated, do both of these, and wait for the answers:

1. **Ask about details** with one round of questions (`AskUserQuestion` when available, at most 4, with options). Ask about what the request leaves open or what could reasonably go two ways: shapes of named details, proportions, how strong the glow is, materials per part, how ornate each tier is. Do not ask what the request already fixes. `references/brief.md` lists what a request must contain and what the defaults cover.
2. **Ask for reference images.** Ask whether the user has pictures of the look they want (their own sketches, screenshots, existing models from the mod). When they have none, say the concept image in step 2 will stand in.

The only way to skip this is the user saying so ("no questions, just build").

What the brief must settle by the end:

- **What and where.** Is it a block, an item, a multiblock, a GUI or a Java model? What is its size in blocks? For a multiblock: the footprint, the height, which block is the core, and where the core sits. A structure file from the user settles this.
- **Mod.** Namespace, Minecraft and NeoForge version (1.21.1 is assumed when unsaid), and texture and model folder names if the mod has them.
- **Style.** Reference images, the project palette, texture density (16 px per block, or 32 for detailed items), and how it should feel. Read `references/style.md`; look for an existing `style_<project>.md`.
- **Motion.** What moves, about what pivot, and what drives it (one shared angle or separate ones, slow or fast).
- **Glow.** What glows, how strong, and when (always, or only while working).
- **Variants.** Stages, tiers or states (for example growth stages, or empty and full).
- **Budget.** Faces per frame. Defaults: about 1 500 for a block, 3 000 to 5 000 for a hero item, 12 000 for a large animated multiblock.

Two more rules:

- **Fixed deliverables win.** When the request fixes file names, folders, sheet sizes, a header comment, or how glow is stored, follow it exactly and add a check for each fixed item. Skill defaults apply only where the request is silent.
- **Out of scope parts.** Name them at the start, and do the rest.

### 2. Concept image: always, before the model

Copy `templates/concept.py` and build 2 to 4 labelled blockouts in flat colours that differ in the things still open (overall shape, where details sit, how ornate). Send the sheet together with the questions of step 1, and ask which option to build. Every panel carries its own label, so camera angles cannot mix them up. For 2D work and Java model textures, a rough enlarged mock-up does the same job.

Wait for the choice before building. When the user picks parts of several options, restate the combined choice in one line. A small change to an approved model needs no new concept.

### 3. Build the hero version first

When there are stages, tiers or sizes, finish the largest or final one first. Get it approved, then derive the others from it as scaled or trimmed versions of the same code.

### 4. Generator script

Copy `templates/new_model.py` (3D) or `templates/new_textures.py` (2D) as `gen_<name>.py`, next to a copy of `scripts/mdl`. Keep these rules:

- **Units and origin.** Units are px; one block is `UNIT` px. The origin is the minimum corner of the core block, so a block centre is (8, 8, 8). Multiblock parts are written in core coordinates.
- **Materials and glow.** Only two materials: `m_0` (normal) and `m_1` (glow). Glow lives in separate `<name>_glow` models and uses only the palette's glow colours. Glow colours never appear on `m_0` faces.
- **Glow storage.** Default: separate `<name>_glow` models on the same sheet. When the request wants one OBJ with a glow sheet in texture slot 1, use two-sheet mode: `Mesh(name, atlas, glow_atlas=...)` and `Pack(..., glow_texture=...)`.
- **Decals.** A glow face that lies on a surface is lifted along the normal by 0.04 to 0.06 px (`decal()`). Two same-facing faces must never share a plane.
- **Moving parts.** Every moving part is its own model with a pivot. Repeated or animated parts get a JSON table, written with `Pack.table`: `pos`, `quat`, `phase`, `ratio`, and the name of the angle that drives it. Also bake a still version of the parts so the table can be checked against it.
- **Faces.** Triangles and quads only. Count faces against the budget and print the counts.
- **Reruns.** The script deletes and rewrites its own output folder, so every run is clean.
- **Atlas.** Register the largest size of a tile key first. Use 256 or 512 px for large models, and keep a note of the rows used.

### 5. Check script: everything must pass

Copy `templates/check_model.py` as `check_<name>.py`. The generic checks run on any pack: format, UVs, glow texels, overlaps, bounds, table rebuild, gear meshing. Add checks for what this model can get wrong (see `references/checks.md`):

- keep-out zones from the code, such as a clear area where the renderer draws something (`points_in_boxes(sample_points(faces), [box])`)
- every deliverable the request fixed: file list, header comment, JSON keys, sheet sizes
- moving parts against the static body (`sweep_profile`, `inside_gear_sweep`)
- nested turning shells (`radial_range`)
- the space the model may use
- face budget

A check has to be able to fail. For gear meshing, `meshing_sensitive` shifts a gear by half a tooth and expects a failure. For new kinds of checks, do the same once by hand: break the input, see the failure, then restore it.

Never weaken a check to make it pass. When a limit cannot be met, report it to the user with the measured number.

### 6. Preview sheets, and look at them

Draw a day view, a night view (glow), the back, a detail view, and one animation pose (parts turned by a known angle). Big structures also get a top view. **Open the PNG and look at it before sending.** Compare it with the concept and the user's latest request; fix what looks wrong and rerun. Words like "faint", "subtle" or "heavy" are not checked by any script: judge them on the sheet, and print a number for them (for example, the share of lit texels) so the user can ask for more or less.

### 7. Deliver

- Write the README from `references/readme_template.md`.
- Zip with `Pack.zip()`. **The zip always carries the generator and check scripts** (`gen_<name>.py`, `check_<name>.py`, in a `scripts/` folder), so the model can be changed later without the session that made it. Send the zip and the preview sheets.
- The reply states, in this order:
  1. what was built
  2. the parts and models
  3. faces per frame (normal and glow) against the budget
  4. sizes and pivots that matter to the user's code
  5. what the checks proved
  6. limits and anything over budget or outside the allowed space
  7. that it was not loaded in game
- Ask any open question as its own last line.

### 8. Iterate

- Before changing a generator, copy it to `scratch_gen_<name>_vN.py`.
- Change only what was asked, then rerun the generator, the check and the preview.
- Report what changed as numbers (faces, sizes, speeds).
- Renamed or removed models must be stated plainly, because the user's Java code refers to them.
- When the user's change breaks an earlier limit, say so.

## Hard rules

- Do not claim anything was tested in game.
- Do not fake numbers. Every number in a reply or README comes from a script run on the written files.
- Every face's material, UV and texel colours must pass the read-back check before delivery.
- When a check fails, fix the model or report the failure. Do not loosen the check silently. If the tolerance itself was wrong, explain why in the code comment and in the reply.
- Keep the user's names (namespace, model names, angle names) stable across iterations unless they ask to rename.
- Keep the project's style decisions in a `style_<project>.md` next to the scripts, and reuse it on the next model.
