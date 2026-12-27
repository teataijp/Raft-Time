package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.entity.*;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.item.HookItem;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/** Floating crates, nets, the end of loose flotsam and derelicts, and what a first ship needs from the start island (-Dendlessocean.salvagetest=true). A second start on the same world looks for the crate left behind. */
public final class SalvageTest {
    private SalvageTest() {}
    private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>(); private static int wait = 40, checks, failed; private static boolean built;
    private static MinecraftServer srv; private static ServerLevel l; private static ServerPlayer p, q; private static Vessel v, hulk, stocked; private static Vec3 sea, way; private static FloatingCrate c; private static double n1, n2, n3; private static int count, had, had2; private static final List<Double> RUN = new ArrayList<>(); private static Vec3 spot = new Vec3(.5, 1, .5); private static HookEntity hook; private static BlockPos mesh; private static boolean helm = true, steer = true, homing;
    private static final Set<Item> BASE = new HashSet<>(); private static final Set<UUID> SEEN = new HashSet<>(); private static final List<Vec3> WHERE = new ArrayList<>();

    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r}); }
    private static void during(int ticks, Runnable r) { for (int i = 0; i < ticks; i++) step(0, "during", r); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!built) { built = true; srv = e.getServer(); l = srv.overworld(); srv.tickRateManager().setTickRate(100); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); ShipPhysics.waits = false; /* the sea is not made at five times the usual pace */ srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv);
            sea = ClientDemo.openSea(l); if (Fleet.of(l).all().isEmpty()) script(); else reload(); }
        for (ServerPlayer x : srv.getPlayerList().getPlayers()) if (x.connection != null) x.connection.resetPosition();
        if (helm && v != null && v.sub(l) != null) { ShipSpots.put(p, v.sub(l), Vec3.atLowerCornerOf(v.core).add(spot)); l.getChunkSource().move(p); }
        // back and forth over the same open water: a straight run of five minutes would end on an island
        if (v != null && v.sub(l) != null) { double off = v.at.subtract(sea).horizontalDistance(); homing = steer && (homing ? off > 120 : off > 380); if (homing) v.motion.rudder = Math.max(-1, Math.min(1, -2 * ShipPhysics.wrap(Math.atan2(sea.x - v.at.x, sea.z - v.at.z) - v.yaw))); }
        if (wait-- > 0) return;
        if (STEPS.isEmpty()) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); wait = Integer.MAX_VALUE; srv.halt(false); return; }
        Object[] s = STEPS.poll(); try { ((Runnable) s[2]).run(); } catch (Throwable t) { check((String) s[1], false, "threw " + t); t.printStackTrace(); }
        wait = STEPS.isEmpty() ? 1 : (int) STEPS.peek()[0];
    }

    // ---------------------------------------------------------------- helpers

    private static BlockPos on(int x, int y, int z) { return v.core.offset(x, y, z); }
    private static double speed() { return Math.hypot(v.motion.vx, v.motion.vz); }
    /** What the seabed itself sheds when fresh chunks settle and gravel falls: the game's own doing, with or without this mod. */
    private static final Set<Item> WILD = Set.of(Items.KELP, Items.SEAGRASS, Items.GRAVEL, Items.SAND);
    private static List<Entity> drifting() { List<Entity> out = new ArrayList<>(); for (Entity e : l.getAllEntities()) if (e instanceof FloatingEntity || e instanceof Flotsam || e instanceof ItemEntity i && i.getY() > 58 && !WILD.contains(i.getItem().getItem())) out.add(e); return out; }
    private static List<ItemStack> roll(ResourceKey<LootTable> t) { return srv.reloadableRegistries().getLootTable(t).getRandomItems(new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, sea).create(LootContextParamSets.CHEST)); }
    private static int worth(Iterable<ItemStack> s) { int n = 0; for (ItemStack i : s) n += i.getCount(); return n; }
    private static int inside(FloatingCrate c) { int n = 0; for (int i = 0; i < 27; i++) n += c.items.getItem(i).getCount(); return n; }
    private static FloatingCrate put(Vec3 at) { FloatingCrate x = Salvage.crate(l, at); if (x == null) throw new IllegalStateException("no room for a crate at " + at); x.driftX = x.driftZ = 0; return x; }
    private static final List<Entity> SHED = new ArrayList<>(); private static String STRAY = "";
    /** Everything loose that is not of the seabed, wherever it went. */
    private static int shed() { int n = 0; StringBuilder b = new StringBuilder(); for (Entity e : l.getAllEntities()) if (e instanceof ItemEntity x && x.getY() > 40 /* what caves under the sea shed is not ours */ && (c == null || x.position().distanceTo(c.position()) < 100) /* nor what falls far away */ && !WILD.contains(x.getItem().getItem())) { n += x.getItem().getCount(); b.append(x.getItem()).append('@').append(x.blockPosition().toShortString()).append(' '); } STRAY = b.toString(); return n; }
    private static CollectionNetBlockEntity mesh() { return (CollectionNetBlockEntity) l.getBlockEntity(mesh); }
    /** An old derelict: a hull without a core, with one chest in it. */
    private static Vessel hulk(Vec3 at, boolean stock) {
        BlockPos b = BlockPos.containing(at.x, 180, at.z); List<BlockPos> all = new ArrayList<>(); for (int x = -1; x <= 1; x++) for (int z = -2; z <= 2; z++) { all.add(b.offset(x, 0, z)); l.setBlock(b.offset(x, 0, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), 18); }
        all.add(b.above()); l.setBlock(b.above(), Blocks.CHEST.defaultBlockState(), 18); ChestBlockEntity c = (ChestBlockEntity) l.getBlockEntity(b.above()); if (stock) c.setItem(3, new ItemStack(Items.EMERALD, 11)); else c.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("endlessocean", "chests/wreck_main")));
        Vessel h = Shipyard.assemble(l, all, null, Vessel.Kind.DERELICT); Shipyard.afloat(l, h, new Vec3(at.x, 63, at.z)); return h;
    }
    private static Entity old(String id, Vec3 at, BlockPos mesh, ItemStack in) {
        CompoundTag t = new CompoundTag(); t.putString("id", "endlessocean:" + id); var pos = new net.minecraft.nbt.ListTag(); for (double x : new double[]{at.x, at.y, at.z}) pos.add(net.minecraft.nbt.DoubleTag.valueOf(x)); t.put("Pos", pos); t.put("Item", in.save(l.registryAccess())); if (mesh != null) { t.putLong("Net", mesh.asLong()); t.putInt("NetSlot", 1); }
        Entity e = EntityType.loadEntityRecursive(t, l, x -> x); if (e != null) l.addFreshEntity(e); return e;
    }

    // ---------------------------------------------------------------- the first start

    private static void script() {
        step(0, "loot", SalvageTest::loot);
        step(1, "start island", SalvageTest::island);
        step(1, "arrive", () -> { p = ShipTest.mock(srv, "Salvor"); q = ShipTest.mock(srv, "Mate"); for (ServerPlayer x : List.of(p, q)) { x.setNoGravity(true); x.teleportTo(l, sea.x, 80, sea.z, 0, 0); l.getChunkSource().move(x); } });
        step(250, "launch", () -> {
            v = ClientDemo.boat(l, p, sea, 13, 5, 1, false); for (int z : new int[]{-3, 1, 4}) for (int i = 0; i < 14; i++) l.setBlock(on(0, 1 + i, z), Reg.LARGE_SAIL.get().defaultBlockState().setValue(SailBlock.FACING, Direction.SOUTH).setValue(SailBlock.PART, i), 3);
            mesh = on(-3, 0, 0); l.setBlock(mesh, Reg.NET.get().defaultBlockState().setValue(CollectionNetBlock.FACING, Direction.WEST), 3);
            int s = 0; for (int i = 0; i < 1000; i++) { int n = Salvage.next(l.random); s += n; if (n < 24000 || n > 36000) s = -1 << 30; } check("a crate comes after 20 to 30 minutes of sailing", s > 28_500_000 && s < 31_500_000, "on average " + s / 1000 / 1200. + " minutes");
        });
        // islands lie closer since 2.1 and may still be drawn: everything between the wrecks has to live first
        for (int i = 0; i < 200; i++) step(20, "sea awake", () -> { boolean all = true; for (int x = -40; x <= 100 && all; x += 16) all = l.isPositionEntityTicking(BlockPos.containing(sea.add(x, 0, 0))); if (all) while (!STEPS.isEmpty() && STEPS.peek()[1].equals("sea awake")) STEPS.poll(); });
        step(40, "old things", () -> { hulk = hulk(sea.add(60, 0, 0), false); stocked = hulk(sea.add(90, 0, 0), true); Entity a = old("debris", sea.add(20, 0, 0), null, new ItemStack(Items.OAK_PLANKS, 3)), b = old("floating_container", sea.add(24, 0, 0), null, new ItemStack(Items.OAK_PLANKS, 3)), d = old("debris", sea.add(-20, 0, 0), mesh, new ItemStack(Items.STRING, 2)); check("old flotsam still loads", a instanceof Flotsam && b instanceof Flotsam && d instanceof Flotsam, a + " " + b); });
        step(60, "old things gone", () -> {
            check("and is gone without a trace", drifting().isEmpty(), drifting() + ""); check("what hung in a net is in the net now", mesh().countItem(Items.STRING) == 2, mesh().items + ""); mesh().clearContent();
            check("an old derelict is gone", Fleet.of(l).get(hulk.id) == null && hulk.sub(l) == null, ""); check("one with somebody's things aboard goes down with them", stocked.sinking, "");
        });
        step(2200, "old hull below", () -> { BlockPos w = Shipyard.LAST_WRECK; int n = 0; if (w != null) for (BlockPos b : BlockPos.betweenClosed(w.offset(-6, -6, -6), w.offset(6, 6, 6))) if (l.getBlockEntity(b) instanceof ChestBlockEntity x) n += x.countItem(Items.EMERALD); check("and lies on the seabed with its chest", Fleet.of(l).get(stocked.id) == null && n == 11, n + " emeralds at " + w); });

        // ---- a long run with the usual settings, at anchor and then under sail
        step(1, "at rest", () -> { EOConfig.CRATE_MIN.set(1); EOConfig.CRATE_MAX.set(1); EOConfig.NET_MINUTES.set(0.05); v.crateAt = v.sailed = 0; });
        step(3000, "idle", () -> { check("a ship at rest gets no crate and an empty net", drifting().isEmpty() && mesh().isEmpty() && v.sailed == 0, drifting() + " sailed " + v.sailed); EOConfig.CRATE_MIN.set(20); EOConfig.CRATE_MAX.set(30); EOConfig.NET_MINUTES.set(4.0); v.crateAt = -1; ClientDemo.sails(l, v, true); way = v.at; });
        during(6000, () -> { for (Entity e : l.getGameTime() % 10 == 0 ? drifting() : List.<Entity>of()) if (!(e instanceof FloatingCrate)) SEEN.add(e.getUUID()); });
        step(1, "long run", () -> { check("five minutes under sail: no loose item, no barrel, no derelict", SEEN.isEmpty() && Fleet.of(l).all().stream().allMatch(x -> x == v), SEEN.size() + " seen, " + Fleet.of(l).all().size() + " ships, " + f(v.at.distanceTo(way)) + " blocks sailed at " + f(speed())); check("her clock runs with her", v.sailed > 5000 && v.crateAt >= 24000 && v.crateAt <= 36000, v.sailed + " of " + v.crateAt); });
        step(1, "faster", () -> { for (Entity e : drifting()) e.discard(); SEEN.clear(); EOConfig.CRATE_MIN.set(1); EOConfig.CRATE_MAX.set(1); v.crateAt = 1200; v.sailed = 0; count = 0; });
        during(6600, () -> { if (l.getGameTime() % 5 != 0) return; for (Entity e : drifting()) if (e instanceof FloatingCrate x && SEEN.add(x.getUUID())) { count++; Vec3 to = x.position().subtract(v.at); double a = Math.atan2(v.motion.vx, v.motion.vz); WHERE.add(new Vec3(to.x * Math.sin(a) + to.z * Math.cos(a), 0, Math.abs(to.x * Math.cos(a) - to.z * Math.sin(a)))); x.discard(); } });
        step(1, "rate", () -> { EOConfig.CRATE_MIN.set(20); EOConfig.CRATE_MAX.set(30); v.crateAt = -1; v.sailed = 0; check("with one minute set, five and a half minutes bring about five crates", count >= 4 && count <= 5, count + " crates"); check("ahead of her and beside her course", !WHERE.isEmpty() && /* one set down beyond the ticking chunks is only seen once she is nearer */ WHERE.stream().allMatch(w -> w.x > 20 && w.x < 115 && w.z > 6 && w.z < 42), WHERE + ""); for (Entity e : drifting()) e.discard(); });
        step(400, "straight", () -> { steer = homing = false; });

        // ---- full speed into a crate, dead ahead and then on one bow
        // the same run without a crate comes first: sails alone do not hold 12 for this hull, so that is what the others are measured against
        for (int k = 0; k < 4; k++) { int side = k < 2 ? 0 : k == 2 ? 1 : -2; boolean bare = k == 0;
            step(60, "ahead", () -> { double a = Math.atan2(v.motion.vx, v.motion.vz); ShipPhysics.push(v, Math.sin(a) * (12 - speed()), 0, Math.cos(a) * (12 - speed()), 0, 0, 0); c = null; if (!bare) { c = put(v.at.add(Math.sin(a) * 18 + Math.cos(a) * side, 0, Math.cos(a) * 18 - Math.sin(a) * side)); c.claimed = true; had = inside(c); } count = Ships.profile(v.sub(l)).blocks; n1 = speed(); n2 = 0; n3 = 99; had2 = 0; });
            during(110, () -> { if (bare) RUN.add(speed()); else { n2 = Math.max(n2, RUN.get(had2++) - speed()); n3 = Math.min(n3, c.position().distanceTo(v.at)); } });
            if (!bare) step(1, "hit", () -> { check("at full speed a crate " + (side == 0 ? "dead ahead" : side + " blocks off her course") + " neither harms nor slows her", n1 > 11.9 && n2 < .25 && v.damage.isEmpty() && Ships.profile(v.sub(l)).blocks == count, "from " + f(n1) + " never more than " + f(n2) + " slower than without one, " + v.damage.size() + " damaged, crate came within " + f(n3)); check("and is unharmed itself, behind her", !c.isRemoved() && inside(c) == had && c.position().distanceTo(v.at) > 12 && !c.isCaught(), f(c.position().distanceTo(v.at)) + " away" + (c.isCaught() ? " in the net" : "") + ", height " + f(c.getY())); c.discard(); }); }

        // ---- nets
        step(1, "nets", () -> { steer = true; mesh().clearContent(); EOConfig.NET_MINUTES.set(.05); });
        step(1500, "haul", () -> { int n = worth(mesh().items); boolean good = true; for (ItemStack s : mesh().items) good &= s.isEmpty() || List.of("cod", "salmon", "tropical_fish", "pufferfish", "kelp", "stick", "oak_planks", "spruce_log", "string").contains(BuiltInRegistries.ITEM.getKey(s.getItem()).getPath()); check("a net under way gathers fish, kelp and driftwood in itself", n > 8 && good, mesh().items + ""); check("crews and the ship's stores leave it alone", !v.chests.contains(mesh) && v.nets.contains(mesh), ""); check("nothing loose came of it", drifting().stream().noneMatch(e -> e instanceof ItemEntity), drifting() + "");
            p.getInventory().clearContent(); click(false); check("a click takes the catch", mesh().isEmpty() && worth(p.getInventory().items) == n, worth(p.getInventory().items) + " of " + n); EOConfig.NET_MINUTES.set(4.0); ClientDemo.sails(l, v, false); });
        step(500, "drifting crate", () -> { Vec3 w = Crew.world(l, mesh.west(3)); c = new FloatingCrate(Reg.CRATE.get(), l); c.setPos(w.x, 62.2, w.z); c.fill(l); l.addFreshEntity(c); had = inside(c); });
        step(80, "moored", () -> { check("a crate that touches a net is held", c.isCaught() && mesh.equals(c.netPos), f(c.position().distanceTo(Crew.world(l, mesh))) + " from the net"); way = Ships.toLocal(v.sub(l).logicalPose(), c.position()); ClientDemo.sails(l, v, true); });
        step(400, "towed", () -> { double d = Ships.toLocal(v.sub(l).logicalPose(), c.position()).subtract(way).horizontalDistance(); /* its height is the sea's */ check("and comes along beside the ship", d < .3 && speed() > 5, "moved " + f(d) + " at " + f(speed())); mesh().clearContent(); click(false); check("a click on the net opens it", p.containerMenu != p.inventoryMenu && c.isOpened(), ""); p.closeContainer(); click(true); check("crouching casts it off", !c.isCaught(), ""); });
        step(1, "sail on", () -> { c.setPos(Crew.world(l, on(4, 0, 0)).x, 62.3, Crew.world(l, on(4, 0, 0)).z); c.open(p); n1 = c.position().distanceTo(p.position()); });
        step(100, "kept", () -> { check("while somebody has it open it keeps beside the moving ship", p.containerMenu != p.inventoryMenu && c.position().distanceTo(p.position()) < n1 + 3 && speed() > 5, f(n1) + " to " + f(c.position().distanceTo(p.position())) + " at " + f(speed())); p.closeContainer(); });
        step(60, "cast off", () -> { check("and it stays behind, whole", !c.isRemoved() && c.position().distanceTo(v.at) > 10 && inside(c) == had, f(c.position().distanceTo(v.at)) + ", " + inside(c) + " of " + had); c.discard(); ClientDemo.sails(l, v, false); });

        // ---- hands and hooks. The ship lies still
        step(700, "open", () -> { c = put(v.at.add(16, 0, 0)); had = inside(c); int kinds = 0; for (int i = 0; i < 27; i++) if (!c.items.getItem(i).isEmpty()) kinds++; check("a crate comes full", had > 60 && kinds > 8, had + " things in " + kinds + " slots");
            for (ServerPlayer x : List.of(p, q)) { x.getInventory().clearContent(); x.interactOn(c, InteractionHand.MAIN_HAND); } check("two players have it open at once", p.containerMenu != p.inventoryMenu && q.containerMenu != q.inventoryMenu, "");
            int i = 0; while (c.items.getItem(i).isEmpty()) i++; int n = c.items.getItem(i).getCount(); p.containerMenu.quickMoveStack(p, i); check("what one takes is gone for the other", q.containerMenu.getSlot(i).getItem().isEmpty() && worth(p.getInventory().items) == n, worth(p.getInventory().items) + " of " + n); p.closeContainer(); q.closeContainer(); });
        step(100, "left open", () -> { check("half full it stays afloat", !c.isRemoved() && !c.isSinking() && Math.abs(c.getY() - com.raftime.endlessocean.ocean.Ocean.of(l).surface(l, c.getX(), c.getZ(), 0) + c.draft()) < .4, f(c.getY()));
            CompoundTag t = new CompoundTag(); c.save(t); Entity e = EntityType.loadEntityRecursive(t, l, x -> x); check("written down and read again it holds the same", e instanceof FloatingCrate x && inside(x) == inside(c) && x.isOpened() && x.claimed, "");
            q.teleportTo(l, c.getX() + 2, 66, c.getZ(), 0, 0); q.interactOn(c, InteractionHand.MAIN_HAND); for (int i = 0; i < 27; i++) q.containerMenu.quickMoveStack(q, i); check("emptied, everything is with the players", c.items.isEmpty() && worth(p.getInventory().items) + worth(q.getInventory().items) == had, worth(p.getInventory().items) + " and " + worth(q.getInventory().items) + " of " + had); });
        step(100, "looked at", () -> { check("it waits while somebody still looks in", !c.isSinking(), ""); q.closeContainer(); });
        step(80, "sinks", () -> { check("then it sinks", c.isSinking() || c.isRemoved(), ""); n1 = c.getY(); });
        step(120, "sunk", () -> { check("and is gone, with nothing left floating", c.isRemoved() && drifting().isEmpty(), drifting() + ""); c = put(v.at.add(16, 0, 0)); had = inside(c); });
        step(20, "break", () -> { q.teleportTo(l, v.at.x - 20, 80, v.at.z, 0, 0); /* or the mate would pick up what falls out */ c.hurt(l.damageSources().explosion(null, null), 200); c.hurt(l.damageSources().lightningBolt(), 200); c.hurt(l.damageSources().mobAttack(EntityType.ZOMBIE.create(l)), 200); check("blasts, lightning and creatures do nothing to it", !c.isRemoved() && inside(c) == had, ""); p.getInventory().clearContent(); p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_AXE)); });
        step(5, "blow", () -> { count = 0; while (!c.isRemoved() && count++ < 9) c.hurt(l.damageSources().playerAttack(p), 9); n1 = shed(); });
        step(40, "broken", () -> { check("broken by hand it drops what it held", c.isRemoved() && n1 == had + 4, count + " blows, " + n1 + " of " + had + " and four planks"); check("and that stays there to be picked up", shed() == had + 4, shed() + " after two seconds; players hold " + worth(p.getInventory().items) + " and " + worth(q.getInventory().items) + "; crate was at " + c.position() + ", ship at " + v.at + ", now " + STRAY); for (Entity e : l.getAllEntities()) if (e instanceof ItemEntity) SHED.add(e); SHED.forEach(Entity::discard); });
        for (int k = 0; k < 2; k++) { boolean deck = k == 1;
            step(20, "hook", () -> { spot = new Vec3(2.5, 2, 2.5); c = put(Crew.world(l, on(17, 0, 2))); helm = deck; if (!deck) { Vec3 w = Crew.world(l, on(7, 0, 2)); p.teleportTo(l, w.x, 62.6, w.z, 0, 0); p.setNoGravity(true); } p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Reg.IRON_HOOK.get())); });
            step(20, "throw", () -> { hook = ((HookItem) Reg.IRON_HOOK.get()).throwHook(p, p.getMainHandItem(), 1); Vec3 d = c.position().add(0, 1, 0).subtract(hook.position()); double t = d.horizontalDistance() / 1.5; hook.setDeltaMovement(d.x / t, d.y / t + .0225 * t + .03, d.z / t); n1 = c.position().distanceTo(p.position()); });
            during(260, () -> { if (!deck) p.setPos(p.getX(), 62.6, p.getZ()); if (!hook.isRemoved() && hook.tickCount > 20) hook.reel(p); if (!hook.isRemoved()) n2 = c.position().subtract(p.position()).horizontalDistance(); });
            step(1, "hooked", () -> { double d = c.position().subtract(p.position()).horizontalDistance(); check("a hook brings a crate " + (deck ? "alongside for somebody on deck" : "to a swimmer") + " and opens it", hook.isRemoved() && n2 < 5.5 && d < 7 && c.isOpened() && p.containerMenu != p.inventoryMenu, f(n1) + " to " + f(n2) + ", ten seconds later " + f(d) + ", hook gone " + hook.isRemoved() + ", open " + c.isOpened()); p.closeContainer(); c.discard(); }); }

        step(1, "command", () -> { helm = true; spot = new Vec3(.5, 1, .5); ClientDemo.sails(l, v, false); q.teleportTo(l, v.at.x + 30, 70, v.at.z, 0, 0); srv.getCommands().performPrefixedCommand(q.createCommandSourceStack().withPermission(4), "raft crate"); check("/raft crate sets one adrift", drifting().stream().anyMatch(e -> e instanceof FloatingCrate x && Math.abs(x.position().distanceTo(q.position()) - 14) < 9), drifting() + ""); for (Entity e : drifting()) e.discard(); });
        step(1, "leave one", () -> { c = put(v.at.add(18, 0, 0)); c.items.setItem(0, new ItemStack(Items.RECOVERY_COMPASS, 1)); c.claimed = true; v.sailed = 777; v.crateAt = 30000; mesh().stow(new ItemStack(Items.KELP, 5)); Fleet.of(l).setDirty(); });
        step(40, "end", () -> {});
    }
    private static void click(boolean crouch) { p.setItemInHand(InteractionHand.MAIN_HAND, p.getMainHandItem()); p.setShiftKeyDown(crouch); BlockState s = l.getBlockState(mesh); s.useWithoutItem(l, p, new BlockHitResult(mesh.getCenter(), Direction.WEST, mesh, false)); p.setShiftKeyDown(false); }

    // ---------------------------------------------------------------- what is in them

    private static void loot() {
        Set<String> rare = new TreeSet<>(); ResourceKey<LootTable> best = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("endlessocean", "floating/crate_treasure")); for (int i = 0; i < 3000; i++) for (ItemStack s : roll(best)) rare.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        int few = 9, most = 0, poor = 0, ours = 0, blank = 0, sum = 0; Map<String, Double> mean = new TreeMap<>(); int[] n = new int[4];
        for (int i = 0; i < 2000; i++) {
            int r = 0, planks = 0, logs = 0, iron = 0, nails = 0, rope = 0, base = 0, cloth = 0;
            for (ItemStack s : roll(FloatingCrate.LOOT)) {
                String k = BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); mean.merge(k, s.getCount() / 2000., Double::sum); if (rare.contains(k)) r++; int a = s.getCount();
                if (s.is(net.minecraft.tags.ItemTags.PLANKS)) planks += a; if (s.is(net.minecraft.tags.ItemTags.LOGS)) logs += a; if (s.is(Items.IRON_INGOT)) iron += a; if (s.is(Items.IRON_NUGGET)) nails += a; if (s.is(Reg.ROPE.get())) rope += a; if (s.is(Reg.FOUNDATION.asItem()) || s.is(Reg.REINFORCED_FOUNDATION.asItem())) base += a; if (s.is(Items.WHITE_WOOL)) cloth += a;
                var name = s.get(DataComponents.ITEM_NAME); if (s.is(Reg.TIDAL_HEART.get()) || name != null && name.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().startsWith("endlessocean.legend.")) ours++;
                if (s.is(Items.ENCHANTED_BOOK) && s.getOrDefault(DataComponents.STORED_ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).isEmpty()) blank++;
            }
            few = Math.min(few, r); most = Math.max(most, r); sum += r; n[Math.min(3, r)]++; if (planks < 40 || logs < 8 || iron < 8 || nails < 12 || rope < 4 || base < 4 || cloth < 8) poor++;
        }
        check("every crate holds one to three treasures", few == 1 && most == 3, few + " to " + most + ", on average " + sum / 2000. + " " + Arrays.toString(n)); check("and everything a repair needs", poor == 0, poor + " of 2000 came short"); check("never a legendary find or a Tidal Heart", ours == 0, ours + ""); check("books are written in", blank == 0, blank + " blank"); System.out.println("[XTEST] note treasures: " + rare); StringBuilder b = new StringBuilder(); mean.forEach((k, x) -> b.append(k.replace("minecraft:", "")).append(' ').append(f(x)).append(", ")); System.out.println("[XTEST] note a crate on average: " + b);
    }

    /** Collects what can be picked by hand or with wooden tools on the start island, then follows every crafting recipe from there. */
    private static void island() {
        Isle i = Isles.of(l).start(); int r = (int) i.radius() + 24, cx = (int) i.x, cz = (int) i.z; Map<String, Integer> n = new TreeMap<>(); BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = cx - r >> 4; x <= cx + r >> 4; x++) for (int z = cz - r >> 4; z <= cz + r >> 4; z++) { var ch = l.getChunk(x, z); for (int a = 0; a < 16; a++) for (int b = 0; b < 16; b++) for (int y = 40; y < 140; y++) {
            BlockState s = ch.getBlockState(m.set((x << 4) + a, y, (z << 4) + b)); if (s.isAir()) continue; Item it = s.is(net.minecraft.tags.BlockTags.LOGS) || s.is(Blocks.VINE) || s.is(Blocks.SHORT_GRASS) || s.is(Blocks.BAMBOO) || s.is(Blocks.IRON_ORE) || s.is(Blocks.COAL_ORE) || s.is(Blocks.STONE) ? s.getBlock().asItem() : s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT) ? Items.KELP : null; if (it == null) continue; n.merge(BuiltInRegistries.ITEM.getKey(it).toString(), 1, Integer::sum); if (it != Items.VINE) BASE.add(it); } }
        System.out.println("[XTEST] note on and around the start island: " + n); int kelp = n.getOrDefault("minecraft:kelp", 0), vine = n.getOrDefault("minecraft:vine", 0), logs = n.entrySet().stream().filter(e -> e.getKey().contains("_log")).mapToInt(Map.Entry::getValue).sum();
        // core 3 string, hook 1, sail 6 wool of 4 string and 3 for its rope
        check("the start island grows fibre and timber for a first ship", kelp + vine >= 72 && logs > 60, kelp + " kelp, " + vine + " vines, " + logs + " logs"); if (vine > 0) BASE.add(Items.VINE);
        Set<Item> have = new HashSet<>(BASE); have.remove(Items.STRING); boolean more = true; List<RecipeHolder<CraftingRecipe>> all = srv.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING);
        while (more) { more = false; for (var h : all) { ItemStack out = h.value().getResultItem(srv.registryAccess()); if (out.isEmpty() || have.contains(out.getItem()) || h.value().getIngredients().isEmpty()) continue; boolean can = true; for (Ingredient g : h.value().getIngredients()) can &= g.isEmpty() || Arrays.stream(g.getItems()).anyMatch(s -> have.contains(s.getItem())); if (can) { have.add(out.getItem()); more = true; } } }
        for (Item it : List.of(Reg.ROPE.get(), Items.STRING, Reg.RAFT_CORE.get().asItem(), Reg.WOODEN_HOOK.get(), Reg.PADDLE.get(), Reg.SAIL.get().asItem(), Reg.FOUNDATION.get().asItem(), Reg.NET.get().asItem())) check(BuiltInRegistries.ITEM.getKey(it) + " can be made on the start island without a mob or a chest", have.contains(it), "");
    }

    // ---------------------------------------------------------------- after a restart

    private static void reload() {
        helm = false; Vessel s = Fleet.of(l).all().iterator().next(); check("her crate clock is saved", s.sailed == 777 && s.crateAt == 30000, s.sailed + " of " + s.crateAt);
        step(1, "back", () -> { p = ShipTest.mock(srv, "Salvor"); p.setNoGravity(true); p.teleportTo(l, s.at.x, 80, s.at.z, 0, 0); l.getChunkSource().move(p); });
        step(400, "found", () -> { List<Entity> d = drifting(); check("the crate left behind is there after a restart, with what it held", d.size() == 1 && d.get(0) instanceof FloatingCrate x && x.items.countItem(Items.RECOVERY_COMPASS) == 1 && inside(x) > 60, d + ""); int k = 0; for (BlockPos n : s.nets) if (l.getBlockEntity(n) instanceof CollectionNetBlockEntity b) k += b.countItem(Items.KELP); check("so is the catch in her net", k == 5, k + " kelp in " + s.nets); });
    }
}
