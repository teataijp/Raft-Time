package com.raftime.endlessocean.session;

import com.raftime.endlessocean.ship.Ships;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Replaces the Blue Shark's hunting with curiosity: circle a swimmer, then leave, or bite once and swim on. */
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
        private final PathfinderMob mob; private ServerPlayer prey; private int state, time, circle, rest; private double angle, dir = 1; private float healthThen;
        public Investigate(PathfinderMob m) { mob = m; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.TARGET)); rest = 100 + m.getRandom().nextInt(300); }
        private static boolean swimming(ServerPlayer p) { return p.isAlive() && !p.isCreative() && !p.isSpectator() && p.isInWater() && Ships.under(p) == null; }

        @Override public boolean canUse() {
            if (--rest > 0 || !mob.isInWater()) return false;
            rest = 40;
            // the nearest swimmer, even with crewmates standing closer on deck
            Player p = mob.level().getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), 26, e -> e instanceof ServerPlayer s && swimming(s));
            if (!(p instanceof ServerPlayer sp) || mob.getRandom().nextInt(3) != 0) return false;
            prey = sp; return true;
        }
        @Override public void start() { state = 0; time = 0; circle = 60 + mob.getRandom().nextInt(101); angle = Math.atan2(mob.getZ() - prey.getZ(), mob.getX() - prey.getX()); dir = mob.getRandom().nextBoolean() ? 1 : -1; healthThen = mob.getHealth(); }
        @Override public boolean canContinueToUse() { return state < 3 && prey != null && time < 400; }
        @Override public void stop() { prey = null; mob.setTarget(null); rest = 300 + mob.getRandom().nextInt(500); }
        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public void tick() {
            time++;
            boolean hurt = mob.getHealth() < healthThen;
            if (state < 2 && (hurt || !swimming(prey))) { leave(); }
            Vec3 c = prey.position();
            if (state == 0) {
                angle += dir * 0.055;
                steer(c.add(Math.cos(angle) * 9, 0.2, Math.sin(angle) * 9), 0.2);
                if (time > circle) { if (mob.getRandom().nextFloat() < 0.5f) state = 1; else leave(); }
            } else if (state == 1) {
                steer(c.add(0, 0.6, 0), 0.42);
                if (mob.getBoundingBox().inflate(0.4).intersects(prey.getBoundingBox())) { prey.hurt(mob.damageSources().mobAttack(mob), 4f); mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND); leave(); }
            } else if (state == 2) {
                mob.setDeltaMovement(mob.getDeltaMovement().scale(0.9).add(mob.getDeltaMovement().normalize().scale(0.045)));
                if (time > circle + 100) state = 3;
            }
        }
        private void leave() { state = 2; circle = time; Vec3 a = mob.position().subtract(prey.position()).multiply(1, 0, 1).normalize(); if (state == 2 && mob.distanceTo(prey) > 4) mob.setDeltaMovement(a.scale(0.35)); }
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
