# Checks

Every check reads the written pack, not the generator's memory. A check script ends with `Report.finish()`, which prints `ALL CHECKS PASSED` or `CHECKS FAILED` and sets the exit code. Deliver only after a pass.

## Generic checks (run on every pack)

| Check | Function | What it proves |
|---|---|---|
| Wrapper and files | `load_pack` | Every `neoforge:obj` JSON has `flip_v` true, and its OBJ, `.mtl` and texture exist. |
| Face format | `load_pack` | Triangles and quads only, no degenerate faces. |
| UVs | `load_pack` | Every texture coordinate is inside the sheet. |
| Glow separation | `load_pack(glow=...)` | Every face is sampled at 32 x 32 points. No `m_0` face touches a glow colour, every `m_1` face uses only glow colours, and no face is wholly transparent. |
| Texture | `check_texture` | Size, alpha 0/255 only for cutout, no glow colours in textures that must not glow. |
| Z-fighting | `overlaps(faces)` | No two same-facing faces in one plane share area. Run it on each group drawn together: a model with its glow, a cage with its gears, a pillar with its moving parts. |
| Bounds | `bounds`, `radial_range` | The model stays inside its allowed box, or its radius range about a pivot. |
| Tables | `table_matches_baked` | `pos + quat + phase` rows rebuild the baked model to within 0.01 px. Check the glow copy too. |
| Meshing | `mesh_interference` | Tooth samples of each meshing pair stay out of the other gear through two tooth periods. |
| Sensitivity | `meshing_sensitive` | The same test fails when the second gear is turned half a tooth: proof the meshing check can see an error. |
| Budget | face counts | Faces drawn per frame, normal and glow separately, against the budget. |

## Model-specific checks (add what this model can get wrong)

| Risk | How |
|---|---|
| A zone the code needs clear (where the renderer draws a book, an item, a beam) | `points_in_boxes(sample_points(faces), [(x0, x1, y0, y1, z0, z1)], eps=0.001)` must return nothing. |
| A required flat surface | Sample points exist at that height inside the zone. |
| Deliverables fixed by the request | File list exists, header comment matches, JSON keys and sheet sizes match. |
| A part turning about an axis hits the body | `sweep_profile(part, pivot, axis)` then `profile_hits(profile, sample_points(body), pivot)`. Repeat at both ends of any bob. |
| A gear sweeps through the frame | `inside_gear_sweep(row, sample_points(frame))`, or `sweep_points(row)` with `points_in_boxes(P, boxes)` when the generator records its solid boxes. |
| Two gears that should not touch | `gears_clash(row_a, row_b)` for every pair that is neither meshing nor on one axle. |
| Nested shells | `radial_range` per shell; then the gaps between neighbours are at least 0.3 px, and growing outward if the brief says so. |
| A free middle (room for an item or a tree) | The nearest shell distance must exceed the inner object's farthest point, plus its own motion. |
| Repeated copies (four pillars) | Check one copy fully; state the symmetry that makes the others equal (for example, 76 ring teeth = 4 x 19). |
| A ring or wheel through brackets | Sample points on the ring at many angles against the bracket boxes. |

## Making checks trustworthy

- **Break it once.** Every new kind of check must be seen to fail once: shift a phase, move a part into the body, set a glow colour on a normal face. Then restore the input. `meshing_sensitive` does this automatically for gears.
- **Tolerances are design numbers.** Write each one next to its check with a comment saying why (for example, "0.15 px: tooth corners of the large wheels"). Never raise one to get a pass without telling the user.
- **Measured numbers go into the README.** Radius ranges, gaps, bounds and face counts are printed by the check, not copied from the generator's intentions.

## Previews are checks too

A pass does not mean the model looks right. Look at every preview sheet before sending. Look for:

- parts floating free
- parts hidden inside others
- glow on the wrong side
- textures upside down or stretched
- a silhouette that does not match the concept
