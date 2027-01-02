package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.RaftCoreBlock;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.session.SeaData;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * What is left of people who die aboard or at sea (-Dendlessocean.gravetest=none|gravestone|yigd|corpse, the last three with that
 * mod present). Every thing carried has a name of its own, and after each case every name must exist exactly once.
 */
public final class GraveTest {
    private GraveTest() {}
    private static final String MOD = System.getProperty("endlessocean.gravetest", "none"); private static final boolean BLOCK = MOD.equals("gravestone") || MOD.equals("yigd"), BODY = MOD.equals("corpse");
    private static int floats, checks, failed, wait = 60, waited, run; private static boolean built, boom; private static BooleanSupplier until; private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>();
    private static MinecraftServer srv; private static ServerLevel l, hell; private static BlockPos bench, land; private static Isle home; private static UUID ship, sailing; private static Vec3 fell;

    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void note(String s) { System.out.println("[XTEST] note " + s); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r, null}); }
    private static void when(int most, BooleanSupplier b, String n, Runnable r) { STEPS.add(new Object[]{most, n, r, b}); }

    /** Another mod that fails in the middle of a death. */
    @SubscribeEvent public static void drops(LivingDropsEvent e) { if (boom) { boom = false; throw new IllegalStateException("the test's own failure"); } }
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!built) { built = true; srv = e.getServer(); l = srv.overworld(); hell = srv.getLevel(Level.NETHER); srv.tickRateManager().setTickRate(100); try { if (Files.exists(memo())) again(); else script(); } catch (Throwable t) { t.printStackTrace(); check("script", false, t.toString()); } next(); return; }
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) { if (p.connection != null) p.connection.resetPosition(); p.hasChangedDimension(); /* what a real client answers; nobody can be hurt before it */ if (!p.isRemoved()) p.serverLevel().getChunkSource().move(p); }
        if (sailing != null && v() != null) ShipPhysics.push(v(), (9 - v().motion.vx) * .1, 0, -v().motion.vz * .1, 0, 0, 0);
        if (until != null ? !until.getAsBoolean() && ++waited < wait : wait-- > 0) return;
        if (STEPS.isEmpty()) { if (wait != Integer.MAX_VALUE) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); wait = Integer.MAX_VALUE; srv.halt(false); } return; }
        Object[] s = STEPS.poll(); try { ((Runnable) s[2]).run(); } catch (Throwable t) { check((String) s[1], false, "threw " + t); t.printStackTrace(); } next();
    }
    private static void next() { waited = 0; if (STEPS.isEmpty()) { wait = 1; until = null; } else { wait = (int) STEPS.peek()[0]; until = (BooleanSupplier) STEPS.peek()[3]; } }
    private static Path memo() { return srv.getWorldPath(LevelResource.ROOT).resolve("gravetest.nbt"); }

    private static ServerPlayer who(String n) { return srv.getPlayerList().getPlayerByName(n); }
    private static ServerPlayer ann() { return who("Ann"); }
    private static Vessel v() { return Fleet.find(srv, ship); }
    private static ServerSubLevel sub() { return v() == null ? null : v().sub(Fleet.where(srv, ship)); }
    private static Graves all() { return Graves.of(srv); }
    private static List<BlockPos> graves() { List<BlockPos> out = new ArrayList<>(); for (long g : v().graves) out.add(BlockPos.of(g)); return out; }
    private static Vec3 sea(double dir, double out) { double r = home.radius() * 1.6 + out; return new Vec3(home.x + Math.cos(dir) * r, 63, home.z + Math.sin(dir) * r); }

    /** A deck of nine by nine with a mast, a chest, a ladder and a winch. */
    private static void build(Vec3 at) {
        BlockPos c = BlockPos.containing(at.x, 180, at.z); List<BlockPos> all = new ArrayList<>(); for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) all.add(c.offset(x, 0, z)); for (int y = 1; y < 5; y++) all.add(c.offset(0, y, 1));
        for (BlockPos p : all) l.setBlock(p, p.equals(c) ? Reg.RAFT_CORE.get().defaultBlockState().setValue(RaftCoreBlock.FACING, Direction.SOUTH) : Blocks.OAK_PLANKS.defaultBlockState(), 2 | 16);
        Vessel v = Shipyard.assemble(l, all, c, Vessel.Kind.CREWED); v.owner = ann().getUUID(); v.ownerName = "Ann"; Shipyard.afloat(l, v, at); Fleet.rename(l, v, "Hearse"); ship = v.id;
        l.setBlock(v.core.offset(2, 1, 0), Blocks.CHEST.defaultBlockState(), 3); l.setBlock(v.core.offset(0, 1, 2), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), 3); l.setBlock(v.core.offset(-2, 1, 0), Reg.ANCHOR_WINCH.get().defaultBlockState(), 3);
    }
    private static void aboard(int x, int z) { ShipSpots.put(ann(), sub(), v().core.offset(x, 1, z).getBottomCenter()); }
    private static void ashore(ServerPlayer p) { p.teleportTo(l, bench.getX() + .5, bench.getY() + 1, bench.getZ() + 1.5, 0, 0); }

    /** 41 things in every slot there is, each with its own name. */
    private static void fill(ServerPlayer p) {
        run++; p.getInventory().clearContent(); Item[] armour = {Items.IRON_BOOTS, Items.IRON_LEGGINGS, Items.IRON_CHESTPLATE, Items.IRON_HELMET};
        for (int i = 0; i < 41; i++) { ItemStack s = new ItemStack(i >= 36 && i < 40 ? armour[i - 36] : Items.PAPER); s.set(DataComponents.CUSTOM_NAME, Component.literal("mark" + run + "-" + i)); p.getInventory().setItem(i, s); }
    }
    /** Without what a corpse wears: the mod keeps a second list of it, for looks only. */
    private static Tag bare(Tag t) { if (t instanceof CompoundTag c) { c = c.copy(); c.remove("Equipment"); for (String k : List.copyOf(c.getAllKeys())) c.put(k, bare(c.get(k))); return c; } if (t instanceof ListTag a) { ListTag b = new ListTag(); for (Tag q : a) b.add(bare(q)); return b; } return t; }
    /** Looks for the names of a run in every loaded entity, every pocket and everything that waits. */
    private static void whole(String n, int of) {
        StringBuilder b = new StringBuilder(bare(all().save(new CompoundTag(), srv.registryAccess())).toString()); for (ServerLevel w : srv.getAllLevels()) for (Entity e : w.getAllEntities()) { CompoundTag t = new CompoundTag(); if (!(e instanceof ServerPlayer) && e.saveAsPassenger(t)) b.append(bare(t)); }
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) b.append(p.getInventory().save(new ListTag())); String s = b.toString(); int missing = 0, twice = 0;
        for (int i = 0; i < 41; i++) { int k = 0, at = -1; while ((at = s.indexOf("mark" + of + "-" + i, at + 1)) >= 0) { char c = s.charAt(at + ("mark" + of + "-" + i).length()); if (!Character.isDigit(c)) k++; } if (k == 0) missing++; if (k > 1) twice++; }
        check(n, missing == 0 && twice == 0, missing + " missing, " + twice + " more than once, of 41");
    }
    private static void kill(ServerPlayer p) { fell = p.position(); p.kill(); check("  dead", p.isDeadOrDying(), p.getHealth() + ""); check("  put back where they really died", p.position().distanceTo(fell) < .01, p.position() + " was " + fell); }
    private static void back(String n) { ServerPlayer q = srv.getPlayerList().respawn(who(n), false, Entity.RemovalReason.KILLED); q.connection.player = q; q.setInvulnerable(true); }
    private static void die(ServerPlayer p) { String n = p.getScoreboardName(); kill(p); back(n); }

    /** The owner opens a grave the way its mod wants it. */
    private static void open(ServerPlayer p, ServerLevel w, BlockPos at) {
        Vec3 c = Ships.worldCenter(w, at); p.teleportTo(w, c.x, c.y + .6, c.z, 0, 0); w.getBlockState(at).useWithoutItem(w, p, new BlockHitResult(at.getCenter(), Direction.UP, at, false)); if (w.getBlockState(at).hasBlockEntity()) p.gameMode.destroyBlock(at); check("  it opens and is gone", !w.getBlockState(at).hasBlockEntity(), w.getBlockState(at) + "");
    }
    /** What must be true of everything that was laid on deck. */
    private static void deck(String n, int many) {
        Vessel v = v(); if (BLOCK) {
            List<BlockPos> g = graves(); check(n + ": " + many + " on deck", g.size() == many, g.size() + " graves, " + all().floating() + " floats, " + all().waiting() + " waiting"); Set<BlockPos> bad = new HashSet<>();
            for (BlockPos p : g) { if (!l.getBlockState(p).hasBlockEntity() || l.getBlockState(p.below()).hasBlockEntity() || !l.getBlockState(p.below()).blocksMotion() || p.getY() != v.core.getY() + 1) bad.add(p); for (Direction d : Direction.Plane.HORIZONTAL) if (l.getBlockState(p.relative(d)).is(Blocks.LADDER) || l.getBlockState(p.relative(d)).is(Blocks.CHEST)) bad.add(p); } check("  on free planks, not beside chest or ladder", bad.isEmpty(), bad + "");
            check("  no damage, no hole", v.holes.isEmpty() && v.damage.isEmpty() && l.getBlockState(v.core.offset(2, 1, 0)).is(Blocks.CHEST), v.holes.size() + " holes");
        } else { int on = 0, off = 0; String where = ""; for (Entity e : l.getAllEntities()) if (e.isAlive() && (BODY ? EntityType.getKey(e.getType()).getPath().contains("corpse") : e instanceof ItemEntity i && i.getItem().getHoverName().getString().startsWith("mark"))) { if (Ships.under(e) == sub()) on++; else { off++; where = e.position() + ""; } } check(n + ": on deck", off == 0 && on == many * (BODY ? 1 : 41), on + " aboard, " + off + " elsewhere " + where); }
    }
    private static List<Entity> theirs() { List<Entity> out = new ArrayList<>(); for (Entity e : l.getAllEntities()) if (e.isAlive() && (BODY ? EntityType.getKey(e.getType()).getPath().contains("corpse") : e instanceof ItemEntity i && i.getItem().getHoverName().getString().startsWith("mark"))) out.add(e); return out; }
    /** Opens all graves aboard and clears the deck. */
    private static void clear(String n, int... runs) { if (BLOCK) for (BlockPos p : graves()) { ServerPlayer a = ann(); open(a, l, p); } for (int r : runs) whole(n + ": nothing lost, nothing doubled", r); }
    private static void sweep() { List<Entity> all = new ArrayList<>(); for (ServerLevel w : srv.getAllLevels()) for (Entity e : w.getAllEntities()) if (e instanceof ItemEntity || EntityType.getKey(e.getType()).getPath().contains("corpse")) all.add(e); for (Entity e : all) e.setRemoved(Entity.RemovalReason.UNLOADED_WITH_PLAYER); ann().getInventory().clearContent(); }

    private static void script() {
        boolean there = MOD.equals("none") || net.neoforged.fml.ModList.get().isLoaded(MOD); check("the grave mod under test is there", there, MOD); if (!there) return;
        Atlas a = Isles.of(l); home = a.start(); EOConfig.WIND_SHIFT.set(0.0); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; ShipTest.mock(srv, "Ann"); ShipTest.mock(srv, "Ben");
        double out = home.radius() * 2; while (out > 0 && a.ground((int) (home.x + Math.cos(.4) * out), (int) (home.z + Math.sin(.4) * out)) < 63) out--; int x = (int) (home.x + Math.cos(.4) * (out - 3)), z = (int) (home.z + Math.sin(.4) * (out - 3)); l.getChunk(x >> 4, z >> 4); bench = new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        step(1, "ashore", () -> { ashore(ann()); ashore(who("Ben")); });
        step(200, "land", () -> { for (int i = -4; i <= 4; i++) for (int k = -4; k <= 4; k++) { l.setBlock(bench.offset(i, -1, k), Blocks.STONE.defaultBlockState(), 2); for (int y = 0; y < 4; y++) l.setBlock(bench.offset(i, y, k), Blocks.AIR.defaultBlockState(), 2); } l.setBlock(bench, Reg.PORT_BENCH.get().defaultBlockState(), 3); land = bench.offset(-3, 0, 2); build(sea(.4, 60)); });

        // ---- aboard, at rest and under way
        step(60, "aboard", () -> { aboard(3, 3); fill(ann()); }); step(30, "dies", () -> { double m = v().mass(); die(ann()); note("she weighed " + m); });
        step(40, "on deck", () -> { deck("died aboard", 1); note("with what lies on her: " + v().mass()); var d = ann().getLastDeathLocation(); check("the compass shows the place in the world, not in the ship's own blocks", d.isPresent() && d.get().pos().distSqr(BlockPos.containing(v().at)) < 400, d + ", ship at " + v().at); clear("died aboard", run); });
        step(10, "gone", () -> { check("  an opened grave leaves nothing behind", v().graves.isEmpty() && all().floating() == 0 && v().holes.isEmpty(), v().graves.size() + ""); sweep(); aboard(-3, 3); fill(ann()); sailing = ship; });
        step(60, "under way", () -> { check("  she makes way", v().motion.vx > 2, v().motion.vx + ""); die(ann()); }); step(200, "sailed", () -> { deck("died under way", 1); clear("died under way", run); sailing = null; sweep(); });

        // ---- overboard, twice in a row
        step(80, "overboard", () -> { Vec3 w = v().at; ann().teleportTo(l, w.x + 22, 55, w.z + 8, 0, 0); fill(ann()); die(ann()); fill(ann()); Vec3 q = v().at; ann().teleportTo(l, q.x - 18, 58, q.z, 0, 0); die(ann()); });
        step(40, "both", () -> { deck("overboard, two deaths in a row", 2); check("  neither floats nor waits", all().floating() == 0 && all().waiting() == 0, ""); clear("two deaths", run - 1, run); sweep(); });
        step(5, "void", () -> { Vec3 w = v().at; fill(ann()); ann().teleportTo(l, w.x + 10, l.getMinBuildHeight() - 20, w.z, 0, 0); die(ann()); }); step(40, "from the void", () -> { deck("in the void under the ship", 1); clear("the void", run); sweep(); });

        // ---- the net: things that go over the side all the same, and a body too
        if (!BLOCK) { step(5, "side", () -> { aboard(3, 3); fill(ann()); die(ann()); }); step(20, "over", () -> { int n = 0; for (Entity e : theirs()) { Vec3 w = v().at; if (n++ < 20) e.setPos(w.x + 14, 52, w.z); else e.setPos(w.x, w.y, w.z + 9); e.setDeltaMovement(0, -.2, 0); } check("  things thrown into the sea", n == (BODY ? 1 : 41), n + ""); });
            step(40, "back", () -> { deck("what went over the side is back", 1); whole("over the side: nothing lost, nothing doubled", run); sweep(); }); }

        // ---- deaths that leave nothing
        step(5, "keep", () -> { l.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true, srv); Vec3 w = v().at; fill(ann()); ann().teleportTo(l, w.x + 20, 55, w.z, 0, 0); die(ann()); }); step(20, "kept", () -> { check("with keepInventory: no grave, no float", v().graves.isEmpty() && all().floating() == 0 && all().waiting() == 0, ""); whole("keepInventory", run); l.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(false, srv); sweep(); });
        step(5, "charm", () -> { ServerPlayer p = ann(); aboard(3, 3); fill(p); p.getInventory().setItem(40, new ItemStack(Items.TOTEM_OF_UNDYING)); p.setInvulnerable(false); p.invulnerableTime = 0; Vec3 at = p.position(); p.hurt(l.damageSources().generic(), 1000); check("a totem: alive, in place, no grave", p.isAlive() && p.position().distanceTo(at) < .01 && v().graves.isEmpty(), p.getHealth() + " at " + p.position() + " was " + at); p.setInvulnerable(true); p.setHealth(20); sweep(); });
        if (MOD.equals("none")) step(5, "failure", () -> { aboard(3, 3); ServerPlayer p = ann(); Vec3 at = p.position(); boom = true; try { p.kill(); } catch (RuntimeException | Error oops) { note("came through: " + oops); } check("a mod that fails does not leave them in the ship's own blocks", p.position().distanceTo(at) < .01, p.position() + " was " + at); back("Ann"); sweep(); });

        // ---- the plank under it breaks, she is stored, she sinks
        step(5, "plank", () -> { aboard(3, 3); fill(ann()); die(ann()); }); step(20, "breaks", () -> { if (!BLOCK || graves().isEmpty()) return; BlockPos p = graves().get(0); for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) if (!p.below().offset(i, 0, k).equals(v().core)) l.setBlock(p.below().offset(i, 0, k), Blocks.AIR.defaultBlockState(), 3); });
        step(20, "moved", () -> { if (BLOCK) check("the planks under it are gone: it stands on others, or on a float", graves().size() + all().floating() == 1, graves().size() + " aboard, " + all().floating() + " afloat"); if (BLOCK && graves().isEmpty()) return; clear("broken planks", run); sweep(); ashore(ann()); });
        step(200, "another", () -> { Shipyard.dissolve(l, v()); build(sea(.55, 60)); }); step(60, "fill", () -> { aboard(3, 3); fill(ann()); die(ann()); ashore(ann()); });
        step(640, "store", () -> { Component no = Port.order(ann(), bench, ship, false); check("  she is stored with it aboard", no == null, no == null ? "" : no.getString()); }); when(2400, Port::idle, "stored", () -> { check("  stored", Port.stored(ship), ""); if (!BLOCK) whole("stored: loose things are ashore", run); });
        step(80, "call", () -> Port.order(ann(), bench, ship, true)); when(4000, Port::idle, "called", () -> {}); step(60, "again", () -> { if (BLOCK) { deck("stored and called back", 1); clear("stored and called back", run); } sweep(); aboard(3, 3); fill(ann()); });
        step(20, "sinks", () -> { die(ann()); ashore(ann()); }); step(20, "founder", () -> Flooding.founder(l, v(), sub()));
        step(20, "sank", () -> afloat("she goes down", ann())); step(130, "float", () -> { check("  the float goes when the grave is open", all().floating() == 0, all().floating() + " left"); sweep(); Shipyard.dissolve(l, v()); });

        // ---- no ship, land, lava
        step(5, "ben", () -> { ServerPlayer b = who("Ben"); Vec3 w = sea(.7, 40); b.teleportTo(l, w.x, 52, w.z, 0, 0); }); step(100, "ben dies", () -> { fill(who("Ben")); kill(who("Ben")); back("Ben"); ashore(who("Ben")); who("Ben").teleportTo(l, fell.x, 70, fell.z, 0, 0); who("Ben").setNoGravity(true); }); step(20, "adrift", () -> afloat("without any ship", who("Ben")));
        step(130, "no float", () -> { check("  and again the float goes", all().floating() == 0, all().floating() + " left"); sweep(); who("Ben").getInventory().clearContent(); who("Ben").setNoGravity(false); who("Ben").teleportTo(l, land.getX() + .5, land.getY(), land.getZ() + .5, 0, 0); }); step(20, "on land", () -> { ServerPlayer b = who("Ben"); fill(b); fell = b.position(); die(b); }); step(10, "land grave", () -> { BlockPos at = BlockPos.containing(fell); int n = 0; for (BlockPos p : BlockPos.betweenClosed(at.offset(-3, -3, -3), at.offset(3, 3, 3))) if (!p.equals(bench) && l.getBlockState(p).hasBlockEntity()) n++; check("on land nothing of ours", all().floating() == 0 && all().waiting() == 0 && (!BLOCK || n == 1), n + " graves there"); sweep(); who("Ben").getInventory().clearContent(); });
        step(5, "hell", () -> { ServerPlayer b = who("Ben"); b.setNoGravity(true); b.teleportTo(hell, 8, 100, 8, 0, 0); }); step(600, "lava", () -> { BlockPos at = null; for (int i = -96; i < 96 && at == null; i += 4) for (int k = -96; k < 96 && at == null; k += 4) { BlockPos q = new BlockPos(i, 31, k); if (hell.getBlockState(q).is(Blocks.LAVA) && hell.getBlockState(q.below()).is(Blocks.LAVA) && hell.getBlockState(q.above()).isAir() && hell.getBlockState(q.above(2)).isAir() && hell.getBlockState(q.above(3)).isAir()) at = q; } check("  open lava", at != null, at + ""); if (at == null) return; ServerPlayer b = who("Ben"); fill(b); b.teleportTo(hell, at.getX() + .5, at.getY() - .5, at.getZ() + .5, 0, 0); kill(b); back("Ben"); b = who("Ben"); b.setNoGravity(true); b.teleportTo(hell, fell.x, 50, fell.z, 0, 0); });
        step(60, "burnt", () -> { afloat("in the lava sea", who("Ben")); who("Ben").setNoGravity(false); ashore(who("Ben")); sweep(); });

        // ---- far from the ship, which is not loaded
        step(200, "last ship", () -> build(sea(.9, 60))); step(1, "near her", () -> { Vec3 w = sea(.9, 60); ann().setNoGravity(true); ann().teleportTo(l, w.x, 90, w.z, 0, 0); }); when(600, () -> sub() != null, "on her", () -> { ann().setNoGravity(false); aboard(3, 3); }); step(50, "off", () -> { Vec3 f = new Vec3(home.x + 2600, 63, home.z + 900); for (int i = -4; i <= 4; i++) for (int k = -4; k <= 4; k++) l.getChunk(((int) f.x >> 4) + i, ((int) f.z >> 4) + k); Vec3 w = sea(.7, 40); ann().teleportTo(l, w.x, 55, w.z, 0, 0); Shipyard.afloat(l, v(), f); });
        when(4000, () -> sub() == null, "asleep", () -> { check("  she is not loaded", sub() == null, ""); fill(ann()); floats = all().floating(); /* one in the Nether stays until somebody comes by */ kill(ann()); }); step(10, "kept", () -> { check("her ship sleeps far away: kept for her", all().waiting() > 0 && all().floating() == floats, all().waiting() + " waiting, floats " + floats + " then " + all().floating()); });
        if (MOD.equals("none")) step(5, "night", () -> { CompoundTag t = new CompoundTag(); t.putUUID("ship", ship); t.putInt("run", run); t.putLong("bench", bench.asLong()); try { NbtIo.writeCompressed(t, memo()); } catch (java.io.IOException io) { check("memo", false, io + ""); } });
        else { step(1, "back", () -> back("Ann")); when(900, () -> all().waiting() == 0, "woken", () -> {}); step(40, "delivered", () -> { deck("set on her deck once she is there", 1); clear("from afar", run); }); } step(5, "end", () -> {});
    }
    /** Afloat beside where it happened: a grave on its float, or the things themselves. */
    private static void afloat(String n, ServerPlayer p) {
        ServerLevel w = p.serverLevel(); int sea = Ocean.seaLevel(w);
        if (BLOCK) { BlockPos at = null; for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(fell.x - 70, sea, fell.z - 70), BlockPos.containing(fell.x + 70, sea, fell.z + 70))) if (w.isLoaded(q) && w.getBlockState(q).hasBlockEntity() && w.getBlockState(q.below()).is(w == hell ? Blocks.OBSIDIAN : Reg.FOUNDATION.get())) at = q.immutable(); check(n + ": a grave at the surface", at != null && all().floating() == 1, at + ", " + all().floating() + " floats"); if (at != null) { open(p, w, at); whole(n + ": nothing lost, nothing doubled", run); } return; }
        int low = 0, k = 0; for (Entity e : w.getAllEntities()) if (BODY ? EntityType.getKey(e.getType()).getPath().contains("corpse") : e instanceof ItemEntity i && i.getItem().getHoverName().getString().startsWith("mark")) { k++; if (e.getY() < sea - 2.5) low++; } check(n + ": at the surface", k == (BODY ? 1 : 41) && low == 0, k + " there, " + low + " sunk"); whole(n + ": nothing lost, nothing doubled", run); if (BODY) sweep();
    }

    /** The second start: they died just before the server stopped, and what they had waits for the ship. */
    private static void again() throws java.io.IOException {
        CompoundTag t = NbtIo.readCompressed(memo(), NbtAccounter.unlimitedHeap()); ship = t.getUUID("ship"); run = t.getInt("run"); bench = BlockPos.of(t.getLong("bench")); home = Isles.of(l).start(); ShipTest.mock(srv, "Ann"); check("what waits outlives a restart", all().waiting() > 0, all().waiting() + " waiting");
        step(20, "looks", () -> { if (ann().isDeadOrDying()) back("Ann"); else { Vec3 w = v().at; ann().setNoGravity(true); ann().teleportTo(l, w.x, 90, w.z, 0, 0); } }); when(900, () -> all().waiting() == 0, "there", () -> {}); step(60, "delivered", () -> { deck("after the restart", 1); whole("after the restart: nothing lost, nothing doubled", run); }); step(5, "end", () -> {});
    }
}
