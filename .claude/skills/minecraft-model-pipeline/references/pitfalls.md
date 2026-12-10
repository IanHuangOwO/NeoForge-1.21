# Pitfalls met before, and their fixes

| Symptom | Cause | Fix |
|---|---|---|
| `AssertionError: atlas key 'foot' first registered 4x2, now asked for 3x2`, or for a larger size | The same tile key was used for faces of different sizes; the first registration set the tile size. | Register the largest size first (`AT.get(key, w, h, painter)` before building), or use separate keys. |
| `atlas full` | Too many unique painted tiles. | Reuse keys for faces with the same look, use flat colours for small faces, or a 512 atlas. |
| Overlap check fails between a glow face and its base | The glow copy lies in the base face's plane. | `decal(..., lift=0.05)`, lifted along the face normal (not along an axis). |
| Overlap check fails between stacked parts (a boss on a bar, two gears on one axle) | Touching faces share a plane. | Leave a 0.1 to 0.3 px gap, or skip the hidden face. |
| "Faces that sample only transparent texels" on thin glow faces | The tile is wider than the painted line, or the painter returns None at the sampled points. | Paint the whole tile, or make the face match the painted area. |
| "Texture coordinates outside the sheet" on a gear cap | The square cap tile was sized to the tip radius, but tooth corners reach further. | Size the tile to `hypot(tip, tooth_half_width)`, as `make_gear` does. |
| Table does not rebuild the baked model (off by whole px) | A quaternion conversion lost a half-turn frame (w close to 0), or a frame flipped near a pole. | Use `lib.quat` (picks the largest component) and `lib.frame` (stable near ±Y). |
| Gears pass the meshing check but look wrong | The check could not see errors (wrong local frame for one of the parts). | `meshing_sensitive` must return True. If it does not, the test is broken; fix the test first. |
| Gears interfere | The phase was set by hand. | Always use `mesh_pair(a, b, pitch_point)`. The pitch point lies on both pitch circles. |
| A turning part touches the body only at the end of its bob | The sweep was checked at rest only. | Check the sweep at both ends of the motion. |
| A moving part sits outside the allowed space after rotation | The bounds were measured at rest only. | Bound turning parts by their radius about the pivot, not their box. |
| A model grows past its limit after a change | Leaves, shards and decorations were added without a bound. | Clamp them toward the centre in the generator, and keep the bound check in the check script. |
| The face count creeps over budget after small requests | Every extra gear or detail adds 50 to 200 faces. | Print counts every run; report the new total against the budget in the reply. |
| Labels on a concept sheet name the wrong option | One label image was drawn for the whole sheet while camera yaw reversed the order. | `render.sheet` draws a label inside every panel. |
| The user says the outside is "a mess" | Too many thin parts at every radius. | Fewer, thicker, sparser parts outward; record it in the style file. |
| Colours clash (gears vanish against their cage) | The part shares the ramp of what is behind it. | Use a contrasting ramp for parts on a frame (copper gears on brass, brass on copper and bronze). |
| A dark ramp looks black in the preview | Dark ramps lose detail at Minecraft brightness. | Keep the mid tone at a luminance of about 90 or more for large surfaces. |
| Checks pass but "faint" glow covers most of the surface | No script checks subjective words. | Look at the night panel; print the lit-texel share and keep it under about 30% for "faint". |
| A decoration sits a fraction of a px inside a keep-out zone | Round parts (n-gons) reach further than their nominal position suggests. | Keep the keep-out check; move the part, do not widen the tolerance. |
| A slot overlap is missed for a big output slot | The check assumed 18 px frames. | Slots record their frame size; `check_2d` uses it. |
| `rm -rf` of the output folder blocked by a safety check | A wildcard or variable in the path. | `Pack(clean=True)` removes only its own `out` folder from Python; run tests in new folders instead of wiping old ones. |
| Java model: overlap check fails on parts copied from vanilla (book pages, flip pages) | Vanilla keeps some faces 0.005 to 0.02 px apart; the overlap check groups planes within 0.01 px. | Keep the vanilla numbers for a drop-in model, test each half with `skip`, and list the inherited cases in the README. Move only your own added cubes at least 0.02 px off any face. |
| Java model: decoration appears on every tier | Geometry is shared by all tier textures. | Separate parts plus `setTier(int)` setting `visible`. |
| A generator gives other output on another computer (parts move, `vt` counts differ) | `math.sin`, `cos`, `atan2`, `acos` differ in the last bit between C libraries (glibc, macOS, Windows). Choices made by comparing floats that are equal in theory (farthest point, ties, `int()` of a float) then go another way, and values on a rounding edge are written one digit apart. | Round before comparing (`round(x, 9)`), break ties by list order, use `int(round(x, 6))` instead of `int(x)`. Once a layout is approved, write the chosen items into the generator as a fixed list. Compare reruns with a tolerance of the written precision. Test by nudging every `math` result by one bit (`math.nextafter`) and rerunning. |
| Output lands in the repo root, not `docs/art/<name>/` (EnchantMod smoke test, 2026-12-08) | The templates write cwd-relative paths. | Run from inside `docs/art/<name>/` with `PYTHONPATH` pointing at the skill's `scripts/`. |
| Java preview cropped at the top (same test) | The hinged-box open pose does not fit at `size=420`. | Check the framing of every pose on the sheet; raise the size or move the camera. |
| Left and right swapped on a facing block (EnchantMod scribing table, 2026-12-08) | With the front at -z (facing north), the player's right is -x; a top view with the front at the bottom shows +x on the viewer's left. | Name sides in the player's terms, mark the front with a coloured floor strip, and use `yaw=160, pitch=30` (front view) and `pitch=89, yaw=180` (top view, front at the bottom). |
| `prism(..., side=None)` crashes | No side painter given. | For a flat disc use `cap(m, ngon(...), Y, key, painter)`. |
| A second generator's files vanish from a shared pack | `Pack(clean=True)` in the first generator deletes the folder. | Run the generators in a fixed order (scribing table: table, then book, then check) and say so in the README. |
| Height bands mix parts in a check | `sample_points` cannot tell parts apart by height alone. | Measure a flat part from its faces: the largest face with all corners at one height. |
| The top surface found as the plinth's top | "Largest flat face" picks the widest one, not the top. | Find a top as the highest flat face wider than 8 px. Measure the reference height from the files and express other checks relative to it. |
| A frame check breaks when the rim width changes | Fixed neighbour rows tested. | Walk texels from the area outward until the frame colour is met. |


## Animated and tiling 2D textures (orichalcum, 2026-12-10)

- `Pack2D._save` writes only `frametime`; a `frames` list, `interpolate` or a subfolder needs a hand-written `.mcmeta`. It also writes a model JSON unless `model=False`.
- With `interpolate`, a held rest frame blends towards the next entry for its whole time: list the rest frame twice (long, then short) to hold it.
- Texture animation runs on one global clock: every stack and every placed block plays the same frame. A pulse that travels exactly one tile length per cycle reads as one current across a wall.
- Seamless connected lines: make each line a closed loop on the wrapped tile and check edge partners from the image. A tile that sends bundles through all four edges repeats as a grid on a wall; keep one direction dominant.
- High-contrast lines on a storage block read as a woven lattice; tone-on-tone lines (one ramp step lighter than the metal) do not. With a shaded finish, paint a line at the lightest level among itself and its neighbours, and keep body, line and pad colour sets disjoint.
- Procedural cube clusters at 16 px come out as round lumps; a hero item icon needs a hand-drawn pixel map (staggered boxes, light, middle and dark faces, dark seams).
- The vanilla ingot's top face is about 36 px (3 px high): state that before promising a pattern on an ingot.
- Hue under 45 degrees is a usable script test for "copper, not gold".
- The art venv is `docs/art/.venv` (`../.venv/bin/python` from an art folder), with `PYTHONPATH` set to this skill's `scripts`; system `python3` has no numpy.
