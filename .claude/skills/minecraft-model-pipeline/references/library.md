# `mdl` API reference

Copy `scripts/mdl` next to the generator and `import mdl`. Units are px. Painters are `f(u, v, w, h) -> (r, g, b) | None`.

## lib

| Name | Use |
|---|---|
| `X, Y, Z, TAU, unit(v)` | Axes, 2π, normalise. |
| `hn(x, y, s)` | Hash noise 0..1 for integers. |
| `vnoise(u, v, seed, cell, period)` | Smooth 2D noise; `period` makes it tile. |
| `n3(p, seed)` | Smooth 3D noise (patchy breakage, variation by position). |
| `Palette.preset(name, **ramps)`, `palette[name]`, `palette.glow`, `assert_no_glow()` | Ramps (dark, mid, light) and glow colours. Presets: `arcane_clockwork`, `neutral`. |
| `flat(c)`, `bevel(ramp)`, `speckle(ramp, seed, cell, spots, period)`, `grain(ramp, along, seed)`, `glyph(rows, on, off, alt)`, `stripes(c0, c1)`, `over(top, base)` | Painters. A colour tuple passed as painter = flat colour. |
| `Atlas(size, fill)`, `.get(key, w, h, painter) -> (U, V)`, `.rows_used()` | Shelf-packed texture sheet; a key is painted once. |
| `Mesh(name, atlas, glow_atlas=None)`, `.quad(mat, pts, key, painter, hint, uax, vax, tag)`, `.poly(mat, pts, uvs, hint, tag)`, `.transform(f)`, `.copy(name)`, `.bounds()` | Faces. `quad` maps 1 texel per px along `uax`/`vax`, and flips winding to agree with `hint`. |
| `metal(ramp)`, `skin(key, painter, py=..., nx=...)` | Box face specs. Faces: `+x -x +y -y +z -z`, `*` = default. |
| `box(m, c, ex, ey, ez, spec, skip)`, `abox(m, x0, x1, y0, y1, z0, z1, spec, skip)` | Oriented box by half-axis vectors; axis-aligned box by corners. |
| `prism(m, c, axis, r, n, h0, h1, side, top, bottom, phase, round_top=(key, painter))` | n-gon cylinder; `round_top` maps one round tile (dials). |
| `ring(m, c, axis, r_in, r_out, h0, h1, n, top, bottom, outer, inner, a0, a1)` | Annulus or arc, with end caps for arcs. |
| `tube(m, pts, radii, n, key, painter, cap_start, cap_end)`, `frustum`, `cap` | Swept tube along a polyline (branches, pipes); rings and fills. |
| `gem(m, c, r, ry, cols, mat, sides)` | Double pyramid: crystals, planets, shards. |
| `card(m, c, nrm, e1, w, h, key, painter, both)` | Flat cutout plane, two-sided: leaves, flames, sigils. |
| `decal(g, pts, hint, key, painter, lift)` | Glow face lifted off a surface. |
| `ngon`, `frame(n)` | Points on a circle; two unit vectors square to n. |
| `catmull(P, t)`, `bezier(p0, c1, c2, p3, t)`, `keys(K, t)` | Curves and keyframe lookup. |
| `rot_y(p, phi)` (JOML rotateY), `rot_axis(p, axis, ang)`, `quat(ex, ey, ez)`, `qrot(q, p)`, `r5(v)` | Rotations and rounding for tables. |

## gears

| Name | Use |
|---|---|
| `make_gear(atlas, name, N, metal, hub, glow, module=1.25, th=2.0, spokes=0, holes=False)` | Returns `{"mesh", "glow", "spec"}`. Axle +Y, body y 0..th, boss to 1.5 th. |
| `spec(N, module, th)` | Pitch, tip, root, tooth width. |
| `solid(spec, x, y, z)` | Inside-test used by the checker. |
| `place(gm, O, axis, e1, phase, ratio, angle, name)` | A gear instance. |
| `mesh_pair(a, b, pitch_point)` | Sets b's phase, ratio and angle to mesh with a. Parallel or crossed axles. |
| `bake(p, "mesh" or "glow", ang)` | Faces of a placed gear. |
| `row(p, model_ref, unit_px)` | Table row (pos in blocks, quat, phase, ratio, angle, gear spec). |

## pack

| Name | Use |
|---|---|
| `Pack(out, ns, texture, kind="block", sub="", unit=16, mtl="model.mtl", clean=True, glow_texture=None)` | Output folder; deletes `out` first when `clean`. `glow_texture` = two-sheet mode. |
| `.write_model(mesh, render_type=..., parent, display, overrides, extra, header)` | OBJ + wrapper JSON. |
| `.item_from_block(item, block_model, display)`, `.blockstate(block, block_model)`, `BLOCK_DISPLAY` | Item JSON that shows a block model; single-variant blockstate (on request). |
| `.write_texture(atlas)`, `.table(name, obj)`, `.readme(text)`, `.zip()`, `.ref(name)` | Texture, tables in `tables/`, README, zip, resource location. |
| `display_for(r_blocks)` | Item display transforms. |

## check

| Name | Use |
|---|---|
| `Report()`, `.info`, `.fail`, `.expect(cond, msg)`, `.finish()` | Collect results; exit code. |
| `load_pack(out, unit, glow, report)` -> `{name: Model}` | Read back and format-check every OBJ model. `Model.faces` = (mat, verts, uvs); `.tex`; `.points()`. |
| `check_texture(path, report, size, cutout, glow, may_glow, only)` | Texture rules; `only` = allowed colours (glow sheets). |
| `overlaps(faces)` | Z-fighting pairs. |
| `bounds(faces)`, `radial_range(faces, c)`, `face_min_dist(v, c)` | Extents. |
| `from_row(row, faces, unit, ang)`, `table_matches_baked(rows, M, baked, report, unit, suffix)` | Tables. |
| `mesh_interference(ra, rb)`, `meshing_sensitive(ra, rb)` | Gear meshing and the proof that the test sees errors. |
| `sweep_points(row)`, `inside_gear_sweep(row, pts)`, `gears_clash(ra, rb)`, `points_in_boxes(P, boxes)` | Gear sweeps. |
| `sample_points(faces)`, `sweep_profile(faces, pivot, axis)`, `profile_hits(profile, pts, pivot)` | Parts turning about an axis against static points. |

## render

| Name | Use |
|---|---|
| `faces_of(model or Mesh, tex, xf)` | Renderer faces from a read-back model or an in-memory mesh. |
| `flat_quad(pts, colour)`, `floor(c, half, y)` | Stand-ins and floors. |
| `render(faces, yaw, pitch, size, scale, centre, night)` | One image. |
| `fit(faces)` | Centre and scale that frame the faces. |
| `sheet(views, cols, size, path, small)` | Labelled multi-view sheet. |

## tex2d

| Name | Use |
|---|---|
| `Canvas(w, h)`: `.px`, `.paint(x, y, w, h, painter)`, `.rect`, `.line`, `.circle`, `.glyph`, `.bevel_rect`, `.frame(x, y, w, h, lit, shade)`, `.outline(c)`, `.shade_edges(light, dark)`, `.blit`, `.save` | Pixel art. |
| `noise_fill(ramp, seed, cell, period=16)` | Tiling fill for block textures. |
| `Gui(w, h, sheet)`: `.panel(painter)`, `.slot(x, y, role, ramp, size)`, `.player_inventory(x, y)`, `.sprite(name, w, h, painter)`, `.mark(name, x, y, w, h)`, `.layout(name)` | Container screens. |
| `arrow(w, h, body, edge)` | Progress arrow painter. |
| `Pack2D(out, ns)`: `.block_texture(name, canvas, frames, frametime)`, `.item_icon`, `.gui(name, gui)`, `.particle(name, frames)` | Writer. |
| `check_2d(pack, report, glow, glow_ok, sizes)`, `preview_2d(pack, path)`, `upscale(img, k, grid)` | Checks and preview. |

## javamodel

| Name | Use |
|---|---|
| `JavaModel(class_name, package, layer_ns, layer_path, tex_w, tex_h)` | One Java entity-style model. |
| `.part(name, parent, pivot, rot)` -> `Part`; `Part.box(tex, origin, size, paint, mirror)` | Parts and cubes. `paint` = painter or `{face: painter, "*": painter}`; faces `east west down up north south`. |
| `.paint(variant)` | Texture image in vanilla box-UV layout. |
| `.java(anim_methods, imports, javadoc)` | Class source text. |
| `.faces(tex, pose)` | Preview faces for a pose `{part: {"rot": (x, y, z), "pivot": (x, y, z)}}`. |
| `.uv_report()`, `.check(report, java_src, required)` | UV use, part names, braces. Not a compile. |
