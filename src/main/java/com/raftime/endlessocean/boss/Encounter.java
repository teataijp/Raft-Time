package com.raftime.endlessocean.boss;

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

/** The fight with the Leviathan: emergence, attacks, death. Progress is stored in SeaData after every step. Whoever guards a place with it calls begin. */
public final class Encounter {
    public static final ResourceLocation LEVIATHAN = ResourceLocation.fromNamespaceAndPath("cataclysm", "the_leviathan");
    public static final String TAG = "eo_encounter";
    private static final int ASCEND = 60, ARC = 110, LAND = 165;

    private enum Move { NONE, BREACH, SLAM, TAIL, WHIRLPOOL, REELING }
    private static Move move = Move.NONE; private static int moveTime, nextMove = 300, retarget, missing, harpoons, harpoonWindow, stunLock, dry;
    private static Vec3 from = Vec3.ZERO, to = Vec3.ZERO, anchor = Vec3.ZERO; private static double swing; private static UUID moveTarget;
    private static final Map<UUID, Double> THREAT = new HashMap<>(); private static final Map<UUID, Integer> FRESH = new HashMap<>();
    private static final Map<UUID, Long> CUSTOM_HIT = new HashMap<>();
    private static boolean exposed, bitten;
    /** The last place in the temple's sea with room for it, and for how long it has had nobody within reach. */
    private static Vec3 good; private static int away;

    private Encounter() {}

    // ------------------------------------------------------------ size

    /** How much taller, and wider to each side, it is than Cataclysm's own (3 high, 4.5 wide). The attacks below were laid out for that one. */
    static double tall(Mob b) { return 3 * (b.getScale() - 1); }
    static double wide(Mob b) { return 2.25 * (b.getScale() - 1); }
    private static void grow(Mob b) {
        var size = b.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (size != null && size.getBaseValue() != EOConfig.LEVIATHAN_SIZE.get()) { size.setBaseValue(EOConfig.LEVIATHAN_SIZE.get()); b.refreshDimensions(); }
    }

    /** The surface attack it is in, for tests: NONE while its own mind steers it. */
    public static String doing() { return move.name(); }
    public static void clear() { move = Move.NONE; moveTime = 0; nextMove = 300; missing = 0; harpoons = 0; harpoonWindow = 0; stunLock = 0; retarget = 0; dry = away = 0; good = null; Opening.clear(); THREAT.clear(); FRESH.clear(); CUSTOM_HIT.clear(); exposed = false; }

    public static boolean isBoss(Entity e) { return e != null && !e.level().isClientSide && e.getServer() != null && (e.getUUID().equals(SeaData.get(e.getServer()).bossId) || e instanceof LivingEntity v && v.isDeadOrDying() && e.getTags().contains(TAG)); } // its loot may fall after the fight is already written off
    /** While true, Cataclysm's out-of-water immunity check is answered with "in water". */
    public static boolean isExposed(Entity e) { return exposed && isBoss(e); }
    public static void noteDamage(ServerPlayer p, float a) { if (p != null) THREAT.merge(p.getUUID(), (double) a, Double::sum); }
    public static void noteWeaponUse(ServerPlayer p) { THREAT.merge(p.getUUID(), 6.0, Double::sum); }
    public static void freshRespawn(ServerPlayer p) { FRESH.put(p.getUUID(), 200); THREAT.remove(p.getUUID()); }

    /** True while the guardian of the End temple is awake: the ring sea is its arena then, instead of the water around a ship. */
    public static boolean guarding(SeaData d) { return d.phase != Phase.NONE && d.temple; }
    private static boolean ring;
    /** True for somebody the guardian fights: from its leap until it is dead, as long as they are near its island. */
    public static boolean fighting(ServerPlayer p) {
        SeaData d = SeaData.get(p.server); if (!guarding(d) || !p.isAlive() || p.level() != p.server.overworld() || !(d.phase == Phase.COMBAT || d.phase == Phase.EMERGING && Opening.leapt())) return false;
        Entity b = d.bossId == null ? null : p.serverLevel().getEntity(d.bossId); return b instanceof LivingEntity v && !v.isDeadOrDying() && b.distanceTo(p) < 200;
    }

    // ------------------------------------------------------------ start

    /** Wakes the guardian of the temple for somebody who came near: it leaps beside them. False while there is no room for that in the sea around them. */
    static boolean guard(ServerLevel l, SeaData d, ServerPlayer p) {
        if (d.phase != Phase.NONE || !BuiltInRegistries.ENTITY_TYPE.containsKey(LEVIATHAN)) return false; clear(); double size = 2.25 * (EOConfig.LEVIATHAN_SIZE.get() - 1);
        if (!Opening.begin(l, p, size, size)) return false; Vessel v = Fleet.under(p); Vec3 at = p.position().add(0, -30, 0);
        d.temple = ring = true; d.arena = v == null ? null : v.id; d.phase = Phase.EMERGING; d.phaseStart = d.activeTicks; d.portalPos = d.exitPos = at; d.bossId = null; d.bossHealth = -1; d.setDirty(); return true;
    }
    /** The guardian's entrance. One that was cut short by a restart begins again when it finds somebody. */
    private static void opening(ServerLevel l, SeaData d) {
        Mob b = boss(l, d); if (b == null && d.bossId == null) { b = spawnBoss(l, d, new Vec3(d.portalPos.x, Waters.SEA - 16, d.portalPos.z)); if (b != null) { b.setNoAi(true); b.setSilent(true); Opening.bar(b, false); } }
        Boolean done = b == null || b.isDeadOrDying() ? null : Opening.tick(l, d, b); if (done == null) { if (b != null) b.discard(); rest(l, d); return; } if (!done) return;
        b.noPhysics = false; b.setNoAi(false); b.setInvulnerable(false); b.setSilent(false); d.phase = Phase.COMBAT; d.phaseStart = d.activeTicks; d.setDirty(); nextMove = 200; retarget = 16; good = b.position();
    }
    private static void rise(ServerLevel l, SeaData d, Vec3 portal, Vec3 exit) {
        d.phase = Phase.EMERGING; d.phaseStart = d.activeTicks; d.portalPos = portal; d.exitPos = exit; d.bossId = null; d.bossHealth = -1; d.setDirty(); clear();
        for (ServerPlayer p : l.players()) if (p.distanceToSqr(portal) < 400 * 400) l.playSound(null, p.blockPosition(), Reg.SOUND_ROAR.get(), SoundSource.HOSTILE, 5f, 0.6f);
        rift(l, portal.add(0, 1, 0), 3, 3, false, LAND);
    }

    /** Wakes the Leviathan at a point near the sea. The ship closest by becomes the middle of its arena. False without deep water or while one is about. */
    public static boolean begin(ServerLevel l, SeaData d, Vec3 portal) {
        if (d.phase != Phase.NONE || !BuiltInRegistries.ENTITY_TYPE.containsKey(LEVIATHAN) || !Ocean.of(l).appliesTo(l)) return false;
        ServerSubLevel crew = pick(l, d, portal);
        Vec3 exit = crew == null ? null : nearby(l, core(l, crew));
        if (exit == null) exit = deepWater(l, portal, 26, 150);
        if (exit == null) return false;
        d.temple = ring = false; rise(l, d, portal, exit); return true;
    }

    /** The ship it fights: the one it began with while that is afloat, otherwise the nearest with people aboard. */
    private static ServerSubLevel pick(ServerLevel l, SeaData d, Vec3 from) {
        Vessel v = Fleet.of(l).get(d.arena); if (v != null && !v.sinking && v.at.distanceTo(from) < 300 && v.sub(l) != null) return v.sub(l);
        for (Vessel o : Fleet.of(l).near(l, from, 200)) if (!o.sinking && !o.crew.isEmpty()) { d.arena = o.id; d.setDirty(); return o.sub(l); }
        return null;
    }
    static Vec3 core(ServerLevel l, SubLevel ship) { Vessel v = Fleet.of(ship); return v == null ? new Vec3(ship.logicalPose().position().x, ship.logicalPose().position().y, ship.logicalPose().position().z) : Ships.worldCenter(l, v.heart(ship)); }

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
    private static Vec3 nearby(ServerLevel l, Vec3 c) { if (ring) return Waters.find(l, c, 24, 72, 9); int max = reach() - 8; return deepWater(l, c, Math.min(22, max), max); }

    // ------------------------------------------------------------ driving

    public static void tick(ServerLevel l, SeaData d) {
        if (d.phase == Phase.NONE) return; ring = d.temple;
        Mob now = boss(l, d); ServerSubLevel ship = pick(l, d, now != null ? now.position() : d.exitPos);
        FRESH.replaceAll((k, v) -> v - 1); FRESH.values().removeIf(v -> v <= 0);
        long t = d.activeTicks - d.phaseStart;
        switch (d.phase) {
            case EMERGING -> { if (ring) opening(l, d); else emerge(l, d, ship, (int) t); }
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
        m.setPersistenceRequired(); m.addTag(TAG); grow(m);
        d.bossId = m.getUUID(); d.setDirty(); // recorded before joining so the join check accepts it
        if (d.bossHealth > 0) m.setHealth((float) d.bossHealth);
        l.addFreshEntity(m);
        return m;
    }

    private static Mob boss(ServerLevel l, SeaData d) { return d.bossId != null && l.getEntity(d.bossId) instanceof Mob m && !m.isRemoved() ? m : null; }

    private static void emerge(ServerLevel l, SeaData d, ServerSubLevel ship, int t) {
        Vec3 portal = d.portalPos;
        if (!l.isPositionEntityTicking(BlockPos.containing(portal))) { d.phaseStart++; return; } // just restarted: wait for the place
        if (t % 2 == 0) l.sendParticles(ParticleTypes.PORTAL, portal.x, portal.y + 1, portal.z, 20, 1.2, 1, 1.2, 0.6);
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
            Vessel v = Fleet.of(ship); double yaw = v.yaw, run = v.speed() * (LAND - ARC) / 20.0;
            Vec3 e = nearby(l, core(l, ship).add(Math.sin(yaw) * run, 0, Math.cos(yaw) * run));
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

    static void place(Mob b, Vec3 p) {
        if (ring && b.level() instanceof ServerLevel l) { int deep = Waters.depth(l, p.x, p.z); if (deep > 3 && p.y < Waters.SEA - deep + .5) p = new Vec3(p.x, Waters.SEA - deep + .5, p.z); } // never under the seabed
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
                Vec3 at = ring ? focus(l, ship, d.exitPos) : ship != null ? core(l, ship) : l.players().isEmpty() ? null : l.players().get(0).position();
                Vec3 w = at == null ? null : nearby(l, at);
                if (w == null && at != null && !ring) w = deepWater(l, at, reach(), 120);
                if (w != null) { Mob n = spawnBoss(l, d, w.add(0, -5 - (ring ? 6 : 0), 0)); move = Move.NONE; if (ring && n != null) surface(l, n, w); }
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
        Vec3 c = ship != null ? core(l, ship) : b.position();
        if (b.isInvulnerable()) b.setInvulnerable(false); // saved with it when the server stopped during the emergence
        if (move == Move.NONE) {
            if (b.isNoAi()) { b.setNoAi(false); b.noPhysics = false; }
            if (b.isSilent()) b.setSilent(false); if (ring) { Opening.after(l, b); shepherd(l, b, ship); }
            else if (ship != null) { leash(l, b, c); refloat(l, b, c); }
        }
        if (--retarget <= 0) { retarget = 80 + l.random.nextInt(80); ServerPlayer p = choose(l, b, ship); if (p != null) { if (!p.isCreative()) b.setTarget(p); Vessel v = ring ? Fleet.under(p) : null; if (v != null && !v.id.equals(d.arena)) { d.arena = v.id; d.setDirty(); } } }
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
        if (!ring && ship != null) { Vec3 p = inside(b.position(), c); if (p != b.position()) b.setPos(p); }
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
        Vec3 p = b.position(), c = focus(l, ship, p), v = b.getDeltaMovement(); double high = b.getBbHeight(), r = 2 + b.getBbWidth() / 2; int deep = Waters.least(l, p.x, p.z, r); boolean fits = deep >= Math.min(Waters.DEPTHS[2], high + 5);
        if (fits) good = p; else if (good != null && good.distanceTo(p) < 24) { b.setPos(p = new Vec3(good.x, p.y, good.z)); v = new Vec3(-v.x * .4, v.y, -v.z * .4); deep = Waters.least(l, p.x, p.z, r); } else { Vec3 w = nearby(l, c); if (w != null) surface(l, b, w); return; }
        double bed = Waters.SEA - deep + .5, crown = Waters.SEA - high * .55; if (p.y < bed) { b.setPos(p = new Vec3(p.x, bed, p.z)); v = new Vec3(v.x, Math.max(v.y, 0), v.z); }
        if (p.y > crown) v = new Vec3(v.x, Math.min(v.y, p.y > Waters.SEA ? -.25 : -.08), v.z); // half of it may show, not more
        Vec3 out = p.subtract(c).multiply(1, 0, 1); double far = out.length(), soft = reach() * .8; if (far > soft && !c.equals(p)) v = v.subtract(out.scale(.05 / far * Math.min(3, far / soft))); b.setDeltaMovement(v); b.hasImpulse = true;
        dry = b.isInWater() ? 0 : dry + 1; away = far > reach() * 1.15 ? away + 1 : 0; if (dry < 50 && away < 120) return; away = dry = 0; Vec3 w = nearby(l, c); if (w != null && (!b.isInWater() || w.subtract(c).horizontalDistance() < far - 12)) surface(l, b, w);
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
        if (ring) return p; // the sea itself is its limit there
        Vec3 out = p.subtract(c).multiply(1, 0, 1); double r = out.length(), limit = reach() - 3;
        return r <= limit ? p : new Vec3(c.x + out.x * limit / r, p.y, c.z + out.z * limit / r);
    }

    private static void finish(ServerLevel l, Mob b) {
        move = Move.NONE; moveTime = 0; exposed = false; b.noPhysics = false; b.setNoAi(false);
        nextMove = 20 * Mth.nextInt(l.random, EOConfig.BREACH_MIN.get(), Math.max(EOConfig.BREACH_MIN.get(), EOConfig.BREACH_MAX.get()));
    }

    /** Weighted by recent damage, closeness, swimming, steering and gunnery. Fresh respawns are mostly ignored. */
    private static ServerPlayer choose(ServerLevel l, Mob b, SubLevel ship) { ServerPlayer p = choose(l, b, ship, false); return p != null || !ring ? p : choose(l, b, ship, true); }
    /** idle: people in creative mode. It shows itself to them, and hurts neither them nor their ship. */
    private static ServerPlayer choose(ServerLevel l, Mob b, SubLevel ship, boolean idle) {
        List<ServerPlayer> all = new ArrayList<>(); List<Double> w = new ArrayList<>(); double sum = 0;
        for (ServerPlayer p : l.players()) {
            if (!p.isAlive() || p.isCreative() != idle || p.isSpectator() || p.distanceTo(b) > (ring ? 220 : 120)) continue;
            // someone far from the ship cannot draw it away from the rest of the crew
            if (ring ? !Temple.about(p) : ship != null && p.position().distanceTo(core(l, ship)) > reach()) continue;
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
        if (ring) { Vessel v = Fleet.under(p); if (v != null && v.sub(l) != null) { ship = v.sub(l); d.arena = v.id; } else if (ship != null && Ships.under(p) != ship) ship = null; }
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
            if (deep(l, t.add(side.scale(near))) && (move != Move.BREACH || deep(l, t.subtract(side.scale(away))))) { fits = !ring || move != Move.BREACH || Waters.open(l, t.add(side.scale(near)), t.subtract(side.scale(away)), 5); if (fits) break; }
        }
        if (ring && !fits) { Vec3 w = Waters.find(l, t, 16, 72, 8); if (w != null) surface(l, b, w); else { finish(l, b); nextMove = 60; } return; } // too close to land for that: it only shows itself
        double sea = WaveModel.SEA_SURFACE, low = tall(b); // deep enough that its back stays under
        switch (move) {
            case BREACH -> { from = new Vec3(t.x, sea - 9 - low, t.z).add(side.scale(near)); to = new Vec3(t.x, sea - 8 - low, t.z).subtract(side.scale(away)); }
            case SLAM -> { Vec3 c = core(l, ship); from = new Vec3(c.x, sea - 13 - low, c.z); to = from; }
            case TAIL -> { from = new Vec3(t.x, sea - 8 - low, t.z).add(side.scale(near + 4)); to = new Vec3(t.x, sea - 0.5 - low * 0.5, t.z).add(side.scale(near)); swing = near + 8; }
            default -> { from = new Vec3(t.x, sea - 7 - low, t.z).add(side.scale(near)); to = from; }
        }
        if (ring) { from = inside(from, t); to = inside(to, t); if (ship != null) anchor = core(l, ship); }
        else if (ship != null) { Vec3 c = core(l, ship); from = inside(from, c); to = inside(to, c); anchor = c; }
        l.playSound(null, from.x, sea, from.z, Reg.SOUND_WARNING.get(), SoundSource.HOSTILE, 4, 0.8f);
    }

    private static boolean deep(ServerLevel l, Vec3 p) { return ring ? Waters.least(l, p.x, p.z, 7) >= Waters.DEPTHS[2] && Waters.clear(l, p, p, 3) : Ocean.of(l).cell(l, Mth.floor(p.x / Ocean.CELL), Mth.floor(p.z / Ocean.CELL)) > 0.9; }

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
        Vessel v = Fleet.of(ship); if (ring && v != null && v.crew.stream().allMatch(ServerPlayer::isCreative)) return; // nobody aboard, or only somebody looking on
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
        d.bossStorm = false; d.bossHealth = -1; d.phase = Phase.NONE; d.phaseStart = d.activeTicks; d.arena = d.bossId = null; d.temple = ring = false; d.setDirty(); clear(); clearHazards(l);
    }

    /** What its attacks leave behind. Its portals would go on swallowing swimmers for minutes. */
    private static final Set<String> HAZARDS = Set.of("abyss_mine", "abyss_blast", "portal_abyss_blast", "abyss_orb", "abyss_portal", "abyss_blast_portal", "dimensional_rift", "the_leviathan_tongue");
    private static void clearHazards(ServerLevel l) {
        List<Entity> gone = new ArrayList<>();
        for (Entity e : l.getAllEntities()) { ResourceLocation id = EntityType.getKey(e.getType()); if (id.getNamespace().equals("cataclysm") && HAZARDS.contains(id.getPath())) gone.add(e); }
        gone.forEach(Entity::discard);
    }

    /** For operators: ends the fight at once. */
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
        if (e.getEntity() instanceof RiftEntity ? d.phase != Phase.EMERGING : d.phase == Phase.NONE || !e.getEntity().getUUID().equals(d.bossId)) e.setCanceled(true);
    }
}
