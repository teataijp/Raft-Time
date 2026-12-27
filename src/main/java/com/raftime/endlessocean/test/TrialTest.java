package com.raftime.endlessocean.test;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.MirrorBlock;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import com.raftime.endlessocean.isles.design2.PrismChapel;
import com.raftime.endlessocean.temple.*;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;
import java.util.function.BooleanSupplier;

/** Trials as players meet them, with real (mock) players, and 10,000 openings of every trial's chest. Enabled with -Dendlessocean.trialtest=true. */
public final class TrialTest {
    private static int checks, failed, tick; private static final int ROLLS = Integer.getInteger("endlessocean.trialtest.rolls", 30000);
    private static void check(String n, boolean ok, Object d) { checks++; if (!ok) failed++; System.out.println("[TRIALTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void end(MinecraftServer s) { System.out.println("[TRIALTEST] DONE " + checks + " checks, " + failed + " failed"); s.halt(false); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer s = e.getServer(); ServerLevel l = s.overworld(); tick++;
        try {
            if (tick <= 20) return; int k = tick - 21; if (k == 0) { again = Temples.Book.of(l).pages.containsKey("trialtest_a"); script(s, l); } boolean rolls = !again && !Boolean.getBoolean("endlessocean.trialtest.real") && !Boolean.getBoolean("endlessocean.trialtest.norolls"); if (rolls && k < Temples.KEYS.size()) { rolls(l, Temples.KEYS.get(k)); return; }
            if (wait > 0) { wait--; return; } if (STEPS.isEmpty()) { end(s); return; } STEPS.poll().run();
        } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t); end(s); }
    }

    // ------------------------------------------------------------ the Prism Chapel, played by real players
    private static boolean again; private static int wait; private static final Deque<Runnable> STEPS = new ArrayDeque<>(); private static ServerLevel l; private static ServerPlayer one, two; private static final boolean LOOTR = ModList.get().isLoaded("lootr");
    /** Does something, then lets the server run for a number of ticks. */
    private static void then(int ticks, Runnable r) { STEPS.add(() -> { r.run(); wait = ticks; }); }
    private static void await(String what, int most, BooleanSupplier b) { int[] n = {0}; Runnable[] r = new Runnable[1]; r[0] = () -> { if (b.getAsBoolean()) check(what, true, "after " + n[0] + " ticks"); else if (++n[0] > most) check(what, false, "not within " + most + " ticks"); else STEPS.addFirst(r[0]); }; STEPS.add(r[0]); }

    /** One chapel hung in the air over the sea, with nothing of the world around it. Only the building and the ice next to it. */
    private static final class Hall {
        final String id; final Volume v; final int x, z, y; final Site site; final List<Isle.Place> places = new ArrayList<>(); final int[] right = new int[3];
        Hall(String id, long seed, int x, int z) { this(id, seed, x, z, "prism_chapel", new PrismChapel()); }
        Hall(String id, long seed, int x, int z, String key, Blueprint art) {
            this.id = id; this.x = x; this.z = z; v = art.build(seed); y = 170; for (Anchor a : v.anchors) places.add(new Isle.Place(a.kind(), pos(a.x(), a.y(), a.z()), a.arg(), a.r())); site = new Site(key, id, x, z, 71, places); Temples.put(site);
            solve();
            double[] b = box(); for (int cx = x + (int) b[0] >> 4; cx <= x + (int) b[3] >> 4; cx++) for (int cz = z + (int) b[2] >> 4; cz <= z + (int) b[5] >> 4; cz++) l.setChunkForced(cx, cz, true);
        }
        /** An island of the world itself, where the chart and the registry put it. */
        Hall(Isle i) { id = i.id(); x = i.x; z = i.z; y = 0; v = null; places.addAll(i.places()); site = null; isle = i; solve(); }
        Isle isle;
        private void solve() { if (places.stream().noneMatch(p -> p.arg().equals("mirror0"))) return; BlockPos[] p = {at("source"), at("mirror0"), at("mirror1"), at("mirror2"), at("eye")}; int[] h = new int[4]; for (int i = 0; i < 4; i++) for (int d = 0; d < 8; d++) if (Light.D[d][0] == Integer.signum(p[i + 1].getX() - p[i].getX()) && Light.D[d][1] == Integer.signum(p[i + 1].getZ() - p[i].getZ())) h[i] = d; for (int i = 0; i < 3; i++) right[i] = Light.pose(h[i], h[i + 1]); }
        double[] box() { double[] o = {1e9, 0, 1e9, -1e9, 0, -1e9}; for (double[] b : v.boxes) { o[0] = Math.min(o[0], b[0] - 2); o[2] = Math.min(o[2], b[2] - 2); o[3] = Math.max(o[3], b[3] + 2); o[5] = Math.max(o[5], b[5] + 2); } return o; }
        BlockPos pos(double px, int py, double pz) { return new BlockPos(x + (int) Math.floor(px), y + py, z + (int) Math.floor(pz)); }
        BlockPos at(String n) { for (Isle.Place p : places) if (p.arg().equals(n)) return p.pos(); throw new IllegalStateException(n); }
        void build() {
            double[] b = box(); int n = 0, odd = 0; BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
            for (int c = 0; c < v.n2; c++) { if (v.X[c] < b[0] || v.X[c] > b[3] || v.Z[c] < b[2] || v.Z[c] > b[5]) continue; for (int k = Math.max(1, v.sea - 6); k < v.ny; k++) {
                int i = c * v.ny + k; if (v.v[i] == 0) continue; String t = v.blocks.get(i); BlockState s; Mat m = Mat.of(v.v[i] & 255); if (t == null) s = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(m.block)).defaultBlockState(); else try { s = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), t, false).blockState(); } catch (Exception e) { odd++; System.out.println("[TRIALTEST] no such block: " + t); continue; }
                l.setBlock(q.set(x + (int) Math.floor(v.X[c]), y + k - v.sea, z + (int) Math.floor(v.Z[c])), s, 2 | 16); n++; } }
            check(id + " is built of real blocks", odd == 0, n + " blocks, " + odd + " unknown states");
        }
        Trial trial() { return isle != null ? Temples.open(l, isle) : Temples.open(l, site); }
        String state() { return trial().state(); }
        boolean won() { return trial().won(); }
        int pose(int i) { BlockState s = l.getBlockState(at("mirror" + i)); return s.is(Reg.MIRROR.get()) ? s.getValue(MirrorBlock.POSE) : -1; }
        boolean lit(int i) { BlockState s = l.getBlockState(at("receiver" + i)); return s.getBlock() instanceof CopperBulbBlock && s.getValue(CopperBulbBlock.LIT); }
        void turn(ServerPlayer p, int i, int want) { for (int n = 0; n < 8 && pose(i) != want; n++) click(p, at("mirror" + i)); }
        boolean chest(BlockPos p) { return p != null && l.getBlockState(p).is(LOOTR ? BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("lootr", "lootr_chest")) : Blocks.CHEST); }
        BlockPos chest() { BlockPos p = trial().rewardAt(); return chest(p) ? p : null; }
        int beams() { return l.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(at("source")).inflate(60), e -> e.getTags().contains("eo_beam")).size(); }
    }
    private static void stand(ServerPlayer p, BlockPos b) { p.setShiftKeyDown(false); p.teleportTo(l, b.getX() + .5, b.getY(), b.getZ() + .5, 0, 0); }
    /** Next to a block on a plinth three high. */
    private static BlockPos beside(BlockPos m) { return m.offset(1, -2, 1); }
    private static void click(ServerPlayer p, BlockPos b) { stand(p, beside(b)); p.gameMode.useItemOn(p, l, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(b), Direction.UP, b, false)); }
    private static int items(BlockPos b) { return l.getEntitiesOfClass(ItemEntity.class, new AABB(b).inflate(5)).size(); }

    private static void script(MinecraftServer s, ServerLevel level) {
        l = level; one = ShipTest.mock(s, "Trial1"); two = ShipTest.mock(s, "Trial2"); one.setGameMode(GameType.SURVIVAL); two.setGameMode(GameType.SURVIVAL); stand(two, new BlockPos(4000, 200, 4000)); two.setNoGravity(true); one.setNoGravity(true);
        if (Boolean.getBoolean("endlessocean.trialtest.real")) { real(); return; }
        Hall a = new Hall("trialtest_a", 1, 2048, 0), b = new Hall("trialtest_b", 3, 2560, 0), c = new Hall("trialtest_c", 7, 3072, 0); if (again) { second(a, b, c); return; }
        then(40, () -> { a.build(); b.build(); c.build(); });
        // ---- alone, with everything that can go wrong before the win
        then(60, () -> stand(one, beside(a.at("mirror0")))); then(1, () -> { check("the trial wakes and shows its beam", a.beams() >= 2 && a.beams() % 2 == 0, a.beams() + " rods, " + a.state()); check("the first pedestal is lit, the others are not", a.lit(0) && !a.lit(1) && !a.lit(2), a.state()); check("inscriptions are written", signs(a), ""); });
        care(a); then(50, () -> stand(one, a.at("reward"))); then(1, () -> check("being in the prize room wins nothing", !a.won() && a.chest() == null && l.getBlockState(a.at("reward")).isAir(), a.trial().payout()));
        then(30, () -> { for (BlockPos q : BlockPos.betweenClosed(a.at("iris.a"), a.at("iris.b"))) if (l.getBlockState(q).is(Blocks.WAXED_EXPOSED_CUT_COPPER)) { one.gameMode.destroyBlock(q.immutable()); break; } }); then(1, () -> check("breaking in wins nothing", !a.won() && a.chest() == null, a.trial().payout()));
        then(15, () -> a.turn(one, 0, a.right[0])); then(1, () -> check("a right turn lights the next pedestal", a.lit(1), a.state()));
        int[] kept = new int[4]; then(120, () -> { for (int i = 0; i < 3; i++) kept[i] = a.pose(i); kept[3] = a.beams(); stand(one, new BlockPos(4000, 200, 4000)); }); then(1, () -> check("nobody there: the beam is taken away", a.beams() == 0, a.beams() + " rods"));
        then(60, () -> stand(one, beside(a.at("mirror0")))); then(1, () -> check("who comes back finds the mirrors as they were left", a.pose(0) == kept[0] && a.pose(1) == kept[1] && a.lit(1), a.state()));
        then(60, Temples::rest); then(1, () -> check("and so after a restart of the trial", a.pose(0) == kept[0] && a.lit(1) && a.beams() == kept[3], a.state() + ", " + a.beams() + " rods"));
        then(20, () -> { stand(one, beside(a.at("mirror1"))); one.gameMode.destroyBlock(a.at("mirror1")); }); then(1, () -> check("a broken mirror drops nothing", l.getBlockState(a.at("mirror1")).isAir() && items(a.at("mirror1")) == 0, items(a.at("mirror1")) + " items"));
        then(60, () -> one.setShiftKeyDown(true)); then(1, () -> check("crouching beside its place brings it back as it was", a.pose(1) == kept[1], a.pose(1) + " was " + kept[1]));
        then(10, () -> { stand(one, beside(a.at("mirror1"))); one.gameMode.destroyBlock(a.at("mirror1")); l.setBlock(a.at("mirror1"), Blocks.COBBLESTONE.defaultBlockState(), 3); });
        String[] before = new String[1]; then(32, () -> { before[0] = a.state(); one.setShiftKeyDown(true); }); then(1, () -> { one.setShiftKeyDown(false); check("a mirror somebody built over still turns, and what was built stays", !a.state().equals(before[0]) && l.getBlockState(a.at("mirror1")).is(Blocks.COBBLESTONE), before[0] + " -> " + a.state()); });
        then(5, () -> l.removeBlock(a.at("mirror1"), false)); then(60, () -> { stand(one, beside(a.at("mirror1"))); one.setShiftKeyDown(true); }); then(1, () -> { one.setShiftKeyDown(false); check("cleared, it comes back", a.pose(1) >= 0, a.state()); });
        then(20, () -> { stand(one, beside(a.at("receiver1"))); one.gameMode.destroyBlock(a.at("receiver1")); }); then(20, () -> { a.turn(one, 0, a.right[0]); click(one, a.at("reset")); }); then(1, () -> check("the lever swings the mirrors back and nothing else", a.pose(0) == (int) hook(a, "mirror0").r() && a.pose(1) == (int) hook(a, "mirror1").r() && !a.won(), a.state()));
        then(10, () -> { for (int i = 0; i < 3; i++) a.turn(one, i, a.right[i]); }); await("alone, with a broken pedestal, the trial is won", 80, a::won); await("the chest stands", 40, () -> a.chest() != null);
        then(1, () -> { boolean shut = false; for (BlockPos q : BlockPos.betweenClosed(a.at("iris.a"), a.at("iris.b"))) shut |= l.getBlockState(q).is(Blocks.WAXED_EXPOSED_CUT_COPPER); check("the iris is open", !shut, ""); check("the chest is where the design wants it", a.at("reward").equals(a.trial().rewardAt()), a.trial().payout()); });
        UUID[] id = new UUID[1]; then(5, () -> { id[0] = lootr(a.trial().rewardAt()); List<ItemStack> in = LootTest.look(l, one, a.trial().rewardAt(), false); String w = in == null ? "stays shut" : TempleTest.wrong("PRISM_CHAPEL", in); check("the chest pays right", w == null, w == null ? in.size() + " stacks" : w); if (LOOTR && in != null) LootTest.look(l, one, a.trial().rewardAt(), true); });
        // broken by a player: with Lootr it comes back, the same chest; without it, it is gone for good and pays nobody twice
        then(20, () -> { BlockPos q = a.trial().rewardAt(); l.removeBlock(q, false); }); then(220, () -> { }); then(1, () -> { if (LOOTR) { check("a broken chest comes back as the same chest", a.chest() != null && id[0].equals(lootr(a.chest())), a.trial().payout()); List<ItemStack> in = a.chest() == null ? null : LootTest.look(l, one, a.chest(), false); check("and stays empty for who emptied it", in != null && in.isEmpty(), in); } else check("a broken chest without Lootr is not paid twice", a.chest() == null, a.trial().payout()); });
        // ---- two players share the work; one empties the chest, the other still gets hers
        then(60, () -> { stand(one, beside(b.at("mirror0"))); stand(two, beside(b.at("mirror2"))); }); then(5, () -> { b.turn(two, 2, b.right[2]); b.turn(one, 1, b.right[1]); }); then(5, () -> b.turn(one, 0, b.right[0])); await("two players win together", 80, b::won); await("their chest stands", 40, () -> b.chest() != null);
        then(5, () -> { List<ItemStack> A = LootTest.look(l, one, b.chest(), true), A2 = LootTest.look(l, one, b.chest(), false), B = LootTest.look(l, two, b.chest(), false); check("the first player empties the chest", A != null && !A.isEmpty() && A2 != null && A2.isEmpty(), A2); if (LOOTR) { String w = B == null ? "stays shut" : TempleTest.wrong("PRISM_CHAPEL", B); check("the second still finds hers, full", w == null, w == null ? B.size() + " stacks" : w); } });
        // ---- everything built over, a crash on either side of the payment
        then(60, () -> { stand(one, beside(c.at("mirror0"))); stand(two, new BlockPos(4000, 200, 4000)); for (BlockPos q : BlockPos.betweenClosed(c.at("reward").offset(-3, -1, -3), c.at("reward").offset(3, 2, 3))) if (l.getBlockState(q).canBeReplaced()) { l.setBlock(q, Blocks.COBBLESTONE.defaultBlockState(), 3); FILLED.add(q.immutable()); } BlockPos r2 = c.at("reward2"); for (int k = 0; k < 2; k++) if (l.getBlockState(r2.above(k)).canBeReplaced()) { l.setBlock(r2.above(k), Blocks.COBBLESTONE.defaultBlockState(), 3); FILLED.add(r2.above(k)); } });
        then(100, () -> { for (int i = 0; i < 3; i++) c.turn(one, i, c.right[i]); }); then(1, () -> { int gone = 0; for (BlockPos q : FILLED) if (!l.getBlockState(q).is(Blocks.COBBLESTONE)) gone++; check("a room built full: won, nothing broken, the reward waits", c.won() && c.chest() == null && gone == 0, c.trial().payout() + ", " + gone + " of " + FILLED.size() + " blocks gone"); });
        then(60, Temples::rest); then(1, () -> check("the debt outlives a restart", c.won() && c.trial().payout().contains("owed"), c.trial().payout())); then(60, () -> { l.removeBlock(c.at("reward2").above(), false); l.removeBlock(c.at("reward2"), false); }); then(1, () -> check("once there is room it is paid, at the spare place", c.at("reward2").equals(c.chest()), c.trial().payout()));
        then(60, () -> { Temples.Book.of(l).pages.remove(c.id); Temples.rest(); }); then(1, () -> check("a win lost in a crash is known by its chest", c.won() && c.chest() != null, c.trial().payout()));
        then(1, () -> { StringBuilder w = new StringBuilder(); int most = 0; for (long k = 1; k <= 8; k++) { int[] j = com.raftime.endlessocean.isles.design2.Causeway.jumps(k); w.append(Arrays.toString(j)); for (int q : j) most = Math.max(most, q); } check("causeway: from pier to pier no jump is wider than three blocks, without a ladder or the sea", most > 0 && most <= 3, w); });
        old(); salt(); moth(); sow(); bellows();
        // the next start of this world looks at what is left; one mirror of the third hall is no use any more, so a fresh page keeps a half played one
        then(5, () -> { Hall d = new Hall("trialtest_d", 11, 3584, 0); d.build(); HALF.add(d); }); then(60, () -> stand(one, beside(HALF.get(0).at("mirror0")))); then(20, () -> HALF.get(0).turn(one, 0, HALF.get(0).right[0])); then(1, () -> check("a fourth hall is left half played", HALF.get(0).lit(1) && !HALF.get(0).won(), HALF.get(0).state()));
    }
    // ------------------------------------------------------------ real islands: found on the chart, made by the world generator, entered and won
    private static final Set<String> STATIONS = Set.of("gun", "sluice", "hammer", "air", "tower", "lock", "latch", "hoop", "seal", "rack", "vane", "mirror", "scale", "lever", "fork", "hopper", "cord", "reset", "clear");
    private static void real() {
        for (String key : System.getProperty("endlessocean.layout", "").split(",")) { Hall[] h = new Hall[1];
            then(0, () -> { long t0 = System.nanoTime(); Isle i = Temples.nearest(l, BlockPos.ZERO, key); check(key + ": lies on the chart", i != null, i); if (i == null) return; h[0] = new Hall(i); long t1 = System.nanoTime(); int R = i.size() / 2 >> 4; for (int cx = (i.x >> 4) - R; cx <= (i.x >> 4) + R; cx++) for (int cz = (i.z >> 4) - R; cz <= (i.z >> 4) + R; cz++) l.getChunk(cx, cz); System.out.printf("[TRIALTEST] %s: drawn in %d ms, chunks in %d ms%n", i, (t1 - t0) / 1000000, (System.nanoTime() - t1) / 1000000);
                for (Isle.Place p : h[0].places) if (p.kind().equals(Anchor.HOOK) || p.kind().equals(Anchor.CHEST)) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) l.setChunkForced((p.pos().getX() >> 4) + dx, (p.pos().getZ() >> 4) + dz, true); });
            then(60, () -> { if (h[0] != null) for (Isle.Place p : h[0].places) if (p.kind().equals(Anchor.LANDING)) stand(one, p.pos()); });
            then(1, () -> { if (h[0] == null) return; int planks = 0; String dry = ""; for (Isle.Place p : h[0].places) { if (p.kind().equals(Anchor.MOORING)) for (BlockPos q : BlockPos.betweenClosed(p.pos().offset(-4, -1, -4), p.pos().offset(4, 1, 4))) if (l.getBlockState(q).is(Blocks.OAK_PLANKS)) planks++; if (p.kind().equals(Anchor.LANDING) && !(l.getBlockState(p.pos()).getCollisionShape(l, p.pos()).isEmpty() && !l.getBlockState(p.pos().below()).isAir())) dry += p; } check(key + ": the landing is free, no raft of the drawing", planks == 0 && dry.isEmpty(), planks + " planks " + dry); });
            then(60, () -> { if (h[0] != null) stand(one, h[0].at("reward")); });
            then(1, () -> { if (h[0] == null) return; Trial t = h[0].trial(); check(key + ": wakes on its island, not won", t != null && !t.won(), t == null ? "asleep" : t.state()); StringBuilder gone = new StringBuilder(); int n = 0; for (Isle.Place p : h[0].places) { String a = p.arg().replaceAll("\\d+$", ""); if (!p.kind().equals(Anchor.HOOK) || !STATIONS.contains(a) || p.arg().equals("scale")) continue; n++; BlockState s = l.getBlockState(p.pos()); if (!(s.is(Reg.MIRROR.get()) || s.is(Blocks.LEVER) || s.is(Blocks.TARGET) || s.getBlock() instanceof CopperBulbBlock || s.is(Blocks.FLETCHING_TABLE) || s.is(Blocks.BELL) || s.is(Blocks.WAXED_COPPER_TRAPDOOR))) gone.append(p.arg()).append('=').append(s.getBlock()).append(' '); } check(key + ": every station stands as drawn", n > 1 && gone.isEmpty(), n + " stations " + gone);
                int blank = 0, signs = 0; for (Isle.Place p : h[0].places) if (p.arg().startsWith("sign:")) { if (!l.isLoaded(p.pos())) continue; signs++; if (!(l.getBlockEntity(p.pos()) instanceof net.minecraft.world.level.block.entity.SignBlockEntity e) || !e.isWaxed()) blank++; } check(key + ": its inscriptions are written", signs > 0 && blank == 0, signs + " signs, " + blank + " blank"); if (t != null) legible(key, t, true); check(key + ": nothing to take before the win", h[0].chest() == null && l.getBlockEntity(h[0].at("reward")) == null, t == null ? "" : t.payout()); });
            then(1, () -> { if (h[0] != null) solve(key, h[0]); });
            await(key + ": is won on its own island", 2400, () -> h[0] != null && h[0].won()); await(key + ": pays there", 60, () -> h[0].chest() != null); then(1, () -> { if (h[0] == null || h[0].chest() == null) return; List<ItemStack> in = LootTest.look(l, one, h[0].chest(), false); String w = in == null ? "stays shut" : TempleTest.wrong(key.toUpperCase(Locale.ROOT), in); check(key + ": the right things", w == null, w == null ? in.size() + " stacks" : w); }); }
    }
    private static void await0(BooleanSupplier b, Runnable r) { if (b.getAsBoolean()) r.run(); else STEPS.addFirst(() -> await0(b, r)); }
    private static List<BlockPos> seals(Hall h) { List<BlockPos> o = new ArrayList<>(); for (Isle.Place p : h.places) if (p.arg().equals("seal")) o.add(p.pos()); return o; }
    /** Plays a trial through with the clicks of one player; steps go in front of those still waiting. */
    private static void solve(String key, Hall h) {
        List<Runnable> todo = new ArrayList<>(); java.util.function.BiConsumer<Integer, Runnable> add = (t, r) -> todo.add(() -> { r.run(); wait = t; });
        switch (key) {
            case "prism_chapel" -> { for (int i = 0; i < 3; i++) { int k = i; add.accept(15, () -> h.turn(one, k, h.right[k])); } }
            case "salt_weighhouse" -> { for (int i = 0; i < 2; i++) { int k = i; add.accept(120, () -> lay(h, (int) hook(h, "round" + k).r(), one)); } }
            case "moth_archive" -> { add.accept(160, () -> stand(one, h.at("cord").below(2))); for (int i = 0; i < 4; i++) { int k = i; add.accept(12, () -> touch(one, h.at("scale" + (int) hook(h, "order" + k).r()))); } }
            case "heart_of_the_tide" -> { for (int i = 0; i < 3; i++) { int k = i; add.accept(0, () -> { BlockPos b = seals(h).get(k); stand(one, b.above(1)); await0(() -> { if (l.getGameTime() % 20 == 0) hit(one, b); return bulb(b); }, () -> { }); }); } }
            case "stormspire" -> { for (int i = 0; i < h.places.stream().filter(p -> p.arg().startsWith("hoop")).count(); i++) { int k = i; add.accept(8, () -> hit(one, h.at("hoop" + k))); } }
            case "drowned_foundry" -> { add.accept(20, () -> hit(one, h.at("sluice"))); for (int i = 0; i < 2; i++) { BlockPos b = h.at("hammer" + i); add.accept(0, () -> await0(() -> { if (l.getGameTime() % 4 == 0 && l.getBlockState(b.above()).isAir()) { stand(one, b.above()); one.gameMode.useItemOn(one, l, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(b), Direction.UP, b, false)); } return bulb(b); }, () -> { })); } }
            case "divers_well" -> { for (int i = 0; i < 3; i++) { int k = i; add.accept(15, () -> stand(one, h.at("air" + k).below(3))); } }
            case "causeway" -> { for (int i = 0; i < h.places.stream().filter(p -> p.arg().startsWith("tower")).count(); i++) { int k = i; add.accept(12, () -> { stand(one, h.at("tower" + k).above()); one.setOnGround(true); }); } }
            case "reef_vault" -> { add.accept(5, () -> { hit(one, h.at("rods")); hit(one, h.at("rods")); int n = one.getInventory().countItem(net.minecraft.world.item.Items.FISHING_ROD); check(key + ": the rack lends one rod and no more", n == 1, n); one.getInventory().clearContent(); });
                add.accept(5, () -> { hit(one, h.at("clue")); hit(one, h.at("clue")); int n = one.getInventory().countItem(net.minecraft.world.item.Items.TRIPWIRE_HOOK); check(key + ": the wall gives one key and no more", n == 1 && !h.won(), n); });
                add.accept(5, () -> { BlockPos b = h.at("lock"); stand(one, b.above(2)); for (int i = 0; i < 36; i++) if (one.getInventory().getItem(i).is(net.minecraft.world.item.Items.TRIPWIRE_HOOK)) { ItemStack k = one.getInventory().getItem(i); one.getInventory().setItem(i, ItemStack.EMPTY); one.setItemInHand(InteractionHand.MAIN_HAND, k); break; } one.gameMode.useItemOn(one, l, one.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(b), Direction.UP, b, false)); }); }
            case "broadside_bastion" -> { net.minecraft.world.Difficulty was = l.getDifficulty(); add.accept(45, () -> { l.getServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true); stand(one, h.at("court")); }); add.accept(5, () -> check(key + ": nobody rises on Peaceful, standing there wins nothing", !h.won() && h.state().startsWith("quiet"), h.state()));
                int[] at = new int[4]; for (int i = 0; i < 4; i++) at[(int) hook(h, "rank" + i).r()] = i; add.accept(5, () -> { hit(one, h.at("gun" + at[0])); hit(one, h.at("gun" + at[2])); check(key + ": the wrong gun starts the count again", !bulb(h.at("gun" + at[0])) && !h.won(), h.state()); });
                for (int i = 0; i < 4; i++) { int k = i; add.accept(5, () -> hit(one, h.at("gun" + at[k]))); } add.accept(5, () -> l.getServer().setDifficulty(was, true)); }
            case "bellows_of_the_sun" -> { for (int i = 0; i < 3; i++) { int k = i; add.accept(0, () -> { stand(one, h.at("rack").above(2)); await0(() -> shut(h, k), () -> await0(() -> !shut(h, k), () -> { shoot(h, k, one); wait = 12; STEPS.addFirst(() -> { BlockPos m = middle(h, k); StringBuilder w = new StringBuilder(); for (var q : l.getEntitiesOfClass(net.minecraft.world.entity.projectile.Arrow.class, new AABB(m).inflate(24))) w.append(q.blockPosition().subtract(m)).append(q.isNoGravity()).append(l.getBlockState(q.blockPosition()).getBlock()); System.out.println("[TRIALTEST] shot at vane " + k + ": " + h.state() + ", arrows " + w + ", ticking " + l.isPositionEntityTicking(m)); }); })); }); } }
            case "sowers_stair" -> { for (int i = 0; i < 3; i++) { int k = i; add.accept(230, () -> { forks(h, one, k > 0, k > 1); hit(one, h.at("hopper")); }); } }
            default -> check(key + " has a player in this test", false, "");
        }
        for (int i = todo.size() - 1; i >= 0; i--) STEPS.addFirst(todo.get(i));
    }

    // ------------------------------------------------------------ the Salt Weighhouse
    private static void hit(ServerPlayer p, BlockPos b) { stand(p, b.offset(0, -1, 0).relative(Direction.NORTH, 2)); p.gameMode.useItemOn(p, l, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(b), Direction.UP, b, false)); }
    /** Lays exactly the salt that sum asks for. */
    private static void lay(Hall h, int sum, ServerPlayer... p) { hit(p[0], h.at("clear")); for (int i = 0; i < 3; i++) if ((sum >> i & 1) == 1) hit(p[i % p.length], h.at("lever" + i)); }
    private static int copper(Hall h) { BlockPos m = h.at("scale"); int n = 0; for (BlockPos q : BlockPos.betweenClosed(m.offset(-13, 1, -13), m.offset(13, 20, 13))) if (l.getBlockState(q).is(Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB)) n++; return n; }
    private static void salt() {
        Hall h = new Hall("trialtest_salt", 5, 4096, 0, "salt_weighhouse", new com.raftime.endlessocean.isles.design2.SaltWeighhouse()), g = new Hall("trialtest_salt2", 9, 4608, 0, "salt_weighhouse", new com.raftime.endlessocean.isles.design2.SaltWeighhouse()); int a = (int) hook(h, "round0").r(), b = (int) hook(h, "round1").r();
        then(60, () -> { h.build(); g.build(); stand(one, h.at("lever1").above(2)); }); then(1, () -> check("weighhouse: wakes unsolved, inscriptions written", !h.won() && h.state().contains("against 0"), h.state())); then(40, () -> stand(one, h.at("reward"))); then(1, () -> check("weighhouse: standing in the safe wins nothing", !h.won() && h.chest() == null, h.trial().payout()));
        then(80, () -> lay(h, a == 7 ? 6 : a + 1, one)); then(1, () -> check("weighhouse: a wrong weight does not count", h.state().startsWith("load 1") && !h.state().contains("level"), h.state()));
        then(12, () -> { lay(h, a, one); }); then(12, () -> hit(one, h.at("lever0"))); then(60, () -> { }); then(1, () -> check("weighhouse: passing the right sum for a moment does not count", h.state().startsWith("load 1"), h.state()));
        int[] pan = new int[1]; then(90, () -> { pan[0] = copper(h); lay(h, a, one); }); then(1, () -> check("weighhouse: the first load counts, the pan is cleared", h.state().startsWith("load 2") && h.state().contains("against 0"), h.state()));
        then(60, () -> stand(one, new BlockPos(4000, 200, 4000))); then(60, () -> { Temples.rest(); stand(one, h.at("lever1").above(2)); }); then(1, () -> check("weighhouse: after leaving and a restart the first load still counts", h.state().startsWith("load 2") && copper(h) == pan[0], h.state() + ", " + copper(h) + " of " + pan[0] + " blocks of pan"));
        then(20, () -> { stand(one, h.at("lever1").above(2)); one.gameMode.destroyBlock(h.at("lever1")); }); then(1, () -> check("weighhouse: a broken lever drops nothing", items(h.at("lever1")) == 0, items(h.at("lever1")) + " items")); then(60, () -> { stand(one, h.at("lever1").offset(1, -1, 1)); one.setShiftKeyDown(true); }); then(1, () -> { one.setShiftKeyDown(false); check("weighhouse: crouching sets it right", l.getBlockState(h.at("lever1")).is(Blocks.LEVER), h.state()); });
        then(1, () -> lay(h, b, one)); await("weighhouse: the second load wins", 160, h::won); await("weighhouse: the chest stands", 40, () -> h.chest() != null); then(1, () -> { boolean shut = false; for (BlockPos q : BlockPos.betweenClosed(h.at("safe.a"), h.at("safe.b"))) shut |= !l.getBlockState(q).isAir(); List<ItemStack> in = LootTest.look(l, one, h.trial().rewardAt(), false); String w = in == null ? "stays shut" : TempleTest.wrong("SALT_WEIGHHOUSE", in); check("weighhouse: the safe is open and pays right", !shut && w == null, w); });
        // two at the levers, and a stranger's wall in the way of a pan
        then(40, () -> { stand(one, g.at("lever0").above(2)); stand(two, g.at("lever2").above(2)); BlockPos m = g.at("scale"); for (BlockPos q : BlockPos.betweenClosed(m.offset(-11, 3, -11), m.offset(11, 3, 11))) if (l.getBlockState(q).isAir()) { l.setBlock(q, Blocks.GLASS.defaultBlockState(), 3); FILLED2.add(q.immutable()); } });
        then(1, () -> lay(g, (int) hook(g, "round0").r(), one, two)); await("weighhouse: two players, first load, with a floor of glass in the way", 160, () -> g.state().startsWith("load 2")); then(1, () -> lay(g, (int) hook(g, "round1").r(), two, one)); await("weighhouse: and the second", 160, g::won); then(1, () -> { int gone = 0; for (BlockPos q : FILLED2) if (!l.getBlockState(q).is(Blocks.GLASS)) gone++; check("weighhouse: what was built in its way stays", gone == 0, gone + " of " + FILLED2.size() + " gone"); });
    }
    // ------------------------------------------------------------ the Moth Archive
    private static void touch(ServerPlayer p, BlockPos b) { stand(p, b.offset(0, -2, 0)); p.gameMode.useItemOn(p, l, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(b), Direction.UP, b, false)); }
    private static void moth() {
        Hall h = new Hall("trialtest_moth", 4, 5120, 0, "moth_archive", new com.raftime.endlessocean.isles.design2.MothArchive()); int[] o = new int[4]; for (int i = 0; i < 4; i++) o[i] = (int) hook(h, "order" + i).r(); List<Integer> seen = new ArrayList<>(); boolean[] was = new boolean[4], eye = {true};
        then(60, () -> { h.build(); stand(one, h.at("cord").below(2)); });
        for (int k = 0; k < 130; k++) then(0, () -> { for (int i = 0; i < 4; i++) { boolean on = bulb(h.at("lamp" + i)); if (on && !was[i]) seen.add(i); was[i] = on; eye[0] &= on == bulb(h.at("eye" + i)); } });
        then(1, () -> check("moth: a second showing is asked for with the cord", h.state().contains("0 of 4") || h.state().contains("showing"), h.state())); await("moth: the showing ends", 200, () -> !h.state().contains("showing"));
        then(1, () -> { seen.clear(); Arrays.fill(was, false); touch(one, h.at("cord")); }); then(5, () -> touch(one, h.at("scale" + o[0]))); then(1, () -> check("moth: touching while the wings read does nothing", h.state().contains("showing"), h.state()));
        for (int k = 0; k < 110; k++) then(0, () -> { for (int i = 0; i < 4; i++) { boolean on = bulb(h.at("lamp" + i)); if (on && !was[i]) seen.add(i); was[i] = on; eye[0] &= on == bulb(h.at("eye" + i)); } });
        then(1, () -> check("moth: lamps and eyes show the order together", seen.equals(List.of(o[0], o[1], o[2], o[3])) && eye[0], seen + " for " + Arrays.toString(o)));
        then(40, () -> stand(one, h.at("reward"))); then(1, () -> check("moth: standing in the store wins nothing", !h.won() && h.chest() == null, h.trial().payout()));
        then(8, () -> touch(one, h.at("scale" + o[0]))); then(8, () -> touch(one, h.at("scale" + o[2]))); then(1, () -> check("moth: a slip clears the attempt", h.state().startsWith("0"), h.state()));
        then(8, () -> { touch(one, h.at("scale" + o[0])); touch(two, h.at("scale" + o[0])); }); then(1, () -> check("moth: two hands in one moment count once", h.state().startsWith("1"), h.state())); then(20, () -> { stand(one, h.at("scale" + o[1]).below(2)); one.gameMode.destroyBlock(h.at("scale" + o[1])); }); then(1, () -> check("moth: a broken scale drops nothing", items(h.at("scale" + o[1])) == 0, "")); then(60, () -> { stand(one, h.at("scale" + o[1]).below(2)); one.setShiftKeyDown(true); }); then(1, () -> { one.setShiftKeyDown(false); check("moth: and is hung again", l.getBlockState(h.at("scale" + o[1])).is(Blocks.WAXED_COPPER_TRAPDOOR), l.getBlockState(h.at("scale" + o[1]))); });
        then(8, () -> { stand(two, h.at("scale" + o[1]).below(2)); touch(two, h.at("scale" + o[1])); }); then(20, Temples::rest); then(1, () -> check("moth: the attempt outlives a restart", h.state().startsWith("2"), h.state())); then(8, () -> touch(one, h.at("scale" + o[2]))); then(8, () -> touch(two, h.at("scale" + o[3]))); await("moth: two players, in order, win", 20, h::won); await("moth: the chest stands", 40, () -> h.chest() != null);
        then(40, () -> { }); then(1, () -> { boolean shut = false; for (BlockPos q : BlockPos.betweenClosed(h.at("panel.a"), h.at("panel.b"))) shut |= !l.getBlockState(q).isAir(); List<ItemStack> in = LootTest.look(l, one, h.trial().rewardAt(), false); String w = in == null ? "stays shut" : TempleTest.wrong("MOTH_ARCHIVE", in); check("moth: the panels are folded and the chest pays right", !shut && w == null, w); });
    }
    private static boolean bulb(BlockPos p) { BlockState s = l.getBlockState(p); return s.getBlock() instanceof CopperBulbBlock && s.getValue(CopperBulbBlock.LIT); }
    // ------------------------------------------------------------ the Sower's Stair
    private static void forks(Hall h, ServerPlayer p, boolean a, boolean b) { boolean[] want = {a, b}; for (int k = 0; k < 2; k++) if (l.getBlockState(h.at("fork" + k)).is(Blocks.LEVER) && l.getBlockState(h.at("fork" + k)).getValue(LeverBlock.POWERED) != want[k]) hit(p, h.at("fork" + k)); }
    private static void sow() {
        Hall h = new Hall("trialtest_seed", 6, 5632, 0, "sowers_stair", new com.raftime.endlessocean.isles.design2.SowersStair()); String[] was = new String[1];
        then(60, () -> { h.build(); stand(one, h.at("hopper").above(2)); }); then(40, () -> stand(one, h.at("reward"))); then(1, () -> check("sower: standing in the granary wins nothing", !h.won() && h.chest() == null, h.state()));
        then(5, () -> { forks(h, one, false, false); hit(one, h.at("hopper")); }); then(1, () -> check("sower: one seed at a time", h.state().contains("on its way"), h.state())); then(5, () -> hit(one, h.at("hopper"))); await("sower: alone, the first bowl is sown", 260, () -> h.state().startsWith("1 of 3")); then(1, () -> check("sower: one root is gone, two still bar the door", l.getBlockState(h.at("root0.a")).isAir() && l.getBlockState(h.at("root1.a")).is(Blocks.MANGROVE_WOOD) && l.getBlockState(h.at("root2.a")).is(Blocks.MANGROVE_WOOD), h.state()));
        then(260, () -> hit(one, h.at("hopper"))); then(1, () -> check("sower: a second seed for a full bowl is lost, nothing else", h.state().startsWith("1 of 3") && !h.state().contains("on its way") && !h.won(), h.state()));
        then(20, () -> { forks(h, one, true, true); hit(one, h.at("hopper")); }); then(1, () -> stand(one, new BlockPos(4000, 200, 4000))); then(60, () -> { }); then(60, () -> { Temples.rest(); stand(one, h.at("hopper").above(2)); }); then(1, () -> check("sower: left while a seed rolled: bowls and forks are kept, the hopper is full", h.state().equals("1 of 3 bowls sown, forks right and right"), h.state()));
        BlockPos[] stone = new BlockPos[1]; then(10, () -> { stone[0] = h.at("gate0r"); l.setBlock(stone[0], Blocks.COBBLESTONE.defaultBlockState(), 3); hit(one, h.at("hopper")); }); then(80, () -> { }); then(1, () -> check("sower: a chute somebody walled up stops the seed and stays", h.state().startsWith("1 of 3") && !h.state().contains("on its way") && l.getBlockState(stone[0]).is(Blocks.COBBLESTONE), h.state())); then(1, () -> l.removeBlock(stone[0], false));
        // the partner turns the lower fork while the seed is under way
        then(30, () -> { forks(h, one, true, false); stand(two, h.at("fork1").above(2)); hit(one, h.at("hopper")); }); then(1, () -> hit(two, h.at("fork1"))); await("sower: a partner turns the fork under way", 260, () -> h.state().startsWith("2 of 3")); then(1, () -> check("sower: and the third bowl has it", bulb(h.at("lamp2")) && !bulb(h.at("lamp1")), h.state()));
        then(20, () -> { stand(one, h.at("fork1").above(1)); one.gameMode.destroyBlock(h.at("fork1")); }); then(60, () -> { stand(one, h.at("fork1").offset(0, -1, -1)); one.setShiftKeyDown(true); }); then(1, () -> { one.setShiftKeyDown(false); check("sower: a broken fork is set right by crouching, as it stood", l.getBlockState(h.at("fork1")).is(Blocks.LEVER) && l.getBlockState(h.at("fork1")).getValue(LeverBlock.POWERED), l.getBlockState(h.at("fork1"))); });
        then(10, () -> { forks(h, one, true, false); hit(one, h.at("hopper")); }); await("sower: the last bowl wins", 260, h::won); await("sower: the chest stands", 40, () -> h.chest() != null); then(1, () -> { List<ItemStack> in = LootTest.look(l, one, h.trial().rewardAt(), false); String w = in == null ? "stays shut" : TempleTest.wrong("SOWERS_STAIR", in); check("sower: the door is free and the chest pays right", w == null && l.getBlockState(h.at("root2.a")).isAir(), w); });
    }
    // ------------------------------------------------------------ the Bellows of the Sun
    private static BlockPos middle(Hall h, int k) { BlockPos a = h.at("shutter" + k + ".a"), b = h.at("shutter" + k + ".b"); return new BlockPos((a.getX() + b.getX()) / 2, (a.getY() + b.getY()) / 2, (a.getZ() + b.getZ()) / 2); }
    /** A real arrow, eight blocks before a vane and flying at it. */
    private static void shoot(Hall h, int k, ServerPlayer p) { BlockPos v = h.at("vane" + k), m = middle(h, k); Vec3 d = Vec3.atCenterOf(m).subtract(Vec3.atCenterOf(v)); var a = new net.minecraft.world.entity.projectile.Arrow(l, p, new ItemStack(net.minecraft.world.item.Items.ARROW), new ItemStack(net.minecraft.world.item.Items.BOW)); a.setPos(Vec3.atCenterOf(v).add(d.scale(8))); a.setDeltaMovement(d.scale(-2.5)); l.addFreshEntity(a); }
    private static boolean shut(Hall h, int k) { return !l.getBlockState(middle(h, k)).isAir(); }
    private static int lent(ServerPlayer p, net.minecraft.world.item.Item i) { int n = 0; for (int k = 0; k < p.getInventory().getContainerSize(); k++) if (p.getInventory().getItem(k).is(i)) n += p.getInventory().getItem(k).getCount(); return n; }
    private static void bellows() {
        Hall h = new Hall("trialtest_vane", 3, 6656, 0, "bellows_of_the_sun", new com.raftime.endlessocean.isles.design2.BellowsOfTheSun()); var bow = net.minecraft.world.item.Items.BOW; var arrow = net.minecraft.world.item.Items.ARROW;
        then(60, () -> { h.build(); one.getInventory().clearContent(); stand(one, h.at("rack").above(3)); }); then(40, () -> stand(one, h.at("reward"))); then(1, () -> check("bellows: standing in the hall wins nothing", !h.won() && h.chest() == null, h.state()));
        then(5, () -> { hit(one, h.at("rack")); hit(one, h.at("rack")); }); then(1, () -> check("bellows: the rack lends one bow and six arrows, not more", lent(one, bow) == 1 && lent(one, arrow) == 6, lent(one, bow) + " and " + lent(one, arrow))); then(5, () -> one.drop(true)); then(1, () -> check("bellows: what is lent cannot be thrown to anybody", items(one.blockPosition()) == 0, items(one.blockPosition()) + " items"));
        await("bellows: a shutter closes", 200, () -> shut(h, 0)); then(20, () -> shoot(h, 0, one)); then(1, () -> check("bellows: an arrow in a closed shutter does not count", h.state().startsWith("0"), h.state())); await("bellows: it opens", 200, () -> !shut(h, 0)); then(40, () -> { }); then(1, () -> check("bellows: nor does it when the shutter opens under it", h.state().startsWith("0"), h.state())); await("bellows: it closes", 200, () -> shut(h, 0));
        await("bellows: it opens again", 200, () -> !shut(h, 0)); then(15, () -> shoot(h, 0, net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(l))); then(1, () -> check("bellows: a machine's arrow does not count", h.state().startsWith("0"), h.state()));
        await("bellows: closed", 200, () -> shut(h, 0)); await("bellows: open", 200, () -> !shut(h, 0)); then(15, () -> shoot(h, 0, one)); then(1, () -> check("bellows: a player's arrow locks the vane", h.state().startsWith("1"), h.state())); then(140, () -> { }); then(1, () -> check("bellows: and it stays open", !shut(h, 0), h.state()));
        then(130, () -> stand(one, new BlockPos(4000, 200, 4000))); then(1, () -> check("bellows: who walks away has nothing lent any more", lent(one, bow) + lent(one, arrow) == 0, lent(one, bow) + " and " + lent(one, arrow))); then(60, () -> { Temples.rest(); stand(one, h.at("rack").above(3)); stand(two, h.at("rack").above(3)); }); then(1, () -> check("bellows: after a restart the vane is still locked", h.state().startsWith("1"), h.state()));
        for (int i = 1; i < 3; i++) { int k = i; await("bellows: vane " + k + " closed", 200, () -> shut(h, k)); await("bellows: vane " + k + " open", 200, () -> !shut(h, k)); then(15, () -> shoot(h, k, k == 1 ? two : one)); } await("bellows: two archers win", 40, h::won); await("bellows: the chest stands", 40, () -> h.chest() != null);
        then(1, () -> { List<ItemStack> in = LootTest.look(l, one, h.trial().rewardAt(), false); String w = in == null ? "stays shut" : TempleTest.wrong("BELLOWS_OF_THE_SUN", in); check("bellows: the gate is open and the chest pays right", w == null && l.getBlockState(h.at("door.a")).isAir(), w); });
    }
    private static final List<BlockPos> FILLED2 = new ArrayList<>();
    private static final List<BlockPos> FILLED = new ArrayList<>(); private static final List<Hall> HALF = new ArrayList<>();

    /** The same world after a real restart. */
    private static void second(Hall a, Hall b, Hall c) {
        Hall d = new Hall("trialtest_d", 11, 3584, 0); then(60, () -> stand(one, beside(d.at("mirror0")))); then(1, () -> check("restart: the half played hall is as it was", d.pose(0) == d.right[0] && d.lit(1) && !d.won() && d.chest() == null, d.state())); then(10, () -> { for (int i = 1; i < 3; i++) d.turn(one, i, d.right[i]); }); await("restart: it can be finished", 80, d::won); await("restart: and pays", 40, () -> d.chest() != null);
        then(60, () -> stand(one, beside(b.at("mirror0")))); then(1, () -> { check("restart: a won hall stays won, its chest stands", b.won() && b.chest() != null, b.trial().payout()); List<ItemStack> A = LootTest.look(l, one, b.trial().rewardAt(), false), B = LootTest.look(l, two, b.trial().rewardAt(), true); check("restart: who emptied the chest finds it empty", A != null && A.isEmpty(), A); if (LOOTR) check("restart: the other's loot is still hers", B != null && !B.isEmpty(), B); });
        then(60, () -> stand(one, beside(c.at("mirror0")))); then(1, () -> check("restart: the spare place is remembered", c.won() && c.at("reward2").equals(c.chest()), c.trial().payout())); then(60, () -> stand(one, beside(a.at("mirror0")))); then(1, () -> check("restart: a chest that was gone stays as it was", a.won() && (a.chest() != null) == LOOTR, a.trial().payout()));
    }
    private static Isle.Place hook(Hall h, String n) { for (Isle.Place p : h.places) if (p.arg().equals(n)) return p; throw new IllegalStateException(n); }
    /** Every inscription of a temple stands, looks the way it was drawn, and nothing hides it from four blocks away. */
    private static void legible(String key, Trial t, boolean all) { int n = 0; StringBuilder w = new StringBuilder(); for (Isle.Place p : t.inscriptions().all()) { if (!l.isLoaded(p.pos())) { if (all) w.append(p.arg()).append(": not loaded "); continue; } n++; String u = t.inscriptions().unread(p); if (!u.isEmpty()) w.append(p.arg()).append(": ").append(u).append(' '); } check(key + ": every inscription can be read from four blocks away", n > 0 && w.isEmpty(), n + " signs, " + t.inscriptions().cleared() + " blocks taken away or put back " + w); }
    /** What happens to a sign when something grows over it, when it is broken, and when a player builds before it. */
    private static void care(Hall h) {
        Isle.Place[] q = new Isle.Place[1]; BlockPos[] c = new BlockPos[7];
        then(5, () -> { for (Isle.Place p : h.trial().inscriptions().all()) if (p.arg().equals("sign:prism.trial")) q[0] = p; int[] w = Sight.WAY[Sight.way((int) q[0].r())]; for (int i = 0; i < 6; i++) c[i] = q[0].pos().offset(w[0] * Sight.SPACE[i][0], Sight.SPACE[i][1], w[1] * Sight.SPACE[i][0]); c[6] = q[0].pos(); legible("a hall", h.trial(), false);
            l.setBlock(c[0], Blocks.OAK_LEAVES.defaultBlockState(), 2 | 16); l.setBlock(c[1], Blocks.SNOW.defaultBlockState(), 2 | 16); l.setBlock(c[4], Blocks.VINE.defaultBlockState(), 2 | 16); l.setBlock(c[6], Blocks.AZALEA_LEAVES.defaultBlockState(), 2); });
        then(50, () -> { }); then(1, () -> legible("grown over, two seconds later", h.trial(), false));
        then(1, () -> { one.gameMode.destroyBlock(c[6]); check("a broken sign drops nothing", items(c[6]) == 0, items(c[6])); }); then(50, () -> { }); then(1, () -> legible("broken, two seconds later", h.trial(), false));
        then(1, () -> { l.setBlock(c[0], Blocks.SAND.defaultBlockState(), 2 | 16); l.setBlock(c[1], Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), 2 | 16); l.setBlock(c[2], Blocks.SNOW_BLOCK.defaultBlockState(), 2); }); then(50, () -> { }); then(1, () -> { check("what a player builds before a sign stays", l.getBlockState(c[0]).is(Blocks.SAND) && l.getBlockState(c[1]).is(Blocks.OAK_LEAVES) && l.getBlockState(c[2]).is(Blocks.SNOW_BLOCK), h.trial().inscriptions().unread(q[0])); l.removeBlock(c[0], false); l.removeBlock(c[1], false); l.removeBlock(c[2], false); });
        // as if the world generator had put it there: a page that has never been written
        then(1, () -> { l.setBlock(c[0], Blocks.STONE.defaultBlockState(), 2); l.setBlock(c[1], Blocks.OAK_PLANKS.defaultBlockState(), 2); l.setBlock(c[5], Blocks.OAK_LOG.defaultBlockState(), 2); l.setBlock(c[6], Blocks.STONE_BRICKS.defaultBlockState(), 2); Temples.Book.of(l).pages.remove(h.id); Temples.rest(); }); then(90, () -> { }); then(1, () -> legible("built over before anybody came", h.trial(), false));
    }
    /** A temple whose island was made before signs told their direction: a player's logs and earth before the sign stay, and it turns to where it can be read. */
    private static void old() {
        Hall h = new Hall("trialtest_old", 1, 7168, 0); BlockPos[] c = new BlockPos[3];
        then(60, () -> { h.build(); for (Isle.Place p : h.places) if (p.arg().equals("sign:prism.trial")) { int[] w = Sight.WAY[Sight.way((int) p.r())]; c[0] = p.pos(); c[1] = p.pos().offset(w[0], 0, w[1]); c[2] = p.pos().offset(w[0] * 2, 0, w[1] * 2); } h.places.replaceAll(p -> p.arg().startsWith("sign:") ? new Isle.Place(p.kind(), p.pos(), p.arg(), 0) : p); l.setBlock(c[1], Blocks.OAK_LOG.defaultBlockState(), 2); l.setBlock(c[2], Blocks.DIRT.defaultBlockState(), 2); stand(one, beside(h.at("mirror0"))); });
        then(90, () -> { }); then(1, () -> { BlockState s = l.getBlockState(c[0]); check("an old temple: what stands before its sign stays", l.getBlockState(c[1]).is(Blocks.OAK_LOG) && l.getBlockState(c[2]).is(Blocks.DIRT), l.getBlockState(c[1]) + " " + l.getBlockState(c[2])); boolean text = l.getBlockEntity(c[0]) instanceof net.minecraft.world.level.block.entity.SignBlockEntity e && e.isWaxed(), free = false; if (s.getBlock() instanceof StandingSignBlock) for (int w = 0; w < 4; w++) if (Sight.turn(w) == s.getValue(StandingSignBlock.ROTATION)) { free = true; for (int[] q : Sight.SPACE) free &= l.getBlockState(c[0].offset(Sight.WAY[w][0] * q[0], q[1], Sight.WAY[w][1] * q[0])).isAir(); } check("an old temple: its sign turns to a free side", text && free, s + ", written " + text); });
    }
    private static boolean signs(Hall h) { int n = 0; double[] b = h.box(); for (Isle.Place p : h.places) if (p.arg().startsWith("sign:") && p.pos().getX() - h.x > b[0] && p.pos().getX() - h.x < b[3] && p.pos().getZ() - h.z > b[2] && p.pos().getZ() - h.z < b[5]) { if (!(l.getBlockEntity(p.pos()) instanceof net.minecraft.world.level.block.entity.SignBlockEntity e) || !e.isWaxed()) return false; n++; } return n == 2; }
    private static UUID lootr(BlockPos p) { var e = l.getBlockEntity(p); if (e == null) return new UUID(0, 0); var n = e.saveWithoutMetadata(l.registryAccess()); return n.hasUUID("LootrId") ? n.getUUID("LootrId") : new UUID(0, 0); }

    /** One sure piece every time, a legendary about once in ten, never two, whatever the other mods of the pack do to our chests. */
    private static void rolls(ServerLevel l, String key) {
        long t0 = System.nanoTime(); String n = key.toUpperCase(Locale.ROOT); LootTable t = l.getServer().reloadableRegistries().getLootTable(IslePlacer.loot("temple:" + key)); int legends = 0, bad = 0, extra = 0; String why = ""; Map<String, Integer> which = new TreeMap<>();
        LootParams p = new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, BlockPos.ZERO.getCenter()).create(LootContextParamSets.CHEST);
        for (int i = 0; i < ROLLS; i++) {
            List<ItemStack> in = t.getRandomItems(p); String w = TempleTest.wrong(n, in); if (w != null) { bad++; why = w + " in " + in; } int gear = 0;
            for (ItemStack s : in) { String g = TempleTest.legend(s); if (g != null) { legends++; which.merge(g, 1, Integer::sum); } else if (s.isDamageableItem() && s.isEnchanted()) gear++; } if (gear > 1) extra++;
        }
        double part = 100.0 * legends / ROLLS; check(n + " pays right in every one of " + ROLLS + " openings", bad == 0, bad == 0 ? extra + " with more gear of other mods" : bad + " wrong, the last " + why); check(n + " gives a legendary about once in ten", part > 9 && part < 11 && which.size() == 2, String.format(Locale.ROOT, "%.2f%% %s, %d ms", part, which, (System.nanoTime() - t0) / 1000000));
    }
}
