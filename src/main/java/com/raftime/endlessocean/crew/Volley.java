package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.block.WeaponBlockEntity;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Guns of a ship that fire on a call, by the same rules as those of her crew. */
public final class Volley {
    private Volley() {}
    /** Fires loaded guns that bear on this one, up to most of them. Returns how many. */
    public static int fire(ServerLevel l, Vessel v, LivingEntity caller, LivingEntity foe, double range, int most) {
        if (v == null || v.sinking || foe.distanceTo(caller) > range) return 0; Vessel t = Fleet.under(foe); if (t == v || t != null && !Rules.mayHit(l, v, t)) return 0; int n = 0;
        for (BlockPos p : v.weapons) { if (n >= most) break; if (!(l.getBlockEntity(p) instanceof WeaponBlockEntity w) || !w.ready(l.getGameTime())) continue; Vec3 at = foe.position().add(0, foe.getBbHeight() / 2, 0); if (Sailor.clear(l, v, p, at) && Crew.fire(l, p, caller, at)) n++; }
        return n;
    }
}
