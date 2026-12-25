package com.raftime.endlessocean.ship;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/** Who belongs to a ship, and who is at war with it. */
public final class Diplomacy {
    private Diplomacy() {}
    /** A shot fired is held against a ship for ten minutes. */
    public static final int GRUDGE = 12000;

    public static boolean owns(Vessel v, UUID player) { return v != null && v.kind == Vessel.Kind.CREWED && Teams.allied(v.owner, player); }
    /** May take the wheel, the anchor and the sails. Ships nobody owns, and those of whoever is away, answer to anyone aboard only when they are derelicts. */
    public static boolean maySteer(Vessel v, Player p) { return v != null && v.kind != Vessel.Kind.GHOST && !v.sinking && (owns(v, p.getUUID()) || v.owner == null || p.hasPermissions(2)); }

    public static boolean friendly(Vessel a, Vessel b) { return a == b || a.kind == b.kind && (a.kind == Vessel.Kind.GHOST || a.kind == Vessel.Kind.CREWED && Teams.allied(a.owner, b.owner)); }
    /** True when the crew of one should fire on the other: ghosts against everyone, and players' ships that have wronged each other lately. */
    public static boolean hostile(ServerLevel l, Vessel a, Vessel b) {
        if (a.kind == Vessel.Kind.DERELICT || b.kind == Vessel.Kind.DERELICT || a.sinking || b.sinking || friendly(a, b)) return false;
        return a.kind != b.kind || bears(l, a, b) || bears(l, b, a);
    }
    private static boolean bears(ServerLevel l, Vessel a, Vessel b) { Long t = a.grudges.get(b.id); return t != null && t > l.getGameTime(); }

    /** Records that by has attacked v. */
    public static void wrong(ServerLevel l, Vessel v, Vessel by) { if (v != null && by != null && !friendly(v, by)) { v.foughtAt = by.foughtAt = l.getGameTime(); v.grudges.put(by.id, l.getGameTime() + GRUDGE); Fleet.of(l).setDirty(); } }

    /** Ghosts and creatures leave a ship alone while nobody is aboard; other players' ships do not. */
    public static boolean mayAttack(Vessel by, Vessel target) { return ShipDurability.mayHarm(target, by != null && by.kind == Vessel.Kind.GHOST ? ShipDurability.Cause.CREATURE : ShipDurability.Cause.PLAYER); }
    /** Whether somebody aboard counts as an enemy of the ship: players who do not own it. Echoes are judged by the crew code, which knows their masters. */
    public static boolean intruder(Vessel v, LivingEntity e) { return e instanceof Player p && !p.isCreative() && !p.isSpectator() && !owns(v, p.getUUID()); }
}
