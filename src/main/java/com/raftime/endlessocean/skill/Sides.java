package com.raftime.endlessocean.skill;

import com.raftime.endlessocean.crew.*;
import com.raftime.endlessocean.ship.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/** Friend, foe, or neither: sheep, villagers and other people's animals are neither, and no skill touches them. */
public final class Sides {
    private Sides() {}
    public static UUID owner(Entity e) { if (e instanceof Player) return e.getUUID(); Hand h = Skills.hand(e); if (h != null && h.caster.master() != null) return h.caster.master().getUUID(); return Echoes.owner(e); }
    static boolean friend(LivingEntity me, Entity e) {
        if (e == me) return true; if (!(e instanceof LivingEntity x) || x instanceof ArmorStand || !e.isAlive() || e.isSpectator()) return false;
        boolean ghost = Crews.ghostly(me), other = Crews.ghostly(e); if (ghost || other) return ghost && other;
        UUID a = owner(me), b = owner(e); if (a != null && b != null) return Teams.allied(a, b); return a == null && b == null && Skills.hand(me) != null && Skills.hand(e) != null;
    }
    /** target is whoever the Echo was told to fight; that alone does not make a friend a foe. */
    static boolean foe(LivingEntity me, LivingEntity target, Entity e) {
        if (!(e instanceof LivingEntity x) || e == me || x instanceof ArmorStand || !x.isAlive() || x.isSpectator() || friend(me, e)) return false; if (x instanceof Player p && p.isCreative()) return false;
        if (!(me.level() instanceof ServerLevel l)) return false; if (Crews.ghostly(me) || Crews.ghostly(e)) return true;
        UUID a = owner(me), b = owner(e);
        // people and what belongs to them: only where the server allows it, and only those the Echo was sent against
        if (b != null) return a == null ? e instanceof Player || Skills.hand(e) != null : Rules.pvp(l) && e == target;
        if (e == target || a != null && x instanceof Enemy) return true; return x instanceof Mob m && m.getTarget() != null && friend(me, m.getTarget());
    }
}
