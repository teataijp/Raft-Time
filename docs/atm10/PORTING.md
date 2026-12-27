# Porting an island design from Python to Java
Package `com.raftime.endlessocean.isles`: `build/` is the kit (engine lead owns it), `design/` holds one class per island (`implements Blueprint`, porter owns it). No Minecraft classes in either, so everything compiles and renders locally in seconds.

**The random numbers are numpy's own.** `Rng` gives the same draws as `np.random.default_rng(seed)`, and all noise is the same. Make the same draws in the same order and the Java island is block for block the approved one. The tool counts the blocks that differ; aim for (nearly) 0.

    python3 tools/isles/preview.py CrescentBay 1 small.crescent_bay     # Java beside Python, /tmp/isles/WORKTREE/CrescentBay_1.png, and the difference
    python3 tools/isles/preview.py CrescentBay 1 game yaw=40 zoom=1.5   # Java only, without the plants the pack grows itself

Read `design/CrescentBay.java` beside `crescent_bay` in small.py first: it is a complete example (0 blocks differ).

| Python | Java |
|---|---|
| `I=Isle(n,ny,seed,sea=24)` | `new Volume(n, ny, seed, 24)`; `SmallKit` = small.py's `start`, `LargeKit` = large_tools.py |
| `h=np.where(X>3,a,b)` new field | `double[] h = I.field((x, z, c) -> x > 3 ? a[c] : b)` |
| `h=np.where(...h...)` | `I.edit(h, (v, x, z, c) -> ...)` in place, so h stays final for lambdas |
| boolean field | `boolean[] k = I.mask((x, z, c) -> ...)` |
| `fbm sm vn seg hypot clip smin` | same names, `import static ...build.Grid.*`; `I.seg(pts)` gives `.d()` and `.t()` per column |
| `nd.maximum_filter, gaussian_filter, distance_transform_edt, label, zoom` | `I.maximum(a,k)`, `I.gauss(a,s)`, `I.edt(mask)`, `Grid.label`, `Grid.zoom` |
| `I.v[mask3d]=0`, `I.v[...]=m('tuff')` | `I.carve((c, y, m) -> ...)`, `I.solid((c, y, m) -> ..., TUFF)`; y is the raw level (`I.sea` = first air), m the material id (`m == STONE.id`, or `Mat.set(..)[m]`) |
| `N=I.noise3(...)` | `var N = I.noise3(...)`, then `N.at(c, y)`; computed only where asked, put the cheap tests first |
| `I.sdf put box cyl ball tube path tree dock crumble strata floor slope at flood waterfall` | same names and argument order; `None` = `null` |
| `I.skin/forest/scatter(..., key=value)` | `I.skin(top, Opt.o().on(..).beachH(1).slope(1.45))` |
| `r.shuffle(np.argwhere(k))` | shuffle the list of column numbers |

**What the game places.** Every `Mat` has a class. *Natural* (stone, dirt, grass, sand, snow): only the shape is used, the pack's biome paints it. *Character* rock (andesite, terracotta, basalt, ice, calcite, gravel...): placed where it is within a few blocks of the surface. *Built* materials: always placed. Ownership can be set: `I.built(() -> ...)` around anything built, including its air (dry rooms under water, stone used as masonry); `I.wild(() -> ...)` for ordinary plants. `forest`, `plant` and leafy `scatter` are wild by themselves and are NOT placed; a direct `tree(...)` is a landmark and is. `raft`/`person` are preview only. `I.block(x, y, z, "minecraft:oak_stairs[facing=east]", PLANKS)` sets an exact block state.

**What a design must declare.** `label` (for tests and plans), `landing(x,z,r)`, `chest(x,y,z,tier)` with `main`, `side`, `secret` or `temple:NAME`, `secret`, `site(x,z,room)` flat ground for the pack's buildings, `guard(x,y,z,name)`, `hook(name,x,y,z,r)` for mechanics, `protect(box)`, `mustWalk`/`mustSail` for every route a player needs (a blocked route draws the island again with the next seed), `I.temp`/`I.humid` (-1..1) so the biome suits the palette. Then register it in `IsleType`.

Keep a build under about 3 seconds and use no static mutable state: designs run on background threads.

`LargeKit` holds all of large_tools.py: `new Frame()`, `seabed grow drainage trail pad shelf calm outline`, `new River().run/lake`, `build(h, "grey", new Rock().amp(3).lean(lx, lz).trails(d))`, `beds rebed tidy unlean two`, `dress(top, new Dress().ledge(..).river(R))`, `layWater`, `stand woods clear boulders`, `bridgeDeck ropebridge tower hut cairn henge litChest pier shore reef`, and `view(...)` last (it also removes loose bits, as in Python). `I._f`, `I._sl` are `I.f`, `I.sl`; `I.loose(on, corners, least, wet)` replaces `nd.label` clean-ups on the whole volume. `design/HangingIsles.java` is the example (1 block differs, the added chest). `frozen=true` in `layWater` gives the ice falls of the pictures; use false so falls are water.

## Into the world
1. Add the island to `IsleType`: `VOLCANO(320, 1, 2, new Volcano())` = grid width, group (0 small, 1 medium, 2 clusters, 3 huge, 4 the common temple, 5 rare temples, 6 Nether, 7 huge Nether, 8 placed by name), number of building sites to look for when the design declares none, design. It replaces the old height-map entry of that name.
2. Test it: `isles minecraft:normal 1100 -Dt.isletest=true -Dt.isletest.types=VOLCANO,THE_MAW` in ci/tests.txt. The nearest island of each type is generated whole and compared with its design block by block, chests and routes are checked on the real blocks, and `dump/VOLCANO.vol` comes back for `preview.py --file dump/VOLCANO.vol out.png`. Look at the picture.
3. Biomes: `I.temp`, `I.humid`; `I.relief` (-1 marsh, 0 plain, 0.4 wooded hills, 0.7 plateau such as meadow and cherry grove, 1 peaks) and `I.variant` (1 = the rarer sister biome) when the palette needs a certain one; `I.climate(step, temp, humid, relief, land)` for zones on huge islands. `I.own = true` places natural materials too.
4. At run time: `Isles.near(level, pos, reach)` lists islands without building any; `isle.placesNow()` gives everything the design declared in world coordinates, or null until the island is built; `isle.places(kind)` waits for it. `isle.id()` never changes.
Changing a design later does not change islands already drawn in a world: each is kept in the save under `endlessocean/isles`.
