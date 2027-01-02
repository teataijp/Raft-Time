package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.RaftCoreBlock;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Where people come back to after death (-Dendlessocean.respawntest=true): the last ship of their own, and what happens when there is none. Players are server-side mocks. */
public final class RespawnTest {
    private RespawnTest() {}
    private static int checks, failed, wait = 60, waited; private static boolean built; private static BooleanSupplier until; private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>();
    private static MinecraftServer srv; private static ServerLevel l, hell; private static BlockPos bench, bed; private static Isle home; private static UUID one, two, foe, ember, sailing; private static Vec3 was;

    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r, null}); }
    private static void when(int most, BooleanSupplier b, String n, Runnable r) { STEPS.add(new Object[]{most, n, r, b}); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!built) { built = true; srv = e.getServer(); l = srv.overworld(); hell = srv.getLevel(Level.NETHER); srv.tickRateManager().setTickRate(100); try { if (Files.exists(memo())) again(); else script(); } catch (Throwable t) { t.printStackTrace(); check("script", false, t.toString()); } next(); return; }
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) { if (p.connection != null) p.connection.resetPosition(); p.hasChangedDimension(); /* what a real client answers; nobody can be hurt before it */ if (!p.isRemoved()) p.serverLevel().getChunkSource().move(p); }
        // a wind that never lets go of her
        if (sailing != null && v(sailing) != null) { Vessel v = v(sailing); ShipPhysics.push(v, (5 - v.motion.vx) * .1, 0, -v.motion.vz * .1, 0, 0, 0); }
        if (until != null ? !until.getAsBoolean() && ++waited < wait : wait-- > 0) return;
        if (STEPS.isEmpty()) { if (wait != Integer.MAX_VALUE) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); wait = Integer.MAX_VALUE; srv.halt(false); } return; }
        Object[] s = STEPS.poll(); try { ((Runnable) s[2]).run(); } catch (Throwable t) { check((String) s[1], false, "threw " + t); t.printStackTrace(); } next();
    }
    private static void next() { waited = 0; if (STEPS.isEmpty()) { wait = 1; until = null; } else { wait = (int) STEPS.peek()[0]; until = (BooleanSupplier) STEPS.peek()[3]; } }
    private static Path memo() { return srv.getWorldPath(LevelResource.ROOT).resolve("respawntest.nbt"); }

    private static ServerPlayer ann() { return srv.getPlayerList().getPlayerByName("Ann"); }
    private static ServerPlayer ben() { return srv.getPlayerList().getPlayerByName("Ben"); }
    private static Vessel v(UUID id) { return Fleet.find(srv, id); }
    private static ServerSubLevel sub(UUID id) { ServerLevel w = Fleet.where(srv, id); return w == null ? null : v(id).sub(w); }
    /** A raft with a low cabin over the core, so that not every spot is a good one. */
    private static UUID raft(ServerLevel w, Vec3 at, int r, BlockState of, ServerPlayer owner, String name) {
        BlockPos c = BlockPos.containing(at.x, w == l ? 180 : 90, at.z); List<BlockPos> all = new ArrayList<>(); for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) all.add(c.offset(x, 0, z)); all.add(c.offset(0, 1, 0)); all.add(c.offset(0, 2, 0));
        for (BlockPos p : all) w.setBlock(p, p.equals(c) ? Reg.RAFT_CORE.get().defaultBlockState().setValue(RaftCoreBlock.FACING, Direction.SOUTH) : of, 2 | 16);
        Vessel v = Shipyard.assemble(w, all, c, Vessel.Kind.CREWED); v.owner = owner.getUUID(); v.ownerName = owner.getGameProfile().getName(); Shipyard.afloat(w, v, new Vec3(at.x, Ocean.seaLevel(w), at.z)); Fleet.rename(w, v, name); return v.id;
    }
    private static Vec3 sea(double dir, double out) { double r = home.radius() * 1.6 + out; return new Vec3(home.x + Math.cos(dir) * r, 63, home.z + Math.sin(dir) * r); }
    private static void aboard(ServerPlayer p, UUID id) { ShipSpots.put(p, sub(id), v(id).core.offset(2, 1, 2).getBottomCenter()); }
    private static void ashore(ServerPlayer p) { p.teleportTo(l, bench.getX() + .5, bench.getY() + 1, bench.getZ() + 1.5, 0, 0); }
    /** Dies and presses the button, the way the game does it. */
    private static void die(ServerPlayer p) { p.kill(); check("  he is dead", p.isDeadOrDying(), p.getHealth() + ""); ServerPlayer q = srv.getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED); q.connection.player = q; q.setInvulnerable(true); }
    private static void on(String n, UUID id) {
        ServerPlayer p = ann(); ServerSubLevel s = sub(id); if (s == null) { check(n, false, "ship not loaded, player at " + p.position()); return; } Vec3 at = Ships.toLocal(s.logicalPose(), p.position()); BlockPos f = BlockPos.containing(at.add(0, .5, 0)); /* a mock has no client and is not lifted when the deck rises in the swell */ ServerLevel w = (ServerLevel) s.getLevel();
        check(n, p.level() == w && Ships.under(p) == s && ShipSpots.standable(w, f) && p.isAlive(), "at " + at + ", core " + v(id).core + ", standable " + ShipSpots.standable(w, f)); check("  dry, near the core", !p.isInWater() && !p.isInLava() && f.distManhattan(v(id).core) <= 5, "");
    }
    private static void atBed(String n) { ServerPlayer p = ann(); check(n, p.level() == l && p.position().distanceTo(bed.getCenter()) < 5, p.position() + ", bed " + bed); }

    private static void script() {
        Atlas a = Isles.of(l); home = a.start(); EOConfig.WIND_SHIFT.set(0.0); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; ShipTest.mock(srv, "Ann"); ShipTest.mock(srv, "Ben");
        double out = home.radius() * 2; while (out > 0 && a.ground((int) (home.x + Math.cos(.4) * out), (int) (home.z + Math.sin(.4) * out)) < 63) out--; int x = (int) (home.x + Math.cos(.4) * (out - 3)), z = (int) (home.z + Math.sin(.4) * (out - 3)); l.getChunk(x >> 4, z >> 4); bench = new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        List<String> off = com.raftime.endlessocean.hook.Hooks.missing(); check("all changes to the player took hold", off != null && off.isEmpty(), String.valueOf(off));
        step(1, "ashore", () -> { ashore(ann()); ashore(ben()); });
        step(200, "land", () -> {
            for (int i = -4; i <= 4; i++) for (int k = -4; k <= 4; k++) { l.setBlock(bench.offset(i, -1, k), Blocks.STONE.defaultBlockState(), 2); for (int y = 0; y < 4; y++) l.setBlock(bench.offset(i, y, k), Blocks.AIR.defaultBlockState(), 2); } l.setBlock(bench, Reg.PORT_BENCH.get().defaultBlockState(), 3);
            bed = bench.offset(-3, 0, 0); BlockState b = Blocks.RED_BED.defaultBlockState(); l.setBlock(bed.relative(b.getValue(BedBlock.FACING)), b.setValue(BedBlock.PART, BedPart.HEAD), 18); l.setBlock(bed, b.setValue(BedBlock.PART, BedPart.FOOT), 18); ann().setRespawnPosition(Level.OVERWORLD, bed, 0, false, false);
            one = raft(l, sea(.4, 50), 3, Blocks.OAK_PLANKS.defaultBlockState(), ann(), "First"); two = raft(l, sea(.55, 60), 3, Blocks.OAK_PLANKS.defaultBlockState(), ann(), "Second"); foe = raft(l, sea(.7, 60), 3, Blocks.OAK_PLANKS.defaultBlockState(), ben(), "Foe"); });
        step(60, "never aboard", () -> die(ann())); step(10, "bed", () -> { atBed("who was never on a ship of their own wakes in bed"); aboard(ann(), one); });
        step(50, "second", () -> aboard(ann(), two)); step(50, "foe", () -> aboard(ann(), foe)); step(50, "dies", () -> die(ann()));
        step(10, "on two", () -> { on("the last own ship, not the older one and not the enemy's", two); ashore(ann()); sailing = two; was = v(two).at; });
        step(60, "under way", () -> { check("  she makes way with nobody aboard", Math.hypot(v(two).motion.vx, v(two).motion.vz) > 2, v(two).motion.vx + "") ; die(ann()); });
        step(5, "on two again", () -> check("aboard while she is under way", ann().isAlive() && Ships.under(ann()) == sub(two), ann().position() + ", ship at " + v(two).at)); /* a mock has no client that walks along with the deck */ step(60, "went on", () -> { check("  she went on meanwhile", v(two).at.distanceTo(was) > 5, v(two).at.distanceTo(was) + " blocks"); sailing = null; });

        // ---- two deaths at once, the switch, the End
        step(1, "twice", () -> { die(ann()); die(ann()); }); step(10, "twice on", () -> { on("after two deaths in a row", two); EOConfig.RESPAWN_ON_SHIP.set(false); die(ann()); });
        step(10, "off", () -> { atBed("with the option off: in bed"); EOConfig.RESPAWN_ON_SHIP.set(true); ServerLevel end = srv.getLevel(Level.END); ann().teleportTo(end, 100.5, 50, .5, 0, 0); });
        step(20, "credits", () -> { ServerPlayer q = srv.getPlayerList().respawn(ann(), true, Entity.RemovalReason.CHANGED_DIMENSION); q.connection.player = q; q.setInvulnerable(true); }); step(10, "from the end", () -> { on("out of the End after the credits", two); ashore(ann()); ben().teleportTo(l, bench.getX(), bench.getY() + 1, bench.getZ(), 0, 0); });

        // ---- far away and asleep
        step(1, "far", () -> { Vec3 f = new Vec3(home.x + 2600, 63, home.z + 900); for (int i = -4; i <= 4; i++) for (int k = -4; k <= 4; k++) l.getChunk(((int) f.x >> 4) + i, ((int) f.z >> 4) + k); Shipyard.afloat(l, v(two), f); });
        when(4000, () -> sub(two) == null, "asleep", () -> { check("  far from everybody she is not loaded", v(two) != null && sub(two) == null, ""); die(ann()); });
        when(700, () -> sub(two) != null && Ships.under(ann()) == sub(two), "woken", () -> {}); step(20, "there", () -> on("on a ship that had to be loaded first", two));

        // ---- stored, and back
        step(1, "home", () -> { ashore(ann()); Shipyard.afloat(l, v(two), sea(.55, 60)); }); step(640, "store", () -> { Component no = Port.order(ann(), bench, two, false); check("  she is being stored", no == null, no == null ? "" : no.getString()); });
        when(2400, Port::idle, "stored", () -> { check("  stored", Port.stored(two), ""); die(ann()); }); step(10, "bed again", () -> { atBed("stored in the port: in bed, not on the older ship"); ashore(ann()); });
        step(80, "call", () -> Port.order(ann(), bench, two, true)); when(4000, Port::idle, "back", () -> die(ann())); step(20, "on again", () -> { on("called back to sea: on her again", two); ashore(ann()); });

        // ---- the lava sea
        step(1, "hell", () -> { ann().setNoGravity(true); ann().teleportTo(hell, 8, 100, 8, 0, 0); });
        step(600, "ember", () -> { BlockPos at = null; for (int i = -96; i < 96 && at == null; i += 4) for (int k = -96; k < 96 && at == null; k += 4) { boolean ok = true; for (int q = -6; q <= 6 && ok; q += 3) for (int r = -6; r <= 6 && ok; r += 3) for (int y = 32; y < 42 && ok; y++) ok = hell.getBlockState(new BlockPos(i + q, 31, k + r)).is(Blocks.LAVA) && hell.getBlockState(new BlockPos(i + q, y, k + r)).isAir(); if (ok) at = new BlockPos(i, 32, k); }
            check("  open lava", at != null, at + ""); if (at == null) return; ember = raft(hell, at.getCenter(), 3, Blocks.OBSIDIAN.defaultBlockState(), ann(), "Ember"); });
        step(60, "on ember", () -> { if (ember == null) return; ann().setNoGravity(false); aboard(ann(), ember); }); step(50, "up", () -> { if (ember != null) ashore(ann()); });
        step(20, "dies above", () -> { if (ember != null) die(ann()); }); when(700, () -> ember == null || sub(ember) != null && Ships.under(ann()) == sub(ember), "below", () -> {}); step(10, "on lava", () -> { if (ember != null) on("died in the overworld, last ship in the Nether: on her there", ember); });
        step(1, "anchor", () -> { if (ember == null) return; BlockPos p = v(ember).core.offset(-3, 1, -3); hell.setBlock(p, Blocks.RESPAWN_ANCHOR.defaultBlockState().setValue(RespawnAnchorBlock.CHARGE, 3), 3); ann().setRespawnPosition(Level.NETHER, p, 0, true, false); die(ann()); });
        step(10, "charge", () -> { if (ember == null) return; BlockState s = hell.getBlockState(v(ember).core.offset(-3, 1, -3)); check("an anchor that is not needed keeps its charge", s.is(Blocks.RESPAWN_ANCHOR) && s.getValue(RespawnAnchorBlock.CHARGE) == 3, s + ""); ann().setRespawnPosition(Level.OVERWORLD, bed, 0, false, false); ashore(ann()); });

        // ---- gone
        step(40, "two again", () -> aboard(ann(), two)); step(50, "founder", () -> { Flooding.founder(l, v(two), sub(two)); die(ann()); }); step(10, "sinking", () -> { atBed("sinking: in bed"); Shipyard.dissolve(l, v(two)); die(ann()); });
        step(10, "no ship", () -> { atBed("gone: in bed, not on the older ship"); l.setBlock(bed, Blocks.AIR.defaultBlockState(), 18); l.setBlock(bed.relative(Direction.NORTH), Blocks.AIR.defaultBlockState(), 18); die(ann()); });
        step(10, "no bed", () -> { check("ship and bed gone: at the start of the world", ann().level() == l && ann().position().multiply(1, 0, 1).distanceTo(Vec3.atLowerCornerOf(l.getSharedSpawnPos()).multiply(1, 0, 1)) < 40, ann().position() + ", start " + l.getSharedSpawnPos()); aboard(ann(), one); });
        step(50, "keep", () -> { ashore(ann()); CompoundTag t = new CompoundTag(); t.putUUID("one", one); t.putLong("bench", bench.asLong()); try { NbtIo.writeCompressed(t, memo()); } catch (java.io.IOException io) { check("memo", false, io + ""); } }); step(5, "end", () -> {});
    }

    /** The second start: nobody has been aboard since. */
    private static void again() throws java.io.IOException {
        CompoundTag t = NbtIo.readCompressed(memo(), NbtAccounter.unlimitedHeap()); one = t.getUUID("one"); bench = BlockPos.of(t.getLong("bench")); home = Isles.of(l).start(); ShipTest.mock(srv, "Ann");
        step(40, "dies", () -> { check("  the ship is on record", v(one) != null, ""); ashore(ann()); die(ann()); }); when(700, () -> sub(one) != null && Ships.under(ann()) == sub(one), "aboard", () -> {}); step(10, "on", () -> on("after a restart the last ship is still known", one)); step(5, "end", () -> {});
    }
}
