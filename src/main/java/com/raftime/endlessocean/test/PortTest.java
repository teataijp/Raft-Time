package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.combat.AmmoType;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.net.PortNet;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.SeaData;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;

/**
 * The Port Bench on a real server (-Dendlessocean.porttest=true): storing and summoning ships with everything in them, berths
 * measured block by block, orders that collide, and a second start on a world that was stopped at the worst moment.
 */
public final class PortTest {
    private PortTest() {}
    private static int checks, failed, wait = 60, waited; private static boolean built; private static BooleanSupplier until; private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>();
    private static MinecraftServer srv; private static ServerLevel l, hell; private static ServerPlayer ann, ben; private static BlockPos bench, second, below; private static Isle home;
    private static UUID big, sloop, raft, stone; private static Map<String, String> was; private static final List<UUID> MOB = new ArrayList<>(); private static Vec3 p1;

    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void note(String s) { System.out.println("[XTEST] note " + s); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r, null}); }
    /** Runs once this is so, or after so many ticks. */
    private static void when(int most, BooleanSupplier b, String n, Runnable r) { STEPS.add(new Object[]{most, n, r, b}); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.1f", v); }

    @SubscribeEvent public static void gone(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e) { if (MOB.contains(e.getEntity().getUUID())) note("the animal leaves the world: " + e.getEntity().getRemovalReason() + " at " + e.getEntity().position()); }
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!built) { built = true; srv = e.getServer(); l = srv.overworld(); srv.tickRateManager().setTickRate(100); try { if (!Files.exists(memo())) script(); else again(); } catch (Throwable t) { t.printStackTrace(); check("script", false, t.toString()); } next(); return; }
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) if (p.connection != null) p.connection.resetPosition();
        if (until != null ? !until.getAsBoolean() && ++waited < wait : wait-- > 0) return;
        if (STEPS.isEmpty()) { if (wait != Integer.MAX_VALUE) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); wait = Integer.MAX_VALUE; srv.halt(false); } return; }
        Object[] s = STEPS.poll(); if (until != null) note(s[1] + " after " + waited + " ticks"); try { ((Runnable) s[2]).run(); } catch (Throwable t) { check((String) s[1], false, "threw " + t); t.printStackTrace(); } next();
    }
    private static void next() { waited = 0; if (STEPS.isEmpty()) { wait = 1; until = null; } else { wait = (int) STEPS.peek()[0]; until = (BooleanSupplier) STEPS.peek()[3]; } }
    private static Path memo() { return srv.getWorldPath(LevelResource.ROOT).resolve("porttest.nbt"); }
    private static Path file(UUID id) { return srv.getWorldPath(LevelResource.ROOT).resolve("endlessocean/port/" + id + ".ship"); }

    // ---------------------------------------------------------------- ships

    private static Vessel v(UUID id) { return Fleet.find(srv, id); }
    private static ServerSubLevel sub(UUID id) { Vessel v = v(id); ServerLevel w = Fleet.where(srv, id); return v == null ? null : v.sub(w); }
    private static BlockPos on(UUID id, int x, int y, int z) { return v(id).core.offset(x, y, z); }
    private static void set(ServerLevel w, UUID id, int x, int y, int z, BlockState s) { w.setBlock(on(id, x, y, z), s, 3); }

    /** A hull with walls, bow to the south. */
    private static UUID hull(ServerLevel w, Vec3 at, int len, int wide, int walls, int count, BlockState of, ServerPlayer owner, String name) {
        BlockPos c = BlockPos.containing(at.x, w == l ? 180 : 90, at.z); LinkedHashSet<BlockPos> all = new LinkedHashSet<>(); int hx = wide / 2, z0 = -(len / 2), z1 = z0 + len - 1;
        for (int z = z0; z <= z1; z++) for (int x = -hx; x <= hx; x++) all.add(c.offset(x, 0, z));
        for (int y = 1; y <= walls; y++) for (int z = z0; z <= z1; z++) for (int x = -hx; x <= hx; x++) if (z == z0 || z == z1 || x == -hx || x == hx) all.add(c.offset(x, y, z));
        for (int y = 1; y < walls; y++) for (int z = 0; z < z1; z++) for (int x = 3; x < hx; x++) for (int q = 0; q < 4; q++) if (all.size() < count) all.add(c.offset((q & 2) == 0 ? x : -x, y, (q & 1) == 0 ? z : -z));
        for (BlockPos p : all) w.setBlock(p, p.equals(c) ? Reg.RAFT_CORE.get().defaultBlockState().setValue(RaftCoreBlock.FACING, Direction.SOUTH) : of, 2 | 16);
        Vessel v = Shipyard.assemble(w, all, c, Vessel.Kind.CREWED); if (v == null) throw new IllegalStateException("not assembled"); v.owner = owner.getUUID(); v.ownerName = owner.getGameProfile().getName(); Shipyard.afloat(w, v, new Vec3(at.x, Ocean.seaLevel(w), at.z)); Fleet.rename(w, v, name); return v.id;
    }

    /** Everything aboard by its place from the core: every block, and all a block entity would save. */
    private static Map<String, String> print(UUID id, boolean places) {
        Map<String, String> out = new TreeMap<>(); ServerSubLevel s = sub(id); Vessel v = v(id); ServerLevel w = Fleet.where(srv, id); if (s == null) return out; var b = s.getPlot().getBoundingBox();
        for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
            BlockState t = w.getBlockState(p); if (t.isAir()) continue; String k = p.subtract(v.core).toShortString(); out.put(k, t.toString()); BlockEntity be = w.getBlockEntity(p); if (be == null) continue;
            IItemHandler h = w.getCapability(Capabilities.ItemHandler.BLOCK, p, null); if (h == null) for (Direction d : Direction.values()) if (h == null) h = w.getCapability(Capabilities.ItemHandler.BLOCK, p, d);
            if (h != null) { Map<String, Integer> n = new TreeMap<>(); for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) n.merge(h.getStackInSlot(i).copyWithCount(1).save(w.registryAccess()).toString(), h.getStackInSlot(i).getCount(), Integer::sum); out.put(k + " holds", n.toString()); }
            if (BuiltInRegistries.BLOCK.getKey(t.getBlock()).getNamespace().equals("minecraft")) { CompoundTag q = be.saveWithFullMetadata(w.registryAccess()); if (!places) { q.remove("x"); q.remove("z"); } out.put(k + " data", q.toString()); }
        }
        return out;
    }
    private static String differ(Map<String, String> a, Map<String, String> b) { StringBuilder o = new StringBuilder(); int n = 0; for (String k : a.keySet()) if (!a.get(k).equals(b.get(k)) && n++ < 4) o.append(k).append(": ").append(a.get(k)).append(" -> ").append(b.get(k)).append("; "); for (String k : b.keySet()) if (!a.containsKey(k) && n++ < 4) o.append("new ").append(k).append("; "); return a.size() + " entries, " + n + " differ. " + o; }
    private static int hung(UUID id) { ServerSubLevel s = sub(id); ServerLevel w = Fleet.where(srv, id); if (s == null) return -1; var b = s.getPlot().getBoundingBox(); return w.getEntitiesOfClass(HangingEntity.class, new AABB(b.minX() - 1, b.minY() - 1, b.minZ() - 1, b.maxX() + 2, b.maxY() + 2, b.maxZ() + 2)).size(); }

    /** Measures a berth with nothing but the blocks of the world: how much is in the way within ten blocks around and two below, and how far the bow has free water. */
    private static void berth(String n, UUID id, BlockPos from) {
        ServerSubLevel s = sub(id); Vessel v = v(id); ServerLevel w = Fleet.where(srv, id); if (s == null) { check(n + " has a berth", false, "not there"); return; } var b = s.getPlot().getBoundingBox(); int bad = 0, seen = 0; String first = "";
        double keel = Ships.toWorld(s.logicalPose(), new Vec3(b.minX(), b.minY(), b.minZ())).y, mast = Ships.toWorld(s.logicalPose(), new Vec3(b.minX(), b.maxY() + 1, b.minZ())).y; Set<Long> cols = new HashSet<>();
        for (double x = b.minX() - 9.9; x <= b.maxX() + 10.9; x += 0.6) for (double z = b.minZ() - 9.9; z <= b.maxZ() + 10.9; z += 0.6) { Vec3 q = Ships.toWorld(s.logicalPose(), new Vec3(x, b.minY(), z)); cols.add(BlockPos.asLong((int) Math.floor(q.x), 0, (int) Math.floor(q.z))); }
        for (long c : cols) for (int y = (int) Math.floor(keel - 1.8); y <= Math.ceil(mast + 1); y++) { BlockPos q = new BlockPos(BlockPos.getX(c), y, BlockPos.getZ(c)); BlockState t = w.getBlockState(q); seen++; if (!t.isAir() && !(t.getBlock() instanceof LiquidBlock)) { if (bad++ == 0) first = t + " at " + q; } }
        check(n + " lies with ten blocks of room on every side", bad == 0 && seen > 1000, seen + " blocks looked at, " + bad + " in the way " + first);
        double gap = 1e9; for (Vessel o : Fleet.of(w).all()) if (o != v && o.sub(w) != null) gap = Math.min(gap, Crew.gap(w, v, o)); check(n + " keeps clear of other ships", gap > 5, f(Math.min(gap, 999)) + " blocks between their outlines");
        double ux = Math.sin(v.yaw), uz = Math.cos(v.yaw), free = 0; double half = (v.facing.getAxis() == Direction.Axis.X ? b.maxX() - b.minX() + 1 : b.maxZ() - b.minZ() + 1) / 2.0; while (free < 300) { BlockPos q = BlockPos.containing(v.at.x + ux * (half + free), Ocean.seaLevel(w) - 1, v.at.z + uz * (half + free)); if (!w.hasChunk(q.getX() >> 4, q.getZ() >> 4) || !(w.getBlockState(q).getBlock() instanceof LiquidBlock)) break; free++; }
        BlockPos stop = BlockPos.containing(v.at.x + ux * (half + free), Ocean.seaLevel(w) - 1, v.at.z + uz * (half + free)); boolean edge = !w.hasChunk(stop.getX() >> 4, stop.getZ() >> 4);
        check(n + " has open water ahead", free >= 150 || edge && free > 40, f(free) + " blocks, then " + (edge ? "the end of the loaded world" : w.getBlockState(stop).toString())); check(n + " lies level and still", Math.toDegrees(v.motion.tilt) < 4 && Math.hypot(v.motion.vx, v.motion.vz) < 0.6, "tilt " + f(Math.toDegrees(v.motion.tilt)) + ", speed " + f(Math.hypot(v.motion.vx, v.motion.vz)));
        note(n + ": " + f(v.at.distanceTo(from.getCenter())) + " blocks from the bench, heading " + f(Math.toDegrees(v.yaw)));
    }
    private static int copies(UUID id) { int n = 0; for (ServerLevel w : srv.getAllLevels()) for (SubLevel s : SubLevelContainer.getContainer(w).getAllSubLevels()) if (s.getUniqueId().equals(id)) n++; return n; }
    private static String word(Component c) { return c == null ? "none" : c.getString(); }
    private static String key(Component c) { return c != null && c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "none"; }
    private static BooleanSupplier idle(UUID... ids) { return () -> { if (ids.length == 0) return Port.idle(); for (UUID i : ids) if (Port.busy(i)) return false; return true; }; }
    private static void order(String n, ServerPlayer p, BlockPos at, UUID id, boolean summon) { Component no = Port.order(p, at, id, summon); check(n, no == null, word(no)); }
    private static void refused(String n, ServerPlayer p, BlockPos at, UUID id, boolean summon, String why) { Component no = Port.order(p, at, id, summon); check(n, key(no).equals("endlessocean.port." + why), word(no)); }
    private static void stand(ServerPlayer p, ServerLevel w, BlockPos at) { p.teleportTo(w, at.getX() + 0.5, at.getY() + 1, at.getZ() + 1.5, 0, 0); w.getChunkSource().move(p); }

    /** Dry ground close to the sea on the way out from the middle of an island. */
    private static BlockPos beach(Atlas a, Isle i, double dir) {
        double out = i.radius() * 2; while (out > 0 && a.ground((int) (i.x + Math.cos(dir) * out), (int) (i.z + Math.sin(dir) * out)) < 63) out--; int x = (int) (i.x + Math.cos(dir) * (out - 3)), z = (int) (i.z + Math.sin(dir) * (out - 3)); l.getChunk(x >> 4, z >> 4);
        return new BlockPos(x, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }
    private static void desk(ServerLevel w, BlockPos p) { for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) { w.setBlock(p.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2); for (int y = 0; y < 3; y++) w.setBlock(p.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2); } w.setBlock(p, Reg.PORT_BENCH.get().defaultBlockState(), 3); }

    /** Containers of other mods, where they are present. */
    private static final String[] MODDED = {"sophisticatedstorage:barrel", "sophisticatedstorage:chest", "ironfurnaces:diamond_furnace", "create:item_vault", "ae2:sky_stone_chest", "ae2:interface", "ae2:drive", "enderstorage:ender_chest", "mekanism:basic_bin", "functionalstorage:oak_1", "powah:energy_cell_basic", "supplementaries:sack"};
    private static int modded;
    private static void load(UUID id) {
        ServerLevel w = Fleet.where(srv, id); set(w, id, 1, 1, 2, Blocks.CHEST.defaultBlockState()); ItemStack sword = new ItemStack(Items.DIAMOND_SWORD); sword.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Saltbiter")); sword.setDamageValue(33); ((Container) w.getBlockEntity(on(id, 1, 1, 2))).setItem(5, sword); ((Container) w.getBlockEntity(on(id, 1, 1, 2))).setItem(26, new ItemStack(Items.DIAMOND, 41));
        set(w, id, -1, 1, 2, Blocks.BARREL.defaultBlockState()); ((Container) w.getBlockEntity(on(id, -1, 1, 2))).setItem(0, new ItemStack(Items.OAK_PLANKS, 64)); set(w, id, 1, 1, 4, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.ENABLED, false)); set(w, id, -1, 1, 4, Blocks.SHULKER_BOX.defaultBlockState()); ((Container) w.getBlockEntity(on(id, -1, 1, 4))).setItem(3, new ItemStack(Items.EMERALD, 7));
        set(w, id, 0, 1, 4, Blocks.OAK_SIGN.defaultBlockState()); if (w.getBlockEntity(on(id, 0, 1, 4)) instanceof SignBlockEntity s) s.updateText(t -> t.setMessage(1, Component.literal("Mind the step")), true); set(w, id, 1, 1, -3, Reg.CANNON.get().defaultBlockState()); if (w.getBlockEntity(on(id, 1, 1, -3)) instanceof WeaponBlockEntity g) g.loaded = new ItemStack(Reg.AMMO.get(AmmoType.IRON_SHOT).get());
        set(w, id, -2, 1, 0, Reg.ANCHOR_WINCH.get().defaultBlockState().setValue(AnchorWinchBlock.FACING, Direction.WEST));
        for (int i = 0; i < MODDED.length; i++) { Block b = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(MODDED[i])).orElse(null); if (b == null) continue; BlockPos p = on(id, i % 2 == 0 ? 1 : -1, 1, -5 - i / 2); w.setBlock(p, b.defaultBlockState(), 3); if (w.getBlockEntity(p) == null) continue; modded++; for (Direction d : Direction.values()) { IItemHandler h = w.getCapability(Capabilities.ItemHandler.BLOCK, p, d); if (h == null) continue; ItemStack left = new ItemStack(Items.GOLD_INGOT, 17 + i); for (int q = 0; q < h.getSlots() && !left.isEmpty(); q++) left = h.insertItem(q, left, false); break; } }
        ItemFrame fr = new ItemFrame(w, on(id, 0, 2, -9), Direction.UP); fr.setItem(new ItemStack(Items.CLOCK), false); if (!w.getBlockState(on(id, 0, 1, -9)).isAir() || w.setBlock(on(id, 0, 1, -9), Blocks.OAK_PLANKS.defaultBlockState(), 3)) w.addFreshEntity(fr);
    }

    // ---------------------------------------------------------------- the first start

    private static void script() {
        Atlas a = Isles.of(l); home = a.start(); EOConfig.WIND_SHIFT.set(0.0); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; ann = ShipTest.mock(srv, "Ann"); ben = ShipTest.mock(srv, "Ben");
        step(1, "bench", () -> { bench = beach(a, home, 0.4); second = beach(a, home, 0.75); stand(ann, l, bench); stand(ben, l, second); });
        step(200, "desk", () -> { desk(l, bench); desk(l, second); check("benches stand on the shore", l.getBlockState(bench).is(Reg.PORT_BENCH.get()), bench + " and " + second + ", island of radius " + f(home.radius())); check("recipe port_bench", srv.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("endlessocean", "port_bench")).isPresent(), ""); check("a bench without ships shows an empty list", PortNet.rows(ann, bench).isEmpty(), "");
            // far out, where nobody looks
            double r = home.radius() * 1.6 + 60; big = hull(l, new Vec3(home.x + Math.cos(0.4) * r, 63, home.z + Math.sin(0.4) * r), 30, 11, 6, 760, Blocks.OAK_PLANKS.defaultBlockState(), ann, "Perseverance"); });
        step(20, "cargo", () -> { load(big); for (int z : new int[]{-7, 8}) { BlockState s = Reg.LARGE_SAIL.get().defaultBlockState().setValue(SailBlock.FACING, Direction.SOUTH); BlockPos p = on(big, 0, 1, z); if (l.setBlock(p, s, 3)) Reg.LARGE_SAIL.get().setPlacedBy(l, p, s, null, ItemStack.EMPTY); }
            Vessel v = v(big); ShipDurability.damage(l, on(big, 3, 0, 5), 20, ShipDurability.Cause.IMPACT); ShipDurability.damage(l, on(big, 3, 0, 6), 21, ShipDurability.Cause.PLAYER); Fittings.fit(l, v, new ItemStack(Reg.NETHERITE_HULL.get())); Upgrades.set(l, v, Upgrades.Kind.SPEED, 40); Upgrades.set(l, v, Upgrades.Kind.HULL, 700);
            Mob cow = EntityType.COW.create(l); cow.moveTo(Crew.world(l, on(big, 0, 2, 0))); cow.setPersistenceRequired(); /* she waits on an island of her own for a while, where the pack has beasts of prey */ cow.setInvulnerable(true); l.addFreshEntity(cow); MOB.add(cow.getUUID()); note(modded + " block entities of other mods aboard"); });
        step(60, "refusals", () -> { Vessel v = v(big); check("a ship of this size is big", Ships.profile(sub(big)).blocks >= 760, Ships.profile(sub(big)).blocks + " blocks"); refused("a ship in a fight cannot be stored", ann, bench, big, false, "fighting"); });
        // ship time runs five times as fast here: thirty seconds are 600 ticks
        step(620, "aboard", () -> { refused("nor by somebody else", ben, second, big, false, "unknown"); ShipSpots.put(ben, sub(big), new Vec3(on(big, 0, 1, 1).getX() + .5, on(big, 0, 1, 1).getY(), on(big, 0, 1, 1).getZ() + .5)); });
        step(5, "people", () -> { refused("nor with people aboard", ann, bench, big, false, "people_aboard"); srv.getPlayerList().remove(ben); });
        step(5, "ledger", () -> {
            var rows = PortNet.rows(ann, bench); var r = rows.isEmpty() ? null : rows.get(0); check("the bench lists her with size, picture and distance", rows.size() == 1 && r.blocks() >= 760 && r.distance() > 0 && !r.stored() && r.plated() && r.w() * r.h() > 100 && r.noStore().isEmpty() && r.condition() > 90, r == null ? "" : r.name().getString() + ", " + r.blocks() + " blocks, picture " + r.w() + "x" + r.h() + ", hull " + r.condition() + "%, " + r.distance() + " away, " + r.noStore().map(PortTest::word).orElse("can be stored"));
            was = print(big, true); check("a picture hangs aboard", hung(big) == 1, hung(big) + ""); long t = System.nanoTime(); order("the owner stores her", ann, bench, big, false); refused("a second order for her is turned away", ann, second, big, true, "too_far"); note("asked in " + (System.nanoTime() - t) / 1000 + " us"); });
        when(2400, idle(), "stored", () -> {});
        step(5, "gone", () -> {
            check("she is out of the world and in the file", Port.stored(big) && v(big) == null && copies(big) == 0 && Files.exists(file(big)), "copies " + copies(big) + ", file " + size(file(big)) + " bytes"); check("nothing that belongs to her is forgotten", Port.known(srv, big), "");
            Entity cow = l.getEntity(MOB.get(0)); check("the cow stands by the bench", cow != null && cow.isAlive() && cow.position().distanceTo(bench.getCenter()) < 8, cow == null ? "gone" : cow.position() + ""); var r = PortNet.rows(ann, bench).get(0); check("the bench says so", r.stored() && r.blocks() >= 760 && r.w() > 0 && r.noSummon().isEmpty(), r.noSummon().map(PortTest::word).orElse(""));
            ben = ShipTest.mock(srv, "Ben"); });
        step(10, "ashore", () -> { check("who had logged out aboard comes back at the bench", ben.position().distanceTo(bench.getCenter()) < 8, ben.position() + ""); stand(ben, l, second);
            // a crowded bay: hulks at anchor right where the nearest berths would be
            for (int i = 0; i < 4; i++) { double r = home.radius() + 40 + i * 22, d = 0.4 + (i % 2 == 0 ? 0.08 : -0.1); hull(l, new Vec3(home.x + Math.cos(d) * r, 63, home.z + Math.sin(d) * r), 7, 5, 0, 20, Blocks.SPRUCE_PLANKS.defaultBlockState(), ShipTest.mock(srv, "Hulk" + i), "Hulk " + i); } });
        step(80, "summon", () -> { order("she is called back", ann, bench, big, true); p1 = null; });
        when(4000, () -> !Port.busy(big), "launched", () -> { check("she is at sea once", v(big) != null && copies(big) == 1 && !Port.stored(big) && !Files.exists(file(big)), "copies " + copies(big)); if (v(big) != null) { p1 = v(big).at; Map<String, String> now = print(big, true); check("every block and every item is where it was", now.equals(was), differ(was, now)); } });
        step(200, "lies", () -> { berth("the big ship", big, bench); Vessel v = v(big); if (v == null) return; check("she kept name, owner, damage and hull", v.name.equals("Perseverance") && ann.getUUID().equals(v.owner) && v.worn(on(big, 3, 0, 6)) == 21 && Fittings.armoured(v), v.name + ", worn " + v.worn(on(big, 3, 0, 6))); check("and her upgrade papers", Upgrades.count(v, Upgrades.Kind.SPEED) == 40 && Upgrades.count(v, Upgrades.Kind.HULL) == 700, ""); check("she rides to her anchor and does not drift", v.holding && v.at.distanceTo(p1) < 8, "moved " + f(v.at.distanceTo(p1)));
            check("the picture still hangs", hung(big) == 1, hung(big) + ""); check("sails are furled, the gun is loaded", v.sails.size() == 2 && l.getBlockEntity(v.sails.get(0)) instanceof SailBlockEntity s && !s.isOpen() && l.getBlockEntity(on(big, 1, 1, -3)) instanceof WeaponBlockEntity g && !g.loaded.isEmpty(), v.sails.size() + " sails"); });

        // ---- a ship at sea far away
        step(1, "far", () -> { Entity cow = l.getEntity(MOB.get(0)); Vec3 far = new Vec3(home.x + 2600, 63, home.z + 900); for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) l.getChunk(((int) far.x >> 4) + x, ((int) far.z >> 4) + z); if (cow != null) Crew.transfer(l, cow, v(big)); was = print(big, true); note("the cow is at " + (cow == null ? null : cow.position()) + ", aboard " + (cow != null && Ships.under(cow) == sub(big))); });
        step(5, "sent", () -> { Entity cow = l.getEntity(MOB.get(0)); Vec3 in = cow == null ? null : Ships.toLocal(sub(big).logicalPose(), cow.position()); Shipyard.afloat(l, v(big), new Vec3(home.x + 2600, 63, home.z + 900)); if (cow != null) { Vec3 w = Ships.toWorld(sub(big).logicalPose(), in); cow.teleportTo(w.x, w.y + .1, w.z); } v(big).anchorDown = v(big).holding = false; });
        when(3000, () -> sub(big) == null, "out of sight", () -> { note("the cow there: " + l.getEntity(MOB.get(0))); check("far from everybody she is not loaded", v(big) != null && sub(big) == null, "at " + (v(big) == null ? null : v(big).at)); order("she is called from there", ann, bench, big, true); });
        when(6000, () -> !Port.busy(big), "came", () -> { check("she came, and only once", sub(big) != null && copies(big) == 1 && v(big).at.distanceTo(bench.getCenter()) < 420, "at " + (v(big) == null ? null : v(big).at)); check("with all her cargo", print(big, true).equals(was), differ(was, print(big, true))); Entity cow = l.getEntity(MOB.get(0)); check("and the cow aboard", cow != null && Ships.under(cow) == sub(big), cow == null ? "gone" : cow.position() + ""); });
        step(200, "came to rest", () -> berth("the ship from afar", big, bench));

        // ---- two benches at once, orders that cannot work, a disk that will not write
        step(1, "two", () -> { double r = home.radius() * 1.6 + 120; sloop = hull(l, new Vec3(home.x + Math.cos(0.9) * r, 63, home.z + Math.sin(0.9) * r), 14, 7, 3, 180, Blocks.OAK_PLANKS.defaultBlockState(), ann, "Wren"); raft = hull(l, new Vec3(home.x + Math.cos(0.2) * r, 63, home.z + Math.sin(0.2) * r), 5, 3, 0, 15, Blocks.OAK_PLANKS.defaultBlockState(), ben, "Cork"); });
        step(60, "store two", () -> { order("one stores a sloop", ann, bench, sloop, false); order("another a raft", ben, second, raft, false); });
        when(2400, idle(), "call two", () -> {});
        step(70, "both", () -> { check("both are stored", Port.stored(sloop) && Port.stored(raft), ""); order("both call at once", ann, bench, sloop, true); order("and the other", ben, second, raft, true); refused("one order for a ship at a time", ben, second, sloop, true, "one_at_a_time"); });
        when(4000, idle(), "both came", () -> check("both came, once each", copies(sloop) == 1 && copies(raft) == 1, copies(sloop) + " and " + copies(raft)));
        step(150, "apart", () -> { berth("the sloop", sloop, bench); berth("the raft", raft, second); });
        step(1, "blocked disk", () -> { try { Files.createDirectories(file(raft).resolveSibling(raft + ".part").resolve("in the way")); } catch (IOException e) { check("blocked", false, e + ""); } was = print(raft, true); order("a store that cannot be written", ben, second, raft, false); });
        when(200, idle(), "kept", () -> { check("she stays at sea when the file cannot be written", v(raft) != null && copies(raft) == 1 && !Port.stored(raft) && !Files.exists(file(raft)) && print(raft, true).equals(was), differ(was, print(raft, true))); try { Files.deleteIfExists(file(raft).resolveSibling(raft + ".part").resolve("in the way")); Files.deleteIfExists(file(raft).resolveSibling(raft + ".part")); } catch (IOException e) { note(e + ""); } });
        step(80, "inland", () -> { EOConfig.PORT_REACH.set(50); BlockPos in = beach(a, home, 2.5); in = new BlockPos((in.getX() - home.x) / 5 + home.x, 0, (in.getZ() - home.z) / 5 + home.z); l.getChunk(in); in = in.atY(l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, in.getX(), in.getZ())); below = in; desk(l, in); stand(ann, l, in); p1 = v(sloop).at; order("a bench far from the sea", ann, in, sloop, true); });
        when(4000, idle(), "none", () -> { check("finds no berth and leaves her where she is", v(sloop) != null && copies(sloop) == 1 && v(sloop).at.distanceTo(p1) < 6, "moved " + f(v(sloop).at.distanceTo(p1))); EOConfig.PORT_REACH.set(400); });

        // ---- the lava sea
        step(1, "stone", () -> { hell = srv.getLevel(Level.NETHER); double r = home.radius() + 75; stone = hull(l, new Vec3(home.x + Math.cos(0.75) * r, 63, home.z + Math.sin(0.75) * r), 9, 7, 3, 60, Blocks.BRICKS.defaultBlockState(), ben, "Ember"); });
        step(40, "nether", () -> { set(l, stone, 1, 1, 1, Blocks.CHEST.defaultBlockState()); ((Container) l.getBlockEntity(on(stone, 1, 1, 1))).setItem(2, new ItemStack(Items.GOLD_BLOCK, 9)); ItemFrame fr = new ItemFrame(l, on(stone, 2, 1, 1), Direction.UP); fr.setItem(new ItemStack(Items.COMPASS), false); l.addFreshEntity(fr); l.setBlock(on(stone, 0, 0, 1), Blocks.BRICKS.defaultBlockState(), 3);
            ShipDurability.damage(l, on(stone, 1, 0, 2), 11, ShipDurability.Cause.PLAYER); ben.setNoGravity(true); ben.teleportTo(hell, 8, 100, 8, 0, 0); hell.getChunkSource().move(ben); });
        step(620, "lava bench", () -> { BlockPos at = null; for (int x = -80; x < 96 && at == null; x += 4) for (int z = -80; z < 96 && at == null; z += 4) if (hell.getBlockState(new BlockPos(x, 31, z)).is(Blocks.LAVA) && hell.getBlockState(new BlockPos(x, 33, z)).isAir()) at = new BlockPos(x, 33, z); check("there is lava", at != null, at + ""); if (at == null) { below = null; return; } below = at; desk(hell, at); stand(ben, hell, at); });
        step(60, "burns", () -> { if (below == null) return; was = print(stone, false); refused("a wooden hull is not let onto the lava", ben, below, raft, true, "burns"); order("a hull of brick is", ben, below, stone, true); });
        when(8000, idle(), "on lava", () -> { if (below == null) return; boolean there = v(stone) != null && Fleet.where(srv, stone) == hell; check("she crossed over, once, or stays stored when the lava has no room", copies(stone) == (there ? 1 : 0) && (there || Port.stored(stone)), there ? "at " + v(stone).at : "stored: no berth"); if (!there) return;
            check("with every block, item and scratch", print(stone, false).equals(was) && v(stone).worn(on(stone, 1, 0, 2)) == 11, differ(was, print(stone, false)) + " worn " + v(stone).worn(on(stone, 1, 0, 2))); });
        step(150, "home again", () -> { if (below == null) return; if (v(stone) != null) { berth("the ship on lava", stone, below); check("her frame came along", hung(stone) == 1, hung(stone) + ""); } ben.setNoGravity(false); stand(ben, l, second); });
        step(80, "back", () -> order("and is called home", ben, second, stone, true));
        when(6000, idle(), "is back", () -> { check("she is back in the water", v(stone) != null && Fleet.where(srv, stone) == l && copies(stone) == 1, ""); if (v(stone) != null) { check("whole", print(stone, false).equals(was) && hung(stone) == 1, differ(was, print(stone, false)) + " hung " + hung(stone)); } });

        // ---- what the second start will look at: one ship stored, one at sea whose file never went, as if the power had failed
        step(80, "last", () -> { stand(ann, l, bench); was = print(big, true); order("the big ship is stored for the night", ann, bench, big, false); });
        when(200, idle(), "keep", () -> {});
        step(80, "night", () -> order("the sloop too", ann, bench, sloop, false));
        when(200, idle(), "copy", () -> { try { Files.copy(file(sloop), file(sloop).resolveSibling("kept")); } catch (IOException e) { check("copy", false, e + ""); } });
        step(80, "out", () -> order("and called again", ann, bench, sloop, true));
        when(4000, idle(), "power", () -> { check("she is at sea", v(sloop) != null && !Files.exists(file(sloop)), ""); try { Files.move(file(sloop).resolveSibling("kept"), file(sloop)); CompoundTag t = new CompoundTag(), q = new CompoundTag(); was.forEach(q::putString); t.put("was", q); t.putUUID("big", big); t.putUUID("sloop", sloop); t.putUUID("raft", raft); t.putLong("bench", bench.asLong()); t.putDouble("x", v(sloop).at.x); t.putDouble("z", v(sloop).at.z); NbtIo.writeCompressed(t, memo()); } catch (IOException e) { check("memo", false, e + ""); } });
        step(5, "end", () -> {});
    }
    private static long size(Path p) { try { return Files.size(p); } catch (IOException e) { return -1; } }

    // ---------------------------------------------------------------- the second start

    private static void again() throws IOException {
        CompoundTag t = NbtIo.readCompressed(memo(), NbtAccounter.unlimitedHeap()); big = t.getUUID("big"); sloop = t.getUUID("sloop"); raft = t.getUUID("raft"); bench = BlockPos.of(t.getLong("bench")); was = new TreeMap<>(); CompoundTag q = t.getCompound("was"); for (String k : q.getAllKeys()) was.put(k, q.getString(k)); EOConfig.WIND_SHIFT.set(0.0);
        check("both files count: the big ship and the sloop are stored", Port.stored(big) && Port.stored(sloop) && !Port.stored(raft), ""); check("the copy of the sloop at sea is off the record", v(sloop) == null && v(raft) != null, "");
        ann = ShipTest.mock(srv, "Ann"); ann.setNoGravity(true); ann.teleportTo(l, t.getDouble("x"), 80, t.getDouble("z"), 0, 0); l.getChunkSource().move(ann);
        step(400, "looked", () -> { check("and gone from the sea where she lay", copies(sloop) == 0, copies(sloop) + " copies"); ann.setNoGravity(false); stand(ann, l, bench); });
        step(100, "sloop", () -> order("the sloop is called", ann, bench, sloop, true));
        when(4000, idle(), "sloop came", () -> check("and comes, once", copies(sloop) == 1 && v(sloop) != null, copies(sloop) + ""));
        step(80, "big", () -> order("the big ship is called after the restart", ann, bench, big, true));
        when(4000, idle(), "big came", () -> { check("she comes, once", copies(big) == 1 && v(big) != null, copies(big) + ""); check("with everything she had the day before", print(big, true).equals(was) && hung(big) >= 0, differ(was, print(big, true))); });
        step(150, "berths", () -> { berth("the big ship", big, bench); berth("the sloop", sloop, bench); check("the picture still hangs", hung(big) == 1, hung(big) + ""); });
        step(5, "end", () -> {});
    }
}
