# Moving parts

The models are still meshes. Motion happens in the user's renderer (a block entity renderer). The pipeline's job is to give each moving part:

- a separate model in the right coordinates
- a pivot
- numbers for a correct and collision-free motion

## Pivots and tables

- **A part that turns as a whole** (a ring, a cage layer, a crystal) is written in place. The README says: translate to the pivot, rotate about the axis, translate back, draw.
- **A part that repeats** (gears, pylons, planets) is written once at its own origin, plus a table row per copy:

```json
{"name": "drive", "model": "<ns>:block/<name>_gear_large", "pos": [0.3125, 0.5, 0.94375], "quat": [x, y, z, w],
 "phase": 0.0, "ratio": 1.0, "angle": "gearAngle",
 "gear": {"teeth": 8, "module_px": 0.5, "thickness_px": 0.6}}
```

  Draw it as `translate(pos) * rotate(quat) * rotateY(phase + ratio * angle)`, then the model. `pos` is in blocks, `quat` is x, y, z, w (JOML `Quaternionf`), and angles are in radians.
- **Baked copy.** Also write a still copy of all rows (`gears.bake`) as one model, `<name>_gears`. The check proves that the table rebuilds it exactly, and the user can draw the baked model for a cheap still version.

## Rotation conventions

- **rotateY.** `lib.rot_y(p, phi)` is JOML's `rotateY(phi)`: a point at polar angle θ in the XZ plane, measured from +X toward +Z, ends up at θ - φ.
- **Frames.** `lib.frame(n)` gives two unit vectors square to a normal, stable near the poles. `lib.quat(ex, ey, ez)` turns a frame into a quaternion and is exact for half turns.
- **Rodrigues.** `lib.rot_axis(p, axis, ang)` turns a point about any axis; use it for cage layers and orbits.

## Angles and speeds

- **Groups.** Group parts by who drives them, and give each group one angle name in the table (`angle` field). The user advances each angle at its own speed, so slow pillars and a fast sphere need no code change.
- **Defaults.** Write a suggested speed per angle (degrees per second) in the table and the README. Gears turn at `ratio` times their angle.
- **Driven parts** have no free speed. For example, a crystal turned by a gear uses `rotateY(ratio * angle)` of that gear's angle.

## Gear maths (`mdl/gears.py`)

- **Size.** Pitch radius = `module * teeth`, tip = pitch + 0.8 module, root = pitch - module. The default module is 1.25 px (16 px per block).
- **Meshing.** Gears mesh only with the same module, at centre distance `module * (N1 + N2)`.
- **Ratio.** A driven gear's ratio is `-(N_driver / N_driven)` times the driver's ratio for a parallel pair. `mesh_pair` works out sign, ratio and phase for any pair, given the pitch point.
- **Crown pairs.** Two crossed axles work when both pitch circles pass through the same point with parallel tangents. For example, a flat gear at height y with a vertical gear whose bottom tooth reaches y + thickness / 2. Spur teeth at a right angle are a look, not true bevel geometry; say so.
- **Ring and pinion.** A large ring gear and a pinion are an ordinary pair with the ring's tooth count. With k pinions spaced evenly, the ring's teeth must divide by k, or the copies need their own phases.
- **Stacks.** Gears on one axle share an angle and ratio; stack them along the axle with a gap of at least 0.3 px.
- **Phase.** Give gears that don't mesh with anything a random phase, so they don't all look aligned.

## Nested turning shells (armillary cages, orbit rings)

- **Radius ranges.** Each shell keeps its own radius range about the shared centre. Then any rotation axis and speed is collision-free. Hung parts (gears on the inside of a rib) count in the shell's range.
- **Measure, don't assume.** Get each shell's (nearest, farthest) distance with `check.radial_range` on the written files.
- **Gaps.** Require a gap of 0.3 px or more between neighbours, and report the gaps. A brief may ask the gaps to grow outward; check that too.

## Bob, sway, float

Give an amplitude and a period in the table, and test the sweep at both ends of the motion (see `check_model.py`, crystal bob).
