package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import com.raftime.endlessocean.isles.effects.IsleEffects;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * -Dendlessocean.effecttest=true: every effect reaches a player who stands beside it and nobody else; then a wooded Volcano is kept ticking for five minutes at twenty times
 * the usual random ticks, after every lava block was updated, and its woods and its lava are counted before and after.
 */
public final class EffectTest {
    private static int checks, failed, tick; private static ServerLevel l; private static ServerPlayer p; private static final ArrayDeque<Runnable> STEPS = new ArrayDeque<>(); private static int pause;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[FXTEST] " + (ok ? "ok   " : "FAIL ") + n + (d.isEmpty() ? "" : ": " + d)); }
    private static void after(int t, Runnable r) { if (t > 0) STEPS.add(() -> pause = t); STEPS.add(r); }
    @SubscribeEvent
    public static void post(ServerTickEvent.Post e) { if (l == null) return; tick++; if (pause > 0) { pause--; return; } Runnable r = STEPS.poll(); if (r == null) return; try { r.run(); } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t.toString()); STEPS.clear(); done(); } }
    private static void done() { System.out.println("[FXTEST] DONE " + checks + " checks, " + failed + " failed"); MinecraftServer s = l.getServer(); l = null; s.halt(false); }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        l = e.getServer().overworld(); Atlas a = Isles.of(l); l.setDayTime(18000); l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, l.getServer()); l.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, l.getServer()); l.setWeatherParameters(12000, 0, false, false);
        Map<IsleEffects.Kind, BlockPos> spots = new EnumMap<>(IsleEffects.Kind.class);
        for (Isle i : new Isle[]{nearest(a, IsleType.VOLCANO), IsleCommand.nearest(l, BlockPos.ZERO, "the_maw"), IsleCommand.nearest(l, BlockPos.ZERO, "stepping_stones"), IsleCommand.nearest(l, BlockPos.ZERO, "sundered_geode")}) { if (i == null) continue; for (Isle.Place q : i.places(Anchor.HOOK)) for (IsleEffects.Kind k : IsleEffects.Kind.values()) if (k.name().equalsIgnoreCase(q.arg())) spots.putIfAbsent(k, q.pos()); }
        Set<IsleEffects.Kind> gone = EnumSet.allOf(IsleEffects.Kind.class); gone.removeAll(spots.keySet()); gone.removeAll(Set.of(IsleEffects.Kind.BLOWHOLE, IsleEffects.Kind.SURF)); /* only the old Stepping Stones have these two, in worlds of 2.0 */ check("the designs name every effect", gone.isEmpty(), "not " + gone);
        after(20, () -> { p = ShipTest.mock(l.getServer(), "Watcher"); p.setGameMode(GameType.SPECTATOR); go(0, 300, 0); Arrays.fill(IsleEffects.SENT, 0); });
        after(220, () -> check("nothing is sent high over the sea", Arrays.stream(IsleEffects.SENT).sum() == 0, Arrays.toString(IsleEffects.SENT)));
        if (!Boolean.getBoolean("endlessocean.effecttest.fireonly")) for (var q : spots.entrySet()) { IsleEffects.Kind k = q.getKey(); BlockPos b = q.getValue(); after(0, () -> { for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) l.getChunk((b.getX() >> 4) + x, (b.getZ() >> 4) + z); go(b.getX() + 6, b.getY() + 6, b.getZ()); }); after(110, () -> Arrays.fill(IsleEffects.SENT, 0)); after(300, () -> { int n = IsleEffects.SENT[k.ordinal()], all = Arrays.stream(IsleEffects.SENT).sum(); check(k + " is drawn for a player beside it", n > 0 && all < 60 * 12, n + " packets in 15 seconds, " + all + " with everything near"); }); }
        fire(a);
    }
    private static void go(double x, double y, double z) { p.moveTo(x, y, z, 0, 0); l.getChunkSource().move(p); }
    private static Isle nearest(Atlas a, IsleType t) { return a.near(0, 0, 12000).stream().filter(i -> i.type() == t).min(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z))).orElse(null); }

    /** What burns and what flows on an island. */
    private record Count(Set<BlockPos> lava, Set<BlockPos> logs, int leaves, int fires, double farthest) {}
    private static Count count(Isle i, Set<BlockPos> first) {
        Set<BlockPos> lava = new HashSet<>(), logs = new HashSet<>(); List<BlockPos> fire = new ArrayList<>(); int leaves = 0, h = i.size() / 2; BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int cx = i.x - h >> 4; cx <= i.x + h >> 4; cx++) for (int cz = i.z - h >> 4; cz <= i.z + h >> 4; cz++) { var c = l.getChunk(cx, cz); for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 60; y < 190; y++) { BlockState s = c.getBlockState(q.set((cx << 4) + x, y, (cz << 4) + z)); if (s.isAir()) continue; if (s.getFluidState().is(FluidTags.LAVA)) lava.add(q.immutable()); else if (s.is(BlockTags.LOGS)) logs.add(q.immutable()); else if (s.is(BlockTags.LEAVES)) leaves++; else if (s.is(Blocks.FIRE)) fire.add(q.immutable()); } }
        double far = 0; if (first != null) for (BlockPos f : fire) { double d = 1e9; for (BlockPos o : first) d = Math.min(d, o.distSqr(f)); far = Math.max(far, Math.sqrt(d)); } return new Count(lava, logs, leaves, fire.size(), far);
    }
    /** The whole island as it stands, for a look at home (-Dendlessocean.effecttest.dump=true): a palette and one short per block. */
    private static void dump(Isle i, String name) {
        if (!Boolean.getBoolean("endlessocean.effecttest.dump")) return;
        int h = i.size() / 2; Map<String, Integer> pal = new LinkedHashMap<>(); try (var o = new java.io.DataOutputStream(new java.io.BufferedOutputStream(new java.util.zip.GZIPOutputStream(java.nio.file.Files.newOutputStream(java.nio.file.Files.createDirectories(java.nio.file.Path.of("dump")).resolve(name + ".raw.gz")))))) {
            short[] v = new short[4 * h * h * 130]; int n = 0; BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(); for (int z = -h; z < h; z++) for (int x = -h; x < h; x++) { var c = l.getChunk(i.x + x >> 4, i.z + z >> 4); for (int y = 60; y < 190; y++) { BlockState b = c.getBlockState(q.set(i.x + x, y, i.z + z)); String k = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath() + (b.is(Blocks.LAVA) ? l.getFluidState(q).isSource() ? "" : "_running" : ""); Integer t = pal.get(k); if (t == null) pal.put(k, t = pal.size()); v[n++] = t.shortValue(); } }
            o.writeInt(2 * h); o.writeUTF(String.join(" ", pal.keySet())); for (short w : v) o.writeShort(w); } catch (java.io.IOException e) { e.printStackTrace(); }
    }
    private static void fire(Atlas a) {
        // the volcano with the thickest woods among the nearest: the tropical one
        Isle i = a.near(0, 0, 12000).stream().filter(k -> k.type() == IsleType.VOLCANO).sorted(Comparator.comparingDouble(k -> Math.hypot(k.x, k.z))).limit(6).min(Comparator.comparingInt(k -> k.baked().pal.equals("tropical") ? 0 : k.baked().pal.equals("frozen") ? 1 : 2)).orElse(null); if (i == null) { after(0, () -> { check("there is a volcano", false, ""); done(); }); return; }
        Baked made = i.baked(); Set<BlockPos> bed = new HashSet<>(); for (int q = 0; q < made.nx * made.nz; q++) for (int y = 0; y < made.ny; y++) { int k = made.code(q, y); if (k == Baked.BUILT + Mat.LAVA.ordinal() || Baked.lava(k) > 0) bed.add(new BlockPos(i.x - made.nx / 2 + q % made.nx, a.sea.level() - made.sea + y, i.z - made.nz / 2 + q / made.nx)); }
        int h = i.size() / 2; Count[] c = new Count[2]; BlockPos[] tinder = {null}; double[] worst = {0}; int[] most = {0};
        after(0, () -> { for (int cx = i.x - h >> 4; cx <= i.x + h >> 4; cx++) for (int cz = i.z - h >> 4; cz <= i.z + h >> 4; cz++) { l.getChunk(cx, cz); l.setChunkForced(cx, cz, true); } p.setGameMode(GameType.CREATIVE); go(i.x, 170, i.z); }); // spectators bring no random ticks
        after(100, () -> { c[0] = count(i, null); dump(i, "fire0"); System.out.println("[FXTEST] " + i + " " + i.baked().pal + " seed " + i.drawing(0) + ": " + c[0].lava.size() + " lava, " + c[0].logs.size() + " logs, " + c[0].leaves + " leaves"); double d = 1e9; for (BlockPos t : c[0].logs) for (BlockPos o : bed) d = Math.min(d, o.distSqr(t)); int own = 0; for (BlockPos o : bed) if (c[0].lava.contains(o)) own++; System.out.println("[FXTEST] " + (c[0].lava.size() - own) + " blocks of lava came with the pack (portals, springs)"); check("the bed is laid as drawn", own == bed.size(), own + " of " + bed.size()); check("the woods keep away from the lava", d >= 64, "nearest log " + (int) Math.sqrt(d) + " blocks off");
            for (BlockPos o : bed) if (l.getBlockState(o.above()).isAir() && l.getFluidState(o).isSource() && l.getBlockState(o.north()).isSolid() && l.getBlockState(o.north().above()).isAir()) { tinder[0] = o.north().above(); l.setBlock(tinder[0], Blocks.WHITE_WOOL.defaultBlockState(), 3); break; } // proof that lava does set fires in this test
            for (BlockPos o : c[0].lava) { l.updateNeighborsAt(o, Blocks.STONE); l.scheduleTick(o, l.getFluidState(o).getType(), 5); } l.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(60, l.getServer()); });
        for (int k = 0; k < 30; k++) { int turn = k; after(200, () -> { if (turn == 1) dump(i, "fire1"); Count n = count(i, bed); worst[0] = Math.max(worst[0], n.farthest); most[0] = Math.max(most[0], n.fires); if (tick % 1200 < 210) System.out.println("[FXTEST] " + n.fires + " fires, farthest " + (int) n.farthest + " blocks from the bed, " + n.lava.size() + " lava"); }); }
        after(0, () -> { c[1] = count(i, bed); dump(i, "fire2"); l.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(3, l.getServer()); int gone = 0, far = 0; for (BlockPos o : c[0].logs) if (!c[1].logs.contains(o)) { double d = 1e9; for (BlockPos q : bed) d = Math.min(d, o.distSqr(q)); if (d < 60 * 60) gone++; else far++; }
            // lava that hangs together with the pack's own is not ours to answer for
            Set<BlockPos> theirs = new HashSet<>(); ArrayDeque<BlockPos> go = new ArrayDeque<>(); for (BlockPos o : c[0].lava) if (!bed.contains(o)) { theirs.add(o); go.add(o); } while (!go.isEmpty()) { BlockPos o = go.poll(); for (Direction d : Direction.values()) { BlockPos q = o.relative(d); if (c[1].lava.contains(q) && !bed.contains(q) && theirs.add(q)) go.add(q); } }
            int grown = 0, dry = 0; for (BlockPos o : c[1].lava) if (!bed.contains(o) && !theirs.contains(o)) grown++; for (BlockPos o : bed) if (!c[1].lava.contains(o)) dry++; System.out.println("[FXTEST] the pack's own lava: " + theirs.size() + " blocks at the end; logs lost more than 60 blocks from the bed: " + far);
            check("lava set something alight, so this test can fail", tinder[0] != null && !l.getBlockState(tinder[0]).is(Blocks.WHITE_WOOL), "bait at " + tinder[0]); check("no log within 60 blocks of the bed burned", gone == 0, gone + " of " + c[0].logs.size() + " gone, leaves " + c[0].leaves + " then " + c[1].leaves + ", at most " + most[0] + " fires on the island, farthest " + (int) worst[0] + " blocks from the bed");
            c[1].lava.stream().filter(o -> !c[0].lava.contains(o)).sorted(Comparator.comparingInt(o -> -o.getY())).limit(8).forEach(o -> { StringBuilder b = new StringBuilder("[FXTEST] new lava, from the centre " + (o.getX() - i.x) + " " + (o.getY() - 63) + " " + (o.getZ() - i.z) + " " + l.getFluidState(o).getAmount() + ":"); for (Direction d : Direction.values()) b.append(' ').append(d).append(' ').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(o.relative(d)).getBlock()).getPath()).append(c[0].lava.contains(o.relative(d)) ? "*" : ""); System.out.println(b); });
            check("the lava stays in its bed", grown == 0 && dry == 0, c[0].lava.size() + " then " + c[1].lava.size() + ", " + grown + " new, " + dry + " gone"); });
        after(0, EffectTest::done);
    }
}
