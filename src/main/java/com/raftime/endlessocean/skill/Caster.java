package com.raftime.endlessocean.skill;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Somebody who has the three skills of a kit. */
public interface Caster {
    LivingEntity body();
    /** Its key in echo_skills.json, such as brin_tallow. */
    String kit();
    /** Its level. Named so because an entity has another level(). */
    int rank();
    /** Whoever it belongs to, if they are there. */
    LivingEntity master();
    /** Plays a move of the body. Unknown names are ignored. */
    void act(String move, int ticks);
    /** Whether the player has left skill 0, 1 or 2 switched on. */
    default boolean enabled(int skill) { return true; }
    /** Every blow goes through here, so that whoever knows more about the body (weapons, experience) can have its say. */
    default boolean hit(LivingEntity target, DamageSource source, float amount) { return target.hurt(source, amount); }
}
