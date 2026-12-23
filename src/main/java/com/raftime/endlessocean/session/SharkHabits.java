package com.raftime.endlessocean.session;

import com.raftime.endlessocean.ship.Ships;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Replaces the Blue Shark's hunting. It finds swimmers from far off, circles them briefly, then charges, pulls away and comes
 * back for more. The circling is the warning; getting aboard, or hurting it badly, is the way out. Wounded prey excites it.
 */
public final class SharkHabits {
    public static final double SIZE = 2;
    private SharkHabits() {}

    public static void apply(PathfinderMob m) {
        if (m.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof Investigate)) return;
        m.goalSelector.removeAllGoals(g -> g instanceof net.minecraft.world.entity.ai.goal.MeleeAttackGoal);
        m.targetSelector.removeAllGoals(g -> g instanceof TargetGoal);
        m.setTarget(null);
        m.goalSelector.addGoal(0, new Investigate(m));
    }

    public static final class Investigate extends Goal {
        private static final int CIRCLE = 0, CHARGE = 1, RETREAT = 2, DONE = 3;
        private static final double SIGHT = 48;
        private final PathfinderMob mob; private ServerPlayer prey; private int state, time, phase, bites, rest; private double angle, dir = 1; private boolean spooked;
        public Investigate(PathfinderMob m) { mob = m; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.TARGET)); rest = 20 + m.getRandom().nextInt(60); }
        private static boolean swimming(ServerPlayer p) { return p.isAlive() && !p.isCreative() && !p.isSpectator() && p.isInWater() && Ships.under(p) == null; }
        private static boolean bleeding(ServerPlayer p) { return p.getHealth() < p.getMaxHealth() * 0.6f; }

        @Override public boolean canUse() {
            if (--rest > 0 || !mob.isInWater()) return false;
            rest = 15;
            // the nearest swimmer, even with crewmates standing closer on deck
            Player p = mob.level().getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), SIGHT, e -> e instanceof ServerPlayer s && swimming(s));
            if (!(p instanceof ServerPlayer sp)) return false;
            prey = sp; return true;
        }
        @Override public void start() { bites = 0; spooked = false; dir = mob.getRandom().nextBoolean() ? 1 : -1; circle(); }
        @Override public boolean canContinueToUse() { return state != DONE && prey != null; }
        @Override public void stop() { prey = null; mob.setTarget(null); rest = spooked ? 500 : 60 + mob.getRandom().nextInt(100); }
        @Override public boolean requiresUpdateEveryTick() { return true; }

        private void circle() { state = CIRCLE; time = 0; phase = (bleeding(prey) ? 15 : 35) + mob.getRandom().nextInt(35); angle = Math.atan2(mob.getZ() - prey.getZ(), mob.getX() - prey.getX()); }

        @Override public void tick() {
            time++;
            if (mob.getHealth() < mob.getMaxHealth() * 0.4f) spooked = true;
            if (state != RETREAT && (spooked || !swimming(prey) || mob.distanceTo(prey) > SIGHT * 1.4)) { bites = 9; leave(); }
            Vec3 c = prey.position();
            if (state == CIRCLE) {
                angle += dir * 0.075;
                boolean near = mob.distanceToSqr(prey) < 14 * 14;
                if (!near) time = Math.min(time, phase - 1); // still on its way: always circle in sight before the first charge
                steer(c.add(Math.cos(angle) * 7, 0.2, Math.sin(angle) * 7), near ? 0.26 : 0.45);
                if (time > phase) { state = CHARGE; time = 0; }
            } else if (state == CHARGE) {
                steer(c.add(0, 0.6, 0), 0.52);
                if (mob.getBoundingBox().inflate(0.4).intersects(prey.getBoundingBox())) { prey.hurt(mob.damageSources().mobAttack(mob), 6f); mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND); bites++; leave(); }
                else if (time > 120) leave();
            } else if (state == RETREAT) {
                mob.setDeltaMovement(mob.getDeltaMovement().scale(0.9).add(mob.getDeltaMovement().normalize().scale(0.045)));
                if (time > (bites >= 3 ? 100 : 25)) { if (bites < 3 && swimming(prey)) circle(); else state = DONE; }
            }
        }
        private void leave() { state = RETREAT; time = 0; Vec3 a = mob.position().subtract(prey.position()).multiply(1, 0, 1).normalize(); if (mob.distanceTo(prey) > 4) mob.setDeltaMovement(a.scale(0.35)); }
        private void steer(Vec3 to, double speed) {
            Vec3 d = to.subtract(mob.position());
            if (d.lengthSqr() < 0.01) return;
            mob.setDeltaMovement(mob.getDeltaMovement().scale(0.8).add(d.normalize().scale(speed * 0.3)));
            Vec3 v = mob.getDeltaMovement();
            float yaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
            mob.setYRot(net.minecraft.util.Mth.approachDegrees(mob.getYRot(), yaw, 12)); mob.yBodyRot = mob.getYRot(); mob.yHeadRot = mob.getYRot();
            mob.getNavigation().stop();
        }
    }
}
