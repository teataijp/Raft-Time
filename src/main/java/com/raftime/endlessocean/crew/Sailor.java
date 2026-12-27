package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.WeaponBlockEntity;
import com.raftime.endlessocean.combat.*;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

import java.util.*;

/** One hand of a crew: where it belongs, what it is doing, and how it gets there on a deck that moves. */
final class Sailor {
    enum Job { REST, GUN, PATCH, MEND, FIGHT }
    static final String TAG = "endlessocean_crew";
    final UUID id; final UUID home; final boolean ghost; final String key; Mob mob;
    /** The ship it stands on, or should: its own, or the one it boards. */
    UUID on; Job job = Job.REST; BlockPos spot, stand; LivingEntity foe; Vessel prey;
    private List<BlockPos> path; private BlockPos pathTo; private int step, stuck, cool; private int off;
    // ---- the leap from ship to ship
    private Vec3 from; private UUID to; private BlockPos land; private int air, flight;
    // ---- a ghost gunner's announced shot
    int tell; Vec3 aim; private long pause;
    // ---- off duty: how long it stays where it is, what there is to see (in the ship's own blocks), and who it looks at right now
    long linger; Vec3 view; private LivingEntity face; private int gaze; private float turn;

    Sailor(Mob m, UUID home, boolean ghost) { id = m.getUUID(); this.home = on = home; this.ghost = ghost; key = Echoes.key(m); bind(m); }
    /** The creature as it is loaded now. It is a new object each time its chunk comes back. */
    void bind(Mob m) {
        mob = m; m.goalSelector.removeAllGoals(g -> g instanceof SailorGoal || ghost && !(g instanceof net.minecraft.world.entity.ai.goal.FloatGoal)); if (ghost) m.targetSelector.removeAllGoals(g -> true);
        m.goalSelector.addGoal(0, new SailorGoal(this)); m.getPersistentData().putUUID(TAG, home); m.setPersistenceRequired();
    }
    void release() { mob.goalSelector.removeAllGoals(g -> g instanceof SailorGoal); mob.getPersistentData().remove(TAG); mob.setNoGravity(false); Drill.tune(mob, 1); }
    boolean dead() { return mob.isDeadOrDying() || mob.isRemoved() && mob.getRemovalReason() != null && mob.getRemovalReason().shouldDestroy(); }
    boolean here() { return !mob.isRemoved() && mob.isAlive(); }
    boolean leaping() { return to != null; }
    private ServerLevel level() { return (ServerLevel) mob.level(); }
    boolean onDuty() { return here() && mob.level() instanceof ServerLevel l && Fleet.of(l).get(on) instanceof Vessel v && !v.sinking && v.loaded(l); }

    void order(Job j, BlockPos spot, BlockPos stand, LivingEntity foe) { if (j != job || !Objects.equals(spot, this.spot) || foe != this.foe) { cool = Math.min(cool, 10); if (j != Job.GUN || !Objects.equals(spot, this.spot)) { tell = 0; aim = null; } } job = j; this.spot = spot; this.stand = stand; this.foe = foe; }

    // ---------------------------------------------------------------- every tick

    void work() {
        ServerLevel l = level(); Vessel v = Fleet.of(l).get(on); ServerSubLevel s = v == null ? null : v.sub(l); Company c = Crews.company(home); if (s == null || c == null || leaping()) return;
        if (cool > 0) cool--; mob.getNavigation().stop(); mob.fallDistance = 0; Deck d = Crews.deck(l, v);
        boolean ours = mob instanceof com.raftime.endlessocean.skill.Caster k && (com.raftime.endlessocean.skill.Skills.busy(k) || com.raftime.endlessocean.skill.Skills.held(k)); if (ours) return;
        if (job == Job.FIGHT) { if (mob instanceof com.raftime.endlessocean.skill.Caster) mob.setTarget(foe); fight(l, v, s, d); return; } if (mob instanceof com.raftime.endlessocean.skill.Caster && mob.getTarget() != null) mob.setTarget(null);
        if (stand == null || !go(l, s, d, stand)) return;
        if (spot != null) { Vec3 w = Crew.world(l, spot); mob.getLookControl().setLookAt(w.x, w.y, w.z, 30, 30); }
        switch (job) {
            case GUN -> gun(l, v, c);
            case PATCH -> { if (cool == 0) { cool = 30; Echoes.swing(mob); if (!Crew.patch(l, v, spot)) order(Job.REST, null, stand, null); } }
            case MEND -> { if (cool == 0) { cool = 20; Echoes.swing(mob); if (!Crew.repair(l, v, spot)) order(Job.REST, null, stand, null); } }
            default -> idle(l, s);
        }
    }

    /** Looks out over the rail or about the deck, and now and then at whoever is close. */
    private void idle(ServerLevel l, ServerSubLevel s) {
        if (mob instanceof com.raftime.endlessocean.echo.Performer p && p.hauling() != null) return;
        if (--gaze <= 0) {
            gaze = 40 + l.random.nextInt(90); if (mob instanceof com.raftime.endlessocean.echo.Performer p) p.pastime(l.random); turn = (l.random.nextFloat() - 0.5f) * 1.4f; face = null;
            if (l.random.nextInt(3) == 0) for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(5, 2, 5), e -> e != mob && e.isAlive() && !e.isSpectator())) if (face == null || e.distanceToSqr(mob) < face.distanceToSqr(mob)) face = e;
        }
        if (face != null && face.isAlive() && face.distanceToSqr(mob) < 49) { mob.getLookControl().setLookAt(face, 12, 20); return; }
        Vec3 here = mob.position(), d = view != null ? Ships.toWorld(s.logicalPose(), view).subtract(here) : Ships.dirToWorld(s.logicalPose(), Vec3.directionFromRotation(0, id.hashCode() % 360)).scale(10); d = d.yRot(d.lengthSqr() < 9 ? turn * 0.2f : turn);
        mob.getLookControl().setLookAt(here.x + d.x, mob.getEyeY() + Math.max(-1, Math.min(1, d.y)) - 0.1, here.z + d.z, 6, 20);
    }

    /** One tick on the way. True once there. */
    private boolean go(ServerLevel l, ServerSubLevel s, Deck d, BlockPos cell) {
        Vec3 here = Ships.toLocal(s.logicalPose(), mob.position()), goal = cell.getBottomCenter();
        if (flat(here, goal) < 0.45 && Math.abs(here.y - goal.y) < 1.1) { path = null; pathTo = null; stuck = 0; return true; }
        if (!cell.equals(pathTo)) { pathTo = cell; path = d.path(BlockPos.containing(here.x, here.y + 0.3, here.z), cell); step = 0; stuck = 0; }
        // no way on foot, or held up: seamen climb where others cannot
        if (path == null) { if (++stuck > 25) { stuck = 0; hop(l, cell); } return false; }
        while (step < path.size() - 1 && flat(here, path.get(step).getBottomCenter()) < 0.6) { step++; stuck = 0; }
        BlockPos next = path.get(Math.min(step, path.size() - 1)); if (++stuck > 45) { stuck = 0; hop(l, next); return false; }
        Vec3 w = Ships.toWorld(s.logicalPose(), next.getBottomCenter()); mob.getMoveControl().setWantedPosition(w.x, w.y, w.z, job == Job.REST ? 0.8 : 1.15); return false;
    }
    private static double flat(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }
    private void hop(ServerLevel l, BlockPos cell) { Vessel v = Fleet.of(l).get(on); if (v != null) Crew.transfer(l, mob, v, cell); }

    private void fight(ServerLevel l, Vessel v, ServerSubLevel s, Deck d) {
        if (foe == null || !foe.isAlive() || foe.level() != l) return;
        double far = mob.distanceTo(foe); mob.getLookControl().setLookAt(foe, 40, 40);
        if (far > 1.9 + foe.getBbWidth() / 2) { Vec3 p = Ships.toLocal(s.logicalPose(), foe.position()); BlockPos c = BlockPos.containing(p.x, p.y + 0.3, p.z); if (!d.has(c)) c = d.near(c, 5, Set.of()); if (c != null) { if (pathTo != null && pathTo.distSqr(c) > 2) pathTo = null; go(l, s, d, pathTo == null || stuck == 0 ? c : pathTo); } }
        if (far < 2.4 + foe.getBbWidth() / 2 && cool == 0 && Math.abs(foe.getY() - mob.getY()) < 2.5) { cool = ghost ? 28 : 20; Rules.strike(l, mob, foe); }
    }

    // ---------------------------------------------------------------- the guns

    private void gun(ServerLevel l, Vessel v, Company c) {
        if (spot == null || !(l.getBlockEntity(spot) instanceof WeaponBlockEntity w)) return;
        if (mob.tickCount % 20 == 0 || cool == 0 && !ShipControl.taken(l, spot)) { cool = 20; if (!Crew.claim(l, spot, mob)) { order(Job.REST, null, stand, null); return; } }
        if (w.loaded.isEmpty()) { tell = 0; if (mob.tickCount % 10 == 0) if (ghost) w.seat(l, new net.minecraft.world.item.ItemStack(Reg.AMMO.get(w.kind() == WeaponKind.BALLISTA ? AmmoType.BOLT : AmmoType.IRON_SHOT).get())); else Crew.load(l, v, spot); return; }
        Vessel t = prey == null ? null : Fleet.of(l).get(prey.id); if (t == null || !t.loaded(l) || !w.ready(l.getGameTime()) || !Rules.mayFire(l, v, t, c.boards(t.id))) { tell = 0; return; }
        if (ghost) { announce(l, v, t, w, c); return; }
        if (mob.tickCount % 5 != 0) return; Vec3 at = lead(l, v, t, w); if (!clear(l, v, spot, at)) return;
        // Echo Warrior keeps its Echoes from ever hurting a ghost, which has no owner, so those shots are the captain's
        if (Crew.fire(l, spot, t.kind == Vessel.Kind.GHOST && Echoes.real(mob) ? Rules.captain(l, v) : mob, at)) Echoes.swing(mob);
    }

    /** Two seconds of warning: a fuse that hisses and glows, then rings on the water where the ball will come down. The aim is fixed when they appear. */
    private void announce(ServerLevel l, Vessel v, Vessel t, WeaponBlockEntity w, Company c) {
        if (tell == 0) {
            if (l.getGameTime() < c.holdFire || l.getGameTime() < pause || mob.tickCount % 5 != 0) return; Vec3 at = lead(l, v, t, w); if (!clear(l, v, spot, at)) return;
            tell = 40; aim = null; Raiders.LAST_WARNING = l.getGameTime(); Vec3 g = Crew.world(l, spot); l.playSound(null, g.x, g.y, g.z, SoundEvents.TNT_PRIMED, SoundSource.HOSTILE, 3, 0.7f);
        }
        tell--; Vec3 g = Crew.world(l, spot);
        if (tell % 3 == 0) { Vec3 a = w.lead(l, aim != null ? aim : Crew.aimAt(l, t)); l.sendParticles(ParticleTypes.FLAME, g.x + a.x * 1.2, g.y + 0.6 + a.y * 1.2, g.z + a.z * 1.2, 3 + (40 - tell) / 6, 0.12, 0.12, 0.12, 0.02); }
        if (tell == 24) { Vec3 at = lead(l, v, t, w); double miss = (0.6 + 0.035 * at.distanceTo(g)) * Raiders.stray(this); double along = (l.random.nextDouble() - 0.5) * 0.7 * Ships.profile(t.sub(l)).sizeZ; aim = at.add(l.random.nextGaussian() * miss + Math.sin(t.yaw) * along, 0, l.random.nextGaussian() * miss + Math.cos(t.yaw) * along); }
        if (aim != null && tell % 4 == 0) { double y = Ocean.of(l).surfaceNear(l, aim.x, aim.y, aim.z); if (y < -1e6) y = aim.y; for (int i = 0; i < 10; i++) { double k = i * Math.PI / 5; for (var p : l.players()) if (p.distanceToSqr(aim) < 96 * 96) l.sendParticles(p, ParticleTypes.WAX_ON, true, aim.x + Math.cos(k) * 1.8, y + 0.4, aim.z + Math.sin(k) * 1.8, 1, 0, 0.05, 0, 0); } }
        if (tell > 0) return; Vec3 at = aim; aim = null; if (at != null && clear(l, v, spot, at)) { Echoes.swing(mob); Crew.fire(l, spot, null, at); pause = l.getGameTime() + Raiders.slow(this) + l.random.nextInt(30); }
    }

    /** Where to aim so that the ball meets the ship: both hulls keep moving while it flies, and it carries the way of its own. */
    static Vec3 lead(ServerLevel l, Vessel v, Vessel t, WeaponBlockEntity w) {
        Vec3 at = Crew.aimAt(l, t), g = Crew.world(l, w.getBlockPos()), way = new Vec3(t.motion.vx - v.motion.vx, 0, t.motion.vz - v.motion.vz), out = at;
        for (int i = 0; i < 3; i++) out = at.add(way.scale(out.distanceTo(g) / w.kind().speed / 20)); return out;
    }
    /** Within reach and arc, and not through the own ship. */
    static boolean clear(ServerLevel l, Vessel v, BlockPos gun, Vec3 at) {
        if (!Crew.covers(l, gun, at) || !(l.getBlockEntity(gun) instanceof WeaponBlockEntity w)) return false; Vec3 a = w.lead(l, at), m = Crew.world(l, gun).add(0, 0.55, 0);
        // along the way the ball will really take, for the whole length of a large ship: a gun amidships can hit her own stern
        double k = w.kind().speed, g = w.kind().gravity / 2; Vec3 from = m.add(a.scale(1.3)); for (double go = 12; go <= 48; go += 12) {
            double t = go / k; Vec3 to = m.add(a.scale(go)).subtract(0, g * t * t, 0); BlockHitResult h = l.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (h.getType() != HitResult.Type.MISS) return Fleet.at(l, h.getBlockPos()) != v; from = to;
        }
        return true;
    }

    // ---------------------------------------------------------------- from ship to ship, and back out of the water

    boolean leap(ServerLevel l, Vessel t) {
        BlockPos c = Crew.deck(l, t, mob.position(), 1).stream().findFirst().orElse(null); if (c == null || leaping()) return false;
        // spread out along the rail instead of landing on one another
        List<BlockPos> few = Crew.deck(l, t, mob.position(), 8); c = few.get(l.random.nextInt(few.size()));
        from = mob.position(); to = t.id; land = c; air = 0; flight = (int) Math.min(40, 14 + from.distanceTo(Crew.world(l, c))); mob.setNoGravity(true); order(Job.REST, null, null, null);
        l.playSound(null, mob.blockPosition(), SoundEvents.GOAT_LONG_JUMP, SoundSource.NEUTRAL, 0.8f, 1.1f); return true;
    }
    /** Moves a leaping hand along its arc, over whatever way both ships make meanwhile. */
    void fly(ServerLevel l) {
        Vessel t = Fleet.of(l).get(to); ServerSubLevel s = t == null ? null : t.sub(l); if (s == null || t.sinking) { mob.setNoGravity(false); to = null; off = 9; return; }
        double k = ++air / (double) flight; Vec3 end = Ships.toWorld(s.logicalPose(), land.getBottomCenter()), p = from.lerp(end, k).add(0, (2 + flight / 12.0) * 4 * k * (1 - k), 0);
        mob.setDeltaMovement(Vec3.ZERO); mob.fallDistance = 0; mob.moveTo(p.x, p.y, p.z, (float) Math.toDegrees(Math.atan2(from.x - end.x, end.z - from.z)), 0); mob.hasImpulse = true;
        if (air < flight) return; mob.setNoGravity(false); on = to; to = null; off = 0; pathTo = null; Crew.transfer(l, mob, t, land); l.playSound(null, mob.blockPosition(), SoundEvents.PLAYER_BIG_FALL, SoundSource.NEUTRAL, 0.6f, 0.9f);
    }
    /** Called twice a second: whoever is no longer on deck is brought back, at once out of the sea and after a second otherwise. */
    void footing(ServerLevel l) {
        if (leaping() || !here()) return; Vessel v = Fleet.of(l).get(on); if (v == null || v.sinking || !v.loaded(l)) { if (on.equals(home)) return; on = home; v = Fleet.of(l).get(on); if (v == null || v.sinking || !v.loaded(l)) return; off = 9; }
        boolean aboard = onDeck(l, v, mob); if (aboard) { off = 0; return; } // also up to the knees in a flooded hold
        if (++off < (mob.isInWater() ? 1 : 3)) return; off = 0; fetch(l, v);
    }
    /** On the ship and not under its keel: what swims below a hull is close to it, but not aboard. */
    static boolean onDeck(ServerLevel l, Vessel v, Entity e) { ServerSubLevel s = v.sub(l); if (s == null || Ships.under(e) != s) return false; Vec3 p = Ships.toLocal(s.logicalPose(), e.position()); HullProfile h = Ships.profile(s); return h.covers(p.x, p.z) && p.y > h.bottomAt(p.x, p.z) + 0.4; }
    void fetch(ServerLevel l, Vessel v) {
        List<BlockPos> main = Crews.deck(l, v).main; Vec3 c = Ships.toLocal(v.sub(l).logicalPose(), mob.position()); BlockPos best = null; double bd = 1e18;
        for (BlockPos p : main) { double d = p.getBottomCenter().distanceToSqr(c); if (d < bd) { bd = d; best = p; } }
        if (best == null) return; l.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY() + 1, mob.getZ(), 8, 0.3, 0.5, 0.3, 0.02); on = v.id; path = null; pathTo = null;
        Crew.transfer(l, mob, v, best); l.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY() + 1, mob.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
    }
}
