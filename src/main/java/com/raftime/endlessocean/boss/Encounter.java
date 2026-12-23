package com.raftime.endlessocean.boss;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.entity.*;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.session.AdventureData.Phase;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.block.WeaponBlock;
import com.raftime.endlessocean.block.ShipWheelBlock;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.pattern.BlockPattern;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.*;

/** The finale: ring, emergence, fight, death, gate and credits. Progress is stored in AdventureData after every step. */
public final class Encounter {
    public static final ResourceLocation LEVIATHAN = ResourceLocation.fromNamespaceAndPath("cataclysm", "the_leviathan");
    public static final String TAG = "eo_encounter";
    private static final int ASCEND = 60, ARC = 110, LAND = 165;

    private enum Move { NONE, BREACH, SLAM, TAIL, WHIRLPOOL, REELING }
    private static Move move = Move.NONE; private static int moveTime, nextMove = 300, retarget, missing, harpoons, harpoonWindow, stunLock, dry;
    private static Vec3 from = Vec3.ZERO, to = Vec3.ZERO, anchor = Vec3.ZERO; private static double swing; private static UUID moveTarget;
    private static final Map<UUID, Double> THREAT = new HashMap<>(); private static final Map<UUID, Integer> FRESH = new HashMap<>();
    private static final Map<UUID, Long> CUSTOM_HIT = new HashMap<>();
    private static Vec3 lastCore; private static boolean exposed, bitten;

    private Encounter() {}

    // ------------------------------------------------------------ size

    /** How much taller, and wider to each side, it is than Cataclysm's own (3 high, 4.5 wide). The attacks below were laid out for that one. */
    private static double tall(Mob b) { return 3 * (b.getScale() - 1); }
    private static double wide(Mob b) { return 2.25 * (b.getScale() - 1); }
    private static void grow(Mob b) {
        var size = b.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (size != null && size.getBaseValue() != EOConfig.LEVIATHAN_SIZE.get()) { size.setBaseValue(EOConfig.LEVIATHAN_SIZE.get()); b.refreshDimensions(); }
    }

    public static void clear() { move = Move.NONE; moveTime = 0; nextMove = 300; missing = 0; harpoons = 0; harpoonWindow = 0; stunLock = 0; retarget = 0; dry = 0; THREAT.clear(); FRESH.clear(); CUSTOM_HIT.clear(); lastCore = null; exposed = false; }

    public static boolean isBoss(Entity e) { return e != null && !e.level().isClientSide && e.getServer() != null && e.getUUID().equals(AdventureData.get(e.getServer()).bossId); }
    /** While true, Cataclysm's out-of-water immunity check is answered with "in water". */
    public static boolean isExposed(Entity e) { return exposed && isBoss(e); }
    public static void noteDamage(ServerPlayer p, float a) { if (p != null) THREAT.merge(p.getUUID(), (double) a, Double::sum); }
    public static void noteWeaponUse(ServerPlayer p) { THREAT.merge(p.getUUID(), 6.0, Double::sum); }
    public static void freshRespawn(ServerPlayer p) { FRESH.put(p.getUUID(), 200); THREAT.remove(p.getUUID()); }

    // ------------------------------------------------------------ ring

    public static void insertEye(ServerLevel l, BlockPos pos, Player who, ItemStack eye) {
        AdventureData d = AdventureData.get(l.getServer());
        BlockState s = l.getBlockState(pos);
        if (!s.is(Blocks.END_PORTAL_FRAME) || s.getValue(EndPortalFrameBlock.HAS_EYE)) return;
        l.setBlock(pos, s.setValue(EndPortalFrameBlock.HAS_EYE, true), 2);
        BlockPattern.BlockPatternMatch ring = EndPortalFrameBlock.getOrCreatePortalShape().find(l, pos);
        if (ring != null) {
            BlockPos centre = ringCentre(l, pos);
            boolean ok = d.started && d.phase == Phase.NONE && begin(l, d, Ships.worldCenter(l, centre), centre);
            if (!ok) {
                // no safe encounter, so the eye goes back to the player's hand
                l.setBlock(pos, s, 2);
                who.displayClientMessage(net.minecraft.network.chat.Component.translatable("endlessocean.ring.refused"), true);
                return;
            }
        }
        eye.consume(1, who);
        l.playSound(null, BlockPos.containing(Ships.worldCenter(l, pos)), SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, 1, 1);
    }

    /** Centre block of the 3x3 opening inside a complete ring that contains this frame. */
    public static BlockPos ringCentre(ServerLevel l, BlockPos frame) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            BlockPos c = frame.offset(x, 0, z);
            int n = 0;
            for (int i = -1; i <= 1; i++) for (BlockPos p : new BlockPos[]{c.offset(i, 0, -2), c.offset(i, 0, 2), c.offset(-2, 0, i), c.offset(2, 0, i)}) if (l.getBlockState(p).is(Blocks.END_PORTAL_FRAME)) n++;
            if (n == 12) return c;
        }
        return frame;
    }

    /** Claims the one encounter of this run. Everything is validated first, so a refusal changes nothing. */
    public static boolean begin(ServerLevel l, AdventureData d, Vec3 portal, BlockPos ring) {
        if (d.phase != Phase.NONE || d.victorySaved) return false;
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(LEVIATHAN)) return false;
        // surface near the crew, so the fight starts inside its own arena
        SubLevel crew = Ships.byId(l, d.shipId);
        Vec3 exit = crew == null ? null : nearby(l, Ships.worldCenter(l, d.corePos));
        if (exit == null) exit = deepWater(l, portal, 26, 150);
        if (exit == null) return false;
        d.encounterId = UUID.randomUUID(); d.phase = Phase.EMERGING; d.phaseStart = d.activeTicks;
        d.portalPos = portal; d.ringCenter = ring.immutable(); d.exitPos = exit; d.bossId = null; d.bossStorm = true; d.stormStart = -1; d.rogueAt = -1;
        d.setDirty(); clear();
        for (ServerPlayer p : l.players()) l.playSound(null, p.blockPosition(), Reg.SOUND_ROAR.get(), SoundSource.HOSTILE, 5f, 0.6f);
        rift(l, portal.add(0, ring.equals(BlockPos.ZERO) ? 1 : 0.1, 0), 3, 3, false, LAND);
        return true;
    }

    private static RiftEntity rift(ServerLevel l, Vec3 at, float w, float h, boolean up, int life) {
        RiftEntity r = new RiftEntity(Reg.RIFT.get(), l);
        r.setup(w, h, up, life); r.setPos(at); r.addTag(TAG); l.addFreshEntity(r);
        return r;
    }

    /** Open sea at least seven deep with room for something enormous, as near as possible to a point. */
    public static Vec3 deepWater(ServerLevel l, Vec3 near, int min, int max) {
        Ocean o = Ocean.of(l);
        for (int r = min; r <= max; r += 8) for (int k = 0; k < 16; k++) {
            double a = k * Math.PI / 8 + r;
            double x = near.x + Math.cos(a) * r, z = near.z + Math.sin(a) * r;
            boolean ok = true;
            for (int i = 0; i < 9 && ok; i++) {
                double sx = x + (i % 3 - 1) * 11, sz = z + (i / 3 - 1) * 11;
                if (!l.hasChunk(Mth.floor(sx) >> 4, Mth.floor(sz) >> 4)) l.getChunk(Mth.floor(sx) >> 4, Mth.floor(sz) >> 4);
                ok = o.cell(l, Mth.floor(sx / Ocean.CELL), Mth.floor(sz / Ocean.CELL)) > 0.99 && Ships.over(l, new Vec3(sx, 63, sz)) == null;
            }
            if (ok) return new Vec3(x, 62, z);
        }
        return null;
    }

    /** Deep water well inside the arena around a point. Null beside a shore that leaves no room. */
    private static Vec3 nearby(ServerLevel l, Vec3 c) { int max = reach() - 8; return deepWater(l, c, Math.min(22, max), max); }

    // ------------------------------------------------------------ driving

    public static void tick(ServerLevel l, AdventureData d, ServerSubLevel ship) {
        FRESH.replaceAll((k, v) -> v - 1); FRESH.values().removeIf(v -> v <= 0);
        long t = d.activeTicks - d.phaseStart;
        switch (d.phase) {
            case EMERGING -> emerge(l, d, ship, (int) t);
            case COMBAT -> combat(l, d, ship);
            case DYING -> {
                exposed = false;
                Entity b = d.bossId == null ? null : l.getEntity(d.bossId);
                if (t > 40 && (b == null || b.isRemoved()) || t > 240) { if (b != null) b.discard(); victory(l, d); }
            }
            case GATE -> gate(l, d, ship, (int) t);
            case COMPLETE -> { if (!d.creditsShown && t > 45) credits(l, d); }
            default -> {}
        }
    }

    private static Mob spawnBoss(ServerLevel l, AdventureData d, Vec3 at) {
        Entity e = BuiltInRegistries.ENTITY_TYPE.get(LEVIATHAN).create(l);
        if (!(e instanceof Mob m)) return null;
        m.moveTo(at.x, at.y, at.z, 0, 0);
        m.finalizeSpawn(l, l.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null);
        m.setPersistenceRequired(); m.addTag(TAG); grow(m);
        d.bossId = m.getUUID(); d.setDirty(); // recorded before joining so the join check accepts it
        if (d.bossHealth > 0) m.setHealth((float) d.bossHealth);
        l.addFreshEntity(m);
        return m;
    }

    private static Mob boss(ServerLevel l, AdventureData d) { return d.bossId != null && l.getEntity(d.bossId) instanceof Mob m && !m.isRemoved() ? m : null; }

    private static void emerge(ServerLevel l, AdventureData d, ServerSubLevel ship, int t) {
        Vec3 portal = d.ringCenter.equals(BlockPos.ZERO) ? d.portalPos : Ships.worldCenter(l, d.ringCenter);
        // a ring on a vessel that is not loaded reports its storage position, millions of blocks away
        if (portal.distanceTo(d.portalPos) > 1000 || !l.isPositionEntityTicking(BlockPos.containing(portal))) {
            if (ship == null) { d.phaseStart++; return; } // just restarted: wait for the ship
            d.ringCenter = BlockPos.ZERO; d.portalPos = portal = Ships.worldCenter(l, d.corePos); d.setDirty();
        }
        if (t % 2 == 0) l.sendParticles(ParticleTypes.PORTAL, portal.x, portal.y + 1, portal.z, 20, 1.2, 1, 1.2, 0.6);
        // follow a ring that is sailing along on deck
        if (!d.ringCenter.equals(BlockPos.ZERO)) for (RiftEntity r : l.getEntitiesOfClass(RiftEntity.class, new AABB(portal, portal).inflate(12), x -> !x.upright())) { r.setPos(portal.x, portal.y + 0.1, portal.z); r.hasImpulse = true; }
        if (t < ASCEND) return;
        Mob b = boss(l, d);
        if (b == null && d.bossId == null) b = spawnBoss(l, d, portal);
        if (b == null) {
            // it was lost on the way: the fight itself waits for it, then brings it back once
            if (d.bossId != null) { d.phase = Phase.COMBAT; d.phaseStart = d.activeTicks; d.setDirty(); nextMove = 260; }
            return;
        }
        b.setNoAi(true); b.setInvulnerable(true); b.noPhysics = true; b.fallDistance = 0;
        if (t == ARC && ship != null) {
            // the ship has sailed on since the ring closed, so come down beside where it will be
            double yaw = ShipPhysics.shipHeading(l, d, ship), run = d.speed * (LAND - ARC) / 20.0;
            Vec3 e = nearby(l, Ships.worldCenter(l, d.corePos).add(Math.sin(yaw) * run, 0, Math.cos(yaw) * run));
            if (e != null) { d.exitPos = e; d.setDirty(); }
        }
        boolean far = portal.distanceTo(d.exitPos) > 70;
        Vec3 p;
        if (t < ARC) p = portal.add(0, 30 * ease((t - ASCEND) / (double) (ARC - ASCEND)), 0);
        else if (t < LAND) {
            double k = (t - ARC) / (double) (LAND - ARC);
            if (far) {
                if (t == ARC) { rift(l, d.exitPos.add(0, 32, 0), 18, 18, false, 60); l.sendParticles(ParticleTypes.REVERSE_PORTAL, portal.x, portal.y + 30, portal.z, 200, 3, 3, 3, 0.4); }
                p = d.exitPos.add(0, 31 * (1 - k * k), 0);
            } else p = new Vec3(Mth.lerp(k, portal.x, d.exitPos.x), portal.y + 30 + Math.sin(k * Math.PI) * 5 - k * k * (portal.y + 30 - d.exitPos.y), Mth.lerp(k, portal.z, d.exitPos.z));
        } else {
            place(b, d.exitPos.add(0, -4 - tall(b), 0)); b.noPhysics = false; b.setNoAi(false); b.setInvulnerable(false);
            splash(l, d.exitPos, 12);
            d.phase = Phase.COMBAT; d.phaseStart = d.activeTicks; d.setDirty(); nextMove = 260;
            return;
        }
        place(b, p);
    }
    private static double ease(double x) { x = Mth.clamp(x, 0, 1); return 1 - (1 - x) * (1 - x); }

    private static void place(Mob b, Vec3 p) {
        Vec3 v = p.subtract(b.position());
        if (v.horizontalDistanceSqr() > 1e-4) { float y = (float) Math.toDegrees(Math.atan2(-v.x, v.z)); b.setYRot(y); b.yBodyRot = y; b.yHeadRot = y; }
        b.setXRot((float) Mth.clamp(-Math.toDegrees(Math.atan2(v.y, Math.max(0.01, v.horizontalDistance()))), -70, 70));
        b.setPos(p); b.setDeltaMovement(Vec3.ZERO); b.hasImpulse = true;
    }

    private static void splash(ServerLevel l, Vec3 p, double r) {
        double y = Ocean.of(l).surface(l, p.x, p.z, 0);
        l.sendParticles(ParticleTypes.SPLASH, p.x, y + 0.5, p.z, 500, r / 2, 1.5, r / 2, 1);
        l.sendParticles(ParticleTypes.CLOUD, p.x, y + 1.5, p.z, 120, r / 3, 2, r / 3, 0.12);
        l.playSound(null, p.x, y, p.z, Reg.SOUND_BIG_SPLASH.get(), SoundSource.HOSTILE, 5, 0.8f);
    }

    // ------------------------------------------------------------ combat

    private static void combat(ServerLevel l, AdventureData d, ServerSubLevel ship) {
        Mob b = boss(l, d);
        if (b == null) {
            // unloaded or lost: bring it back near the crew with the health it had. The old copy is refused if it ever loads.
            if (++missing > 100) {
                missing = 0;
                Vec3 at = ship != null ? Ships.worldCenter(l, d.corePos) : l.players().isEmpty() ? null : l.players().get(0).position();
                Vec3 w = at == null ? null : nearby(l, at);
                if (w == null && at != null) w = deepWater(l, at, reach(), 120);
                if (w != null) { spawnBoss(l, d, w.add(0, -5, 0)); move = Move.NONE; }
            }
            return;
        }
        missing = 0;
        if (b.isDeadOrDying()) return;
        grow(b); // one saved by an older version is still small
        // wounds stay: whatever tries to heal it, its health only ever goes down
        if (d.bossHealth > 0 && b.getHealth() > d.bossHealth) b.setHealth((float) d.bossHealth);
        d.bossHealth = b.getHealth();
        THREAT.replaceAll((k, v) -> v * 0.997);
        Vec3 c = ship != null ? Ships.worldCenter(l, d.corePos) : b.position();
        if (b.isInvulnerable()) b.setInvulnerable(false); // saved with it when the server stopped during the emergence
        if (move == Move.NONE) {
            if (b.isNoAi()) { b.setNoAi(false); b.noPhysics = false; }
            if (ship != null) { leash(l, b, c); refloat(l, b, c); }
        }
        if (--retarget <= 0) { retarget = 80 + l.random.nextInt(80); ServerPlayer p = choose(l, b, ship); if (p != null) b.setTarget(p); }
        if (harpoonWindow > 0 && --harpoonWindow == 0) harpoons = 0;
        if (stunLock > 0) stunLock--;
        if (move == Move.NONE) { exposed = b.getHealth() > 0 && Ocean.of(l).surface(l, b.getX(), b.getZ(), 0) - b.getY() < 5 + tall(b); if (--nextMove <= 0) plan(l, d, ship, b); return; }
        moveTime++;
        switch (move) {
            case BREACH -> breach(l, ship, b);
            case SLAM -> slam(l, d, ship, b);
            case TAIL -> tail(l, d, ship, b);
            case WHIRLPOOL -> whirl(l, d, ship, b);
            case REELING -> reel(l, ship, b);
            default -> {}
        }
        // the ship sails on during an attack, so the limit holds here too
        if (ship != null) { Vec3 p = inside(b.position(), c); if (p != b.position()) b.setPos(p); }
    }

    private static int reach() { return EOConfig.LEASH.get(); }

    /** Keeps it with the ship: a growing pull near the edge of the arena, and a hard stop just inside the limit. */
    private static void leash(ServerLevel l, Mob b, Vec3 c) {
        double limit = reach() - 3, soft = limit * 0.72;
        Vec3 out = b.position().subtract(c).multiply(1, 0, 1);
        double r = out.length();
        if (r <= soft) return;
        Vec3 n = out.scale(1 / r), v = b.getDeltaMovement();
        if (r > limit + 12) {
            // left far behind by a rescue or a restart: come up again close by
            Vec3 w = nearby(l, c);
            if (w != null) { place(b, w.add(0, -6 - tall(b), 0)); splash(l, w, 6); return; }
        }
        double away = v.dot(n);
        if (away > 0) v = v.subtract(n.scale(away * Math.min(1, (r - soft) / (limit - soft))));
        b.setDeltaMovement(v.subtract(n.scale(0.06 * (r - soft) / (limit - soft))));
        b.hasImpulse = true;
        if (r > limit) b.setPos(c.x + n.x * limit, b.getY(), c.z + n.z * limit);
    }

    /** Three seconds out of the water, on a deck or ashore, and it goes back to the sea. */
    private static void refloat(ServerLevel l, Mob b, Vec3 c) {
        if (b.isInWater()) { dry = 0; return; }
        if (++dry < 60) return;
        dry = 0;
        Vec3 w = nearby(l, c);
        if (w != null) { splash(l, b.position(), 6); place(b, w.add(0, -6 - tall(b), 0)); splash(l, w, 6); }
    }

    /** Dragged up by harpoons: out from under the hull first, then to the surface. */
    private static void reel(ServerLevel l, SubLevel ship, Mob b) {
        exposed = true;
        Vec3 w = new Vec3(b.getX(), Ocean.of(l).surface(l, b.getX(), b.getZ(), 0) - 2 - tall(b) * 0.5, b.getZ());
        if (ship != null) {
            var bb = ship.boundingBox();
            double m = 4 + wide(b), x0 = b.getX() - bb.minX() + m, x1 = bb.maxX() + m - b.getX(), z0 = b.getZ() - bb.minZ() + m, z1 = bb.maxZ() + m - b.getZ(), k = Math.min(Math.min(x0, x1), Math.min(z0, z1));
            if (k > 0) {
                double y = Math.min(b.getY(), bb.minY() - 4 - tall(b)), go = k + 3;
                w = k == x0 ? new Vec3(b.getX() - go, y, b.getZ()) : k == x1 ? new Vec3(b.getX() + go, y, b.getZ()) : new Vec3(b.getX(), y, k == z0 ? b.getZ() - go : b.getZ() + go);
            }
        }
        place(b, b.position().lerp(w, 0.1));
        if (moveTime > 60) finish(l, b);
    }

    /** Holds a point of a planned attack inside the arena. */
    private static Vec3 inside(Vec3 p, Vec3 c) {
        Vec3 out = p.subtract(c).multiply(1, 0, 1); double r = out.length(), limit = reach() - 3;
        return r <= limit ? p : new Vec3(c.x + out.x * limit / r, p.y, c.z + out.z * limit / r);
    }

    private static void finish(ServerLevel l, Mob b) {
        move = Move.NONE; moveTime = 0; exposed = false; b.noPhysics = false; b.setNoAi(false);
        nextMove = 20 * Mth.nextInt(l.random, EOConfig.BREACH_MIN.get(), Math.max(EOConfig.BREACH_MIN.get(), EOConfig.BREACH_MAX.get()));
    }

    /** Weighted by recent damage, closeness, swimming, steering and gunnery. Fresh respawns are mostly ignored. */
    private static ServerPlayer choose(ServerLevel l, Mob b, SubLevel ship) {
        List<ServerPlayer> all = new ArrayList<>(); List<Double> w = new ArrayList<>(); double sum = 0;
        for (ServerPlayer p : l.players()) {
            if (!p.isAlive() || p.isCreative() || p.isSpectator() || p.distanceTo(b) > 120) continue;
            // someone far from the ship cannot draw it away from the rest of the crew
            if (ship != null && p.position().distanceTo(Ships.worldCenter(l, AdventureData.get(l.getServer()).corePos)) > reach()) continue;
            double v = 12 + THREAT.getOrDefault(p.getUUID(), 0.0) + Math.max(0, 40 - p.distanceTo(b)) * 0.4;
            if (p.isInWater() && Ships.under(p) == null) v += 18;
            ShipControl.Station s = ShipControl.station(p);
            if (s != null) v += l.getBlockState(s.pos).getBlock() instanceof ShipWheelBlock ? 10 : l.getBlockState(s.pos).getBlock() instanceof WeaponBlock ? 14 : 0;
            if (p == b.getTarget()) v *= 0.45;
            if (FRESH.containsKey(p.getUUID())) v *= 0.08;
            all.add(p); w.add(v); sum += v;
        }
        double r = l.random.nextDouble() * sum;
        for (int i = 0; i < all.size(); i++) if ((r -= w.get(i)) <= 0) return all.get(i);
        return all.isEmpty() ? null : all.get(all.size() - 1);
    }

    /** Set by the self test, which cannot wait for a random choice. */
    public static boolean breachOnly;

    private static void plan(ServerLevel l, AdventureData d, SubLevel ship, Mob b) {
        ServerPlayer p = choose(l, b, ship);
        if (p == null) { nextMove = 60; return; }
        if (b.isVehicle()) { nextMove = 20; return; } // it is holding someone: let that attack end first
        moveTarget = p.getUUID();
        boolean aboard = ship != null && Ships.under(p) == ship;
        int r = l.random.nextInt(100);
        move = breachOnly || r < 45 || !aboard && r < 80 ? Move.BREACH : !aboard ? Move.WHIRLPOOL : r < 62 ? Move.SLAM : r < 82 ? Move.TAIL : Move.WHIRLPOOL;
        moveTime = 0; bitten = false; b.setNoAi(true); b.noPhysics = true;
        Vec3 t = p.position();
        // start and end clear of the hull, over deep water if any direction offers it
        Vec3 side = Vec3.ZERO; double near = 0, away = 0;
        for (int i = 0; i < 12; i++) {
            double a = l.random.nextDouble() * Math.PI * 2;
            side = new Vec3(Math.cos(a), 0, Math.sin(a));
            near = past(ship, t, side, wide(b), move == Move.BREACH ? aboard ? 15 : 9 : move == Move.TAIL ? 5 : 13);
            away = past(ship, t, side.scale(-1), wide(b), aboard ? 17 : 10);
            if (deep(l, t.add(side.scale(near))) && (move != Move.BREACH || deep(l, t.subtract(side.scale(away))))) break;
        }
        double sea = WaveModel.SEA_SURFACE, low = tall(b); // deep enough that its back stays under
        switch (move) {
            case BREACH -> { from = new Vec3(t.x, sea - 9 - low, t.z).add(side.scale(near)); to = new Vec3(t.x, sea - 8 - low, t.z).subtract(side.scale(away)); }
            case SLAM -> { Vec3 c = Ships.worldCenter(l, d.corePos); from = new Vec3(c.x, sea - 13 - low, c.z); to = from; }
            case TAIL -> { from = new Vec3(t.x, sea - 8 - low, t.z).add(side.scale(near + 4)); to = new Vec3(t.x, sea - 0.5 - low * 0.5, t.z).add(side.scale(near)); swing = near + 8; }
            default -> { from = new Vec3(t.x, sea - 7 - low, t.z).add(side.scale(near)); to = from; }
        }
        if (ship != null) { Vec3 c = Ships.worldCenter(l, d.corePos); from = inside(from, c); to = inside(to, c); anchor = c; }
        l.playSound(null, from.x, sea, from.z, Reg.SOUND_WARNING.get(), SoundSource.HOSTILE, 4, 0.8f);
    }

    private static boolean deep(ServerLevel l, Vec3 p) { return Ocean.of(l).cell(l, Mth.floor(p.x / Ocean.CELL), Mth.floor(p.z / Ocean.CELL)) > 0.9; }

    /** Distance from a point along a direction, at least min, that lies clear of the hull for a body this much wider than usual. */
    private static double past(SubLevel ship, Vec3 p, Vec3 dir, double wide, double min) {
        min += wide;
        if (ship == null) return min;
        var bb = ship.boundingBox(); double r = min;
        for (; r < 60; r += 2) { double x = p.x + dir.x * r, z = p.z + dir.z * r; if (x < bb.minX() - 4 - wide || x > bb.maxX() + 4 + wide || z < bb.minZ() - 4 - wide || z > bb.maxZ() + 4 + wide) break; }
        return r;
    }

    private static void bubbles(ServerLevel l, Vec3 at, int n) {
        double y = Ocean.of(l).surface(l, at.x, at.z, 0);
        l.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, at.x, y - 1.5, at.z, n, 1.8, 0.8, 1.8, 0.2);
        l.sendParticles(ParticleTypes.BUBBLE_POP, at.x, y + 0.15, at.z, n, 1.8, 0.05, 1.8, 0.02);
        l.sendParticles(ParticleTypes.SPLASH, at.x, y + 0.2, at.z, n, 1.6, 0.1, 1.6, 0.1);
    }

    private static final int WARN = 50, LEAP = 44;
    /** Bubbles, a rising shadow, then a leap across the target. The whole leap is a window to hurt it. */
    private static void breach(ServerLevel l, SubLevel ship, Mob b) {
        if (moveTime < WARN) { bubbles(l, from, 14); double k = moveTime / (double) WARN; place(b, b.position().lerp(from.add(0, -5 + 4 * k, 0), 0.14)); return; }
        double k = (moveTime - WARN) / (double) LEAP;
        exposed = true;
        if (moveTime == WARN) splash(l, from, 9);
        if (k <= 1) {
            Vec3 p = from.lerp(to, k).add(0, Math.sin(k * Math.PI) * (19 + 2 * tall(b)), 0);
            place(b, p);
            bite(l, b, 4.2, 14);
            if (ship != null && moveTime % 6 == 0 && k > 0.35 && k < 0.8 && Ships.over(l, p.add(0, 2, 0)) == ship && p.y < ship.boundingBox().maxY() + 1.5) { if (!bitten) { bitten = true; snap(l, p); } hitShip(l, ship, p.subtract(0, 0.5, 0), EOConfig.SHIP_HIT.get().floatValue(), 9); }
            if (moveTime == WARN + LEAP) { splash(l, to, 11); shove(l, to, 12, 0.5); }
        } else if (moveTime > WARN + LEAP + 30) finish(l, b);
    }

    private static void slam(ServerLevel l, AdventureData d, SubLevel ship, Mob b) {
        if (ship == null) { finish(l, b); return; }
        Vec3 c = Ships.worldCenter(l, d.corePos);
        Vec3 low = new Vec3(c.x, from.y, c.z), high = new Vec3(c.x, Math.min(WaveModel.SEA_SURFACE, ship.boundingBox().minY()) - 3.2 - tall(b), c.z);
        if (moveTime < WARN) { bubbles(l, c.add(l.random.nextGaussian() * 3, 0, l.random.nextGaussian() * 3), 10); place(b, b.position().lerp(low, 0.14)); return; }
        double k = Math.min(1, (moveTime - WARN) / 9.0);
        exposed = true;
        // up into the keel, a moment there, then down a little so it is not left against the hull
        place(b, low.lerp(high, k).subtract(0, 3 * Mth.clamp((moveTime - WARN - 25) / 15.0, 0, 1), 0));
        if (moveTime == WARN + 9) {
            hitShip(l, ship, new Vec3(c.x, ship.boundingBox().minY() + 0.5, c.z).add(l.random.nextGaussian() * 1.5, 0, l.random.nextGaussian() * 1.5), EOConfig.SHIP_HIT.get().floatValue(), 10);
            d.yawRate += (l.random.nextBoolean() ? 1 : -1) * 0.5; d.speed *= 0.4;
            for (ServerPlayer p : l.players()) if (Ships.under(p) == ship) { p.push(0, 0.55, 0); p.hurtMarked = true; }
            l.playSound(null, c.x, c.y, c.z, Reg.SOUND_CRASH.get(), SoundSource.HOSTILE, 4, 0.6f);
        }
        if (moveTime > WARN + 45) finish(l, b);
    }

    private static void tail(ServerLevel l, AdventureData d, SubLevel ship, Mob b) {
        // keeps pace with the ship, so the bubbles mark where the blow really falls
        if (ship != null) { Vec3 c = Ships.worldCenter(l, d.corePos), run = c.subtract(anchor).multiply(1, 0, 1); from = from.add(run); to = to.add(run); anchor = c; }
        if (moveTime < WARN) { bubbles(l, to, 12); place(b, b.position().lerp(from, 0.14)); return; }
        double k = Math.min(1, (moveTime - WARN) / 10.0);
        exposed = true;
        place(b, from.lerp(to, k));
        b.setYRot(b.getYRot() + 18); b.yBodyRot = b.getYRot();
        if (moveTime == WARN + 12) {
            splash(l, to, 8);
            Vec3 aim = moveTarget != null && l.getServer().getPlayerList().getPlayer(moveTarget) != null ? l.getServer().getPlayerList().getPlayer(moveTarget).position() : to;
            if (aim.subtract(to).horizontalDistance() > swing) aim = to; // got away in time
            Vec3 dir = aim.subtract(to).multiply(1, 0, 1).normalize();
            for (ServerPlayer p : l.players()) if (p.isAlive() && p.position().distanceTo(aim) < 6.5 && Weather.exposure(l, p, dir.x, dir.z) > 0.3) { custom(l, b, p, 8); p.push(dir.x * 1.0, 0.45, dir.z * 1.0); p.hurtMarked = true; }
            if (ship != null && Ships.over(l, aim) == ship) hitShip(l, ship, aim.subtract(0, 0.6, 0).subtract(dir.scale(1.5)), EOConfig.SHIP_HIT.get().floatValue() * 0.7f, 8);
        }
        if (moveTime > WARN + 50) finish(l, b);
    }

    private static void whirl(ServerLevel l, AdventureData d, SubLevel ship, Mob b) {
        Vec3 c = from;
        place(b, b.position().lerp(c.add(Math.cos(moveTime * 0.12) * 5, -3, Math.sin(moveTime * 0.12) * 5), 0.2));
        exposed = moveTime > 60;
        double y = Ocean.of(l).surface(l, c.x, c.z, 0);
        for (int i = 0; i < 5; i++) { double a = moveTime * 0.25 + i * 1.257, r = 2 + (moveTime * 0.35 + i * 2) % 9; l.sendParticles(ParticleTypes.CLOUD, c.x + Math.cos(a) * r, y + 0.2, c.z + Math.sin(a) * r, 1, 0.2, 0, 0.2, 0); l.sendParticles(ParticleTypes.SPLASH, c.x + Math.cos(a) * r, y + 0.2, c.z + Math.sin(a) * r, 6, 0.4, 0.1, 0.4, 0.2); }
        if (moveTime % 30 == 1) l.playSound(null, c.x, y, c.z, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundSource.HOSTILE, 4, 0.5f);
        for (Entity e : l.getEntities(b, new AABB(c, c).inflate(16, 8, 16), e -> e instanceof ServerPlayer p && p.isInWater() && Ships.under(p) == null || e instanceof FloatingEntity f && !f.isCaught())) {
            Vec3 v = c.subtract(e.position()).multiply(1, 0, 1); double m = v.length();
            if (m < 1) continue;
            v = v.normalize(); Vec3 spin = new Vec3(-v.z, 0, v.x);
            e.setDeltaMovement(e.getDeltaMovement().add(v.scale(0.035)).add(spin.scale(0.03)).add(0, m < 4 ? -0.03 : 0, 0)); e.hurtMarked = true;
        }
        if (moveTime % 20 == 0) bite(l, b, 3.0, 7);
        if (moveTime > 170) finish(l, b);
    }

    private static void bite(ServerLevel l, Mob b, double r, float dmg) {
        for (ServerPlayer p : l.players()) if (p.isAlive() && p.getBoundingBox().getCenter().distanceTo(b.getBoundingBox().getCenter()) < r + b.getBbWidth() * 0.3 && custom(l, b, p, dmg)) snap(l, p.position());
    }
    private static void snap(ServerLevel l, Vec3 at) { l.playSound(null, at.x, at.y, at.z, Reg.SOUND_BITE.get(), SoundSource.HOSTILE, 3, 0.95f + l.random.nextFloat() * 0.1f); }
    private static void shove(ServerLevel l, Vec3 at, double r, double f) {
        for (ServerPlayer p : l.players()) { Vec3 v = p.position().subtract(at).multiply(1, 0, 1); if (v.length() < r && p.isAlive() && v.length() > 0.1) { p.push(v.normalize().x * f, 0.2, v.normalize().z * f); p.hurtMarked = true; } }
    }

    /** A hit from one of the added surface attacks. At most one per second and player, and it blocks a native hit in the same moment. */
    private static boolean custom(ServerLevel l, Mob b, ServerPlayer p, float dmg) {
        long now = l.getGameTime(); Long last = CUSTOM_HIT.get(p.getUUID());
        if (last != null && now - last < 20) return false;
        CUSTOM_HIT.remove(p.getUUID());
        boolean hit = p.hurt(l.damageSources().mobAttack(b), dmg);
        CUSTOM_HIT.put(p.getUUID(), now);
        return hit;
    }
    public static void filterStacked(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !isBoss(e.getSource().getEntity())) return;
        Long t = CUSTOM_HIT.get(p.getUUID());
        if (t != null && p.level().getGameTime() - t < 10) e.setCanceled(true);
    }

    private static void hitShip(ServerLevel l, SubLevel ship, Vec3 at, float dmg, int limit) {
        ShipDurability.blast(l, ship, at, 2.4, dmg, limit);
        l.playSound(null, at.x, at.y, at.z, Reg.SOUND_CRASH.get(), SoundSource.HOSTILE, 3, 0.75f);
        l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_PLANKS.defaultBlockState()), at.x, at.y + 0.5, at.z, 60, 1.2, 0.6, 1.2, 0.2);
    }

    /** Three harpoons within eight seconds drag it to the surface briefly, then it cannot be held again for a while. */
    public static void harpooned(ServerLevel l, Entity e, boolean reinforced) {
        if (stunLock > 0 || !(e instanceof Mob b) || AdventureData.get(l.getServer()).phase != Phase.COMBAT) return;
        harpoons += reinforced ? 2 : 1; harpoonWindow = 160;
        if (harpoons < 3) return;
        harpoons = 0; stunLock = 500; move = Move.REELING; moveTime = 0; b.setNoAi(true); b.noPhysics = true;
        l.playSound(null, b.getX(), b.getY(), b.getZ(), Reg.SOUND_WARNING.get(), SoundSource.HOSTILE, 4, 1.3f);
    }

    // ------------------------------------------------------------ victory

    public static void onDeath(ServerLevel l, LivingEntity e) {
        AdventureData d = AdventureData.get(l.getServer());
        if (!e.getUUID().equals(d.bossId) || d.phase != Phase.COMBAT && d.phase != Phase.EMERGING) return;
        move = Move.NONE; exposed = false;
        if (e instanceof Mob m) { m.setNoAi(false); m.noPhysics = false; }
        d.phase = Phase.DYING; d.phaseStart = d.activeTicks; d.setDirty();
    }

    private static void victory(ServerLevel l, AdventureData d) {
        d.victorySaved = true; d.bossStorm = false; d.stormStart = -1; d.rogueAt = -1; d.bossHealth = -1;
        d.phase = Phase.GATE; d.phaseStart = d.activeTicks; d.gatePos = Vec3.ZERO; lastCore = null;
        Weather.schedule(d, l.random); d.setDirty();
        clearHazards(l);
        l.getServer().saveEverything(true, false, false);
        SubLevel ship = Ships.byId(l, d.shipId);
        if (ship != null) {
            Vec3 c = Ships.worldCenter(l, d.corePos);
            ItemStack[] kit = {new ItemStack(Items.OAK_PLANKS, 6), new ItemStack(Items.STICK, 4), new ItemStack(Items.OAK_PLANKS, 6), new ItemStack(Items.STICK, 4), new ItemStack(Reg.PADDLE.get())};
            for (int i = 0; i < kit.length; i++) { double a = i * 1.257, r = (ship.boundingBox().maxX() - ship.boundingBox().minX()) / 2 + 2.5; FloatingSpawner.place(l, FloatingSpawner.debris(l, kit[i]), c.add(Math.cos(a) * r, 0, Math.sin(a) * r), Vec3.ZERO); }
        }
    }

    /** What its attacks leave behind. Its portals would go on swallowing swimmers for minutes. */
    private static final Set<String> HAZARDS = Set.of("abyss_mine", "abyss_blast", "portal_abyss_blast", "abyss_orb", "abyss_portal", "abyss_blast_portal", "dimensional_rift", "the_leviathan_tongue");
    private static void clearHazards(ServerLevel l) {
        List<Entity> gone = new ArrayList<>();
        for (Entity e : l.getAllEntities()) { ResourceLocation id = EntityType.getKey(e.getType()); if (id.getNamespace().equals("cataclysm") && HAZARDS.contains(id.getPath())) gone.add(e); }
        gone.forEach(Entity::discard);
    }

    public static boolean forceVictory(ServerLevel l, AdventureData d) {
        if (d.victorySaved) return false;
        Mob b = boss(l, d); if (b != null) b.discard();
        if (d.encounterId == null) d.encounterId = UUID.randomUUID();
        victory(l, d);
        return true;
    }

    // ------------------------------------------------------------ gate

    private static void gate(ServerLevel l, AdventureData d, ServerSubLevel ship, int t) {
        if (ship == null || t < 60) return;
        Vec3 core = Ships.worldCenter(l, d.corePos);
        if (d.gatePos == Vec3.ZERO || d.gatePos.lengthSqr() < 1) {
            if (t % 20 != 0) return;
            var bb = ship.boundingBox();
            d.gateWidth = (float) Math.max(80, Math.hypot(bb.maxX() - bb.minX(), bb.maxZ() - bb.minZ()) + 30);
            d.gateHeight = (float) Math.max(60, bb.maxY() - bb.minY() + 30);
            double yaw = ShipPhysics.shipHeading(l, d, ship);
            // straight ahead first, then swing either way until the approach is clear water
            for (int i = 0; i < 24; i++) {
                double a = yaw + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.toRadians(15);
                if (clear(l, core, a, d.gateWidth)) { openGate(l, d, core, a); return; }
            }
            return; // boxed in by land: keep trying as the ship moves
        }
        if (t % 40 == 0 && l.getEntitiesOfClass(RiftEntity.class, new AABB(d.gatePos, d.gatePos).inflate(8), RiftEntity::upright).isEmpty() && l.isPositionEntityTicking(BlockPos.containing(d.gatePos)) && l.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(BlockPos.containing(d.gatePos)))) spawnGate(l, d);
        // left far behind: form a new one ahead rather than force a long row back
        if (core.distanceTo(d.gatePos) > 320) { removeGate(l, d); d.gatePos = Vec3.ZERO; lastCore = null; d.setDirty(); return; }
        if (lastCore != null && crossed(lastCore, core, d.gatePos, d.gateYaw, d.gateWidth, d.gateHeight)) {
            d.phase = Phase.COMPLETE; d.phaseStart = d.activeTicks; d.setDirty();
            for (ServerPlayer p : l.getServer().getPlayerList().getPlayers()) { p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0, false, false)); p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false)); }
            l.playSound(null, core.x, core.y, core.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.AMBIENT, 3, 1);
        }
        lastCore = core;
    }

    private static boolean clear(ServerLevel l, Vec3 c, double yaw, float width) {
        Ocean o = Ocean.of(l);
        double fx = Math.sin(yaw), fz = Math.cos(yaw);
        for (int f = 12; f <= 130; f += 12) for (int s = -1; s <= 1; s++) {
            double off = s * Math.min(width / 2 - 4, 14 + f * 0.25), x = c.x + fx * f + fz * off, z = c.z + fz * f - fx * off;
            l.getChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
            if (o.cell(l, Mth.floor(x / Ocean.CELL), Mth.floor(z / Ocean.CELL)) < 0.7) return false;
            SubLevel there = Ships.over(l, new Vec3(x, 63, z));
            if (there != null && !there.getUniqueId().equals(AdventureData.get(l.getServer()).shipId)) return false;
        }
        return true;
    }

    private static void openGate(ServerLevel l, AdventureData d, Vec3 c, double yaw) {
        d.gatePos = new Vec3(c.x + Math.sin(yaw) * 100, WaveModel.SEA_SURFACE - 6, c.z + Math.cos(yaw) * 100);
        d.gateYaw = (float) yaw; lastCore = c; d.setDirty();
        spawnGate(l, d);
        for (ServerPlayer p : l.players()) l.playSound(null, p.blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.AMBIENT, 2, 0.6f);
        splash(l, d.gatePos, 30);
    }
    private static void spawnGate(ServerLevel l, AdventureData d) {
        RiftEntity r = new RiftEntity(Reg.RIFT.get(), l);
        r.setup(d.gateWidth, d.gateHeight, true, -1);
        r.moveTo(d.gatePos.x, d.gatePos.y, d.gatePos.z, (float) Math.toDegrees(d.gateYaw), 0);
        r.addTag(TAG); l.addFreshEntity(r);
    }
    private static void removeGate(ServerLevel l, AdventureData d) { for (RiftEntity r : l.getEntitiesOfClass(RiftEntity.class, new AABB(d.gatePos, d.gatePos).inflate(8))) r.discard(); }

    /** Swept test, so a fast ship cannot skip across the plane between two ticks. */
    public static boolean crossed(Vec3 a, Vec3 b, Vec3 gate, double yaw, double w, double h) {
        double nx = Math.sin(yaw), nz = Math.cos(yaw);
        double da = (a.x - gate.x) * nx + (a.z - gate.z) * nz, db = (b.x - gate.x) * nx + (b.z - gate.z) * nz;
        if (da == db || da > 0 == db > 0) return false;
        Vec3 p = a.lerp(b, da / (da - db)).subtract(gate);
        return Math.abs(p.x * nz - p.z * nx) <= w / 2 && p.y >= -8 && p.y <= h;
    }

    /** The End credits, for everyone online, exactly once per run. The world stays as it is. */
    private static void credits(ServerLevel l, AdventureData d) {
        d.creditsShown = true; d.setDirty();
        for (ServerPlayer p : l.getServer().getPlayerList().getPlayers()) p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.WIN_GAME, 1f));
    }

    // ------------------------------------------------------------ integrity

    /** Refuses stale copies of the boss and leftovers of finished phases when old chunks load again. */
    public static void onJoin(EntityJoinLevelEvent e, ServerLevel l) {
        if (!e.loadedFromDisk() || !e.getEntity().getTags().contains(TAG)) return;
        AdventureData d = AdventureData.get(l.getServer());
        if (e.getEntity() instanceof RiftEntity r) { if (r.upright() ? d.phase != Phase.GATE && d.phase != Phase.COMPLETE : d.phase != Phase.EMERGING) e.setCanceled(true); }
        else if (!e.getEntity().getUUID().equals(d.bossId) || d.victorySaved) e.setCanceled(true);
    }
}
