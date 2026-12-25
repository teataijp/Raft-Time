package com.raftime.endlessocean.crew;

import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Holds a hand to the ship's work. While it runs, following an owner, wandering and the like wait. */
final class SailorGoal extends Goal {
    final Sailor of;
    SailorGoal(Sailor of) { this.of = of; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
    @Override public boolean canUse() { return of.onDuty(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void start() { of.mob.getNavigation().stop(); }
    @Override public void tick() { of.work(); }
}
