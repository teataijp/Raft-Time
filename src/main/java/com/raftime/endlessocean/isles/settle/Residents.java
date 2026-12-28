package com.raftime.endlessocean.isles.settle;

import com.google.common.collect.ImmutableSet;
import com.raftime.endlessocean.*;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.design2.Settlement;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.registries.*;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * The people of the settlements the designs name with "resident" anchors: ordinary villagers with a bed, a work place and wares of their own. Each moves in once in the
 * life of a world. Who has done so is kept with the save, so neither a reload nor a death brings anybody twice.
 */
public final class Residents extends SavedData {
    private static final DeferredRegister<PoiType> POI = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, EndlessOcean.ID); private static final DeferredRegister<VillagerProfession> JOBS = DeferredRegister.create(Registries.VILLAGER_PROFESSION, EndlessOcean.ID);
    private static final ResourceKey<PoiType> BENCH = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "shipwright"));
    /** The one trade the game does not know: works at a Port Bench. */
    public static final DeferredHolder<VillagerProfession, VillagerProfession> SHIPWRIGHT = JOBS.register("shipwright", () -> new VillagerProfession("shipwright", h -> h.is(BENCH), h -> h.is(BENCH), ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_FLETCHER));
    static { POI.register("shipwright", () -> new PoiType(Set.copyOf(Reg.PORT_BENCH.get().getStateDefinition().getPossibleStates()), 1, 1)); }
    public static void register(IEventBus bus) { POI.register(bus); JOBS.register(bus); }

    private static final int EVERY = 20, LOOK = 60, NEAR = 120; public static final String TAG = "endlessocean.resident";
    private final Set<String> in = new HashSet<>();
    public static Residents of(ServerLevel l) { return l.getDataStorage().computeIfAbsent(new Factory<>(Residents::new, Residents::load, null), "endlessocean_residents"); }
    private static Residents load(CompoundTag t, HolderLookup.Provider p) { Residents r = new Residents(); for (Tag s : t.getList("in", Tag.TAG_STRING)) r.in.add(s.getAsString()); return r; }
    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider p) { ListTag l = new ListTag(); for (String s : in) l.add(StringTag.valueOf(s)); t.put("in", l); return t; }
    public int count() { return in.size(); }

    /** Somebody who belongs to a bed: stays the same however often the island is loaded. */
    public static UUID id(Isle i, BlockPos bed) { return UUID.nameUUIDFromBytes((EndlessOcean.ID + " " + key(i, bed)).getBytes(StandardCharsets.UTF_8)); }
    private static String key(Isle i, BlockPos bed) { return i.id() + " " + bed.getX() + " " + bed.getY() + " " + bed.getZ(); }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || l.players().isEmpty()) return; long t = l.getGameTime();
        for (ServerPlayer p : l.players()) if ((t + p.getId()) % EVERY == 0) arrive(l, p.blockPosition());
    }
    /** Moves in everybody near a place whose home and work place are loaded. Never makes an island be drawn or a chunk be loaded. */
    public static void arrive(ServerLevel l, BlockPos at) {
        Residents r = null; for (Isle i : Isles.near(l, at, 600)) { // most islands have no people and are passed over at once
            if (!i.drawn() || Math.max(Math.abs(i.x - at.getX()), Math.abs(i.z - at.getZ())) > i.size() / 2 + NEAR) continue; List<Isle.Place> all = i.placesNow(); if (all == null) continue;
            for (Isle.Place q : all) if (q.kind().equals(Settlement.RESIDENT) && Math.hypot(q.pos().getX() - at.getX(), q.pos().getZ() - at.getZ()) < NEAR) {
                if (r == null) r = of(l); String k = key(i, q.pos()); if (r.in.contains(k)) { if (l.getEntity(id(i, q.pos())) instanceof Villager v && v.isAlive()) { com.raftime.endlessocean.echo.People.settle(l, i.id(), all, q, v); keep(l, v, q); } continue; } BlockPos bell = null; /* the nearest one: an island may have several villages */ for (Isle.Place b : all) if (b.kind().equals(Settlement.BELL) && (bell == null || b.pos().distSqr(q.pos()) < bell.distSqr(q.pos()))) bell = b.pos();
                if (moveIn(l, i, all, q, bell)) { r.in.add(k); r.setDirty(); } }
        }
    }
    private static boolean ready(ServerLevel l, BlockPos p) { return l.isPositionEntityTicking(p) && l.areEntitiesLoaded(ChunkPos.asLong(p)); }
    /** True when this place needs no more looking after. */
    private static boolean moveIn(ServerLevel l, Isle i, List<Isle.Place> all, Isle.Place q, BlockPos bell) {
        String[] w = q.arg().split("\\|"); BlockPos bed = q.pos(), job = job(q); if (!ready(l, bed) || !ready(l, job)) return false;
        UUID id = id(i, bed); if (l.getEntity(id) != null) return true; BlockState b = l.getBlockState(bed); if (!(b.getBlock() instanceof BedBlock)) return true; // somebody took the house apart before anyone came
        ResourceLocation name = w[0].equals("shipwright") ? SHIPWRIGHT.getId() : ResourceLocation.withDefaultNamespace(w[0]); VillagerProfession prof = BuiltInRegistries.VILLAGER_PROFESSION.get(name);
        Vec3 at = BedBlock.findStandUpPosition(EntityType.VILLAGER, l, bed, b.getValue(BedBlock.FACING), 0).orElse(Vec3.atBottomCenterOf(bed.above())); Villager v = EntityType.VILLAGER.create(l); if (v == null) return false;
        v.setUUID(id); v.moveTo(at.x, at.y, at.z, l.random.nextFloat() * 360, 0); v.setVillagerData(new VillagerData(VillagerType.byBiome(l.getBiome(bed)), prof, 5).setType(BuiltInRegistries.VILLAGER_TYPE.get(ResourceLocation.withDefaultNamespace(look(w[2]))))); // masters of a small trade: the game adds no wares of its own to them
        v.refreshBrain(l); /* the brain was made for somebody without a trade and would forget the work place at once */ v.setVillagerXp(250); v.setOffers(Wares.of(w[1], w[2])); v.setCustomName(Component.translatable("resident.endlessocean." + w[1])); v.setPersistenceRequired(); v.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE).setBaseValue(64); /* how far they can see a way ahead: lanes wind more than village streets */ v.addTag(TAG); com.raftime.endlessocean.echo.People.settle(l, i.id(), all, q, v);
        PoiManager poi = l.getPoiManager(); GlobalPos home = claim(l, poi, bed), work = claim(l, poi, job), meet = bell != null && ready(l, bell) ? claim(l, poi, bell) : null;
        if (home != null) v.getBrain().setMemory(MemoryModuleType.HOME, home); if (work != null) v.getBrain().setMemory(MemoryModuleType.JOB_SITE, work); if (meet != null) v.getBrain().setMemory(MemoryModuleType.MEETING_POINT, meet);
        if (l.addFreshEntity(v) && !v.isRemoved()) return true;
        // a mod of the pack now and then puts a creature of its own in the place of one that is about to come: that one goes, and ours tries again later
        for (Villager o : l.getEntitiesOfClass(Villager.class, v.getBoundingBox().inflate(.5), x -> x != v && x.tickCount == 0 && x.getType() != EntityType.VILLAGER)) o.discard();
        for (GlobalPos g : new GlobalPos[]{home, work, meet}) if (g != null) poi.release(g.pos()); return l.getEntity(id) != null;
    }
    /** Looks after somebody who lives here: gives back a bed or a work place the game let go of, and brings home whoever has been in the water or in a hole for half a minute. */
    private static void keep(ServerLevel l, Villager v, Isle.Place q) {
        if (v.isBaby() || v.isTrading()) return; BlockPos bed = q.pos(), job = job(q); if (!ready(l, bed) || !ready(l, job)) return; var b = v.getBrain(); PoiManager poi = l.getPoiManager();
        if (!b.hasMemoryValue(MemoryModuleType.HOME)) { GlobalPos g = claim(l, poi, bed); if (g != null && l.getBlockState(bed).getBlock() instanceof BedBlock) b.setMemory(MemoryModuleType.HOME, g); }
        if (!b.hasMemoryValue(MemoryModuleType.JOB_SITE)) { var h = PoiTypes.forState(l.getBlockState(job)); if (h.isPresent() && v.getVillagerData().getProfession().heldJobSite().test(h.get())) { GlobalPos g = claim(l, poi, job); if (g != null) { b.eraseMemory(MemoryModuleType.POTENTIAL_JOB_SITE); b.setMemory(MemoryModuleType.JOB_SITE, g); } } }
        CompoundTag t = v.getPersistentData(); long now = l.getGameTime();
        if (Math.abs(now - t.getLong("eoSeen")) < LOOK - 5) { if (v.isInWater() && t.getInt("eoLost") > 0 && now - t.getLong("eoPush") > EVERY - 5) { t.putLong("eoPush", now); hop(v, q, v.blockPosition(), t.contains("eoVia") ? BlockPos.of(t.getLong("eoVia")) : null, t.getInt("eoPart") == 2, .5, false); } return; } /* a swimmer is helped every second */
        t.putLong("eoSeen", now); com.raftime.endlessocean.echo.People.live(l, v); /* two players near by, or a test, are no reason to lose patience twice as fast */ BlockPos at = v.blockPosition(); boolean night = b.isActive(net.minecraft.world.entity.schedule.Activity.REST), work = b.isActive(net.minecraft.world.entity.schedule.Activity.WORK), still = at.closerThan(BlockPos.of(t.getLong("eoAt")), 3); // somebody at work walks about, tends a field or fetches things
        var range = v.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE); if (range != null && range.getBaseValue() < 128) range.setBaseValue(128); v.getNavigation().setMaxVisitedNodesMultiplier(3); /* the game looks no farther than this for a way. When the stairs lie farther round than that, it sends them to the foot of the wall their bed is behind, again and again */
        if (!v.isInWater()) { v.setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, 80); v.setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER_BORDER, 12); } else { v.setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, 0); v.setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER_BORDER, 0); } // no swimming to save a corner; out of the water by any way there is
        // whoever has not been to the place of this part of the day yet is on the way, however near it is: a bench three blocks off can lie behind a wall or up a step with a branch over it
        int part = night ? 2 : work ? 1 : 0; if (t.getInt("eoPart") != part) { t.putInt("eoPart", part); t.putBoolean("eoThere", false); t.remove("eoVia"); t.remove("eoBend"); } if (part > 0 && (v.isSleeping() || at.closerThan(end(q, night), 2) || at.closerThan(night ? bed : job, 1.8))) t.putBoolean("eoThere", true); boolean there = t.getBoolean("eoThere");
        // the flat the tide runs over is no place to stroll on: they are called up from it before it floods
        boolean low = part == 0 && at.getY() <= l.getSeaLevel() + 1 && bed.getY() > at.getY() + 1, wet = v.isInWater();
        boolean lost = wet || still && !v.isSleeping() && (night && !at.closerThan(bed, 2) || work && (!there || !at.closerThan(job, 12))) || !at.closerThan(bed, 150); int n = lost ? t.getInt("eoLost") + 1 : 0;
        if (!still) t.putLong("eoAt", at.asLong()); BlockPos via = t.contains("eoVia") ? BlockPos.of(t.getLong("eoVia")) : null; if (via != null && (at.closerThan(via, 3) || part == 0 && !wet && !low)) { t.remove("eoVia"); via = null; }
        // the next bend may lie up on a terrace, with them pacing about below it: that is seen at once, not only when they stand still
        if (part > 0 && !there && !wet && via == null && !v.isSleeping() && v.onGround()) { BlockPos to = next(v, q, at, night); if (to != null && !reach(v, to)) { via = around(v, q, at, night, true); t.remove("eoBend"); if (via != null) t.putLong("eoVia", via.asLong()); else if (at.closerThan(night ? bed : job, 8)) v.addTag(CLIMBS); /* a room drawn before 2.1 whose only way leads over the counter */ } }
        if ((low || wet) && via == null) { via = around(v, q, at, night, false); if (via != null) t.putLong("eoVia", via.asLong()); }
        if ((wet || low || night || work && (!there || !at.closerThan(job, 6))) && !v.isSleeping()) lead(v, via != null ? via : next(v, q, at, night), wet || low ? .8f : .5f);
        if (n > 0 && n % 4 == 0 && l.getBlockState(at).getBlock() instanceof net.minecraft.world.level.block.DoorBlock d && d.type().canOpenByHand()) { BlockState s = l.getBlockState(at); d.setOpen(v, l, s, at, !d.isOpen(s)); } // caught between a door and its frame
        boolean shut = false; if (n > 0 && n % (wet ? 3 : 6) == 0) { t.remove("eoBend"); via = around(v, q, at, night, !wet); if (via != null) { t.putLong("eoVia", via.asLong()); lead(v, via, wet ? .8f : .5f); } else { t.remove("eoVia"); shut = !climb(l, v, q, at, night); } } // fell off a terrace, or shut in by a fence
        if (n > 0 && (wet || n % 3 == 0 && (via == null || n % 6 == 3))) hop(v, q, at, via, night, shut ? .56 : wet ? .5 : .42, n > 8); // over a kerb, off a railing, up a bank
        if (n >= (v.isInWater() ? 10 : 20) && !watched(l, at) && !watched(l, bed)) { n = 0; home(l, v, q, at, v.isInWater() ? "in the water" : !at.closerThan(bed, 150) ? "far away" : night ? "not in bed" : "not at work"); }
        t.putInt("eoLost", n);
    }
    private static void home(ServerLevel l, Villager v, Isle.Place q, BlockPos at, String why) {
        BlockPos bed = q.pos(); BlockState s = l.getBlockState(bed); if (!(s.getBlock() instanceof BedBlock)) return; String[] a = q.arg().split("\\|");
        BedBlock.findStandUpPosition(EntityType.VILLAGER, l, bed, s.getValue(BedBlock.FACING), 0).ifPresent(p -> { v.stopRiding(); v.getNavigation().stop(); v.getPersistentData().remove("eoVia"); v.getPersistentData().remove("eoBend"); if (BROUGHT.size() < 500) BROUGHT.add(a[2] + " " + a[1] + " " + why + " at " + at.toShortString() + " standing in " + name(l, at) + " on " + name(l, at.below()) + " bed " + bed.toShortString() + " work " + job(q).toShortString() + " time " + l.getDayTime() % 24000 + ahead(v, q, at, why)); v.teleportTo(p.x, p.y, p.z); });
    }
    /** One small jump along the way they mean to go: whoever is caught on an edge comes free of it, and to people looking on it is only a hop. wild = a little to the side, when straight on did not help. */
    private static void hop(Villager v, Isle.Place q, BlockPos at, BlockPos via, boolean night, double up, boolean wild) {
        if (!v.onGround() && !v.isInWater()) return; BlockPos goal = via != null ? via : next(v, q, at, night); if (goal == null) goal = night ? q.pos() : job(q); Vec3 to = null; var w = v.getNavigation().createPath(goal, 1); // the way can begin in the opposite direction: round a post, up the bank behind
        if (w != null) for (int i = 0; i < w.getNodeCount() && to == null; i++) { Vec3 c = Vec3.atBottomCenterOf(w.getNodePos(i)); if (c.subtract(v.position()).horizontalDistance() > .75) to = c; } if (to == null) to = Vec3.atBottomCenterOf(goal);
        Vec3 d = to.subtract(v.position()).multiply(1, 0, 1); if (d.lengthSqr() < .1) return; if (cramped(v, at)) { Vec3 free = null; for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { BlockPos b = at.offset(x, 0, z); if (x == 0 && z == 0 || !open(v, b) || !open(v, b.above()) || open(v, b.below()) || cramped(v, b)) continue; Vec3 c = Vec3.atBottomCenterOf(b); if (free == null || c.distanceToSqr(to) < free.distanceToSqr(to)) free = c; } if (free != null) { d = free.subtract(v.position()).multiply(1, 0, 1); up = 0; } } // under a branch nobody can jump: out from under it first
        // two at one door: the game opens and shuts it between them. Whoever stands before it gets it turned
        BlockPos front = at.relative(Direction.getNearest(d.x, 0, d.z)); for (BlockPos b : new BlockPos[]{at, front}) { BlockState s = v.level().getBlockState(b); if (s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock door && door.type().canOpenByHand()) { if (b != at || wild) door.setOpen(v, v.level(), s, b, !door.isOpen(s)); up = 0; break; } }
        d = d.normalize().yRot(wild ? (v.getRandom().nextFloat() - .5f) * 1.6f : 0).scale(v.isInWater() ? .32 : .24); v.setDeltaMovement(d.x, up, d.z); v.hasImpulse = true;
    }
    /** Out of a corner no way leads from: over the fence or the ledge beside them, two or three blocks, to where their way can be walked again. */
    private static boolean climb(ServerLevel l, Villager v, Isle.Place q, BlockPos at, boolean night) {
        Vec3 was = v.position(); List<BlockPos> c = new ArrayList<>(); for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -2; y <= 2; y++) { BlockPos b = at.offset(x, y, z); if (Math.abs(x) + Math.abs(z) > 1 && open(v, b) && open(v, b.above()) && l.getFluidState(b).isEmpty() && l.getBlockState(b.below()).isFaceSturdy(l, b.below(), Direction.UP) && !furniture(l.getBlockState(b.below()))) c.add(b); }
        c.sort(Comparator.comparingDouble(b -> b.distSqr(at))); BlockPos end = end(q, night); int tries = 0; for (BlockPos b : c) { if (tries++ > 14) break; v.setPos(Vec3.atBottomCenterOf(b)); v.setOnGround(true); if (reach(v, end)) { v.getNavigation().stop(); v.hasImpulse = true; return true; } } v.setPos(was); return false;
    }
    private static boolean open(Villager v, BlockPos p) { return v.level().getBlockState(p).getCollisionShape(v.level(), p).isEmpty(); }
    private static boolean cramped(Villager v, BlockPos at) { return !open(v, at.above(2)); }
    private static boolean reach(Villager v, BlockPos p) { var w = v.getNavigation().createPath(p, 1); return w != null && w.canReach(); }
    /** Furniture and goods. The game takes the top of a table for floor and plans ways over it, even where a carpet and a low ceiling leave no room for a head. */
    public static final String CLIMBS = "endlessocean.climbs"; private static final Map<net.minecraft.world.level.block.Block, Boolean> GOODS = new java.util.concurrent.ConcurrentHashMap<>(); private static final String[] NAMES = {"barrel", "chest", "composter", "cauldron", "furnace", "smoker", "_table", "lectern", "stonecutter", "grindstone", "loom", "anvil", "hay_block", "bookshelf", "brewing_stand", "bee_nest", "beehive", "decorated_pot"};
    public static boolean furniture(BlockState s) { if (s.getBlock() instanceof net.minecraft.world.level.block.StairBlock) return s.getValue(net.minecraft.world.level.block.StairBlock.HALF) == net.minecraft.world.level.block.state.properties.Half.TOP; return GOODS.computeIfAbsent(s.getBlock(), b -> { String n = BuiltInRegistries.BLOCK.getKey(b).getPath(); for (String k : NAMES) if (n.contains(k)) return true; return false; }); }
    private static String l(Villager v, BlockPos p) { return name((ServerLevel) v.level(), p); }
    public static String ahead(Villager v, Isle.Place q, BlockPos at, String why) { CompoundTag t = v.getPersistentData(); boolean had = t.contains("eoBend"); int was = t.getInt("eoBend"); BlockPos to = next(v, q, at, t.getInt("eoPart") == 2); if (had) t.putInt("eoBend", was); else t.remove("eoBend"); /* only looking */ if (to == null) return " at the end of the way"; var p = v.getNavigation().createPath(to, 1); return " next bend " + to.toShortString() + (p == null ? " no path" : p.canReach() ? " path" : " path only to " + p.getEndNode().asBlockPos().toShortString()) + " at " + v.position() + " beside " + l(v, at.north()) + " " + l(v, at.east()) + " " + l(v, at.south()) + " " + l(v, at.west()) + " " + v.getBlockStateOn(); }
    /** Nobody is to see it happen. */
    private static boolean watched(ServerLevel l, BlockPos p) { for (ServerPlayer q : l.players()) if (!q.isSpectator() && q.blockPosition().closerThan(p, 64)) return true; return false; }
    private static String name(ServerLevel l, BlockPos p) { return BuiltInRegistries.BLOCK.getKey(l.getBlockState(p).getBlock()).getPath(); }
    /** Who had to be brought home and from where, for the test. Bounded. */
    public static final List<String> BROUGHT = new ArrayList<>();
    private static BlockPos job(Isle.Place q) { String[] d = q.arg().split("\\|")[3].split(","); return q.pos().offset(Integer.parseInt(d[0]), Integer.parseInt(d[1]), Integer.parseInt(d[2])); }
    /** Shows somebody on the way home or to work the next bend of their own way. The last steps the game finds by itself. */
    private static void lead(Villager v, BlockPos to, float speed) { if (to != null) { v.getBrain().eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE); v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new net.minecraft.world.entity.ai.memory.WalkTarget(to, speed, 1)); } }
    /** A bend of somebody's own way that can be walked to from here: the end of it if they are bound there, else the nearest. The nearest of all may lie up on a terrace they fell from. Null when there is none. */
    private static BlockPos around(Villager v, Isle.Place q, BlockPos at, boolean home, boolean bound) {
        String[] a = q.arg().split("\\|"); if (a.length < 6 || a[5].isEmpty()) return null; List<BlockPos> p = new ArrayList<>(); for (String w : a[5].split(";")) { String[] d = w.split(","); BlockPos b = q.pos().offset(Integer.parseInt(d[0]), Integer.parseInt(d[1]), Integer.parseInt(d[2])); if (!b.closerThan(at, bound ? 2 : 3) && b.closerThan(at, 60)) p.add(b); }
        BlockPos end = end(q, home); p.sort(Comparator.comparingDouble(b -> bound && b.equals(end) ? -1 : b.distSqr(at))); for (int i = 0; i < Math.min(8, p.size()); i++) if (reach(v, p.get(i))) return p.get(i); return null;
    }
    /** Where somebody's way ends: beside the bed, or at the work place. */
    private static BlockPos end(Isle.Place q, boolean home) { String[] a = q.arg().split("\\|"); if (a.length < 6 || a[5].isEmpty()) return home ? q.pos() : job(q); String[] w = a[5].split(";"), d = w[home ? 0 : w.length - 1].split(","); return q.pos().offset(Integer.parseInt(d[0]), Integer.parseInt(d[1]), Integer.parseInt(d[2])); }
    private static BlockPos next(Villager v, Isle.Place q, BlockPos at, boolean home) {
        String[] a = q.arg().split("\\|"); if (a.length < 6 || a[5].isEmpty()) return null; String[] w = a[5].split(";"); int near = -1; double best = 1e9; BlockPos[] p = new BlockPos[w.length];
        for (int i = 0; i < w.length; i++) { String[] d = w[i].split(","); p[i] = q.pos().offset(Integer.parseInt(d[0]), Integer.parseInt(d[1]), Integer.parseInt(d[2])); double h = Math.hypot(p[i].getX() - at.getX(), p[i].getZ() - at.getZ()) + 3 * Math.abs(p[i].getY() - at.getY()); if (h < best) { best = h; near = i; } }
        int to = best > 5 ? near : home ? near - 2 : near + 2; to = Math.max(0, Math.min(p.length - 1, to));
        CompoundTag t = v.getPersistentData(); if (t.getInt("eoPart") > 0 && t.contains("eoBend")) to = home ? Math.min(to, t.getInt("eoBend")) : Math.max(to, t.getInt("eoBend")); t.putInt("eoBend", Math.min(p.length - 1, to)); /* never back to a bend they have passed: where the way winds round a garden, that one can be the nearest again */ /* to the very last bend, not only near it: a bench three blocks away can be on the other side of a wall */ return at.closerThan(p[to], 2) ? null : p[to];
    }
    private static String look(String setting) { return com.raftime.endlessocean.isles.design2.Setting.valueOf(setting.toUpperCase(Locale.ROOT)).look; }
    /** Takes a bed, a work place or a seat at the bell. Blocks laid while a chunk is made are not on the game's list of such places before its next loading, so they are put there first. */
    private static GlobalPos claim(ServerLevel l, PoiManager poi, BlockPos p) {
        Optional<Holder<PoiType>> h = PoiTypes.forState(l.getBlockState(p)); if (h.isEmpty()) return null; if (poi.getType(p).isEmpty()) poi.add(p, h.get());
        return poi.take(t -> t.equals(h.get()), (t, q) -> q.equals(p), p, 1).isPresent() ? GlobalPos.of(l.dimension(), p) : null;
    }

    /** Monsters leave the people of the islands alone, or a village would stand empty after a week of nights near a player. Players can still do them harm. */
    @SubscribeEvent
    public static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e) { var t = e.getNewAboutToBeSetTarget(); if (t instanceof Villager && e.getEntity() instanceof net.minecraft.world.entity.monster.Enemy && t.getTags().contains(TAG)) e.setCanceled(true); }

    /** Anybody who takes up the trade at a Port Bench somewhere else learns it step by step. */
    @SubscribeEvent
    public static void trades(VillagerTradesEvent e) {
        if (e.getType() != SHIPWRIGHT.get()) return; var o = Wares.of("shipwright", ""); for (int i = 0; i < o.size(); i++) { var x = o.get(i); e.getTrades().get(Math.min(5, i / 2 + 1)).add((who, r) -> new net.minecraft.world.item.trading.MerchantOffer(x.getItemCostA(), x.getResult().copy(), 12, 2 + 4 * r.nextInt(2), .05f)); }
    }
}
