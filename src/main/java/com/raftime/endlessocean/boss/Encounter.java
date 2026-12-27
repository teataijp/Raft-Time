package com.raftime.endlessocean.boss;

import com.mojang.logging.LogUtils;
import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.entity.*;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.session.SeaData.Phase;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.block.WeaponBlock;
import com.raftime.endlessocean.block.ShipWheelBlock;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.*;

/** The fight with the Leviathan: emergence, attacks, death. Progress is stored in SeaData after every step. It is the guardian of the End temple, and only that one: see Guardian. */
public final class Encounter {
    public static final ResourceLocation LEVIATHAN = ResourceLocation.fromNamespaceAndPath("cataclysm", "the_leviathan");
    public static final String TAG = "eo_encounter";
    private enum Move { NONE, BREACH, SLAM, TAIL, WHIRLPOOL, REELING, SLIDE }
    private static Vec3 lay; private static Move move = Move.NONE; private static int moveTime, nextMove = 300, retarget, missing, harpoons, harpoonWindow, stunLock, dry;
    private static Vec3 from = Vec3.ZERO, to = Vec3.ZERO, anchor = Vec3.ZERO; private static double swing; private static UUID moveTarget;
    private static final Map<UUID, Double> THREAT = new HashMap<>(); private static final Map<UUID, Integer> FRESH = new HashMap<>();
    private static final Map<UUID, Long> CUSTOM_HIT = new HashMap<>();
    private static boolean exposed, bitten;
    /** The last place in the temple's sea with room for it, and for how long it has had nobody within reach. */
    private static Vec3 good, seen; private static int away;

    private Encounter() {}

    // ------------------------------------------------------------ size

    /** How much taller, and wider to each side, it is than Cataclysm's own (3 high, 4.5 wide). The attacks below were laid out for that one. */
    static double tall(Mob b) { return 3 * (b.getScale() - 1); }
    static double wide(Mob b) { return 2.25 * (b.getScale() - 1); }
    /** The surface attack it is in, for tests: NONE while its own mind steers it. */
    public static String doing() { return move.name(); }
    public static void clear() { move = Move.NONE; moveTime = 0; nextMove = 300; missing = 0; harpoons = 0; harpoonWindow = 0; stunLock = 0; retarget = 0; dry = away = 0; good = null; Opening.clear(); THREAT.clear(); FRESH.clear(); CUSTOM_HIT.clear(); exposed = false; }

    public static boolean isBoss(Entity e) { return e != null && !e.level().isClientSide && e.getServer() != null && (e.getUUID().equals(SeaData.get(e.getServer()).bossId) || e instanceof LivingEntity v && v.isDeadOrDying() && e.getTags().contains(TAG)); } // its loot may fall after the fight is already written off
    /** While true, Cataclysm's out-of-water immunity check is answered with "in water". */
    public static boolean isExposed(Entity e) { return exposed && isBoss(e); }
    public static void noteDamage(ServerPlayer p, float a) { if (p != null) THREAT.merge(p.getUUID(), (double) a, Double::sum); }
    public static void noteWeaponUse(ServerPlayer p) { THREAT.merge(p.getUUID(), 6.0, Double::sum); }
    public static void freshRespawn(ServerPlayer p) { FRESH.put(p.getUUID(), 200); THREAT.remove(p.getUUID()); }

    /** True while the guardian of the End temple is awake, from the first signs of it. */
    public static boolean guarding(SeaData d) { return d.phase != Phase.NONE && d.temple; }
    /** Whether this player is in the fight: from the moment it leaps, while it lives and they are within its sea. */
    public static boolean fighting(ServerPlayer p) { SeaData d = SeaData.get(p.server); return d.temple && (d.phase == Phase.COMBAT || d.phase == Phase.EMERGING && Opening.flying()) && p.isAlive() && !p.isSpectator() && p.level() == p.server.overworld() && Temple.about(p); }

    // ------------------------------------------------------------ start

    /** Wakes the guardian of the temple for somebody who came near: it leaps beside them. False while there is no room for that in the sea around them. */
    static boolean guard(ServerLevel l, SeaData d, ServerPlayer p) {
        if (d.phase != Phase.NONE || !BuiltInRegistries.ENTITY_TYPE.containsKey(LEVIATHAN)) return false; clear(); double size = 2.25 * (EOConfig.LEVIATHAN_SIZE.get() - 1);
        if (!Opening.begin(l, p, size, size)) return false; Vessel v = Fleet.under(p); Vec3 at = p.position().add(0, -30, 0);
        d.temple = true; d.arena = v == null ? null : v.id; d.phase = Phase.EMERGING; d.phaseStart = d.activeTicks; d.portalPos = d.exitPos = at; d.bossId = null; d.bossHealth = -1; d.setDirty(); return true;
    }
    /** The guardian's entrance. One that was cut short by a restart begins again when it finds somebody. */
    private static void opening(ServerLevel l, SeaData d) {
        Mob b = boss(l, d); if (b != null) loosen(b); if (b == null && d.bossId == null) { b = spawnBoss(l, d, new Vec3(d.portalPos.x, Waters.SEA - 16, d.portalPos.z)); if (b != null) { b.setNoAi(true); b.setSilent(true); Opening.bar(b, false); } }
        if (b != null) { missing = 0; seen = b.position(); } else if (++missing % 8 != 0) return; else if (missing < 200) { // its patch of sea has left the world: it goes on from beside them, and the lost copy is refused should it ever load
            LogUtils.getLogger().info("The guardian was lost at {} during its entrance (loaded {}, ticking {}), it goes on", seen, seen != null && l.hasChunkAt(BlockPos.containing(seen)), seen != null && l.isPositionEntityTicking(BlockPos.containing(seen))); Vec3 at = Opening.beside(); if (at != null) d.portalPos = at; d.bossId = null; return; }
        Boolean done = b == null || b.isDeadOrDying() ? null : Opening.tick(l, d, b); if (done == null) { if (b != null) b.discard(); rest(l, d); return; } if (!done) return;
        b.noPhysics = false; b.setNoAi(false); b.setInvulnerable(false); b.setSilent(false); d.phase = Phase.COMBAT; d.phaseStart = d.activeTicks; d.setDirty(); nextMove = 200; retarget = 16; good = b.position();
    }
    /** The ship it fights: the one it began with while that is afloat, otherwise the nearest with people aboard. */
    private static ServerSubLevel pick(ServerLevel l, SeaData d, Vec3 from) {
        Vessel v = Fleet.of(l).get(d.arena); if (v != null && !v.sinking && v.at.distanceTo(from) < 300 && v.sub(l) != null) return v.sub(l);
        for (Vessel o : Fleet.of(l).near(l, from, 200)) if (!o.sinking && !o.crew.isEmpty()) { d.arena = o.id; d.setDirty(); return o.sub(l); }
        return null;
    }
    static Vec3 core(ServerLevel l, SubLevel ship) { Vessel v = Fleet.of(ship); return v == null ? new Vec3(ship.logicalPose().position().x, ship.logicalPose().position().y, ship.logicalPose().position().z) : Ships.worldCenter(l, v.heart(ship)); }

    /** Deep water with room for it, near a point but not under it, or null. */
    private static Vec3 nearby(ServerLevel l, Vec3 c) { return Waters.find(l, c, 24, 72, 9); }

    // ------------------------------------------------------------ driving

    public static void tick(ServerLevel l, SeaData d) {
        if (d.phase == Phase.NONE) return; if (!d.temple) { dismiss(l, d); return; } // a fight of an older version, away from the temple
        Mob now = boss(l, d); ServerSubLevel ship = pick(l, d, now != null ? now.position() : d.exitPos);
        FRESH.replaceAll((k, v) -> v - 1); FRESH.values().removeIf(v -> v <= 0);
        long t = d.activeTicks - d.phaseStart;
        switch (d.phase) {
            case EMERGING -> opening(l, d);
            case COMBAT -> combat(l, d, ship);
            case DYING -> {
                exposed = false;
                Entity b = d.bossId == null ? null : l.getEntity(d.bossId);
                if (t > 40 && (b == null || b.isRemoved()) || t > 240) { if (b != null) b.discard(); victory(l, d); }
            }
            default -> {}
        }
    }

    private static Mob spawnBoss(ServerLevel l, SeaData d, Vec3 at) {
        Entity e = BuiltInRegistries.ENTITY_TYPE.get(LEVIATHAN).create(l);
        if (!(e instanceof Mob m)) return null;
        m.moveTo(at.x, at.y, at.z, 0, 0);
        m.finalizeSpawn(l, l.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null);
        m.setPersistenceRequired(); m.addTag(TAG); Guardian.mark(m);
        d.bossId = m.getUUID(); d.setDirty(); // recorded before joining so the join check accepts it
        if (d.bossHealth > 0) m.setHealth((float) d.bossHealth);
        l.addFreshEntity(m);
        return m;
    }

    private static Mob boss(ServerLevel l, SeaData d) { return d.bossId != null && l.getEntity(d.bossId) instanceof Mob m && !m.isRemoved() ? m : null; }

    /** During its attacks it passes through everything, and then nobody tells it that a ship it once touched is gone: the next step would stop the server ("Body has been removed"). */
    private static void loosen(Mob b) {
        if (!(b instanceof dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension m)) return; if (m.sable$getTrackingSubLevel() != null && m.sable$getTrackingSubLevel().isRemoved()) m.sable$setTrackingSubLevel(null); var c = m.sable$getCollisionInfo(); if (c == null || c.firstCollisions == null || c.firstCollisions.isEmpty()) return;
        if (b.noPhysics) c.firstCollisions.clear(); else c.firstCollisions.keySet().removeIf(SubLevel::isRemoved);
    }
    static void place(Mob b, Vec3 p) {
        if (b.level() instanceof ServerLevel l) { if (!l.isPositionEntityTicking(BlockPos.containing(p))) return; int deep = Waters.depth(l, p.x, p.z); if (deep > 3 && p.y < Waters.SEA - deep + .5) p = new Vec3(p.x, Waters.SEA - deep + .5, p.z); } // never under the seabed
        Vec3 v = p.subtract(b.position());
        if (v.horizontalDistanceSqr() > 1e-4) { float y = (float) Math.toDegrees(Math.atan2(-v.x, v.z)); b.setYRot(y); b.yBodyRot = y; b.yHeadRot = y; }
        b.setXRot((float) Mth.clamp(-Math.toDegrees(Math.atan2(v.y, Math.max(0.01, v.horizontalDistance()))), -70, 70));
        b.setPos(p); b.setDeltaMovement(Vec3.ZERO); b.hasImpulse = true;
    }

    /** Particles that are seen from as far as the beast itself, also by a camera high above the ship: the game would stop at 32 blocks. */
    static void spray(ServerLevel l, net.minecraft.core.particles.ParticleOptions o, Vec3 p, int n, double x, double y, double z, double v) { for (ServerPlayer q : l.players()) if (q.distanceToSqr(p) < 200 * 200) l.sendParticles(q, o, true, p.x, p.y, p.z, n, x, y, z, v); }
    static void foam(ServerLevel l, Vec3 p, int n) { double y = Ocean.of(l).surface(l, p.x, p.z, 0); spray(l, ParticleTypes.CLOUD, new Vec3(p.x, y + .4, p.z), 1, .5, .2, .5, .02); spray(l, ParticleTypes.SPLASH, new Vec3(p.x, y + .4, p.z), n * 2, .8, .4, .8, .3); }
    static void splash(ServerLevel l, Vec3 p, double r) {
        double y = Ocean.of(l).surface(l, p.x, p.z, 0);
        spray(l, ParticleTypes.SPLASH, new Vec3(p.x, y + 0.5, p.z), 500, r / 2, 1.5, r / 2, 1);
        spray(l, ParticleTypes.CLOUD, new Vec3(p.x, y + 1.5, p.z), 120, r / 3, 2, r / 3, 0.12);
        l.playSound(null, p.x, y, p.z, Reg.SOUND_BIG_SPLASH.get(), SoundSource.HOSTILE, 5, 0.8f);
    }

    // ------------------------------------------------------------ combat

    private static void combat(ServerLevel l, SeaData d, ServerSubLevel ship) {
        Mob b = boss(l, d);
        if (b == null) {
            // unloaded or lost: bring it back near the crew with the health it had. The old copy is refused if it ever loads.
            if (++missing > 100) {
                missing = 0;
                Vec3 w = nearby(l, focus(l, ship, d.exitPos));
                if (w != null) { Mob n = spawnBoss(l, d, w.add(0, -11, 0)); move = Move.NONE; if (n != null) surface(l, n, w); }
            }
            return;
        }
        missing = 0; loosen(b);
        if (b.isDeadOrDying()) return;
        Guardian.mark(b);
        // wounds stay: whatever tries to heal it, its health only ever goes down
        if (d.bossHealth > 0 && b.getHealth() > d.bossHealth) b.setHealth((float) d.bossHealth);
        d.bossHealth = b.getHealth();
        THREAT.replaceAll((k, v) -> v * 0.997);
        if (b.isInvulnerable()) b.setInvulnerable(false); // saved with it when the server stopped during the emergence
        if (move == Move.NONE) {
            if (b.isNoAi()) { b.setNoAi(false); b.noPhysics = false; }
            if (b.isSilent()) b.setSilent(false); Opening.after(l, b); shepherd(l, b, ship);
        }
        if (--retarget <= 0) { retarget = 80 + l.random.nextInt(80); ServerPlayer p = choose(l, b, ship); if (p != null) { if (!p.isCreative()) b.setTarget(p); Vessel v = Fleet.under(p); if (v != null && !v.id.equals(d.arena)) { d.arena = v.id; d.setDirty(); } } }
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
            case SLIDE -> slide(l, b);
            default -> {}
        }
    }

    private static int reach() { return EOConfig.LEASH.get(); }

    /** What it fights around in the temple's sea: the ship, or whoever is nearest. */
    private static Vec3 focus(ServerLevel l, SubLevel ship, Vec3 or) {
        if (ship != null && Fleet.of(ship) != null && !Fleet.of(ship).crew.isEmpty()) return core(l, ship); ServerPlayer n = null; for (ServerPlayer p : l.players()) if (Temple.about(p) && !p.isSpectator() && p.isAlive() && (n == null || p.distanceToSqr(or) < n.distanceToSqr(or))) n = p; return n == null ? or : n.position();
    }
    /** Comes up at a place in the open: how it changes its ground, always in deep water and beside people, never over them. */
    private static void surface(ServerLevel l, Mob b, Vec3 w) {
        Vec3 to = w; for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6; Vec3 q = w.add(Math.cos(a) * 24, 0, Math.sin(a) * 24); if (deep(l, q) && Waters.open(l, w, q, 8) && Waters.clear(l, w, q, 6 + wide(b))) { to = q; break; } }
        if (b.getY() > Waters.SEA - 6) splash(l, b.position(), 6); double low = tall(b); move = Move.BREACH; moveTime = 0; bitten = true; moveTarget = null; b.setNoAi(true); b.noPhysics = true; from = new Vec3(w.x, WaveModel.SEA_SURFACE - 9 - low, w.z); to = new Vec3(to.x, from.y, to.z); Encounter.to = to; place(b, from.add(0, -5, 0)); good = null; away = dry = 0;
        l.playSound(null, w.x, Waters.SEA, w.z, Reg.SOUND_WARNING.get(), SoundSource.HOSTILE, 4, .8f);
    }
    /** Between its attacks Cataclysm's own mind steers it. This keeps that in the water: never ashore, on a deck, in rock or under the bed, near the people it fights, and back with a new surfacing when it has lost them. */
    private static void shepherd(ServerLevel l, Mob b, SubLevel ship) {
        if (!b.isInWater() && slip(l, b)) return;
        Vec3 p = b.position(), c = focus(l, ship, p), v = b.getDeltaMovement(); double high = b.getBbHeight(), r = 2 + b.getBbWidth() / 2; int deep = Waters.least(l, p.x, p.z, r); boolean fits = deep >= Math.min(Waters.DEPTHS[2], high + 5);
        if (fits) good = p; else if (good != null && good.distanceTo(p) < 24) { b.setPos(p = new Vec3(good.x, p.y, good.z)); v = new Vec3(-v.x * .4, v.y, -v.z * .4); deep = Waters.least(l, p.x, p.z, r); } else { Vec3 w = nearby(l, c); if (w != null) surface(l, b, w); return; }
        double bed = Waters.SEA - deep + .5, crown = Waters.SEA - high * .55; if (p.y < bed) { b.setPos(p = new Vec3(p.x, bed, p.z)); v = new Vec3(v.x, Math.max(v.y, 0), v.z); }
        if (p.y > crown) v = new Vec3(v.x, Math.min(v.y, p.y > Waters.SEA ? -.25 : -.08), v.z); // half of it may show, not more
        Vec3 out = p.subtract(c).multiply(1, 0, 1); double far = out.length(), soft = reach() * .8; if (far > soft && !c.equals(p)) v = v.subtract(out.scale(.05 / far * Math.min(3, far / soft))); b.setDeltaMovement(v); b.hasImpulse = true;
        dry = b.isInWater() ? 0 : dry + (p.equals(lay) ? 5 : 1); /* one that lies still up there does not wait */ lay = p; away = far > reach() * 1.15 ? away + 1 : 0; if (dry < 50 && away < 120) return; away = dry = 0; Vec3 w = nearby(l, c); if (w != null && (!b.isInWater() || w.subtract(c).horizontalDistance() < far - 12)) surface(l, b, w);
    }

    /** Left lying on a hull after a leap: over the nearest side with open water behind it, then down. False when it lies on none. */
    private static boolean slip(ServerLevel l, Mob b) {
        var a = b.getBoundingBox(); Vec3 p = b.position(), best = null; double m = 3 + a.getXsize() / 2, least = 1e9;
        for (Vessel x : Fleet.of(l).loaded(l)) {
            SubLevel s = x.sub(l); if (s == null) continue; var q = s.boundingBox();
            if (a.maxX < q.minX() || a.minX > q.maxX() || a.maxZ < q.minZ() || a.minZ > q.maxZ() || a.minY > q.maxY() + 1.5 || a.maxY < q.minY()) continue;
            Vec3[] sides = {new Vec3(q.minX() - m, p.y, p.z), new Vec3(q.maxX() + m, p.y, p.z), new Vec3(p.x, p.y, q.minZ() - m), new Vec3(p.x, p.y, q.maxZ() + m)};
            for (Vec3 w : sides) { double d = w.distanceTo(p) + (deep(l, w) && Waters.clear(l, w, w, wide(b) + 1) ? 0 : 500); if (d < least) { least = d; best = w; } }
        }
        if (best == null) return false;
        move = Move.SLIDE; moveTime = 0; b.setNoAi(true); b.noPhysics = true; from = p; to = new Vec3(best.x, WaveModel.SEA_SURFACE - 9 - tall(b), best.z); dry = 0; return true;
    }
    /** Level until its middle is over the side, so that it does not sink through the deck, then head first under water. */
    private static void slide(ServerLevel l, Mob b) {
        double go = Math.max(8, from.subtract(to).horizontalDistance() / 1.3), k = Math.min(1, moveTime / go), f = Mth.clamp((moveTime - go * .6) / 12, 0, 1);
        exposed = true; double was = b.getY(); place(b, new Vec3(Mth.lerp(k, from.x, to.x), Mth.lerp(f * f, from.y, to.y), Mth.lerp(k, from.z, to.z)));
        if (was > Waters.SEA && b.getY() <= Waters.SEA) splash(l, b.position(), 8);
        if (k >= 1 && f >= 1) finish(l, b);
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

    /** For tests: whatever it is doing ends here. */
    public static void rest(ServerLevel l, Mob b) { finish(l, b); }
    private static void finish(ServerLevel l, Mob b) {
        move = Move.NONE; moveTime = 0; exposed = false; b.noPhysics = false; b.setNoAi(false);
        nextMove = 20 * Mth.nextInt(l.random, EOConfig.BREACH_MIN.get(), Math.max(EOConfig.BREACH_MIN.get(), EOConfig.BREACH_MAX.get()));
    }

    /** Weighted by recent damage, closeness, swimming, steering and gunnery. Fresh respawns are mostly ignored. */
    private static ServerPlayer choose(ServerLevel l, Mob b, SubLevel ship) { ServerPlayer p = choose(l, b, ship, false); return p != null ? p : choose(l, b, ship, true); }
    /** idle: people in creative mode. It shows itself to them, and hurts neither them nor their ship. */
    private static ServerPlayer choose(ServerLevel l, Mob b, SubLevel ship, boolean idle) {
        List<ServerPlayer> all = new ArrayList<>(); List<Double> w = new ArrayList<>(); double sum = 0;
        for (ServerPlayer p : l.players()) {
            if (!p.isAlive() || p.isCreative() != idle || p.isSpectator() || p.distanceTo(b) > 220 || !Temple.about(p)) continue;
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

    private static void plan(ServerLevel l, SeaData d, SubLevel ship, Mob b) {
        ServerPlayer p = choose(l, b, ship);
        if (p == null) { nextMove = 60; return; }
        if (b.isVehicle()) { nextMove = 20; return; } // it is holding someone: let that attack end first
        { Vessel v = Fleet.under(p); if (v != null && v.sub(l) != null) { ship = v.sub(l); d.arena = v.id; } else if (ship != null && Ships.under(p) != ship) ship = null; }
        moveTarget = p.getUUID();
        boolean aboard = ship != null && Ships.under(p) == ship;
        int r = l.random.nextInt(100);
        move = breachOnly || r < 45 || !aboard && r < 80 ? Move.BREACH : !aboard ? Move.WHIRLPOOL : r < 62 ? Move.SLAM : r < 82 ? Move.TAIL : Move.WHIRLPOOL;
        moveTime = 0; bitten = false; b.setNoAi(true); b.noPhysics = true;
        Vec3 t = p.position();
        // start and end clear of the hull, over deep water if any direction offers it
        Vec3 side = Vec3.ZERO; double near = 0, away = 0; boolean fits = false;
        for (int i = 0; i < 12; i++) {
            double a = l.random.nextDouble() * Math.PI * 2;
            side = new Vec3(Math.cos(a), 0, Math.sin(a));
            near = past(ship, t, side, wide(b), move == Move.BREACH ? aboard ? 15 : 9 : move == Move.TAIL ? 5 : 13);
            away = past(ship, t, side.scale(-1), wide(b), aboard ? 17 : 10);
            if (deep(l, t.add(side.scale(near))) && (move != Move.BREACH || deep(l, t.subtract(side.scale(away))))) { fits = move != Move.BREACH || Waters.open(l, t.add(side.scale(near)), t.subtract(side.scale(away)), 5); if (fits) break; }
        }
        if (!fits) { Vec3 w = Waters.find(l, t, 16, 72, 8); if (w != null) surface(l, b, w); else { finish(l, b); nextMove = 60; } return; } // too close to land for that: it only shows itself
        double sea = WaveModel.SEA_SURFACE, low = tall(b); // deep enough that its back stays under
        switch (move) {
            case BREACH -> { from = new Vec3(t.x, sea - 9 - low, t.z).add(side.scale(near)); to = new Vec3(t.x, sea - 8 - low, t.z).subtract(side.scale(away)); }
            case SLAM -> { Vec3 c = core(l, ship); from = new Vec3(c.x, sea - 13 - low, c.z); to = from; }
            case TAIL -> { from = new Vec3(t.x, sea - 8 - low, t.z).add(side.scale(near + 4)); to = new Vec3(t.x, sea - 0.5 - low * 0.5, t.z).add(side.scale(near)); swing = near + 8; }
            default -> { from = new Vec3(t.x, sea - 7 - low, t.z).add(side.scale(near)); to = from; }
        }
        if (ship != null) anchor = core(l, ship);
        l.playSound(null, from.x, sea, from.z, Reg.SOUND_WARNING.get(), SoundSource.HOSTILE, 4, 0.8f);
    }

    private static boolean deep(ServerLevel l, Vec3 p) { return Waters.least(l, p.x, p.z, 7) >= Waters.DEPTHS[2] && Waters.clear(l, p, p, 3); }

    /** Distance from a point along a direction, at least min, that lies clear of the hull for a body this much wider than usual. */
    private static double past(SubLevel ship, Vec3 p, Vec3 dir, double wide, double min) {
        min += wide;
        if (ship == null) return min;
        var bb = ship.boundingBox(); double r = min;
        for (; r < 60; r += 2) { double x = p.x + dir.x * r, z = p.z + dir.z * r; if (x < bb.minX() - 4 - wide || x > bb.maxX() + 4 + wide || z < bb.minZ() - 4 - wide || z > bb.maxZ() + 4 + wide) break; }
        return r;
    }

    static void bubbles(ServerLevel l, Vec3 at, int n) {
        double y = Ocean.of(l).surface(l, at.x, at.z, 0);
        spray(l, ParticleTypes.BUBBLE_COLUMN_UP, new Vec3(at.x, y - 1.5, at.z), n, 1.8, 0.8, 1.8, 0.2);
        spray(l, ParticleTypes.BUBBLE_POP, new Vec3(at.x, y + 0.15, at.z), n, 1.8, 0.05, 1.8, 0.02);
        spray(l, ParticleTypes.SPLASH, new Vec3(at.x, y + 0.2, at.z), n, 1.6, 0.1, 1.6, 0.1);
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

    private static void slam(ServerLevel l, SeaData d, SubLevel ship, Mob b) {
        if (ship == null) { finish(l, b); return; }
        Vec3 c = core(l, ship);
        Vec3 low = new Vec3(c.x, from.y, c.z), high = new Vec3(c.x, Math.min(WaveModel.SEA_SURFACE, ship.boundingBox().minY()) - 3.2 - tall(b), c.z);
        if (moveTime < WARN) { bubbles(l, c.add(l.random.nextGaussian() * 3, 0, l.random.nextGaussian() * 3), 10); place(b, b.position().lerp(low, 0.14)); return; }
        double k = Math.min(1, (moveTime - WARN) / 9.0);
        exposed = true;
        // up into the keel, a moment there, then down a little so it is not left against the hull
        place(b, low.lerp(high, k).subtract(0, 3 * Mth.clamp((moveTime - WARN - 25) / 15.0, 0, 1), 0));
        if (moveTime == WARN + 9) {
            hitShip(l, ship, new Vec3(c.x, ship.boundingBox().minY() + 0.5, c.z).add(l.random.nextGaussian() * 1.5, 0, l.random.nextGaussian() * 1.5), EOConfig.SHIP_HIT.get().floatValue(), 10);
            Vessel v = Fleet.of(ship); if (v != null) { ShipPhysics.shove(v, -v.motion.vx * 0.6, -v.motion.vz * 0.6, (l.random.nextBoolean() ? 1 : -1) * 0.5); }
            for (ServerPlayer p : l.players()) if (Ships.under(p) == ship) { p.push(0, 0.55, 0); p.hurtMarked = true; }
            l.playSound(null, c.x, c.y, c.z, Reg.SOUND_CRASH.get(), SoundSource.HOSTILE, 4, 0.6f);
        }
        if (moveTime > WARN + 45) finish(l, b);
    }

    private static void tail(ServerLevel l, SeaData d, SubLevel ship, Mob b) {
        // keeps pace with the ship, so the bubbles mark where the blow really falls
        if (ship != null) { Vec3 c = core(l, ship), run = c.subtract(anchor).multiply(1, 0, 1); from = from.add(run); to = to.add(run); anchor = c; }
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

    private static void whirl(ServerLevel l, SeaData d, SubLevel ship, Mob b) {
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
        Vessel v = Fleet.of(ship); if (v != null && v.crew.stream().allMatch(ServerPlayer::isCreative)) return; // nobody aboard, or only somebody looking on
        ShipDurability.blast(l, ship, at, 2.4, dmg, limit, ShipDurability.Cause.CREATURE);
        l.playSound(null, at.x, at.y, at.z, Reg.SOUND_CRASH.get(), SoundSource.HOSTILE, 3, 0.75f);
        l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_PLANKS.defaultBlockState()), at.x, at.y + 0.5, at.z, 60, 1.2, 0.6, 1.2, 0.2);
    }

    /** Three harpoons within eight seconds drag it to the surface briefly, then it cannot be held again for a while. */
    public static void harpooned(ServerLevel l, Entity e, boolean reinforced) {
        if (stunLock > 0 || !(e instanceof Mob b) || SeaData.get(l.getServer()).phase != Phase.COMBAT) return;
        harpoons += reinforced ? 2 : 1; harpoonWindow = 160;
        if (harpoons < 3) return;
        harpoons = 0; stunLock = 500; move = Move.REELING; moveTime = 0; b.setNoAi(true); b.noPhysics = true;
        l.playSound(null, b.getX(), b.getY(), b.getZ(), Reg.SOUND_WARNING.get(), SoundSource.HOSTILE, 4, 1.3f);
    }

    // ------------------------------------------------------------ victory

    public static void onDeath(ServerLevel l, LivingEntity e) {
        SeaData d = SeaData.get(l.getServer());
        if (!e.getUUID().equals(d.bossId) || d.phase != Phase.COMBAT && d.phase != Phase.EMERGING) return;
        move = Move.NONE; exposed = false;
        if (e instanceof Mob m) { m.setNoAi(false); m.noPhysics = false; }
        d.phase = Phase.DYING; d.phaseStart = d.activeTicks; d.setDirty(); fallen = e.position(); quiet = l.getGameTime() + 600;
    }
    private static Vec3 fallen; private static long quiet;
    /** Things of Cataclysm's that turn up where it died, without anyone having thrown them. Its trophies are not to be had here, whichever way they are handed out. */
    static boolean spoils(ServerLevel l, Entity e) {
        if (fallen == null || l.getGameTime() > quiet || l.getGameTime() < quiet - 600) { fallen = null; return false; } SeaData d = SeaData.get(l.getServer()); Mob b = boss(l, d); if (b != null) fallen = b.position();
        return e instanceof net.minecraft.world.entity.item.ItemEntity i && i.getOwner() == null && i.position().distanceTo(fallen) < 32 && BuiltInRegistries.ITEM.getKey(i.getItem().getItem()).getNamespace().equals("cataclysm");
    }

    private static void victory(ServerLevel l, SeaData d) { boolean won = d.temple; rest(l, d); d.beaten++; if (won) Temple.won(l); }
    /** Everything back to quiet water. */
    private static void rest(ServerLevel l, SeaData d) {
        d.bossStorm = false; d.bossHealth = -1; d.phase = Phase.NONE; d.phaseStart = d.activeTicks; d.arena = d.bossId = null; d.temple = false; d.setDirty(); clear(); clearHazards(l, d.exitPos);
    }

    /** What its attacks leave behind. Its portals would go on swallowing swimmers for minutes. */
    private static final Set<String> HAZARDS = Set.of("abyss_mine", "abyss_blast", "portal_abyss_blast", "abyss_orb", "abyss_portal", "abyss_blast_portal", "dimensional_rift", "the_leviathan_tongue");
    private static void clearHazards(ServerLevel l, Vec3 near) {
        if (near == null) return; // those of a wild Leviathan somewhere else are none of our business
        List<Entity> gone = new ArrayList<>();
        for (Entity e : l.getAllEntities()) { ResourceLocation id = EntityType.getKey(e.getType()); if (id.getNamespace().equals("cataclysm") && HAZARDS.contains(id.getPath()) && e.position().distanceTo(near) < 400) gone.add(e); }
        gone.forEach(Entity::discard);
    }

    /** Ends the fight at once: everybody has gone, or an operator says so. */
    public static boolean dismiss(ServerLevel l, SeaData d) {
        if (d.phase == Phase.NONE) return false;
        Mob b = boss(l, d); if (b != null) b.discard();
        rest(l, d); return true;
    }

    // ------------------------------------------------------------ integrity

    /** Refuses stale copies of the boss and leftovers of finished phases when old chunks load again. */
    public static void onJoin(EntityJoinLevelEvent e, ServerLevel l) {
        if (!e.loadedFromDisk() || !e.getEntity().getTags().contains(TAG)) return;
        SeaData d = SeaData.get(l.getServer());
        if (e.getEntity() instanceof RiftEntity || d.phase == Phase.NONE || !e.getEntity().getUUID().equals(d.bossId)) e.setCanceled(true);
    }
}
