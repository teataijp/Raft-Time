package com.raftime.endlessocean.boss;

import net.minecraft.world.entity.*;

/** Tells the guardian of the End temple from the Leviathans that live in the sea, on both sides: only ours is made bigger. */
public final class Guardian {
    private Guardian() {}
    public static boolean is(Entity e) { return e instanceof LivingEntity v && Encounter.LEVIATHAN.equals(EntityType.getKey(e.getType())) && (v.getScale() > 1.01f || e.getTags().contains(Encounter.TAG)); }
}
