package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import com.raftime.endlessocean.temple.*;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * No lamp in the air and no hidden inscription (-Dendlessocean.lamptest=true).
 * lamptest.seeds=N with lamptest.types: that many drawings of each kind, without a world. lamptest.world=TYPE,TYPE: the islands themselves.
 * lamptest.level=nether: the islands of the lava sea.
 * lamptest.old=true: the world was made by an earlier version, and what that left is tidied up now.
 */
public final class LampTest {
    private LampTest() {}
    private static final ArrayDeque<Runnable> STEPS = new ArrayDeque<>(); private static int checks, failed, pause = 20; private static boolean built; private static ServerLevel l;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void step(int wait, Runnable r) { STEPS.add(() -> pause = wait); STEPS.add(r); }
    private static List<IsleType> kinds(String p) { List<IsleType> o = new ArrayList<>(); for (String n : System.getProperty(p, "").split(",")) if (!n.isBlank()) o.add(IsleType.valueOf(n.trim())); return o; }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!built) { built = true; MinecraftServer s = e.getServer(); l = System.getProperty("endlessocean.lamptest.level", "").equals("nether") ? s.getLevel(net.minecraft.world.level.Level.NETHER) : s.overworld(); script(); }
        if (pause > 0) { pause--; return; } Runnable r = STEPS.poll(); if (r == null) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); pause = Integer.MAX_VALUE; e.getServer().halt(false); return; }
        try { r.run(); } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t + ""); }
    }
    private static void script() {
        int n = Integer.getInteger("endlessocean.lamptest.seeds", 0); if (n > 0) step(0, () -> drawings(kinds("endlessocean.lamptest.types"), n));
        boolean old = Boolean.getBoolean("endlessocean.lamptest.old"); Atlas a = Isles.of(l); int k = 0; Set<String> made = new HashSet<>(); // what the old world drew: a denser sea has new islands nearer by
        if (old) try (var f = java.nio.file.Files.walk(l.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("endlessocean/isles"))) { f.map(p -> p.getFileName().toString()).filter(p -> p.endsWith(".isle")).forEach(p -> made.add(p.substring(0, p.length() - 5))); } catch (java.io.IOException x) { check("drawings of the old world", false, x + ""); }
        for (IsleType t : kinds("endlessocean.lamptest.world")) { Isle i = a.near(0, 0, 30000).stream().filter(q -> q.type() == t && (!old || made.contains(q.id()))).min(Comparator.comparingDouble(q -> Math.hypot(q.x, q.z))).orElse(null); if (i == null) { check(t + " exists", false, ""); continue; } if (old) old(i, k++ == 0); else fresh(i); }
    }

    // ---------------------------------------------------------------- drawings

    private static void drawings(List<IsleType> types, int seeds) {
        long t0 = System.nanoTime(); ExecutorService pool = Executors.newFixedThreadPool(3); Semaphore room = new Semaphore(6);
        for (IsleType t : types) { List<Future<?>> all = new ArrayList<>(); long t1 = System.nanoTime();
            AtomicInteger before = new AtomicInteger(), hung = new AtomicInteger(), after = new AtomicInteger(), hidden = new AtomicInteger(), shut = new AtomicInteger(), signs = new AtomicInteger(), done = new AtomicInteger(); Map<String, String> first = new ConcurrentHashMap<>(); int cost = Math.min(6, Math.max(1, t.size * t.size / 90000));
            for (int s = 0; s < seeds; s++) { long seed = s; all.add(pool.submit(() -> { room.acquire(cost); try {
                Volume v = t.design.build(seed); List<String> bad = Check.problems(v); int n = Lamps.mend(v); before.addAndGet(n); if (n > 0) hung.incrementAndGet(); if (bad.isEmpty() && !Check.problems(v).isEmpty()) { shut.incrementAndGet(); first.putIfAbsent("route", "seed " + seed + " " + Check.problems(v)); }
                Baked b = Baked.of(v); int left = b.loose().length; after.addAndGet(left); if (left > 0) { int q = b.loose()[0][0]; first.putIfAbsent("lamp", "seed " + seed + " at " + (q / b.ny % b.nx - b.nx / 2) + " " + (q % b.ny - b.sea) + " " + (q / b.ny / b.nx - b.nz / 2)); }
                for (Anchor k : v.anchors) if (k.arg().startsWith("sign:")) signs.incrementAndGet(); List<String> h = Sight.hidden(v); if (!h.isEmpty()) { hidden.addAndGet(h.size()); first.putIfAbsent("sign", "seed " + seed + " " + h); } done.incrementAndGet();
            } finally { room.release(cost); } return null; })); }
            for (Future<?> f : all) try { f.get(); } catch (InterruptedException | ExecutionException x) { x.printStackTrace(); check("drawing", false, x + ""); }
            check(t + " has no lamp in the air", done.get() == seeds && after.get() == 0, done + " drawings, " + before + " loose lamps on " + hung + " of them before, " + after + " after " + first.getOrDefault("lamp", "")); if (signs.get() > 0) check(t + " inscriptions can be read", hidden.get() == 0, signs + " signs, " + hidden + " hidden " + first.getOrDefault("sign", "")); check(t + " posts block no route", shut.get() <= seeds / 50, shut + " drawings blocked by them, which are drawn again " + first.getOrDefault("route", "") + ", " + (System.nanoTime() - t1) / 1000000000 + " s");
        }
        pool.shutdown(); System.out.println("[XTEST] note drawings took " + (System.nanoTime() - t0) / 1000000000 + " s");
    }

    // ---------------------------------------------------------------- islands in the world

    private static void hold(Isle i, boolean on) { int r = i.size() / 2; for (int x = i.x - r >> 4; x <= i.x + r >> 4; x++) for (int z = i.z - r >> 4; z <= i.z + r >> 4; z++) { l.setChunkForced(x, z, on); if (on) l.getChunk(x, z); } }
    /** Every lamp of our drawing that hangs in the air. */
    private static List<BlockPos> hanging(Isle i) {
        List<BlockPos> o = new ArrayList<>(); int r = i.size() / 2; for (int x = i.x - r >> 4; x <= i.x + r >> 4; x++) for (int z = i.z - r >> 4; z <= i.z + r >> 4; z++) { LevelChunk c = l.getChunk(x, z);
            for (int s = 0; s < c.getSectionsCount(); s++) { var q = c.getSection(s); if (q.hasOnlyAir() || !q.maybeHas(Lamplighter::lamp)) continue; int y0 = SectionPos.sectionToBlockCoord(c.getSectionYFromSectionIndex(s)); if (y0 < 16) continue; for (int n = 0; n < 4096; n++) if (Lamplighter.lamp(q.getBlockState(n & 15, n >> 8, n >> 4 & 15))) { BlockPos p = new BlockPos((x << 4) + (n & 15), y0 + (n >> 8), (z << 4) + (n >> 4 & 15)); if (Lamplighter.hangs(l, p) && drawn(i, p) != null) o.add(p); } } } return o;
    }
    private static BlockState drawn(Isle i, BlockPos p) { Baked b = i.baked(); return IslePlacer.drawn(b, b.col(p.getX() - i.x, p.getZ() - i.z), p.getY() - i.level() + b.sea); }
    /** What is left of the small bodies of our drawing that hang free; the one a player built on may stay. */
    private static List<BlockPos> scraps(Isle i) {
        List<BlockPos> o = new ArrayList<>(); Baked b = i.baked(); for (int[] q : b.loose()) if (q.length <= 12) for (int k : q) { int c = k / b.ny; BlockPos p = new BlockPos(i.x - b.nx / 2 + c % b.nx, i.level() - b.sea + k % b.ny, i.z - b.nz / 2 + c / b.nx); if (l.getBlockState(p).isAir() || l.getBlockState(p).getBlock() instanceof LiquidBlock || l.getBlockState(p) != drawn(i, p)) continue;
            String by = held(i, b, q); if (by == null) o.add(p); else System.out.println("[XTEST] note " + l.getBlockState(p).getBlock() + " at " + p.toShortString() + " stays, held by " + by); break; } return o;
    }
    /** What the world has beside a body of our drawing, or null. */
    private static String held(Isle i, Baked b, int[] q) {
        Set<BlockPos> own = new HashSet<>(); for (int k : q) { int c = k / b.ny; own.add(new BlockPos(i.x - b.nx / 2 + c % b.nx, i.level() - b.sea + k % b.ny, i.z - b.nz / 2 + c / b.nx)); }
        for (BlockPos p : own) for (Direction d : Direction.values()) { BlockState n = l.getBlockState(p.relative(d)); if (!own.contains(p.relative(d)) && !Lamplighter.loose(n) && !(n.getBlock() instanceof LeavesBlock)) return n + " " + p.relative(d).toShortString(); } return null;
    }
    private static String some(List<BlockPos> p) { return p.size() + p.stream().limit(3).map(q -> " " + l.getBlockState(q).getBlock() + " " + q.toShortString()).reduce("", String::concat); }

    private static void fresh(Isle i) {
        step(0, () -> hold(i, true)); step(60, () -> { List<BlockPos> h = hanging(i); check(i.type() + " is made without lamps in the air", h.isEmpty() && i.baked().loose().length == 0, some(h) + ", " + i); hold(i, false); });
    }

    private static List<BlockPos> had; private static BlockPos kept, set; private static int before;
    private static int hidden(Trial t, StringBuilder w) {
        int n = 0; for (Isle.Place p : t.inscriptions().all()) {
            BlockState b = l.getBlockState(p.pos()); if (!(b.getBlock() instanceof StandingSignBlock)) { n++; w.append(p.arg()).append(" is ").append(b).append("; "); continue; }
            int way = way(b); String s = ""; for (int[] e : Sight.SPACE) { if (e[0] > 2) continue; /* old closets are three blocks wide: from two away it must be readable */ BlockState o = l.getBlockState(p.pos().offset(Sight.WAY[way][0] * e[0], e[1], Sight.WAY[way][1] * e[0])); if (!o.isAir() && !(o.getBlock() instanceof LiquidBlock) && !(o.getBlock() instanceof BubbleColumnBlock)) s += " " + e[0] + "/" + e[1] + " " + o.getBlock(); } if (!s.isEmpty()) { n++; w.append(p.arg()).append(s).append("; "); }
        } return n;
    }
    private static int way(BlockState b) { for (int k = 0; k < 4; k++) if (Sight.turn(k) == b.getValue(StandingSignBlock.ROTATION)) return k; return 0; }
    /** The island as the earlier version left it. On the first one the lamplighter only starts after we have looked and built; the others are tidied as their chunks load. */
    private static void old(Isle i, boolean watched) {
        step(0, () -> { Lamplighter.on = !watched; before = Lamplighter.taken; hold(i, true); System.out.println("[XTEST] note " + i + " drawn by the old world: " + i.drawn() + ", loose lamps in its drawing " + i.baked().loose().length); });
        if (watched) step(20, () -> {
            had = hanging(i); check(i.type() + " of the old world has lamps in the air", had.size() > 3, some(had));
            // what players may have done: fastened something to one of them, and hung a lamp of their own
            kept = had.get(0); l.setBlock(kept.above(), Blocks.OAK_PLANKS.defaultBlockState(), 3); set = had.get(had.size() - 1).above(9); while (!l.isEmptyBlock(set) || drawn(i, set) != null) set = set.above(); l.setBlock(set, Blocks.GLOWSTONE.defaultBlockState(), 3);
            Lamplighter.on = true; int r = i.size() / 2; for (int x = i.x - r >> 4; x <= i.x + r >> 4; x++) for (int z = i.z - r >> 4; z <= i.z + r >> 4; z++) Lamplighter.look(l, new ChunkPos(x, z)); });
        step(200, () -> {
            List<BlockPos> h = hanging(i); int n = Lamplighter.taken - before; check(i.type() + " old lamps in the air are gone", h.isEmpty(), n + " taken away, left " + some(h)); if (!watched) return;
            check("they were taken away", n > 0, n + ""); check("with what little hung on them", scraps(i).size() <= 1, some(scraps(i))); check("a lamp a player built on stays", Lamplighter.lamp(l.getBlockState(kept)), l.getBlockState(kept) + ""); check("so does a player's own lamp", l.getBlockState(set).is(Blocks.GLOWSTONE), l.getBlockState(set) + "");
            // done once: a player may put one back into the very same place
            BlockPos p = null; BlockState was = null; for (BlockPos q : had) if (l.isEmptyBlock(q)) { p = q; was = drawn(i, q); } if (p == null) { check("there is an emptied place", false, ""); return; }
            BlockPos at = p; BlockState w = was; l.setBlock(at, w, 18); Lamplighter.look(l, new ChunkPos(at)); STEPS.addFirst(() -> check("and one set there again later", l.getBlockState(at) == w, l.getBlockState(at) + "")); STEPS.addFirst(() -> pause = 60); });
        if (i.group() == 4 || i.group() == 5) step(0, () -> {
            var f = FakePlayerFactory.getMinecraft(l); f.setPos(i.x + 60, 90, i.z); Trial t = Temples.open(l, i); if (t == null) { check(i.type() + " wakes", false, ""); return; }
            StringBuilder w = new StringBuilder(), v = new StringBuilder(); int n = hidden(t, w); List<Isle.Place> all = t.inscriptions().all(); l.setBlock(all.get(0).pos(), l.getFluidState(all.get(0).pos()).createLegacyBlock(), 18); // one that is gone
            for (int k = 0; k < 41; k++) t.tick(List.of(f), k); int m = hidden(t, v), blank = 0; for (Isle.Place p : all) if (!(l.getBlockEntity(p.pos()) instanceof SignBlockEntity s) || !s.isWaxed()) blank++;
            check(i.type() + " old inscriptions can be read", m == 0 && blank == 0, all.size() + " signs, hidden before " + n + " (" + w + "), after " + m + " " + v + blank + " blank, " + t.inscriptions().cleared() + " blocks changed");
            BlockPos q = all.get(all.size() - 1).pos(); BlockState b = l.getBlockState(q); if (!(b.getBlock() instanceof StandingSignBlock)) return; int k = way(b); BlockPos wall = q.offset(Sight.WAY[k][0], 0, Sight.WAY[k][1]); BlockState mine = (i.x & 1) == 0 ? Blocks.SANDSTONE.defaultBlockState() : Blocks.SAND.defaultBlockState(); l.setBlock(wall.below(), Blocks.STONE.defaultBlockState(), 3); l.setBlock(wall, mine, 3); for (int u = 0; u < 81; u++) t.tick(List.of(f), 41 + u); check(i.type() + " a player's wall before a sign stays", l.getBlockState(wall) == mine, l.getBlockState(wall) + ""); });
        step(0, () -> hold(i, false));
    }
}
