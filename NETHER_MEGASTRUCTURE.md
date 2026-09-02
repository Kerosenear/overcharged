# Nether megastructure: foundations, platforms and architecture

Default-biome starts use `nether_megastructure/layout/*_small`, `layout/platform`
and the selected `base/*` foundations. The `pathways` biome uses the five
`*_extra_small` layouts and only `base/pillars_9/pillars_9`; `old_city` uses
the ordinary `*_small` layouts, the same pillars_3/7/8 rules as default, and its own ruin decor.
`pipes` uses extra-small layouts, pillars_9 and the exclusive visible `pipes/pipe`
architecture set in long, one-sector-wide chains.
`test_structure` assets remain available
only for old saved pieces. `pillars_2` is temporarily disabled (interior chance 0).
`pillars_1` and `solid_inner_corner` are not selected by the new planner.
Architecture and context-aware decor remain distinct logical layers. Fresh
architecture-bearing modules compose those layers before erosion; closed-zone
doorways and rooms participate in the same assembly. Old-city decor stays separate.

## Room towers and foundation variants (2026-08-31)

Every selected room in the six room-capable architecture sets independently has
a 10% chance (50% on floor 2) to use `architecture/room/tower_1` or `tower_2`, equally weighted.
This overrides only that room's design, not the surrounding architecture zone.
Both authored 17×48×17 templates retain their piston. The template starts two
blocks above the layout origin, on a 17×17 floor: the ordinary room's 19×19
wall perimeter is NOT added. Only narrow connecting thresholds extend outside it.
The planner detects adjacent six-wide layout walks and evaluates all four tower
rotations. The supplied dead-end reference defines a four-wide shifted entrance,
three-block headroom and a widened, two-deep vestibule joining the old inner
corridor. The authored entrance is preferentially turned toward the primary walk;
secondary connections use stair-safe minimum-cut routes when needed. The low
decorative soffit can be removed, but walking stairs (including bottom/double
slabs), block entities and the piston pedestal are protected. This may produce a
new door or multiple connected doors, not necessarily the authored south entrance.
Unused short authored entrances are sealed. Exterior doorways/roof transitions
stay outside the tower; their six-wide bays align with the module's facade.
Tower connections use doorway variant 2: its four-wide opening fits the
four-wide entrance without cutting a jamb (variant 1 is only two-wide).
Alley trees and intersecting open_1 ornaments are handled as complete objects,
before either tower is composed, including modules containing two rooms.
Ordinary rooms also receive only a 17×17 procedural floor plus their connecting
thresholds, not an extra 19×19 plinth. Their authored 19×19 NBT walls, windows and
ornaments are retained; there is no separate procedural perimeter wall to remove.
Room loot uses the upper terrace (local Y=48), retaining the existing loot odds,
wall-side placement and two-chest-per-module limit. If erosion removes all safe
upper positions, it does not move the chest downstairs.

`planning.rooms.tower_chance` defaults to `0.10`,
`planning.rooms.floor_two_tower_chance` to `0.50`, and
`planning.rooms.solid_small_chance` to `0.20`. Every tower room gets the new
17×47×17 `base/solid_small`; ordinary rooms use it 20% of the time, otherwise
keeping the biome's pillar family. The room foundation reaches the existing
ground baseline, including floor 2. Tower rooms do not host crystal-tower decor.
Assembly NBT version 3 saves `RoomVariants` (two bits per slot) and `SolidRooms`.
The older `TowerRooms` field still means exclusive **crystal** decor rooms.
Missing fields in old saves default to ordinary room designs/foundations.

Platform solid foundations choose `solid_pattern_1` or `solid_pattern_2` with
equal probability, deterministically per connected same-floor platform cluster;
all its members and exposed faces share the choice across sector/region boundaries.
Pillars_6 substitutions do not split the cluster used for pattern selection.
Pattern 2's opposite authored orientation is normalized by a 180-degree turn,
including block states, before the face rotation.
Both cut only one block into the 48-square core. Pattern 1 protrudes
one block; the three-block-thick pattern 2 protrudes two. Shared solid faces stay
closed. Both patterns are raised two blocks without moving the core or bedrock
baseline. Their topmost blocks inside the 48×48 platform footprint are omitted.
A facade-only placement processor lets the remaining relief replace only air or
lava, preserving existing layouts, architecture, decor and other solid objects.
The receiving-sector overflow uses the same low placement priority.
Expanded piece bounds and receiving-sector overflow strips handle either
width. `SolidPattern` and `MegaSolidPadding` preserve the variant and origin on
reload; old pieces retain pattern 1 and their original offset.

Automated geometry/statistics/regression checks, without launching a game client:

```powershell
.\gradlew.bat assemble worldGenerationChecks --args=room-expansion
```

Checks cover 432 tower/style/slot/rotation cases, roof-only loot, both foundation
heights, both patterns with all connected-neighbor masks, chunk clipping, saved
choices, connected-cluster consistency and probability distributions. The fixture
`src/worldgenCheck/resources/references/tower_dead_end.nbt` preserves the supplied
reference unchanged; checks compare its 5,202 low-level voxel positions across
six architecture sets (ignoring random cracked-brick substitutions). Ordinary room
checks reject added floor outside the 17×17 pads and connecting thresholds.
Private test copies substitute a beacon
for the custom piston block because these checks do not initialize Fabric's block
registry; the source NBT and in-game block remain unchanged. Generated piston
NBT clears the author's `FiredAt` clock instead of importing another world's cooldown.
New generation rules do not rebuild already generated terrain.

## Ancient mud

`overcharged:ancient_mud` replaces nether-brick/cracked-nether-brick blocks in the
original layout footprint of `pipes` assemblies. This runs after architecture
composition and before shared erosion; it does not paint foundations or unrelated
architecture. The supplied 16×16 texture is used unchanged on all cube faces.
The block appears in the creative tab, drops itself and is shovel-mineable.

Ground input acceleration is multiplied by 2 while touching ancient mud; its
friction remains the ordinary floor value 0.6. This doubles steady running speed
without ice's prolonged coasting. There is no passive push, stored speed modifier,
or acceleration bonus in water, lava or flight. The common LivingEntity mixin
runs on client and server. `AncientMud.SPEED` and `FRICTION` hold the tuning values.
Headless checks verify the motion recurrence, braking and actual pipe-floor
replacement for all 15 masks, plus non-pipes exclusion and facade collision
priority. Geometry-only checks substitute packed mud because Fabric's custom
block registry is not initialized there; a separate headless Fabric startup
validates registration and mixin loading.

## Module connection contract

Each module occupies one 48 x 48 cell; a sector contains 3 x 3 cells (9 x 9
chunks, 144 x 144 blocks). Small-layout floor ports are six blocks wide, at transverse
coordinates **21 through 26**, and two blocks thick. Closed module sides
do not touch the cell boundary. A full platform fills the entire 48 x 48 cell.

| Layout NBT | Size X/Y/Z | Authored exits | Origin X/Z in cell |
| --- | --- | --- | --- |
| bridge_small | 6 / 2 / 48 | N, S | 21 / 0 |
| corner_small | 27 / 2 / 27 | N, W | 0 / 0 |
| crossroads_small | 48 / 2 / 48 | N, E, S, W | 0 / 0 |
| dead_end_small | 6 / 2 / 24 | N | 21 / 0 |
| stairs_small | 6 / 14 / 48 | N low, S high | 21 / 0 |
| three_way_crossroads_small | 48 / 2 / 27 | N, E, W | 0 / 0 |
| platform | 48 / 2 / 48 | Entire perimeter | 0 / 0 |

Rotate the template origin **with the whole cell**, using inclusive maximum 47.
Do not recenter cropped templates independently after rotating. This keeps the
six-block ports aligned in all four directions and at negative coordinates.

The supplied corner, cross and T had an arm shifted by one block. The supplied
dead end duplicated the L-shaped corner. These four simple brick templates were
corrected by `scripts/align_small_platforms.py --write`; original copies are in
`build/nbt-before-small-platform-alignment`. This opt-in script is only for these
plain prototypes, not future detailed architectural modules. All base NBT files
and all extra-small layouts are unchanged.

## Planning order

1. Generate global sector occupancy, allocate structure-biome patches, then build
   each sector's cell layout. Shared external connections use the same global rules.
2. Roll independent platform seeds: 25% for a four-way cross, 5% for other masks.
3. Grow platform chains: each seed has a configurable chance to convert one adjacent,
   occupied non-platform cell. Every newly converted cell continues with 55%.
   No diagonals, empty-cell filling, revisiting or branching within one chain.
   All seeds are established before growth; each seed keeps its own first roll.
   Growth never crosses a biome boundary. Code fallback is 40% for the first
   spread; the existing shipped JSON override is 70% and has been preserved.
4. Resolve platform-cluster spacing (see below), then select stairs from remaining
   straight small modules. Each accepted stair grows one connected upper component
   of **1..15 actual modules** at Y=58; those modules may include full platforms.
   Planning-region rims prevent recursive cross-region height queries. The stair
   is the only edge between Y=46 and its upper component, and the rise remains 12 blocks.
   Every upper module receives a bedrock-reaching foundation even when it is
   completely surrounded and would have been considered an unsupported interior on floor 1.
5. Choose pillars_6 ONCE from the original platform-neighbour graph, then derive
   solid masks from remaining participants. Select ordinary pillar families separately.
6. Assign connected architecture zones, resolve boundary/biome decor slots, then place foundations, floors, architecture and decor,
   with the same world-space fracture/noise field replacing selected brick cubes in all layers.

Everything is a pure function of seed, coordinates and the structure's settings.
There is no shared advancing RNG or dependency on chunk load order. Decisions
work across sector borders, at negative coordinates and after cache eviction.

### Bounded generation

Growth is planned in deterministic regions of **4 x 4 sectors** (12 x 12 cells,
576 x 576 blocks), with up to **64 conversions per seed**. Chains can cross
ordinary sector boundaries but stop at their planning-region boundary. Adjacent
platforms are now also checked against candidates in neighbouring planning regions.
These bounds prevent an unlucky chain from requesting arbitrarily distant chunks.

### Platform-cluster spacing

No two connected platform clusters larger than **2 modules** may be within
**3 sectors (432 blocks)** of each other. Distance is Euclidean, measured between
occupied cell footprints, not seed locations or bounding-box centres. Nearby
isolated platforms and two-module clusters remain allowed.

The planner first builds complete candidate components, gives each a stable seeded
priority, and limits a large candidate to a connected two-cell prefix when a
higher-priority large candidate is too close. Small proposals that would touch
and merge with another proposal are suppressed using the same priority order.
This includes the borders of planning regions. Suppressed cells revert to their
ordinary corridor shape, never empty space. Stairs and P6/solid masks are computed
after this decision. This bounded, conservative priority thinning can suppress
more candidates than an unbounded greedy pass, but never depends on chunk order.

After spacing, the final set is stabilized against corner-only contacts. In every
2x2 group, two diagonal platforms are legal only when at least one of the other
two cells is also a platform and therefore connects them cardinally. Otherwise
the lower seeded-priority platform reverts to its corridor module. Removals are
rechecked until they cannot expose another forbidden diagonal. Platforms separated
by one or more complete cells are unaffected.

Configure `platforms.cluster_separation_sectors` (3; 0 disables) and
`platforms.nearby_cluster_max_modules` (2). These two spacing rules, like planning
region size, are global across biome profiles.

Pillars_6 selection is a **single simultaneous pass over the original graph**.
An original connected component of exactly **two platforms** is exempt:
both bases are always full solids cut with one facing connection pattern.
This takes priority over P6 rolls and fixed-foundation profile overrides, and
works across sector/planning-region boundaries. A pair produced only by pruning
a larger cluster is not reclassified as an original two-platform component.
Only an originally isolated platform or original dead end is eligible for its
50% replacement roll. The second pass updates neighbours' solid shapes, but
does NOT roll any more replacements. A platform newly isolated by both neighbours'
replacement uses pillars_4. For example, a five-cell line whose two endpoints
become pillars_6 leaves three full solids with one-side/two-side/one-side pattern
cuts; it does not roll pillars_6 again. The obsolete `pruning_rounds` setting was removed.

## Foundations

`platform` is the visible layout type. Its *solid participant* flag is separate:
a platform on pillars_6 stays visually a platform but is excluded from every
neighbour's solid mask. Pillars_4 is not excluded.

| Remaining neighbouring platforms | Foundation |
| --- | --- |
| 1..4 | `solid_full` with `solid_pattern_1` cut from every exposed side |
| 0 | pillars_4 |

The table applies AFTER original endpoints/isolated cells have made their single
50% pillars_6 roll. Selected pillars_6 cells bypass this table. Newly exposed
endpoints/isolated cells receive no second replacement roll.

The old shape-specific `solid_dead_end`, `solid_bridge`, `solid_corner` and
`solid_side` files are no longer selected. Every participating cell starts from
the updated 48x47x48 `solid_full`. The 48x47x2 `solid_pattern_1` is sparse: its
missing voxels are the recesses, not explicit air entries. The entire rotated
two-block facade slab is cleared before the authored relief is inserted on each
exposed side (the inverse of the participant mask). This is essential on north
and west, where otherwise the full cube fills the missing pattern voxels. All
four sides now use the same ordinary rotation of both positions and block states;
the earlier north/west-only 180-degree state workaround has been removed.
The authored core already fills the full 48-block cell; no synthetic extension
is added. Only one block of the two-deep relief is inset; its front layer
projects one block beyond the 48-square core. Derived templates use a normalized
50-square envelope and an origin offset of (-1,0,-1), persisted with
`MegaExpandedSolidOrigin`, so chunk clipping/reloads preserve the overhang.
Vanilla finds structure starts only within eight chunks; east/south sector
overflow is in the ninth. The receiving sector therefore saves a one-block
`MegaSolidFacade` piece (also in otherwise empty sectors). It reproduces only
the incoming relief with the source floor height/mask, never a new platform.
Every connected face is finally sealed across all 48 lanes, including its corner
intersections with exposed patterns, so neighbouring solid bases have no seam gap.

For **default-biome corridor modules**, a missing immediately adjacent cell selects
pillars_3, pillars_7 or pillars_8. **Corners, T junctions and crossroads also select that
family when surrounded by occupied cells**, controlled by
`always_supported_modules`. Previously the all-neighbours-occupied test bypassed
their supports after pillars_2 was disabled; that was the missing-support bug.
Other fully surrounded types retain the optional interior rule.
`interior_pillars_chance` remains configurable to re-enable pillars_2
later, but both the code default and shipped JSON are 0. This tests occupancy,
not whether a neighbour's corridor opens toward this cell.

Pillars_3, pillars_7 and pillars_8 use the **same eligibility rule** and a one-third-each region-family
roll, independent of layout type. By default, all eligible cells follow their
8x8-cell region's family (`family_cohesion=1`), with no individual switches inside
a cluster. Adjacent regions can have any family; measured neighbour agreement
is about 94%. A module uses one family for all its copies.

**P3 and P8 have one copy per port**: dead end 1, bridge/corner/stairs 2, T 3, cross 4.
P7 has two: 2, 4, 4, 4, 6, 8 respectively. P3's original 5x5 capitals use
the sparse exit-bay placement. P7's 12-block capitals
touch end-to-end at a 12-block pitch, also across straight cell boundaries. At
turns/intersections, only capital blocks in the shared central 6x6 junction may
merge; the authored shafts are not stretched or filled into a wall. This keeps
the arcade profile. Set `dense_pillars_7=false` to restore sparse spacing for
new pieces. `dense_pillars_3=false` is now the default; true enables the older
experimental two-copy P3 arrangement (north offsets Z=3 and 15).
Neither setting changes the three-family roll. P3, P7 and P8 keep their different
authored shapes; equal family frequency does not mean equal physical column counts.
Pillars_3 is 5x47x5; pillars_7 is 6x47x12; pillars_8 is 6x47x6; pillars_2 is 9x47x9.
The wide capital of pillars_2 may overhang a six-wide floor if re-enabled.
Pillars_4 (13x47x13) and pillars_6 (31x47x31) are centered under full platforms.

Cap tops are adjacent to, **one block below**, the actual floor underside. On
stairs, only overlapping cap columns extend upward to meet the step profile.
Foundations reach Y=0; authored portions below build height are clipped. Upper
supports extend their original bottom footprints down to bedrock. Existing
bedrock is protected, source air never excavates terrain, and no support leaves
its own 48x48 cell. Derived geometry is cached; identical full-platform supports
share geometry regardless of the original corridor mask.

New default-biome pieces use `MegaSupport.Version=5`, saving the foundation
shape, floor, stair direction, `DensePillars7` and `DensePillars3`. Version-3
P3 pieces retain one copy per port; version-2 P7 pieces retain sparse spacing,
including their original metadata versions when saved again. Pieces without a version
reconstruct with the old placement contract and test templates. New rules never
retroactively alter geometry inside an already saved structure start.

## Cracked brick variation

`NetherMegaCracks` replaces only `nether_bricks` cubes with
`cracked_nether_bricks` during structure placement. It does not modify source
NBT or texture PNGs. Existing cracked/chiseled blocks, stairs, walls, air,
bedrock and unrelated blocks are untouched; there is no cracked stair/wall cube
substitution and no excavation.

The coherent pattern is a sparse set of finite, tilted fracture sheets with coarse,
smooth bends, narrow tapering tips and occasional connected branches. Their
intersections with floor and wall surfaces form thin lines. Independently,
`noise_chance=0.08` adds scattered cracked bricks to 8% of eligible cubes,
including outside those lines. The final pattern is the union of both fields:
noise never erases a fracture. Setting noise to 0 restores fracture-only wear;
setting density to 0 leaves noise only. Default fracture width is about one
block; the authored cracked texture supplies the fine detail within each block.

One seed-addressed world-coordinate field is shared by layout and foundation
pieces. Rotation, clipping and chunk generation order do not reset its phase.
`MegaCracks` stores the seed and all fracture settings on each new piece, so
partially generated starts retain the same pattern after save/load or config
changes. Old pieces without this tag do not acquire cracks on reload. Saved
fracture settings without `noise_chance` decode as zero noise, not the new 8%.
Section
caches are bounded and can be discarded without changing the result.

## Configuration

Edit `src/main/resources/data/overcharged/worldgen/structure/nether_megastructure.json`,
inside `planning`. The same resource can be overridden by a data pack. Probabilities
are 0..1, not 0..100. Missing settings use defaults; out-of-range values fail codec
validation. Restart the world/server after changing worldgen settings and inspect
fresh chunks. Existing chunk geometry and saved support choices are not replaced.

| Group / field | Default | Meaning |
| --- | --- | --- |
| layout.max_empty_cells | 6 | Maximum attempted empty cells per sector (0..8) |
| layout.empty_cluster_chance | .18 | Empty 3x3-sector clusters |
| layout.floor_two_min_modules / floor_two_max_modules | 1 / 15 | Connected upper component size after each accepted stair |
| layout.empty_horizontal_band_chance | .07 | Empty horizontal bands, 4 sectors wide |
| layout.empty_vertical_band_chance | .07 | Empty vertical bands, 4 sectors wide |
| layout.empty_sector_chance | .16 | Additional independently empty sectors |
| layout.empty_cell_cluster_chance | .65 | Cluster pattern within occupied sector |
| layout.empty_cell_line_chance | .20 | Line pattern; remainder uses scattered cells |
| layout.stairs_chance | 1 | Attempt stairs if a valid candidate exists |
| platforms.default_chance | .05 | Default seed probability |
| platforms.chance_by_module | see JSON | Override bridge/corner/dead_end/three_way_crossroads/crossroads |
| platforms.first_spread_chance | .70 | First infection from a seed |
| platforms.continued_spread_chance | .55 | Infection from a newly converted cell |
| platforms.planning_region_sectors | 4 | Region side in sectors (1..8) |
| platforms.max_spread_steps | 64 | Maximum conversions per seed (0..256) |
| platforms.cluster_separation_sectors | 3 | Edge-to-edge distance between large platform clusters; 0 disables |
| platforms.nearby_cluster_max_modules | 2 | Maximum size of a cluster permitted near a large cluster |
| foundations.interior_pillars_chance | 0 | Pillars_2 disabled; increase to re-enable |
| foundations.pillars_3_weight | 1/3 | Share of standard support locations using P3 |
| foundations.pillars_8_weight | 1/3 | Share using P8; P7 receives the remaining share |
| foundations.family_region_cells | 8 | Pillar-family region side (1..128) |
| foundations.family_cohesion | 1 | Follow regional family; no isolated switches within a cluster |
| foundations.dead_end_pillars_6_chance | .50 | Original dead-end P6 roll only |
| foundations.isolated_pillars_6_chance | .50 | Original isolated P6 vs P4 roll only |
| foundations.dense_pillars_7 | true | Two touching capitals per port instead of one |
| foundations.dense_pillars_3 | false | Sparse P3: one original pillar per port; true restores two |
| foundations.always_supported_modules | corner, three_way_crossroads, crossroads | Use family 3/7/8 even without empty neighbours |
| cracks.enabled | true | Enable cracked brick replacement on new pieces |
| cracks.spacing_blocks | 32 | Fracture seed-region size (16..128) |
| cracks.density | .75 | Chance of a fracture in a seed region, NOT per block |
| cracks.length_blocks | 28 | Typical horizontal fracture extent (8..64) |
| cracks.width_blocks | 1.15 | Main fracture width (.5..2) |
| cracks.branch_chance | .65 | Chance of a connected, shorter branch |
| cracks.noise_chance | .08 | Independent per-cube cracked-brick noise, combined with fractures |

Empty-sector rules are sequential OR tests, not weights that sum to one. The two
within-sector pattern probabilities must sum to at most 1. A per-module seed
override takes precedence over `default_chance`; the shipped JSON lists all five
overrides explicitly, so edit those to change their frequencies. Stair slots
start as straight bridge candidates and use the bridge seed probability.

Settings belong to each structure instance, not mutable globals. Structure-biome
profiles and architecture zones are described below.

## Architecture zones and window slots

Each occupied non-platform module receives a formal
`MegaArchitecture` assignment. Zones are partitioned from the actual reciprocal
corridor graph, not rectangular coordinates. A zone randomly targets the equivalent
of **3..5 sectors**: with the default 6.666 modules per sector that is approximately
20, 27 or 33 ordinary architecture-bearing modules. Platforms and every `old_city`
module receive no regular architecture. A stair receives the identity of the
upper-floor zone and the matching dedicated stair design; it never inherits the
zone approaching its low end. Extra-small pathway modules receive a
formal assignment but currently no visible asset; ineligible modules can be neutral connecting
nodes between eligible modules. Empty gaps are never crossed, so an isolated
connected component smaller than the target remains a deliberately smaller zone.
Zone growth never crosses a structure-biome instance, a stair, or a floor height.
Consequently floor 2 always receives independent architecture-zone instances;
it never inherits the set instance that approaches its stair on floor 1.
Every eligible module in a zone shares its set and window design, even when the
set lacks that module's NBT.

Assets resolve to
`nether_megastructure/architecture/<layout_module>/<set>.nbt`, for example
`architecture/bridge_small/closed_2.nbt`. Stairs use the special shared path
`architecture/stairs/<set>.nbt`, while their layout identity remains
`stairs_small`. Registered sets are open_1, open_2,
closed_1, closed_2, ribcage and alley, with equal default weights. A missing
asset places nothing: **no fallback and no change of district identity**.
All six sets now contain all five ordinary small module shapes plus stairs: 36
templates plus the special bridge columns_1 template. All 37 supplied NBTs are used.
Pathways retains a formal set, but currently has no extra-small architecture;
adding that geometry requires an appropriate adapter, not stretching wide walls.

For bridges in open_1, open_2 and ribcage, `columns_1` independently replaces
the visual variant with probability 25%. It does not replace the district set.
Neighbouring zones have a 75% coupling chance: a closed
family choice then favours opposite closed_1/closed_2 sets in the pair. With
equal weights the paired closed choices are opposite; configured marginal
set weights are preserved. Other neighbours can still match by chance.

All settings are in `planning.architecture`:

- `enabled`: true.
- `planning_region_sectors`: 16 (bounded deterministic planning/cache region).
- `min_zone_sectors`, `max_zone_sectors`: 3, 5.
- `modules_per_sector`: 6.6666666667 (turns sector-equivalent size into a module target).
- `set_weights`: six named weights of 1; zero disables a set.
- `closed_neighbour_chance`: .75 (pair coupling, not total conditional adjacency).
- `columns_1_chance`: .25.
- `columns_1_sets`: open_1, open_2, ribcage.
- `ruined_set_chance`: .15.
- `ruined_neighbour_chance`: .30.
- `ruined_module_chance`: .35.

Every architecture-zone instance first rolls a 15% ruined marker. A directly
adjacent zone to one of those primary ruined zones has its own 30% marker roll;
this propagation is one hop and cannot cascade indefinitely. Within a marked
zone, each eligible module has a stable 35% ruined roll. Both the ordinary layout
and any present architecture layer are eroded procedurally by one continuous
world-space three-dimensional field. Severity is independently stable per module
from 20% to 100%, then blended toward the neighbour at shared ruined edges.
If the neighbour is intact, a three-block connection rim is protected. If both
are ruined, their outer faces sample the exact same seam plane and therefore make
matching cut decisions instead of producing a hard intact/broken join. Capital
rims and the two floor layers above them receive one shared cut mask. They are
no longer invulnerable cuboids; retained contact cores keep the floor supported.
Authored `*_ruined.nbt` files are visual references only and are never
selected by the generator.

Fresh starts first merge floors, corridor architecture, annex rooms and explicitly
ruinable decor into one `NetherMegaAssembly`. Erosion runs once on this combined
geometry. A subsequent flood from actual foundation contacts and connected module
faces removes surviving interior islands that have become detached on all sides.
A component reaching a module face is retained because it may be carried by the
neighbouring module. Doorway is explicitly registered as ruinable; unregistered
future decor defaults to intact until its policy is specified.
Damage now combines the broad field with three-block-scale chips and sparse
single-block pinholes. The final result, including disconnected debris and whole
tree removal, may remove at most 32% of solid blocks and 32% of the floor. More
aggressive cuts are retried at lower strength without changing decisions exactly
on shared faces. Fragile modules may remain intact if no safe cut fits the budget.
Alley trees are atomic connected groups of netherrack, crimson hyphae, wart and
crimson trapdoors: damage to any member removes the whole planter/tree.

Standard foundations in ruined modules use the same spatial damage field below
the floor. Surface cuts and chips preserve buried feet and connectivity from Y=0
to surviving capital blocks. Shared rim cuts extend through the top three base
layers and both floor layers; no retry independently restores those cuts.
At least 75% of foundation blocks
remain; detached chips are removed. Per-start `MegaFoundationAssembly` stores the
owning room/architecture/ruin spec, outside the shared immutable geometry cache.

### Geometry and placement

Architecture is normalized into the same 48-square cell before rotating both
positions and block states. Its Y=0 aligns to the **top floor block** (47/59):
alley's authored wood replaces the walking surface rather than becoming a step.
Normal bridge walls land at X=20 and 27, outside floor lanes 21..26; columns_1
keeps a two-block centre passage. New 28-square corners already align; only the
older 29-square open_2 corner is corrected to rail coordinates 20/27.
The dead-end prototype opens south, so it is mirrored
and fitted to the 24-block north-opening floor before applying the cell rotation.
Its end wall sits at local Z=24. The missing bottom blocks of cropped open_1
and ribcage entrance posts are restored without filling their decorative rail gaps.
T and cross prototypes already align.
Source architecture NBT is never edited.

The six `architecture/stairs` templates are centered around layout lanes 21..26.
Their position and directional block states use the saved low-end direction, so
the rising profile follows north, east, south or west together with `stairs_small`.
The authored material may replace the brick walking surface (for example alley's
wood), but the two-block headroom and both connection mouths remain open. A closed
doorway at the high mouth is raised by the same 12 blocks when that mouth really
is an architecture/biome boundary. `StairLow` is stored in the assembly spec so
reloads and the derived-geometry cache retain the exact orientation.

For `alley`, connected authored `nether_wart_block` canopies are treated as
individual small trees. Each tree independently has a 50% chance to receive
exactly one additional wart block in a randomly selected free position touching
the original canopy on any of its six faces. The choice is stable per placed
module; source NBT remains unchanged.

### Closed_1 windows

`NetherMegaWindows` registers eight authored designs `window_1`..`window_8`
and `window_none`. Each zone instance chooses one of the nine with **1/9**
probability. Different closed_1 zones choose independently and may coincidentally
match. All its bridges, corners, dead ends, both junction types and stairs use that choice.

The current source is `bridge_small/closed_1.nbt`: wall X=0/7, eight six-block
bays Z=0..5 through 42..47. Each design occupies Y=2..7. The 16 receiving slots
are `west_1`..`west_8` and `east_1`..`east_8`; each bay receives the chosen
design, including its original air, fences, slabs, walls and stair directions.
The ninth choice fills these boxes with Nether bricks (a wall, not an open hole).
The bridge remains the design library for all shapes. On stairs, each window
column follows the exact stepped wall profile, including both seven-block
landings, instead of remaining at a fixed Y. The fitted facade registry
contains 16 bridge bays, 14 corner bays, 24 cross bays, 20 T bays and 8 dead-end
bays. The closed end of a dead end deliberately receives no window. Only complete
six-block bays are used; masonry
corners and junction mouths are never cut. Horizontal facades rotate the source
states, so fences/stairs face correctly. Windows are applied after fitting a
short dead end, preserving their six-block proportions. Roofs and frames remain
unchanged. A future new module shape still needs explicit facade registration.

Fresh floor pieces save a `MegaAssembly` version-1 spec containing the room-slot
mask, opted-in decor placements and the formal architecture assignment. Old
separate architecture pieces still load via `MegaArchitectureLayer=true`.
The embedded architecture version 5 contains set, visual
variant, module, connection mask, zone root, biome, window, cell coordinates,
decoration seed, ruined-zone/module flags, severity, ruin seed, ruined-neighbour
mask, selected foundation, optional stair low-end direction and version.
Partially generated starts rebuild the same derived geometry after reload even
if probabilities change. Old starts without these tags do not gain architecture.
Missing-asset assignments in an already saved start do not retroactively acquire
new pieces; test the completed catalog in fresh starts.

### Room annexes

The `_room` references register up to four 17x17 interior pads per eligible small
module. Their one-block perimeter uses the supplied 19x19 `architecture/room/<set>`
design. The reference arm offsets and one-layer crossroads floor are normalized
to the current two-layer six-wide layout rather than replacing it wholesale.
Room pads and doors rotate with the whole 48-block cell.

- Corner: three pads; crossroads and T junction: four pads; dead end: one pad.
- Bridge has no `_room` reference yet, so no bridge slots are invented.
- Stairs, platforms, extra-small biomes and old_city have no room selection.
- `planning.rooms.chance=.05` rolls the first room, then
  `additional_chance=.05` conditionally rolls a second distinct slot.
  Thus two rooms occur in about 0.25% of ordinary eligible modules.
- Dead ends use `dead_end_chance=.50` and their single registered slot.
- Rooms inherit the formal set (open_1/open_2/closed_1/closed_2/ribcage/alley),
  not the bridge-only columns_1 visual variant.

The room owns its shared wall: existing corridor/end-wall geometry inside its
footprint is removed before placing the room shell. A six-wide entrance is cleared
through both faces, including two blocks of approach clearance on either side.
Closed_1 inserts a tall doorway and closed_2 a small doorway; both retain at least
two clear central lanes and three blocks of headroom. Opening cuts happen after
all rooms are merged, so another room cannot close the entrance again. Floor
aprons support the wall ring, and the original external corridor ports are unchanged.
Each selected room adds a centred copy of the owning P3/P7/P8 foundation. If the
ordinary interior module has no base, its coherent local family supplies one.
Upper-floor room shafts extend to Y=0 using their authored bottom footprints.
Room capital contacts participate in the same shared floor/capital erosion.

Closed_1 rooms use the same nine-way window selection as their architecture zone;
the shared entrance wall is masonry so a doorway cannot leave half-window fragments.
Ribcage and closed room entrances receive a roof neck connecting the two authored
ceiling setbacks. Closed_2 cornices turn along the neck's jambs. Alley trees touched
by either a room footprint or an entrance cut are removed as complete groups.

## Context-aware decor slots

`NetherMegaDecor` is the registry/planner for additions whose choice depends on
neighbouring architecture or on the internal structure biome. Each result records
its template, local origin and rotation and is emitted as an ordinary saved
`NetherMegaPiece`, so partial generation and reload do not reroll it. New transition
ornaments should be added here instead of multiplying complete architecture NBTs.

At every connected edge where `closed_1` ends beside another architecture set,
the closed_1 side places `decor/doorway_tall_1` or `_2`. Closed_2 does the same
with `doorway_small_1` or `_2`. A direct closed_1/closed_2 transition forces
variant 2 on both sides; variant 1 is never legal on that pairing. Doorway planes
are rotated from the canonical north slot at the final block of the owning cell.
The owning module must have visible small architecture. Pathways' formal closed
assignments never emit doorways, and pipes uses only its pipe shell. Fresh doorway
placements are merged into the owning assembly before ruined processing.

`old_city` has no ordinary architecture. On each bridge, a 30% roll selects
exactly one equally weighted category:

- `thick_columns`: the supplied bridge architecture object, raised by one block.
  It occurs in seeded straight runs of 1..3 bridges while retaining the same 10%
  marginal frequency. Each of its five columns receives one independently placed
  1x2 opening cut through the full three-block column depth;
- `colonnade`: seven columns with three empty blocks between four-block bases.
  The columns and their optional beam are raised by one block.
  Each column independently chooses ruin variants 1..6 with weights
  20/18/17/16/15/14. A beam is added only when at least four columns are variants
  1 or 2; those weights make this happen in approximately one colonnade out of four;
- `benches`: one of four bench designs is selected, then four copies of that same
  design are raised one block and placed on the bridge centreline, longitudinally
  at equal 12-block intervals with symmetric three-block end margins.

Old-city corners, crossroads and three-way crossroads independently receive
`decor/peak` with 20% probability. These chances and all category/ruin weights
live under `planning.decor`. Natural mob spawning is rejected throughout an
old-city patch in the Nether; commands and spawners are unaffected.

## Nether vertical layout and ambient light

The upper terrain group moves **+35 blocks**; this is not a global Y translation.

| Part | Before | Now |
| --- | --- | --- |
| Bottom bedrock / lower shell | Y=0, original lower gradients | Unchanged |
| Lava sea level | 25 | 25 |
| Megastructure floor undersides | 46 / 58 | 46 / 58 |
| Natural upper-platform gradient bounds | 75..132 | 110..167 |
| Ceiling lance nominal root | 183 | 218 |
| Ceiling lance minimum tip | 114 | 149 |
| Highest ceiling bedrock | 191 | 226 |
| Noise-generation buffer height | 192 | 240 |
| Dimension storage/build height | 256 | 256 |

Noise buffers must be divisible by 16, but the physical roof need not be.
The density field and surface rules explicitly keep Y=227..255 empty, and the
roof's five-block bedrock gradient uses absolute anchors 221/226 rather than
the buffer top. Thus no accidental +48 roof or thick extra shell is introduced.
The lower shell branch and lava level are untouched. Upper gradients move +35;
3D upper noise uses vanilla shifted_noise with shift_y=-35*y_scale, preserving
the original relief at its translated coordinates. No new density codec is needed.

`NetherVerticalLayout` centralizes the Java attachment/search heights. All
custom ceiling cones, their joining spires and support platforms move together.
The ceiling feature placement range becomes 195..215; its lower platform search
starts at 110 and cannot attach to the megastructure. Volcano-portal arrival
search/fallback also follow the upper terrain; existing linked portal coordinates
are not rewritten. Heat/lava thresholds remain tied to the unchanged lower world.

`data/minecraft/dimension_type/the_nether.json` preserves vanilla Nether
physics, time, spawn-light rules, coordinate scale, min_y and storage height.
`logical_height=227` lets portal searches include the raised playable strata.
`ambient_light` increases gently from **.10 to .15**; this is render brightness,
not artificial light-emitting blocks or a change to block-light mob spawn rules.
Overworld lighting and the player's gamma option are not changed.

Existing chunks are never moved/rebuilt. Storage remains 0..255, so this does
not resize the saved chunk format. Nevertheless, old Y=191 roofs next to fresh
Y=226 roofs have a generation boundary: use a new world for a continuous roof,
or explore entirely new terrain. There is no destructive world migration.

Regression fixture `src/worldgenCheck/resources/nether-height-baseline.json`
contains the pre-change density functions. Checks use Minecraft NormalNoise
to compare 69,696 old/new samples on three seeds, plus roof caps, dimension codec,
lava, attachment heights and unchanged bottom bedrock rules. The read-only
`scripts/check_nether_height_smoke.py` checks actual saved roof columns and,
optionally, compares the bottom bedrock mask with an earlier isolated world.
The client Nether fog/world tint is restored to **#330808** (RGB 51,8,8).

## Structure biomes and the profile constructor

These are **internal megastructure biomes**, not replacements for Minecraft's
vanilla Nether biomes. Configure them in `planning.biomes.profiles`, keyed by
name. `default` is implicit and inherits the top-level layout/platform/foundation
settings. To add a biome, copy a profile under a new name; no planner code branch
is needed for a different combination of supported rules.

| Field | Pathways | Old city | Pipes | Meaning |
| --- | --- | --- | --- | --- |
| weight | 0.35 | 0.35 | 0.55 | Allocation weight; implicit default weight is 1 |
| min_sectors / max_sectors | 5 / 20 | 1 / 3 | 20 / 40 | Connected patch size in occupied 144-block sectors |
| layout_family | extra_small | small | extra_small | Geometry family |
| sparse_paths | true | true | true | Choose connected cell subsets while penalizing branching |
| elongated | false | false | true | Require the sector patch itself to be a self-avoiding path |
| junction_penalty | 10 | 10 | 40 | Penalty per squared excess degree above 2 |
| cell_penalty | 1 | 1 | 1 | Cost per occupied cell |
| variation | 1.5 | 1.5 | 0.25 | Seeded variation in candidate layout scores |
| only_foundation | pillars_9 | none | pillars_9 | Override ordinary foundation selection |
| architecture | ordinary formal set | none | pipes / pipe | Optional exclusive architecture override |
| platforms | all chances 0 | all chances 0 | all chances 0 | Optional platform-rule group override |
| layout.stairs_chance | inherited/unused | 0 | inherited/unused | Extra-small families have no stairs |

Probabilities within an overridden group use that group's codec defaults, not
the currently configured default-biome group. Copy the group when retaining some
custom values. **Global** empty-sector rules and `planning.platforms.planning_region_sectors`
remain shared across biomes; profile layout overrides affect only the local
empty-cell/stair rules. Crack/noise settings are global across profiles so the
weathering field does not change at biome boundaries.

For Java registrations/tests, the same profile has a fluent constructor:

```java
NetherMegaBiomes.Profile.builder()
    .weight(0.35).size(5, 20)
    .family(NetherMegaBiomes.Family.EXTRA_SMALL)
    .sparsePaths(10, 1, 1.5)
    .onlyFoundation(ResourceLocation.fromNamespaceAndPath(
        "overcharged", "nether_megastructure/base/pillars_9/pillars_9"))
    .build();
```

Allocation uses bounded `biomes.region_sectors=32` macroregions and expected area
budgets based on **all nonempty sectors**. Pathways now has allocation weight 0.35
against the implicit default weight 1, reduced from 0.75. On the three-seed scan
the pathways/default occupied-sector ratio decreased from 0.2431 to 0.1362.
The weight applies to occupied sectors, not to the number of whole patches. Patch sizes are uniformly
drawn from 5..20, grown through cardinally adjacent nonempty sectors, and committed
only if the full target size can be reached. A one-sector guard prevents separate
patches from merging, including across macroregion boundaries. Sparse disconnected
terrain or extreme custom weights can undershoot a requested coverage; there is
no unbounded search or forced filling of empty sectors. Setting `profiles` to `{}`
disables special biomes. Zero-weight profiles are not allocated.

Every assigned sector stores both its biome name and its patch root. Module and
architecture planning compares this instance identity, not only the name, so a
biome patch is one contiguous unit and cannot resume on the far side of another
biome. The resulting hierarchy is biome instance -> architecture-zone instance
-> sector -> module.

With several profiles, the one-sector non-merging guards remain default terrain,
so measured visible coverage can be below the ideal weight ratio. Old-city patches
remain only 1..3 sectors. Pipes uses a lower area weight but much larger instances;
its 0.55 weight yields approximately one 20..40-sector pipes instance per ten
other named-biome instances in the shipped statistical sample.

`pathways` selects connected subsets of the 3x3 cells, preserving every external
exit. Crossroads and T junctions are discouraged, not forbidden: some combinations
of three or four external routes require a junction. Default sectors retain their
existing cell generator. Platform infection cannot enter pathways or cross to
another named biome. There is no `stairs_extra_small`, so this family stays on the
lower floor and never places stairs or full platforms.

`pipes` grows each biome instance as a self-avoiding cardinal path: every sector
has at most two neighbours in the same instance, the component contains no loop,
and straight continuation is favoured while seeded turns remain possible. Its
3x3 module solver also forbids four-way crossings, strongly suppresses T junctions
and requires a connected acyclic internal graph. Up to two reciprocal external
sector exits are retained, so even transitions at planning-region boundaries can
never become one-way. The fitted `pipe.nbt` shell follows the two-wide lanes of
each extra-small layout without occupying its open entrance blocks.

### Extra-small geometry and transitions

The replacement NBT files are bridge=2x1x48, corner=27x1x27,
cross=48x1x48, dead end=2x1x19 and T=48x1x25. `NetherMegaNarrowLayouts` fits
their authored ranges directly into the 48-cell grid; it no longer rescales the
straight prototypes.

All extra-small ports are **two blocks wide, lanes 23..24**, one block thick,
with the walking surface at **Y=47**, exactly level with default floors (Y=46..47).
The ordinary inclusive 47-square cell rotation keeps those even-width ports aligned.
The fitted floor is saved as its source
template ID plus `MegaNarrowMask`; on reload it is rebuilt with rotation already
baked in. Do not apply a second ordinary cell rotation. The adapter is for these
one-block-thick floor prototypes, not arbitrary decorated architecture/containers.

Pillars_9 is now 4x47x1. Each open arm receives one original support, rotated with
the same cell transform. Its four-block capital is centred beneath the two-wide floor at
Y=46 and its two feet reach Y=0; bedrock stays protected. The fitted
supports use `MegaSupport.Version=4` plus `Narrow=true`. New default foundations
use version 5; versions 1..3 do not gain narrow geometry on reload.

Mixed default/pathways seams narrow from six lanes to two without an elevation
change. Shared exit locations never depend on either sector's profile.

Extra-small profiles must specify `only_foundation` with a narrow capital;
the codec rejects a missing foundation override. A fixed foundation override on
a small/full-platform profile also overrides solid participation: fixed pillars_6
is excluded from neighbours' solid masks, other fixed foundations participate.

## Verification

Run `gradlew.bat worldGenerationChecks` or `gradlew.bat build` (includes checks).
The tests use real Minecraft NBT loading, block-state rotation and chunk clipping:
all masks, four stair directions, two heights, negative coordinates, solid open
faces, rotated decorative states, capital contact, bedrock protection, old/new
support metadata, seven seeds, config codecs, probability extremes and reverse
query order/cache eviction. Added regression checks cover 100%-chance P6 without
cascades, disabled P2, touching P7 capitals, smaller platform coverage, saved crack
settings/seed, three surface orientations, connected line shape and preservation
of non-cube blocks. Assertions fail the build.

The current suite additionally checks every solid mask composed from
`solid_full + solid_pattern_1`; forbidden platform diagonals after stabilization;
1..3-sector old-city patches whose actually applied modules are connected; all
doorway transition rules; 30% bridge and 20% peak rolls; mutually exclusive
thick-columns/colonnade/benches categories; longitudinal equal-pitch benches,
1..3 thick-column runs, five randomized through-holes, raised decor, seven weighted
column variants, approximately 25% colonnade beams and the four-intact-column
beam threshold. Procedural ruin checks cover saved marker/severity state, deterministic
geometry, increasing erosion and protected layout seams. `smoke-old-city-expected.nbt` includes the
final old-city decor blocks and the expected serialized decor template list.
Biome checks additionally cover all 15 extra-small masks, 512 actual block seams,
all pillars_9 caps/feet, mixed-profile elevations, negative coordinates, patch
connectivity/sizes, coverage ratio, reduced junctions and restored default supports.
Noise checks independently verify the 8% rate and old fracture-only save decoding.
Assembly checks cover 642 room/set/mask combinations and 1,272 entrances,
all room-slot subsets and all rotations, first/second/dead-end probabilities,
phantom narrow doorways, save/load equality, doorway erosion and anchored surviving
components. The independent solid-face oracle checks missing voxels and stair
facing on all four sides instead of reproducing the former rotation workaround.

Generated QA artifacts in `build/world-generation-checks`:

- `module-foundation-atlas.png`: floor rotations and foundation plan/side views.
- `crack-pattern-preview.png`: floor plus two wall orientations, rendered with
  actual block textures. Gold outlines are diagnostic only, not in-game tint.
- `planner-map.png`: seed-1 layout; rust = full platform, grey = narrow floor,
  blue = upper floor, white outline = stairs; green/magenta dots = pillar 3/7,
  orange = pillar 8, yellow = pillar 6.
- `biome-map.png`: one pixel group per sector; turquoise = pathways, orange = old_city,
  red = pipes, grey = default, dark = globally empty. This is a planner diagnostic,
  not an in-game screenshot.
- `smoke-expected.nbt`: seed 1, sector (5,-4), X=720..863, Z=-576..-433;
  contains platforms, stairs and supported floor two.
- `smoke-solids-expected.nbt`: seed 1, sector (19,-2), X=2736..2879, Z=-288..-145;
  exercises multiple composed solid masks in a cluster.
- `smoke-pathways-expected.nbt`: seed 1, sector (-2,-3), X=-288..-145, Z=-432..-289.
- `smoke-pipes-expected.nbt`: a complete seed-1 pipes sector with extra-small
  floors, pillars_9, fitted pipe shells and procedural ruin state when selected.
- `smoke-biome-boundary-expected.nbt`: adjacent default sector (-1,-3), X=-144..-1,
  Z=-432..-289. Smoke exports read the shipped JSON, including existing overrides.
- `smoke-old-city-expected.nbt`: seed 1, sector (-30,-4), including serialized ruin decor.
- `smoke-closed_1-expected.nbt`: seed 1, sector (4,-4), with shared window slots and doorways.
- `smoke-alley-expected.nbt`: seed 1, sector (0,-5), including inlaid wood/decor.

After generating either sample in an isolated test world, compare saved chunks:
`python scripts/check_nether_support_smoke.py <world-directory> <expected.nbt>`.
The checker is read-only and checks block types, bedrock exceptions, selected
templates, serialized support version and fracture metadata. Expected block types
include actual cracked replacements and final architecture overlays. Saved formal
assignments, architecture pieces and window choices are checked too. Geometry tests additionally
check rotated block states before placement. Before this revision, the old smoke
expectations were retained in `build/pre-revision-smoke-expected` for compatibility
checks against the earlier isolated `build/final-layout-smoke` world.

Initial biome revision verification (2026-08-28, before the 1:10 update): `gradlew.bat build --offline` passed.
Across three seeds and 196,608 sectors, 116,278 nonempty sectors were default and
3,862 were pathways (ratio 0.03321, target 1/30); 308 connected patches all had
5..20 sectors. On those same sectors, T/cross fractions changed from 12,456/24,886
default cells to 5,132/18,433 pathways cells. 2,413 surrounded default junctions
received their restored supports. Independent profile-composition tests cover
two custom biome names, overridden rules, profile insertion order and cache eviction.

The isolated `build/biome-layout-smoke` world was saved with only 9/81 pathways
chunks fully generated, restarted, and then completed. Readback matched all
382,603 expected blocks across pathways, its adjacent default sector, and the
stair/upper-floor sample, including saved narrow masks, version-4 supports and
the exact crack/noise settings. The smoke server was stopped; no regular user
world was used. Existing unrelated `ceiling_lance_cluster` far-chunk warnings
remain outside this change.

Historical family-balance / 1:10 revision (2026-08-28, before sparse P3 was requested): build and all checks passed.
The observed mismatch was physical copy density, not a crossroad-only selection
rule: a read-only audit of the latest development save counted P3/P7 under
444/447 modules, but 1,096/2,258 authored pillar copies. P3 now gets the same
number of copies per arm without reducing P7's requested dense placement.
Seven regression seeds produced 6,481/6,368 family assignments and
31,512/30,776 authored copies (50.6%/49.4%); every module type is checked separately.
15,500/16,488 adjacent family pairs match, with no changes inside a family region.
Biome sampling produced 109,252 default and 10,888 pathways sectors (ratio
0.09966), in 871 connected patches, all still 5..20 sectors. Old v3 P3 placement
is separately checked for all 15 connection masks.
The isolated `build/family-balance-smoke` server was restarted with only 9/81
chunks of the stair sample fully generated, then completed that saved start and
both biome-boundary samples. All 50,114 saved blocks matched expectations,
including version-5 dense P3 metadata, P7, stairs and upper-floor support contact.
The test server was stopped; the development save was only read for the audit.

Architecture / spacing revision (2026-08-28): P3 returns to one copy per port
while P7 remains dense; the same seven-seed family assignments now yield
15,756/30,776 authored P3/P7 copies. The new spacing integration test found
93 large and 799 small components across five seeds and checked all 832
large-component pairs, reversed queries, cache eviction and mixed-biome seams.
Architecture tests cover 12,000 districts, all six set weights, nine window
choices and 43 fitted/rotated template variants. Columns appeared on
1,561/6,107 eligible bridges (25.6%); 1,531/1,937 sampled closed_1 districts
had closed_2 in their paired neighbour. Geometry tests also verify unchanged
source NBT, entry clearance, rails, explicit window air and rotated window states.

The isolated architecture smoke world was restarted after only 9/81 chunks of
the closed_1 and stair/ribcage samples had reached full generation. Remaining
chunks were then completed from the saved piece specs. The readback checks
compare final layered blocks, saved formal assignments and exact window choices.
Vanilla ore generation runs after surface structures; the checker reports its
nether-gold/quartz replacements of authored alley netherrack separately.

Final build and automated checks passed. Five saved-world samples (stairs/ribcage,
closed_1, alley, pathways and its default neighbour) matched **59,441** final
block expectations, including preserved bedrock and one explicitly reported
vanilla ore replacement. The large-solid sample has a separate unresolved
worldgen interaction: **16 brick/cracked-brick blocks at Y=24 near X=1869..1871,
Z=-132..-126 became basalt**. Vanilla BasaltPillarFeature's base/hang-off writes
can overwrite occupied blocks after structure placement; this is consistent
with the observed patch. The smoke checker deliberately still fails that sample:
brick-to-basalt is not an allowed exception. Protecting structures from natural
features is not part of this architecture revision. The isolated server was
stopped; no regular user world was changed.

Always verify in fresh terrain. Old/new generation boundaries are not repaired
retroactively. Do not run an ordinary development server against a valued world
as a smoke test.

Connected-zone / pillars_8 revision (2026-08-29): deterministic tests sampled
386 graph-partitioned zones across complete planning regions. Every zone was
connected through reciprocal module ports; 267 main zones contained 16..40 visible
architecture modules around the configured 20/27/33 targets. Smaller results were
physically isolated graph components and were not joined across empty space.
All six architecture sets and nine window choices appeared; columns_1 appeared
on 153/629 eligible bridges and 46/80 closed_1 zones touched closed_2. Geometry
checks still cover all 212 module/window/rotation variants, including no end-wall
window on dead ends and the per-tree alley wart rule. Across seven seeds the
standard support slots selected P3/P7/P8 4,444/4,138/4,267 times, with coherent
same-family clustering and successful support geometry for the new 6x47x6 NBT.

### Room refinement verification (2026-08-30)

See [the Ukrainian testing guide](NETHER_TESTING_UK.md) for reproducible commands,
statistics interpretation, custom-seed PNG/CSV maps and read-only saved-world checks.

The refinement checks cover 642 room combinations / 1,272 entrances, nine room
window designs, ceiling/cornice continuity, whole alley trees, 78 foundation
family/mask/floor combinations and 144 high-severity ruined assemblies. Every
ruined sample stayed inside the damage budget; 138 foundations were visibly
weathered, 711 whole trees/planters were removed and 3,147 single-block chips
were measured. All support capitals retained a connection to Y=0.

The isolated `build/rooms-smoke/room-refinement-smoke` world was restarted when
25 of the room sector's 81 chunks were full; remaining chunks had earlier
generation statuses. Saved block-name and structure-spec readback matched
**950,052 positions**: rooms sector (14,-14), 77,814; solids (1,20), 861,206;
alley (0,-1), 11,032. Room/foundation/erosion specs survived the restart.
Directional state checks run separately against the real NBT rotation code;
the saved-world checker compares block names, not full directional states.
The server was stopped. No ordinary user world was modified.

### Previous room/assembly saved-world verification (2026-08-30)

An isolated `build/rooms-smoke/rooms-smoke` seed-1 world was stopped after
partially generating the room and pipes sectors, then restarted and completed.
`gradlew build worldGenerationChecks` passed for this revision.
Readback matched **909,147 block expectations** across four samples:

- Rooms/ruins: sector (9,2), 65,631 blocks; saved room selections, ruin parameters
  and absorbed doorway specs match the deterministic planner after restart.
- Pipes: sector (1,1), 2,536 blocks, with visible pipe architecture.
- Pathways: sector (-2,-2), 1,716 blocks, without phantom doorway pieces.
- Solids: sector (1,20), 839,264 blocks, including all saved support assemblies.

The geometric checks independently cover all four pattern orientations, sparse
cutout voxels, inward-facing stair states, 642 room combinations and 1,272 clear
entrances. The readback retains bedrock protection and does not excuse unexpected
brick-to-basalt changes. Existing ceiling-lance far-chunk warnings still occur
above the megastructure and are outside this revision. The isolated server was
stopped; no ordinary user world was opened or modified.

## Creative defaults and brick tint

### Loot, broken remnants and joint refinement (2026-08-30)

`planning.loot` controls `chance`/`second_chance` (0.03/0.03),
`closed_chance`/`closed_second_chance` (0.06/0.06), and
`dead_end_chance`/`dead_end_second_chance` (0.30/0.30, overriding closed rates).
Only default-biome non-platform modules qualify, including stairs.
Each selected room has additional independent `room_chance`/`room_second_chance`
rolls (0.30/0.30), restricted to that room. Each second roll requires its first.
Successful module and room tickets compete in seeded order under one two-chest
cap. No safe wall position means that ticket places nothing, never a centre chest.
At most two separate chests are placed on solid walkable surfaces of the final
eroded assembly, adjacent to a masonry wall/parapet with lid/front clearance and separation; the main two-wide
cross-shaped corridor remains clear. Each receives vanilla
`minecraft:chests/end_city_treasure` with its own deterministic loot seed.
`MegaLoot` saves positions, facings and seeds for partial-chunk reloads.
Old-city `thick_columns` is a separate exception: `thick_columns_chance=0.80`
replaces exactly one supported block on its highest layer with an End City chest.
This selection is saved as normal loot, with rotation/height matching the decor.

Closed architecture emits its own doorway at reciprocal-port biome boundaries
even if the other biome has no architecture assignment. The narrow side does
not acquire an extra doorway. Closed_1/closed_2 still require variant 2.
Natural Nether spawning also excludes magma cubes, alongside ghasts, piglins
and zombified piglins; existing entities, commands and eggs are not removed.

Side-click chest rotation in the development client was Axiom's `tinker` mode,
not generated chest NBT. Local `run/config/axiom/axiom.json` now disables it;
an already running client may need Tinker turned off in its UI or a restart.

`planning.remnants` defaults to chance 0.20, `min_top_y=29`, `max_top_y=37`.
An empty module in a nonempty sector may inherit a neighbouring ruined zone's
foundation family, within the same biome instance. It receives one centred,
jagged truncated pillar, rooted at Y=0 and rising above lava at Y=25. It receives
no layout, room, architecture or loot. `MegaRemnant` persists family, broken-top
shape seed and owning zone. Entirely empty sectors stay empty.

Room joins now have six separate recipes: complete open_1 ornaments, low open_2
rails, atomic alley planters plus continued wooden paving, ribcage's two-wide
roof spine, closed_1 masonry/window-aware portal and closed_2 wall-following
cornice. All entrances replace slab thresholds with full walkable blocks.
The review atlas covers all 72 style/module/slot pairs; regression checks cover
642 combinations including rotations and multiple rooms.

Zombified piglins, piglins and ghasts are temporarily removed from Nether biome
natural spawn tables and rejected by the Nether natural-spawn check. Existing
entities, summon commands, spawn eggs and structure-authored entities are not
deleted or intercepted. Other mob types retain their existing rules.

Verification: 144/144 high-severity assemblies and foundations eroded within
their limits, with matching floor/capital cuts, 672 complete alley tree removals
and 3,112 single-block chips. Loot rolls on 200,000 samples gave 1,993 ordinary
first chests and 21 second chests; dead ends gave 60,135 first and 18,024 second.
Geometry checks cover 180 intact/ruined loot assemblies and all stair rotations
on both floors, plus 12 remnant shapes and 17 real planned remnants.

Saved-world checks matched **950,665 block expectations** across rooms (78,688),
solid bases (861,206), pathways (1,310), pipes (2,554), and loot/remnants (6,907).
The first four samples are in `build/rooms-smoke/loot-remnants-smoke`.
The final loot sample is in `build/rooms-smoke/loot-seed-smoke`: its start was
saved after partial generation, then remaining chunks generated after restart.
Both actual chest block entities preserve their End City table and saved seeds;
two standalone remnants preserve their specifications. Vanilla StructureTemplate
overwrites container seeds during placement, so MegaLoot restores its saved seed
after placement inside the current chunk's bounding box. The initial smoke run
caught this discrepancy; the corrected fresh-world readback passes.
Both isolated servers are stopped. Existing ceiling_lance far-chunk warnings and
offline authentication-key fetch warnings remain outside this revision.

Completed-catalog / +35-height revision (2026-08-28): build passed with all
212 architecture/window/rotation variants, 504 guaranteed two-platform solid
pairs and 69,696 old/new density samples. An isolated
`build/height-architecture-smoke` world was restarted with 9/81 full chunks
in both the closed_1 and stair samples, then completed those saved starts.
Six saved-world samples matched **561,381** final block expectations (bedrock
protection and one separately reported vanilla ore replacement included).
The height readback checked 20,736 columns: the roof is at Y=226, all 227..255
are air, and all 62,120 original lower bedrock blocks in the comparison area
retain their positions. The earlier basalt collision did not occur in this new
sample; no general natural-feature overwrite protection was added. Existing
ceiling_lance far-chunk warnings remain outside this change. The isolated server
was stopped; no regular user save was opened or migrated.

New creative worlds still start at noon, clear weather, with persisted vanilla
`doDaylightCycle=false` and `doWeatherCycle=false`. Loading old worlds or changing
game mode does not overwrite their settings.

Coordinate-dependent tint registration and tint indices were removed from normal,
cracked and chiseled Nether brick models. Existing texture PNGs are retained.
The separate lava-surface tint remains enabled.
