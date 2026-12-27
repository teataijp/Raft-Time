package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/**
 * Friend, foe and PvP, in one place.
 * Ships of one team never harm each other. Players' ships harm each other only where the server allows PvP, also while the owners are away.
 * Ghost ships attack only ships that have somebody of the owner's team aboard. Crews of players obey the PvP style of Echo Warrior.
 */
public final class Rules {
    private Rules() {}
    private static final ResourceKey<DamageType> BLADE = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "ghost_blade"));

    public static boolean pvp(ServerLevel l) { return l.getServer().isPvpAllowed(); }
    /** Somebody of the owner's team is aboard. */
    public static boolean attended(Vessel v) { for (ServerPlayer p : v.crew) if (Diplomacy.owns(v, p.getUUID())) return true; return false; }

    /** Whether a shot of one ship may harm the hull of another. by is null for a weapon on land. */
    public static boolean mayHit(ServerLevel l, Vessel by, Vessel target) {
        if (by == null || target == null) return true; if (Diplomacy.friendly(by, target)) return false;
        if (by.kind == Vessel.Kind.GHOST) return target.kind != Vessel.Kind.CREWED || attended(target);
        return target.kind != Vessel.Kind.CREWED || pvp(l);
    }
    private static boolean wronged(ServerLevel l, Vessel v, Vessel by) { Long t = v.grudges.get(by.id); return t != null && t > l.getGameTime(); }
    /** Whether the crew of v fires on t by itself. */
    static boolean mayFire(ServerLevel l, Vessel v, Vessel t, boolean marked) {
        if (t.sinking || v.sinking || t.kind == Vessel.Kind.DERELICT || !mayHit(l, v, t)) return false;
        if (v.kind == Vessel.Kind.GHOST || t.kind == Vessel.Kind.GHOST) return true;
        return switch (Echoes.pvpStyle()) { case Echoes.CONFLICT -> marked || Diplomacy.hostile(l, v, t); case Echoes.BRIEF -> wronged(l, v, t); default -> false; };
    }
    /** Ships a player can mark. Whether the crew then goes is up to refusal. */
    static boolean target(ServerLevel l, UUID player, Vessel t) { return !t.sinking && (t.kind == Vessel.Kind.GHOST || t.kind == Vessel.Kind.CREWED && pvp(l) && !Diplomacy.owns(t, player)); }
    /** Why a crew will not board, as a language key, or null when it will. */
    static String refusal(ServerLevel l, Vessel v, Vessel t) {
        if (t.kind == Vessel.Kind.GHOST) return null;
        return switch (Echoes.pvpStyle()) { case Echoes.CONFLICT -> null; case Echoes.BRIEF -> wronged(l, v, t) ? null : "endlessocean.crew.brief"; default -> "endlessocean.crew.peace"; };
    }

    /** Whether a hand of ship v should fight this creature. */
    static boolean foe(ServerLevel l, Vessel v, Mob me, LivingEntity e) {
        if (e == me || !e.isAlive()) return false; Sailor s = Crews.sailor(e); boolean ghost = Crews.ghostly(e);
        if (v.kind == Vessel.Kind.GHOST) return !ghost && (e instanceof Player p ? !p.isCreative() && !p.isSpectator() : s != null || Echoes.is(e) && Echoes.owner(e) != null);
        if (ghost) return true;
        UUID who = e instanceof Player ? e.getUUID() : Echoes.is(e) ? Echoes.owner(e) : null;
        if (who == null) return e instanceof Enemy && s == null;
        if (e instanceof Player p && (p.isCreative() || p.isSpectator()) || Teams.allied(v.owner, who) || !pvp(l) || !atWar(l, v, who)) return false;
        if (me == null || !Echoes.real(me)) return Echoes.pvpStyle() == Echoes.CONFLICT || Echoes.pvpStyle() == Echoes.BRIEF && e instanceof Player;
        // the mod wants both owners there to answer for the fight
        return switch (Echoes.pvpStyle()) { case Echoes.CONFLICT -> l.getPlayerByUUID(who) != null && Echoes.owner(me) instanceof UUID u && l.getPlayerByUUID(u) != null; case Echoes.BRIEF -> e instanceof Player && me.canAttack(e); default -> false; };
    }
    private static boolean atWar(ServerLevel l, Vessel v, UUID who) {
        Company c = Crews.company(v.id); if (c != null && c.angryAt(who, l.getGameTime())) return true;
        for (Vessel o : Fleet.of(l).all()) if (o != v && o.kind == Vessel.Kind.CREWED && o.at.distanceToSqr(v.at) < 200 * 200 && Diplomacy.owns(o, who)) {
            Company d = Crews.company(o.id); if (Diplomacy.hostile(l, v, o) || c != null && c.boards(o.id) || d != null && d.boards(v.id)) return true;
        }
        return false;
    }

    /** Who answers for what the crew does to ghosts: the owner, or one of their team. They may have jumped across with the crew, so near the ship is enough. */
    public static ServerPlayer captain(ServerLevel l, Vessel v) { ServerPlayer any = null; if (v != null) for (ServerPlayer p : l.players()) if (p.isAlive() && !p.isSpectator() && Diplomacy.owns(v, p.getUUID()) && p.position().distanceToSqr(v.at) < 96 * 96) { if (p.getUUID().equals(v.owner)) return p; any = p; } return any; }

    /** One blow with the hand weapon. */
    static boolean strike(ServerLevel l, Mob me, LivingEntity e) {
        boolean ghostly = Crews.ghostly(me) || Crews.ghostly(e), people = e instanceof Player || Echoes.real(e);
        if (!ghostly && Echoes.real(me) && people && !me.canAttack(e) && !Echoes.quarrel(l, me, e)) return false;
        // our own people fight with all they know
        if (me instanceof com.raftime.endlessocean.skill.Caster c) return com.raftime.endlessocean.skill.Skills.strike(c, e);
        Echoes.swing(me); float n = me.getAttribute(Attributes.ATTACK_DAMAGE) != null ? (float) me.getAttributeValue(Attributes.ATTACK_DAMAGE) : 3; if (Crews.ghostly(me)) n *= Raiders.blow(Crews.sailor(me)); return blow(l, me, e, n);
    }
    /** A blow that lands whatever Echo Warrior thinks of hostile Echoes. */
    public static boolean blow(ServerLevel l, Mob me, LivingEntity e, float n) {
        boolean ghostly = Crews.ghostly(me) || Crews.ghostly(e), people = e instanceof Player || Echoes.real(e);
        // the mod knows no hostile Echoes: a fight with a ghost is no quarrel between players, so it is not put to its PvP rules. Such an Echo of
        // nobody's also shrugs off every blow that has no author, so what our Echoes do to it is done in the name of somebody aboard
        boolean nameless = ghostly && Echoes.real(me) && people; Sailor h = Crews.sailor(me); LivingEntity by = !nameless || Crews.ghostly(me) || h == null ? null : captain(l, Fleet.of(l).get(h.home)); if (nameless && Crews.ghostly(e) && by == null) return false;
        DamageSource s = nameless ? new DamageSource(l.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BLADE), null, by) : l.damageSources().mobAttack(me);
        // a blow in the captain's name does not say whose arm it was
        if (nameless) n *= (float) Drill.factor(me);
        boolean hit = e.hurt(s, n); if (hit && nameless) e.knockback(0.35, me.getX() - e.getX(), me.getZ() - e.getZ()); return hit;
    }
}
