package com.raftime.endlessocean.test;

import com.raftime.endlessocean.boss.*;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import com.raftime.endlessocean.isles.design.EndTemple;
import com.raftime.endlessocean.nether.*;
import com.raftime.endlessocean.session.SeaData;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/** The lava ocean and the End temple on a real server, enabled with -Dendlessocean.nethertest=true. Players are server-side mocks: rules are tested, looks and client prediction are not. */
public final class NetherTest {
    private NetherTest() {}
    private static int checks, failed, wait = 40; private static boolean built; private static MinecraftServer srv; private static ServerLevel l, hell; private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>();
    private static ServerPlayer hero; private static BlockPos mid; private static Isle temple; private static int bad, samples, wet; private static double lost; private static Vec3 quay, portal, spot;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r}); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        srv = e.getServer(); if (!built) { built = true; l = srv.overworld(); hell = srv.getLevel(Level.NETHER); plan(); srv.tickRateManager().setTickRate(60); }
        if (hero != null && hero.connection != null) { hero.connection.resetPosition(); hero.setDeltaMovement(Vec3.ZERO); hero.setAirSupply(300); if (hero.level() == l) l.getChunkSource().move(hero); } if (wait-- > 0) return;
        Object[] s = STEPS.poll(); if (s == null) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.halt(false); wait = 1 << 30; return; }
        long t = System.nanoTime(); try { ((Runnable) s[2]).run(); } catch (Throwable x) { x.printStackTrace(); check((String) s[1], false, x.toString()); } wait = (int) s[0]; if (!s[1].equals("watch")) System.out.printf("[XTEST] -- %s took %d ms%n", s[1], (System.nanoTime() - t) / 1000000);
    }

    private static void plan() {
        String only = System.getProperty("endlessocean.nethertest.only", "");
        if (!only.equals("temple")) { step(2, "lava sea", NetherTest::sea); step(2, "islands", NetherTest::islands); step(2, "buildings", NetherTest::buildings); step(2, "pictures", NetherTest::pictures); step(2, "portals", NetherTest::portals); step(2, "falls", NetherTest::falls); }
        if (!only.equals("nether")) temple();
    }
    // ---------------------------------------------------------------- the lava ocean

    private static String hung = "";
    private static void sea() {
        Atlas a = Isles.of(hell); check("the Nether is an ocean", a != null, ""); if (a == null) return; int n = 0, ok = 0, roof = 0, floor = 0, low = 999; Map<String, Integer> ore = new TreeMap<>();
        for (int x = -2600; x <= 2600 && n < 12; x += 101) { int z = 1900 - x / 3; int X = x; if (a.near(x, z, 700).stream().anyMatch(i -> Math.max(Math.abs(i.x - X), Math.abs(i.z - z)) < i.size() / 2 + 40)) continue; n++; LevelChunk c = hell.getChunk(x >> 4, z >> 4); int gap = 0;
            for (int i = 0; i < 16; i++) for (int k = 0; k < 16; k++) { BlockPos p = c.getPos().getWorldPosition().offset(i, 0, k); boolean lava = c.getBlockState(p.atY(31)).is(Blocks.LAVA), air = c.getBlockState(p.atY(32)).isAir() && c.getBlockState(p.atY(70)).isAir() && c.getBlockState(p.atY(110)).isAir(); if (lava && air) gap++; if (c.getBlockState(p.atY(127)).is(Blocks.BEDROCK)) roof++; if (c.getBlockState(p).is(Blocks.BEDROCK)) floor++;
                for (int y = 1; y < 128; y++) { BlockState s = c.getBlockState(p.atY(y)); if (y > 60 && y < low && !s.getCollisionShape(hell, p.atY(y)).isEmpty()) { low = y; hung = s.getBlock() + " at " + p.atY(y).toShortString(); } String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(); if (id.contains("ore") || id.equals("ancient_debris")) ore.merge(id, 1, Integer::sum); } }
            if (gap > 240) ok++; }
        check("open lava at y 31 with clear air above", n > 3 && ok == n, ok + " of " + n + " chunks"); check("bedrock below and at 127", roof == n * 256 && floor == n * 256, roof + " " + floor); check("the ceiling leaves room for masts", low >= 112, "lowest rock overhead " + low + " " + hung); check("ores in the seabed", ore.size() >= 2, ore.toString());
    }
    private static void islands() {
        Atlas a = Isles.of(hell); List<Isle> near = Isles.near(hell, BlockPos.ZERO, 4200); Map<IsleType, Isle> kinds = new LinkedHashMap<>(); for (Isle i : near) kinds.putIfAbsent(i.type(), i); check("every kind of island within 4200 blocks", kinds.size() >= com.raftime.endlessocean.isles.Layouts.netherKinds(), kinds.toString()); check("land at the middle", !near.isEmpty() && near.get(0).x == 0 && near.get(0).z == 0, near.isEmpty() ? "" : near.get(0).toString());
        int budget = Integer.getInteger("endlessocean.nethertest.islands", 4); Map<String, Integer> biomes = new TreeMap<>(), ore = new TreeMap<>();
        // first the layouts a test asks for by name: they stand where a type of the old list would, and that list knows nothing of them
        List<Isle> look = new ArrayList<>(); for (String key : System.getProperty("endlessocean.layout", "").split(",")) if (!key.isBlank()) { Isle f = a.near(0, 0, 30000).stream().filter(q -> q.layout().equals(key.trim())).findFirst().orElse(null); check(key + " stands in the Nether", f != null, f == null ? "" : f.x + " " + f.z); if (f != null) look.add(f); } for (Isle i : kinds.values()) if (!look.contains(i)) look.add(i);
        for (Isle i : look) { String n = i.layout().isEmpty() ? i.type().name() : i.layout();
            long t = System.nanoTime(); List<Isle.Place> p = i.places(); long made = (System.nanoTime() - t) / 1000000; int top = 0; for (int x = i.x - i.size() / 2; x < i.x + i.size() / 2; x += 3) for (int z = i.z - i.size() / 2; z < i.z + i.size() / 2; z += 3) top = Math.max(top, (int) a.ground(x, z));
            check(n + " fits under the ceiling", top <= 121, "top " + top + ", drawn in " + made + " ms"); if (budget-- <= 0) continue; t = System.nanoTime(); int off = 0, all = 0, loot = 0, chests = 0, r = i.size() / 32 + 1;
            for (int cx = -r; cx <= r; cx++) for (int cz = -r; cz <= r; cz++) { LevelChunk c = hell.getChunk((i.x >> 4) + cx, (i.z >> 4) + cz);
                for (int q = 2; q < 16; q += 6) for (int w = 2; w < 16; w += 6) { BlockPos b = c.getPos().getWorldPosition().offset(q, 0, w); int g = (int) a.ground(b.getX(), b.getZ()); all++; if (g < 33) { if (!c.getBlockState(b.atY(31)).getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) off++; } else if (c.getBlockState(b.atY(g - 1)).isAir()) off++; if (g > 33) biomes.merge(hell.getBiome(b.atY(g)).unwrapKey().map(k -> i.type() + "/" + k.location().getPath()).orElse("?"), 1, Integer::sum);
                    for (int y = 5; y < 120; y++) { String id = BuiltInRegistries.BLOCK.getKey(c.getBlockState(b.atY(y)).getBlock()).getPath(); if (id.contains("ore") || id.equals("ancient_debris")) ore.merge(id, 1, Integer::sum); } } }
            for (Isle.Place q : p) if (q.kind().equals(Anchor.CHEST)) { chests++; if (hell.getBlockEntity(q.pos()) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity b && b.getLootTable() != null) loot++; }
            check(n + " stands as drawn", off < all * .1, off + " of " + all + " columns off, made in " + (System.nanoTime() - t) / 1000000 + " ms for " + (2 * r + 1) * (2 * r + 1) + " chunks"); check(n + " chests have loot", chests > 1 && loot == chests, loot + " of " + chests); System.out.println("[XTEST] " + n + " at " + i.x + " " + i.z + ", look " + i.baked().pal);
        }
        System.out.println("[XTEST] biomes on islands " + biomes); check("ores inside the islands", ore.size() >= 2, ore.toString()); check("several biomes", biomes.keySet().stream().map(k -> k.substring(k.indexOf('/'))).distinct().count() >= 3, "");
    }
    private static void buildings() {
        Atlas a = Isles.of(hell); Map<String, Integer> found = new TreeMap<>(); int sites = 0, used = 0; var reg = hell.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Isle i : Isles.near(hell, BlockPos.ZERO, 2600)) for (Isle.Site s : i == a.start() ? List.<Isle.Site>of() : i.sites(a)) { sites++; ChunkAccess c = hell.getChunk(s.x() >> 4, s.z() >> 4, ChunkStatus.STRUCTURE_STARTS); boolean any = false; for (var e : c.getAllStarts().entrySet()) if (e.getValue().isValid()) { found.merge(String.valueOf(reg.getKey(e.getKey())), 1, Integer::sum); any = true; } if (any) used++; }
        check("flat places are built on", sites > 8 && used * 2 > sites, used + " of " + sites + " " + found); check("a fortress within 2600", found.keySet().stream().anyMatch(k -> k.contains("fortress")), ""); check("a bastion within 2600", found.keySet().stream().anyMatch(k -> k.contains("bastion")), "");
    }
    /** Whole islands as they came out, with what the game and the pack built on them, for tools/isles/preview.py. */
    private static void pictures() {
        Atlas a = Isles.of(hell); var reg = hell.registryAccess().registryOrThrow(Registries.STRUCTURE); Set<String> want = new HashSet<>(List.of("fortress", "bastion_remnant", "burning_arena", "soul_black_smith", "NETHER_MAINLAND")); Map<String, Mat> names = new HashMap<>(); for (Mat m : Mat.values()) names.putIfAbsent(m.block, m);
        for (Isle i : Isles.near(hell, BlockPos.ZERO, 2600)) {
            if (want.isEmpty() || i == a.start()) continue; String tag = null; if (want.contains(i.type().name())) tag = i.type().name(); for (Isle.Site s : i.sites(a)) for (var e : hell.getChunk(s.x() >> 4, s.z() >> 4, ChunkStatus.STRUCTURE_STARTS).getAllStarts().entrySet()) if (e.getValue().isValid() && want.contains(reg.getKey(e.getKey()).getPath())) { if (tag == null) tag = reg.getKey(e.getKey()).getPath(); System.out.println("[XTEST] " + reg.getKey(e.getKey()) + " box " + e.getValue().getBoundingBox() + " on " + i + ", ground " + (int) a.ground(s.x(), s.z())); }
            if (tag == null || !want.remove(tag)) continue; int n = i.size(), ny = 95, x0 = i.x - n / 2, z0 = i.z - n / 2, wet = 0; Volume v = new Volume(n, n, ny, 1, 16, Mat.LAVA, Mat.NETHERRACK); BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int c = 0; c < v.n2; c++) { int x = x0 + c % n, z = z0 + c / n; LevelChunk ch = hell.getChunk(x >> 4, z >> 4); for (int y = 1; y < ny; y++) { BlockState s = ch.getBlockState(p.set(x, y + 16, z)); if (s.isAir()) continue; Mat m = names.get(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath()); if (s.is(Blocks.WATER)) wet++; if (m == null) m = s.is(Blocks.SOUL_FIRE) ? Mat.SOUL_FIRE : s.getCollisionShape(hell, p).isEmpty() ? s.getFluidState().isEmpty() ? Mat.CRIMSON_CAP : Mat.LAVA : BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("nether_brick") ? Mat.BRICK_NETHER : BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("ore") ? Mat.NETHERRACK : s.is(Blocks.SOUL_SOIL) ? Mat.SOUL_SAND : Mat.BRICK_BLACK; v.set(c, y, m); } }
            try { java.nio.file.Path d = java.nio.file.Path.of("dump"); java.nio.file.Files.createDirectories(d); try (var o = new java.io.DataOutputStream(new java.io.BufferedOutputStream(new java.util.zip.GZIPOutputStream(java.nio.file.Files.newOutputStream(d.resolve(tag + ".vol")))))) { byte[] h = (n + " " + n + " " + ny + " 16 0 30 1 0 NaN 0 nether " + i.type() + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8); o.writeInt(h.length); o.write(h); o.write(v.v); } } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        }
        check("pictures of islands with buildings", want.size() < 4, "missing " + want);
    }
    private static void portals() {
        Atlas a = Isles.of(hell); BlockPos open = null; for (int x = 300; x < 4000 && open == null; x += 37) if (a.over(x, 900) == null) open = new BlockPos(x, 70, 900); hell.getChunk(open);
        var f = hell.getPortalForcer().createPortal(open, Direction.Axis.X); check("a portal over open lava", f.isPresent(), open + ""); if (f.isEmpty()) return; BlockPos p = f.get().minCorner; int firm = 0; for (int x = -2; x <= 3; x++) for (int z = -3; z <= 3; z++) if (hell.getBlockState(p.offset(x, -1, z)).is(Blocks.OBSIDIAN) && hell.getBlockState(p.offset(x, 0, z)).getFluidState().isEmpty()) firm++;
        check("stands on its own quay", firm == 42 && hell.getBlockState(p).is(Blocks.NETHER_PORTAL) && p.getY() == 33, firm + " of 42 at " + p); check("it is found again", hell.getPortalForcer().findClosestPortalPosition(open, true, hell.getWorldBorder()).isPresent(), "");
        BlockPos home = new BlockPos(0, 70, 0); f = hell.getPortalForcer().createPortal(home, Direction.Axis.Z); p = f.orElseThrow().minCorner; int solid = 0; for (int x = -2; x <= 2; x++) for (int z = -1; z <= 2; z++) if (hell.getBlockState(p.offset(x, -1, z)).isFaceSturdy(hell, p.offset(x, -1, z), Direction.UP)) solid++; check("the first portal comes out on land", solid == 20 && a.ground(p.getX() + 3, p.getZ()) > 32, solid + " of 20 at " + p);
    }
    private static void falls() {
        for (Isle i : Isles.near(hell, BlockPos.ZERO, 4200)) if (i.type() == IsleType.MAGMA_PEAK) { for (Isle.Place q : i.places(Anchor.HOOK)) if (q.arg().equals("falls")) { double x = q.pos().getX() + 4, z = q.pos().getZ() + 3; Vec3 v = NetherSea.push(hell, x, z); check("falls push away from their foot", v.length() > .5 && v.length() < 8, v + ""); Vec3 off = NetherSea.push(hell, 2 * i.x - x, 2 * i.z - z), start = NetherSea.push(hell, 0, 0); check("and nowhere else", off == Vec3.ZERO && start == Vec3.ZERO, off + " " + start); var boat = net.minecraft.world.entity.EntityType.BOAT.create(hell); boat.setPos(x, 32.2, z); hell.getChunk(BlockPos.containing(x, 32, z)); boat.tickCount = 5; NetherSea.drift(new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(boat)); check("a boat at their foot is moved", boat.getDeltaMovement().horizontalDistance() > .005, boat.getDeltaMovement() + ""); return; } } check("a Magma Peak with falls", false, "none");
    }

    // ---------------------------------------------------------------- the End temple

    private static SeaData data() { return SeaData.get(srv); }
    private static Mob boss() { return data().bossId != null && l.getEntity(data().bossId) instanceof Mob m ? m : null; }
    private static void to(Vec3 p) { hero.teleportTo(l, p.x, p.y, p.z, 0, 0); hero.setDeltaMovement(Vec3.ZERO); }
    private static Vec3 at(String hook) { for (Isle.Place p : temple.places(Anchor.HOOK)) if (p.arg().equals(hook)) return Vec3.atBottomCenterOf(p.pos()); throw new IllegalStateException(hook); }
    private static void temple() {
        if (Temple.beaten(srv)) { // the second start of a world that was won
            step(5, "won before", () -> { temple = Isles.of(l).temple(); boolean drawn = temple.places(Anchor.HOOK).stream().anyMatch(p -> p.arg().equals("frame")); portal = at(drawn ? "frame" : "portal"); for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) l.getChunk((temple.x >> 4) + x, (temple.z >> 4) + z); int shut = 0, lit = 0; for (BlockPos p : Temple.door()) if (!l.getBlockState(p).isAir()) shut++; for (int x = -1; x < 2; x++) for (int z = -1; z < 2; z++) if (l.getBlockState(BlockPos.containing(portal).offset(x, 0, z)).is(Blocks.END_PORTAL)) lit++;
                check("after a restart the gate is still open", shut == 0 && !Temple.door().isEmpty(), shut + " blocks of " + Temple.door().size()); check("and the portal still lit", lit == 9, lit + ""); check("and the layout is the same", drawn != Boolean.getBoolean("endlessocean.rejectend"), temple.plan().key()); hero = ShipTest.mock(srv, "TempleHero"); hero.setGameMode(GameType.SURVIVAL); hero.setNoGravity(true); to(at("quay")); });
            step(400, "come back", () -> {}); step(5, "no guardian", () -> { check("nothing wakes", data().phase == SeaData.Phase.NONE, data().phase + ""); BlockPos b = BlockPos.containing(at("gate")).above(1); check("one may build there", !Temple.guards(l, b), ""); }); return;
        }
        step(5, "temple in place", () -> {
            Atlas a = Isles.of(l); temple = a.temple(); mid = Temple.where(l); check("there is one End temple", temple != null, temple + ""); double d = Math.hypot(temple.x, temple.z); check("3000 to 4500 from the start", d >= 2999 && d <= 4501, (int) d + ""); long twins = Isles.near(l, BlockPos.ZERO, 9000).stream().filter(i -> i.type() == IsleType.END_TEMPLE).count(); check("and only one", twins == 1, twins + "");
            BlockPos f = l.findNearestMapStructure(StructureTags.EYE_OF_ENDER_LOCATED, new BlockPos(0, 64, 0), 100, false); check("Eyes of Ender point to it", f != null && f.getX() == temple.x && f.getZ() == temple.z, f + ""); quay = at("quay"); boolean drawn = temple.places(Anchor.HOOK).stream().anyMatch(p -> p.arg().equals("frame")); portal = at(drawn ? "frame" : "portal"); System.out.println("[XTEST] note layout " + temple.plan().key() + (drawn ? "" : ", as the temple of 2.0") + ", middle " + mid + ", frames " + portal); check("the frames stand in the middle of the place", Math.hypot(portal.x - temple.x, portal.z - temple.z) < 3, portal + ""); check("a refused layout falls back", drawn != Boolean.getBoolean("endlessocean.rejectend"), "");
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) l.getChunk((temple.x >> 4) + x, (temple.z >> 4) + z); int frames = 0; BlockPos c = BlockPos.containing(portal); for (Direction q : Direction.Plane.HORIZONTAL) for (int k = -1; k < 2; k++) { BlockState s = l.getBlockState(c.relative(q, 2).relative(q.getClockWise(), k)); if (s.is(Blocks.END_PORTAL_FRAME) && s.getValue(EndPortalFrameBlock.FACING) == q.getOpposite() && !s.getValue(EndPortalFrameBlock.HAS_EYE)) frames++; }
            check("twelve empty frames look at the middle", frames == 12, frames + " at " + c); BlockState deep = l.getBlockState(new BlockPos(temple.x + 160, 40, temple.z)), deep2 = l.getBlockState(new BlockPos(temple.x - 160, 40, temple.z)); check("the ring sea is water", deep.is(Blocks.WATER) && deep2.is(Blocks.WATER), deep + " " + deep2); });
        step(5, "seal", () -> {
            Vec3 g = at("gate"); BlockPos door = shut(); /* the middle of the door */ BlockState was = l.getBlockState(door); check("the doors are shut", !was.isAir(), was + ""); l.setBlock(door, Blocks.AIR.defaultBlockState(), 3); l.destroyBlock(door, true); BlockPos wall = door.above(24); while (l.getBlockState(wall).isAir()) wall = wall.below(); BlockState brick = l.getBlockState(wall); l.destroyBlock(wall, true); check("no block of it can be changed", l.getBlockState(door) == was, l.getBlockState(door) + ""); l.explode(null, g.x, g.y + 2, g.z, 8, Level.ExplosionInteraction.TNT); int dust = l.getEntitiesOfClass(ItemEntity.class, new AABB(door).inflate(40)).size(); check("blasts do nothing", l.getBlockState(door) == was && l.getBlockState(wall) == brick && !brick.isAir(), brick + ""); check("and nothing drops from it", dust == 0, dust + " items");
            hero = ShipTest.mock(srv, "TempleHero"); hero.setGameMode(GameType.SURVIVAL); hero.setNoGravity(true); to(new Vec3(0, 90, 0)); l.setBlock(new BlockPos(temple.x + 230, 70, temple.z), Blocks.STONE.defaultBlockState(), 3); check("the sea around it is free", l.getBlockState(new BlockPos(temple.x + 230, 70, temple.z)).is(Blocks.STONE), "");
            double out = TempleStorm.strength(l, temple.x + 400, temple.z), in = TempleStorm.strength(l, temple.x + 230, temple.z), eye = TempleStorm.strength(l, temple.x + 60, temple.z); check("a storm with a calm eye", out == 0 && in > .95 && eye == 0, out + " " + in + " " + eye); });
        step(20, "step inside", () -> to(portal));
        step(5, "thrown out", () -> { check("nobody stays in the sealed hall", hero.position().distanceTo(quay) < 6, hero.position() + " quay " + quay); check("no advancement for that", !done(), ""); check("chorus fruit cannot enter", EventHooks.onChorusFruitTeleport(hero, portal.x, portal.y, portal.z).isCanceled(), ""); });
        step(20, "a hook thrown at it", () -> { to(quay.add(0, .1, 0)); Vec3 d = portal.subtract(quay).multiply(1, 0, 1).normalize(); hero.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z))); hero.setXRot(30); hero.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.raftime.endlessocean.Reg.DIAMOND_HOOK.get())); ((com.raftime.endlessocean.item.HookItem) hero.getMainHandItem().getItem()).throwHook(hero, hero.getMainHandItem(), 1); });
        step(5, "no hold", () -> { var h = com.raftime.endlessocean.entity.HookEntity.of(hero); check("a hook finds no hold on the sealed temple", h != null && !(h.held() && Temple.guards(l, h.blockPosition())) && h.distanceTo(hero) < 30, h == null ? "gone" : h.position() + " from " + hero.position()); if (h != null) h.discard(); hero.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); });
        for (int k = 0; k < 60; k++) step(15, "watch", () -> { /* the leap waits for the sea around to be made, which takes seconds and not ticks: a server that catches up would run out of ticks first */ if (data().phase == SeaData.Phase.NONE) try { Thread.sleep(400); } catch (InterruptedException e) { throw new IllegalStateException(e); } });
        step(20, "the guardian wakes", () -> { check("it wakes", data().phase != SeaData.Phase.NONE && Encounter.guarding(data()), data().phase + ""); samples = bad = wet = 0; });
        for (int k = 0; k < 80; k++) step(10, "watch", () -> { Mob b = boss(); if (b == null) return; samples++; if (b.isInWater()) wet++; double r = Math.hypot(b.getX() - temple.x, b.getZ() - temple.z); if (r < 60 || r > 300) { bad++; lost = r; } });
        step(1, "fight", () -> { Mob b = boss(); check("the fight is on", b != null && data().phase == SeaData.Phase.COMBAT, data().phase + " " + b); check("it keeps to the ring sea", samples > 40 && bad == 0, bad + " of " + samples + " outside, last " + (int) lost); check("and mostly in the water", wet * 2 > samples, wet + " of " + samples); if (b != null) { b.hurt(l.damageSources().playerAttack(hero), 30); System.out.println("[XTEST] health " + b.getHealth() + " of " + b.getMaxHealth()); } });
        step(300, "leave", () -> to(new Vec3(temple.x + 900, 90, temple.z)));
        step(1200, "still remembers", () -> check("fifteen seconds away change nothing", Encounter.guarding(data()), ""));
        step(140, "forgotten", () -> { check("a minute away and it sleeps", !Encounter.guarding(data()) && data().phase == SeaData.Phase.NONE, data().phase + ""); check("the temple is still shut", !Temple.beaten(srv), ""); to(quay.add(0, .1, 0)); });
        step(320, "wakes again", () -> { });
        step(20, "beat it", () -> { Mob b = boss(); check("it is back, unhurt", b != null && b.getHealth() > b.getMaxHealth() - 20, /* thirty were taken before it slept; a passing shark may have had a bite since */ b == null ? "none" : b.getHealth() + ""); if (b != null) { b.setInvulnerable(false); b.setNoAi(false); spot = b.position(); b.hurt(l.damageSources().genericKill(), Float.MAX_VALUE); if (b.isAlive()) b.kill(); } });
        step(460, "death", () -> check("it dies", data().phase == SeaData.Phase.DYING || Temple.beaten(srv), data().phase + ""));
        step(5, "open", () -> { check("the temple counts as won", Temple.beaten(srv), data().phase + ""); int shut = 0; for (BlockPos p : Temple.door()) if (!l.getBlockState(p).isAir()) shut++; check("the gate stands open", shut == 0, shut + " blocks left");
            List<String> items = l.getEntitiesOfClass(ItemEntity.class, new AABB(spot, spot).inflate(120)).stream().filter(i -> i.getAge() < 464 /* what lay there before is not its doing */).map(i -> BuiltInRegistries.ITEM.getKey(i.getItem().getItem()) + " at " + i.blockPosition().toShortString() + " age " + i.getAge() + (i.hasGlowingTag() ? " glowing" : "")).filter(i -> i.startsWith("cataclysm")).toList(); check("it drops nothing", items.isEmpty(), items + " it died at " + spot); BlockPos b = BlockPos.containing(temple.x + 30, 63 + 60, temple.z); l.setBlock(b, Blocks.GLASS.defaultBlockState(), 3); check("its blocks can be changed now", l.getBlockState(b).is(Blocks.GLASS), ""); to(portal.add(0, 1.2, 4)); });
        step(20, "inside", () -> { });
        step(5, "portal", () -> { check("one may stay in the hall", hero.position().distanceTo(portal) < 8, hero.position() + ""); check("follow_ender_eye is done", done(), ""); hero.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ENDER_EYE, 12)); BlockPos c = BlockPos.containing(portal);
            for (Direction q : Direction.Plane.HORIZONTAL) for (int k = -1; k < 2; k++) { BlockPos p = c.relative(q, 2).relative(q.getClockWise(), k); hero.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(hero, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false))); } int n = 0; for (int x = -1; x < 2; x++) for (int z = -1; z < 2; z++) if (l.getBlockState(c.offset(x, 0, z)).is(Blocks.END_PORTAL)) n++; check("twelve eyes light the End portal", n == 9, n + " of 9, eyes left " + hero.getMainHandItem().getCount()); });
        step(5, "through it", () -> { BlockPos c = BlockPos.containing(portal); to(portal); var way = ((Portal) Blocks.END_PORTAL).getPortalDestination(l, hero, c); if (way != null) hero.changeDimension(way); check("it leads to the End", way != null && hero.level().dimension() == Level.END, hero.level().dimension().location() + " " + hero.position()); });
    }
    /** A block in the middle of the shut door, two courses up. */
    private static BlockPos shut() { List<BlockPos> d = Temple.door().stream().filter(p -> !l.getBlockState(p).isAir()).toList(); int y = d.stream().mapToInt(BlockPos::getY).min().orElseThrow() + 2; List<BlockPos> row = d.stream().filter(p -> p.getY() == y).toList(); double x = row.stream().mapToInt(BlockPos::getX).average().orElseThrow(), z = row.stream().mapToInt(BlockPos::getZ).average().orElseThrow(); return row.stream().min(Comparator.comparingDouble(p -> Math.hypot(p.getX() - x, p.getZ() - z))).orElseThrow(); }
    private static boolean done() { var a = srv.getAdvancements().get(ResourceLocation.withDefaultNamespace("story/follow_ender_eye")); return a != null && hero.getAdvancements().getOrStartProgress(a).isDone(); }
}
