# Nether module connection contract

Each module lives inside a 48 x 48 block cell. Every open side has the same
24-block-wide, two-block-thick floor: transverse coordinates **12 through 35**.
Closed sides must not reach the cell boundary. Module blocks must stay inside
their cell, including after rotation, so vanilla chunk references cover them.

The width is even because the cell is even: rotating an odd-width corridor in a
48-block cell otherwise moves its edges by one block.

| Template | Authored size X/Y/Z | Base exits | Unrotated origin in cell X/Z |
| --- | --- | --- | --- |
| bridge | 24 / 2 / 48 | North, south | 12 / 0 |
| corner | 36 / 2 / 36 | East, south | 12 / 12 |
| crossroads | 48 / 2 / 48 | All four | 0 / 0 |
| dead_end | 24 / 2 / 24 | North | 12 / 0 |
| stairs | 24 / 14 / 48 | North (low), south (high) | 12 / 0 |
| three_way_crossroads | 36 / 2 / 48 | North, east, south | 12 / 0 |

`NetherMegaStructure.placementFor` rotates the template origin together with the
whole virtual cell, using the inclusive cell maximum 47. Do not independently
recenter cropped templates after rotating them. In particular, the broad sides
of the corner are its inner elbow; its narrow east/south tips are its exits.

The base floor starts at Y=46. The stairs preserve their authored step/landing
profile and finish 12 blocks higher, joining the Y=58 floor.

## Stairs and supports

Stairs are now selected in every sector with a valid candidate (previously only
15% of sectors even attempted selection). There is still at most one stair per
sector. The lifted branch must not touch an external sector connection, and the
stair must separate the low and high branches. Horizontal occupancy and all
sector-border connections remain unchanged. The regression sample goes from
19 to 119 stair sectors among 1,124 nonempty sectors, about 6.3 times as many.

Support selection uses the four immediately neighbouring **48-block cells**,
including cells across sector borders. A missing neighbouring cell, or an
entirely empty neighbouring sector, selects `pillars_1` unconditionally. If all
four neighbouring cells contain modules, an independent seeded 50/50 decision
selects `pillars_2` or no supports. This roll is per module, not per support copy.

Each supported module gets one support copy per exit: one for a dead end, two
for a bridge/corner/stairs, three for a T, and four for a cross. Copies occupy
separate 18-block-long exit bays and rotate toward those exits. The authored
`pillars_1` is 9x47x18; `pillars_2` is 9x47x9 and is centred within the same bay.
`pillars_3` (5x47x5) is preserved but unused until its selection rule is specified.

Support caps embed in the bottom platform layer (Y=46 or Y=58), not the walking
surface. The ground-floor support starts at Y=0. On the second floor only the
existing bottom shaft footprints are continued down to Y=0. Under stairs, cap
columns extend to the actual underside of each step. Existing bedrock is skipped,
not replaced, and no surrounding air is carved. All support blocks stay under
their owning module and inside its cell.

The original NBT files are never rewritten. Derived support templates are built
in memory, cached, placed before the corresponding floor, and reconstructed from
the saved piece's `MegaSupport` metadata when a world is loaded.

## Verification

Run `gradlew.bat worldGenerationChecks`, or `gradlew.bat build` (which includes it).
The checks use the real Minecraft NBT loader, rotation and bounding-box clipping,
and the production layout/placement methods. They check all masks, stairs in all
four directions, both floor heights, negative coordinates, chunk edges, matching
neighbour pairs, and seeded layouts across sector boundaries.

A top-down atlas of all module orientations is written to
`build/world-generation-checks/module-atlas.png`.
Support plan/side views are written to `support-atlas-pillars_1.png` and
`support-atlas-pillars_2.png` in the same directory. Checks cover 228 support
assemblies, cap contact, continuous foundations, cell/chunk bounds, support
selection across sector borders, the 50/50 distribution and bedrock protection.

The check task also exports `smoke-expected.nbt` for seed 1, sector (2, -1),
blocks X=288..431, Z=-144..-1. After generating and saving that area in an isolated
test world, run `python scripts/check_nether_support_smoke.py <world-directory>
build/world-generation-checks/smoke-expected.nbt` to compare real saved chunk
blocks and support-piece metadata. This is read-only. The smoke sample checks
14,088 block entries, including ground foundations, stairs and floor two.

`scripts/normalize_nether_templates.py --write` is an opt-in migration for the
simple nether-brick test assets. It saves originals in `build/nbt-before-seam-fix`.
Do not run it on future detailed builds: use the connection contract and checks
to validate those assets instead.

Test changes in a fresh world. Existing chunks retain their old blocks, and
boundaries between old and new generation are not retroactively repaired.

## Creative-world defaults

New creative worlds start at noon (6000), clear weather, with `doDaylightCycle`
and `doWeatherCycle` disabled. These are persisted vanilla gamerules, not a timed
weather command. The hook runs during initial spawn setup only; loading an
existing world or changing its game mode does not reset its time or weather.
