package com.raftime.endlessocean.session;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.boss.Encounter;
import com.raftime.endlessocean.entity.*;
import com.raftime.endlessocean.item.TidalHeartItem;
import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.world.*;
import com.mojang.serialization.Codec;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.*;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.*;

import java.util.*;

/** Session flow: staging, start, joining, leaving, freezing, respawning, rescue and the rules of the preset. */
public final class Adventure {
    public static final SubLevelLoadingTicketType<Unit> TICKET = SubLevelLoadingTicketType.create(ResourceLocation.fromNamespaceAndPath("endlessocean", "crew_ship"), Unit.CODEC);
    public static final BlockPos STAGE = new BlockPos(0, 80, 0);
    private static final Map<UUID, Integer> STRANDED = new HashMap<>(), PENDING_BOARD = new HashMap<>();
    private static final Set<UUID> OFFERED = new HashSet<>();
    private static boolean frozenByUs, ticketed;

    private Adventure() {}
    /** Loads this class early: Sable reads saved loading tickets before any event reaches us. */
    public static void init() {}

    public static boolean isPreset(Level l) { return l instanceof ServerLevel s && s.dimension() == Level.OVERWORLD && s.getChunkSource().getGenerator() instanceof OceanChunkGenerator; }
    public static boolean isPresetServer(MinecraftServer s) { return isPreset(s.overworld()); }

    // ---------------------------------------------------------------- lifecycle

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        resetStatics();
        ServerLevel l = e.getServer().overworld();
        if (!isPreset(l)) return;
        Ocean.get(false).active = true;
        AdventureData d = AdventureData.get(e.getServer());
        if (!d.started) stage(l, true);
        else { Ocean.get(false).state.storm = Weather.target(d); if (d.stormStart >= 0 || d.bossStorm) Ocean.get(false).state.waveHeight = (d.bossStorm ? EOConfig.BOSS_SEA.get() : d.stormHeight) * Weather.target(d); }
    }

    private static void resetStatics() {
        Ocean.get(false).reset(); Ships.clear(false); ShipPhysics.clear(); ShipStructure.clear(); ShipControl.clear(); HookEntity.clear(); Encounter.clear();
        STRANDED.clear(); PENDING_BOARD.clear(); OFFERED.clear(); frozenByUs = false; ticketed = false;
    }

    /** The loading ticket must not outlive the session: a saved one makes Sable reload the ship while the server unloads it. */
    @SubscribeEvent
    public static void stopping(ServerStoppingEvent e) {
        ServerLevel l = e.getServer().overworld();
        if (l == null || !isPreset(l)) return;
        AdventureData d = AdventureData.get(e.getServer());
        if (Ships.byId(l, d.shipId) instanceof ServerSubLevel ship) {
            SubLevelContainer.getContainer(l).removeForceLoadTicket(ship, TICKET, Unit.INSTANCE);
            d.shipAt = Ships.worldCenter(l, d.corePos); d.setDirty();
        }
        ticketed = false;
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { resetStatics(); }

    /** The temporary platform players wait on before the moderator starts the run. */
    private static void stage(ServerLevel l, boolean build) {
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            boolean edge = Math.abs(x) == 6 || Math.abs(z) == 6;
            l.setBlock(STAGE.offset(x, 0, z), build ? (edge ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS).defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
            for (int y = 1; y <= 3; y++) if (edge) l.setBlock(STAGE.offset(x, y, z), build ? Blocks.BARRIER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        if (build) l.setDefaultSpawnPos(STAGE.above(), 0);
    }

    // ---------------------------------------------------------------- start

    public static Component start(MinecraftServer server) {
        ServerLevel l = server.overworld();
        AdventureData d = AdventureData.get(server);
        if (!isPreset(l)) return Component.translatable("endlessocean.start.wrong_world");
        if (d.started) return Component.translatable("endlessocean.start.already");
        List<ServerPlayer> crew = new ArrayList<>(server.getPlayerList().getPlayers());
        crew.removeIf(p -> p.isSpectator());
        if (crew.isEmpty()) return Component.translatable("endlessocean.start.nobody");
        BlockPos site = findOpenWater(l);
        if (site == null) return Component.translatable("endlessocean.start.no_water");
        ServerSubLevel ship = buildRaft(l, d, site);
        if (ship == null) return Component.translatable("endlessocean.start.failed");

        // the world is ready, so from here on nothing can fail and inventories may be cleared
        d.started = true; d.stopped = false; d.spawnX = site.getX() + 0.5; d.spawnZ = site.getZ() + 0.5;
        d.activeTicks = 0; Weather.schedule(d, l.random);
        l.setDayTime(1000); l.setWeatherParameters(1_000_000, 0, false, false);
        l.setDefaultSpawnPos(new BlockPos(site.getX(), 64, site.getZ()), 0);
        int i = 0;
        for (ServerPlayer p : crew) { enlist(p, d); ShipSpots.put(p, ship, ringSpot(d, i++)); }
        stage(l, false);
        FloatingSpawner.starter(l, new Vec3(d.spawnX, 63, d.spawnZ));
        d.setDirty();
        return null;
    }

    private static Vec3 ringSpot(AdventureData d, int i) {
        int[][] s = {{-1, -1}, {1, 1}, {1, -1}, {-1, 1}, {0, 1}, {0, -1}, {1, 0}, {-1, 0}};
        int[] o = s[i % 8];
        return new Vec3(d.corePos.getX() + 0.5 + o[0] * 0.9, d.corePos.getY() + 1, d.corePos.getZ() + 0.5 + o[1] * 0.9);
    }

    private static void enlist(ServerPlayer p, AdventureData d) {
        if (!d.participants.add(p.getUUID())) return;
        p.closeContainer();
        p.getInventory().clearContent();
        p.inventoryMenu.setCarried(ItemStack.EMPTY);
        p.getEnderChestInventory().clearContent();
        p.setHealth(p.getMaxHealth()); p.getFoodData().setFoodLevel(20);
        if (p.gameMode.getGameModeForPlayer() == GameType.ADVENTURE) p.setGameMode(GameType.SURVIVAL);
        d.setDirty();
    }

    private static BlockPos findOpenWater(ServerLevel l) {
        OceanLayout layout = ((OceanChunkGenerator) l.getChunkSource().getGenerator()).layout();
        for (int r = 0; r <= 12; r++) for (int k = 0; k < Math.max(1, r * 6); k++) {
            double a = k * Math.PI * 2 / Math.max(1, r * 6);
            int x = (int) (Math.cos(a) * r * 48), z = (int) (Math.sin(a) * r * 48);
            if (layout.nearestIsland(x, z) < 170 || layout.nearestWreck(x, z) < 30) continue;
            boolean ok = true;
            for (int dx = -16; dx <= 16 && ok; dx += 8) for (int dz = -16; dz <= 16 && ok; dz += 8) {
                l.getChunk((x + dx) >> 4, (z + dz) >> 4);
                for (int y = 0; y < 6 && ok; y++) ok = l.getBlockState(new BlockPos(x + dx, 62 - y, z + dz)).getFluidState().isSource();
                ok = ok && l.getBlockState(new BlockPos(x + dx, 63, z + dz)).isAir();
            }
            if (ok) return new BlockPos(x, 62, z);
        }
        return null;
    }

    /** Builds the nine blocks in the air, lifts them into a moving structure and lowers it onto the sea. */
    public static ServerSubLevel buildRaft(ServerLevel l, AdventureData d, BlockPos site) {
        BlockPos c = site.atY(120);
        List<BlockPos> blocks = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos p = c.offset(x, 0, z);
            l.setBlock(p, x == 0 && z == 0 ? Reg.RAFT_CORE.get().defaultBlockState() : Reg.FOUNDATION.get().defaultBlockState(), 2);
            blocks.add(p);
        }
        ServerSubLevel s = SubLevelAssemblyHelper.assembleBlocks(l, c, blocks, new BoundingBox3i(c.getX() - 1, c.getY(), c.getZ() - 1, c.getX() + 1, c.getY(), c.getZ() + 1));
        if (s == null || s.isRemoved()) return null;
        BlockPos core = s.getPlot().getCenterBlock();
        if (!l.getBlockState(core).is(Reg.RAFT_CORE.get())) return null;
        d.shipId = s.getUniqueId(); d.corePos = core.immutable(); d.setDirty();
        place(l, s, new Vec3(site.getX() + 0.5, Ocean.of(l).surface(l, site.getX() + 0.5, site.getZ() + 0.5, 0), site.getZ() + 0.5));
        ShipStructure.markParts(); ticketed = false;
        return s;
    }

    /** Moves a vessel so its centre of mass sits at a world position, keeping its orientation. */
    public static void place(ServerLevel l, ServerSubLevel s, Vec3 at) {
        var pos = new org.joml.Vector3d(at.x, at.y, at.z);
        SubLevelContainer.getContainer(l).physicsSystem().getPipeline().teleport(s, pos, s.logicalPose().orientation());
        s.logicalPose().position().set(pos);
        s.updateLastPose(); s.updateBoundingBox();
    }

    public static boolean nameShip(ServerLevel l, BlockPos pos, String name) {
        AdventureData d = AdventureData.get(l.getServer());
        SubLevel s = Ships.containing(l, pos);
        if (s == null || !pos.equals(d.corePos)) return false;
        d.shipName = name.substring(0, Math.min(32, name.length())); d.setDirty();
        ((ServerSubLevel) s).setName(d.shipName);
        if (l.getBlockEntity(pos) instanceof RaftCoreBlockEntity be) { be.name = d.shipName; be.sync(); }
        l.playSound(null, BlockPos.containing(Ships.worldCenter(l, pos)), Reg.SOUND_HAMMER.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
        return true;
    }

    // ---------------------------------------------------------------- ticking

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        ServerLevel l = server.overworld();
        if (!isPreset(l)) return;
        AdventureData d = AdventureData.get(server);
        boolean pause = server.getPlayerList().getPlayerCount() == 0 || d.stopped;
        freeze(server, l, pause);
        if (pause) return;
        d.activeTicks++;
        l.setDayTimePerTick(l.getDayTime() % 24000 < 12000 ? (float) (12000 / (EOConfig.DAY_MINUTES.get() * 1200)) : (float) (12000 / (EOConfig.NIGHT_MINUTES.get() * 1200)));
        if (d.started) {
            ServerSubLevel ship = (ServerSubLevel) Ships.byId(l, d.shipId);
            if (ship != null) {
                if (!ticketed) { SubLevelContainer.getContainer(l).addForceLoadTicket(ship, TICKET, Unit.INSTANCE); ticketed = true; }
                ShipStructure.tick(l, d, ship);
            }
            // after a restart the ship sleeps in the chunks where it was saved, so wake those first
            else if ((l.getGameTime() % 40 == 0 || PENDING_BOARD.containsValue(0)) && d.shipAt.lengthSqr() > 0) l.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(BlockPos.containing(d.shipAt)), 4, BlockPos.containing(d.shipAt));
            ShipControl.tick(l, d, ship);
            Weather.tick(l, d);
            if (ship != null) FloatingSpawner.tick(l, d);
            Derelicts.tick(l, d);
            Encounter.tick(l, d, ship);
            if (l.getGameTime() % 200 == 0) ShipDurability.refresh(l);
            board(l, d);
            standing(l, ship);
            rescue(l, d, ship);
            if (l.getGameTime() % 20 == 0 && ship != null) d.shipAt = Ships.worldCenter(l, d.corePos);
            if (l.getGameTime() % 20 == 0) for (ServerPlayer p : l.players()) remember(p, d, ship);
            d.setDirty();
        }
        Net.syncSea(l, d);
    }

    /** With nobody online the whole adventure stands still: time, physics, mobs, drops and every schedule. */
    private static void freeze(MinecraftServer s, ServerLevel l, boolean pause) {
        if (pause && !frozenByUs) { frozenByUs = true; s.tickRateManager().setFrozen(true); SubLevelContainer.getContainer(l).physicsSystem().setPaused(true); }
        else if (!pause && frozenByUs) { frozenByUs = false; s.tickRateManager().setFrozen(false); SubLevelContainer.getContainer(l).physicsSystem().setPaused(false); }
    }

    private static void remember(ServerPlayer p, AdventureData d, SubLevel ship) {
        if (ship == null || !p.isAlive() || PENDING_BOARD.containsKey(p.getUUID())) return;
        if (Ships.under(p) == ship) d.lastLocal.put(p.getUUID(), Ships.toLocal(ship.logicalPose(), p.position())); else d.lastLocal.remove(p.getUUID());
    }

    private static void board(ServerLevel l, AdventureData d) {
        for (UUID id : List.copyOf(PENDING_BOARD.keySet())) {
            ServerPlayer p = l.getServer().getPlayerList().getPlayer(id);
            int t = PENDING_BOARD.get(id);
            // the ship can take a while to load on a slow disk, and letting go too early would leave a returning player in the sea
            if (p == null || t > 6000) { PENDING_BOARD.remove(id); continue; }
            PENDING_BOARD.put(id, t + 1);
            if (t < 2 || !p.isAlive()) continue;
            if (ShipSpots.toShip(p, true)) { PENDING_BOARD.remove(id); ShipSpots.holdClient(p, Ships.byId(l, d.shipId)); }
            else {
                // the ship is stored in chunks near its last position, so go there and let it load
                if (t == 40 && d.shipAt.lengthSqr() > 0) p.teleportTo(l, d.shipAt.x, d.shipAt.y + 3, d.shipAt.z, p.getYRot(), p.getXRot());
                p.setDeltaMovement(Vec3.ZERO); p.fallDistance = 0;
            }
        }
    }

    /** The server cannot always see a moving deck under someone's feet, and would throw them out for flying. */
    private static void standing(ServerLevel l, SubLevel ship) {
        if (ship == null) return;
        var b = ship.boundingBox();
        for (ServerPlayer p : l.players()) if (p.connection != null && (PENDING_BOARD.containsKey(p.getUUID()) || p.getX() > b.minX() - 3 && p.getX() < b.maxX() + 3 && p.getY() > b.minY() - 3 && p.getY() < b.maxY() + 3 && p.getZ() > b.minZ() - 3 && p.getZ() < b.maxZ() + 3)) p.connection.clientIsFloating = false;
    }

    // ---------------------------------------------------------------- rescue

    private static void rescue(ServerLevel l, AdventureData d, SubLevel ship) {
        if (ship == null) return;
        Vec3 c = Ships.worldCenter(l, d.corePos);
        for (ServerPlayer p : l.players()) {
            boolean adrift = p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.onGround() && Ships.under(p) == null
                    && p.position().distanceTo(c) > EOConfig.RESCUE_DISTANCE.get() && Ocean.of(l).damping(l, p.getX(), p.getZ()) > 0.4;
            if (!adrift) { STRANDED.remove(p.getUUID()); OFFERED.remove(p.getUUID()); continue; }
            // a crest can lift a swimmer clear of the water for a moment; that pauses the count without losing it
            if (!p.isInWater() && p.getY() > Ocean.of(l).surface(l, p.getX(), p.getZ(), 0) + 4) { STRANDED.remove(p.getUUID()); continue; }
            int t = STRANDED.merge(p.getUUID(), 1, Integer::sum);
            if (t >= EOConfig.RESCUE_SECONDS.get() * 20) {
                OFFERED.add(p.getUUID());
                if (t % 40 == 0) p.displayClientMessage(Component.translatable("endlessocean.rescue.offer", Component.keybind("key.endlessocean.return")), true);
            }
        }
    }

    public static boolean acceptRescue(ServerPlayer p) {
        if (!OFFERED.remove(p.getUUID())) return false;
        STRANDED.remove(p.getUUID());
        return ShipSpots.toShip(p, false);
    }
    public static int strandedTicks(ServerPlayer p) { return STRANDED.getOrDefault(p.getUUID(), 0); }

    // ---------------------------------------------------------------- players

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !isPresetServer(p.server)) return;
        AdventureData d = AdventureData.get(p.server);
        Net.syncAll(p); TidalHeartItem.refresh(p, false);
        if (!d.started) { p.teleportTo(p.server.overworld(), 0.5, STAGE.getY() + 1, 0.5, 0, 0); p.setGameMode(GameType.ADVENTURE); return; }
        boolean fresh = !d.participants.contains(p.getUUID());
        if (fresh) enlist(p, d);
        if (fresh || d.lastLocal.containsKey(p.getUUID())) PENDING_BOARD.put(p.getUUID(), 0);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        // mounted weapons work in any world, and must be free again for the next player there too
        if (!isPresetServer(p.server)) { ShipControl.leave(p); return; }
        ServerLevel l = p.server.overworld();
        AdventureData d = AdventureData.get(p.server);
        if (d.started) remember(p, d, Ships.byId(l, d.shipId));
        ShipControl.leave(p); STRANDED.remove(p.getUUID()); OFFERED.remove(p.getUUID()); PENDING_BOARD.remove(p.getUUID());
        HookEntity h = HookEntity.of(p); if (h != null) h.discard();
        d.setDirty();
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer h) TidalHeartItem.refresh(h, !e.isEndConquered());
        if (!(e.getEntity() instanceof ServerPlayer p) || !isPresetServer(p.server) || !AdventureData.get(p.server).started) return;
        AdventureData.get(p.server).lastLocal.remove(p.getUUID());
        Encounter.freshRespawn(p);
        p.connection.player = p; // vanilla does this just after the event, but until then a teleport would move the dead player
        if (ShipSpots.toShip(p, false)) { PENDING_BOARD.remove(p.getUUID()); ShipSpots.holdClient(p, Ships.byId(p.serverLevel(), AdventureData.get(p.server).shipId)); } else PENDING_BOARD.put(p.getUUID(), 0);
        Net.syncAll(p);
    }

    @SubscribeEvent public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) Net.syncAll(p); }

    // ---------------------------------------------------------------- preset rules

    @SubscribeEvent
    public static void travel(EntityTravelToDimensionEvent e) {
        MinecraftServer s = e.getEntity().getServer();
        if (s != null && isPresetServer(s) && (e.getDimension() == Level.NETHER || e.getDimension() == Level.END)) {
            e.setCanceled(true);
            if (e.getEntity() instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("endlessocean.no_nether"), true);
        }
    }

    @SubscribeEvent public static void portal(BlockEvent.PortalSpawnEvent e) { if (e.getLevel() instanceof ServerLevel l && isPreset(l)) e.setCanceled(true); }

    @SubscribeEvent
    public static void spawnCheck(FinalizeSpawnEvent e) {
        if (!(e.getLevel().getLevel() instanceof ServerLevel l) || !isPreset(l)) return;
        ResourceLocation id = EntityType.getKey(e.getEntity().getType());
        boolean natural = e.getSpawnType() == MobSpawnType.NATURAL || e.getSpawnType() == MobSpawnType.CHUNK_GENERATION;
        if (!natural) return;
        // the waiting crew cannot fight or leave the platform, so its first nights are quiet
        if (e.getSpawnType() == MobSpawnType.NATURAL && e.getEntity() instanceof Enemy && !AdventureData.get(l.getServer()).started) { e.setSpawnCancelled(true); e.setCanceled(true); return; }
        // of the added sharks, only the supplied Blue Shark belongs to this ocean
        if (id.getNamespace().equals("benssharks") && !id.getPath().equals("blue_shark")) { e.setSpawnCancelled(true); e.setCanceled(true); return; }
        if (e.getEntity() instanceof Enemy && (Ships.containing(l, BlockPos.containing(e.getX(), e.getY(), e.getZ())) != null || Ships.over(l, new Vec3(e.getX(), e.getY(), e.getZ())) != null)) { e.setSpawnCancelled(true); e.setCanceled(true); }
    }

    @SubscribeEvent
    public static void joinLevel(EntityJoinLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !isPreset(l)) return;
        if (EntityType.getKey(e.getEntity().getType()).toString().equals("benssharks:blue_shark") && e.getEntity() instanceof PathfinderMob m) { var size = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE); if (size != null) size.setBaseValue(SharkHabits.SIZE); SharkHabits.apply(m); }
        Encounter.onJoin(e, l);
    }

    @SubscribeEvent
    public static void fished(ItemFishedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !isPreset(p.level()) || p.getRandom().nextInt(100) >= 45) return;
        Item[] pool = {Items.STRING, Items.STICK, Items.OAK_PLANKS, Items.IRON_NUGGET, Items.IRON_INGOT, Items.GUNPOWDER, Items.LEATHER, Items.FEATHER, Items.COAL, Items.ENDER_PEARL, Items.GOLD_INGOT, Items.BLAZE_POWDER};
        int[] weight = {18, 14, 14, 14, 10, 7, 7, 7, 6, 2, 2, 1};
        int r = p.getRandom().nextInt(102);
        for (int i = 0; i < pool.length; i++) if ((r -= weight[i]) < 0) { ItemStack s = new ItemStack(pool[i], 1 + (weight[i] > 10 ? p.getRandom().nextInt(3) : 0)); p.getInventory().add(s); if (!s.isEmpty()) p.drop(s, false); return; }
    }

    /** Placed frames come back with a diamond or better pickaxe. The matching mining speed lives in a mixin. Runs last, so a protected block drops nothing. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void broke(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !isPreset(l) || !e.getState().is(Blocks.END_PORTAL_FRAME) || e.getPlayer().hasInfiniteMaterials() || !canLiftFrame(e.getPlayer().getMainHandItem())) return;
        Block.popResource(l, e.getPos(), new ItemStack(Items.END_PORTAL_FRAME));
        if (e.getState().getValue(EndPortalFrameBlock.HAS_EYE)) Block.popResource(l, e.getPos(), new ItemStack(Items.ENDER_EYE));
    }
    public static boolean canLiftFrame(ItemStack s) { return s.getItem() instanceof PickaxeItem && s.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()); }

    /** The last eye belongs to the Leviathan, not to an End portal. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void useEye(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getItemStack().is(Items.ENDER_EYE)) return;
        BlockState s = e.getLevel().getBlockState(e.getPos());
        if (!s.is(Blocks.END_PORTAL_FRAME) || s.getValue(EndPortalFrameBlock.HAS_EYE)) return;
        if (!Ocean.of(e.getLevel()).active) return;
        e.setCanceled(true); e.setCancellationResult(InteractionResultHelper.success(e.getLevel()));
        if (e.getLevel() instanceof ServerLevel l) Encounter.insertEye(l, e.getPos(), e.getEntity(), e.getItemStack());
    }

    /** The eye in the sky never points anywhere here, so it must not be wasted. */
    @SubscribeEvent public static void throwEye(PlayerInteractEvent.RightClickItem e) { if (e.getItemStack().is(Items.ENDER_EYE) && Ocean.of(e.getLevel()).active) { e.setCanceled(true); e.setCancellationResult(net.minecraft.world.InteractionResult.FAIL); } }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void died(LivingDeathEvent e) { if (e.getEntity().level() instanceof ServerLevel l && isPreset(l)) Encounter.onDeath(l, e.getEntity()); }
    @SubscribeEvent public static void hurt(LivingDamageEvent.Post e) { if (e.getEntity().level() instanceof ServerLevel l && isPreset(l) && Encounter.isBoss(e.getEntity()) && e.getSource().getEntity() instanceof ServerPlayer p) Encounter.noteDamage(p, e.getNewDamage()); }
    /** Nothing mends the Leviathan during the fight. */
    @SubscribeEvent public static void heal(LivingHealEvent e) { if (Encounter.isBoss(e.getEntity())) e.setCanceled(true); }
    @SubscribeEvent public static void hurtIn(LivingIncomingDamageEvent e) { Encounter.filterStacked(e); }

    /** No explosion ever removes the core. */
    @SubscribeEvent
    public static void exploded(ExplosionEvent.Detonate e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !isPreset(l)) return;
        e.getAffectedBlocks().removeIf(p -> l.getBlockState(p).is(Reg.RAFT_CORE.get()));
    }

    private static final class InteractionResultHelper { static net.minecraft.world.InteractionResult success(Level l) { return net.minecraft.world.InteractionResult.sidedSuccess(l.isClientSide); } }
}
