package com.raftime.endlessocean.crew;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.*;

/** The Echo Warrior mod, as far as crews need it. Nothing here needs the mod to be installed, and all its own rules are asked, not bent. */
public final class Echoes {
    private Echoes() {}
    private static final String MOD = "echo_warrior";
    /** How Echoes treat other people, as set in the mod: never fight them, only strike back at players, or fight players and their Echoes. */
    public static final int PEACE = 0, BRIEF = 1, CONFLICT = 2;
    /** Tests only: a tameable creature that counts as an Echo, and the answer to pvpStyle. */
    public static EntityType<?> standIn; public static int testStyle = -1;
    private static boolean tried; private static Method integer, record;
    private static final Map<Class<?>, Optional<Method>> SUMMONER = new HashMap<>(), TRIGGER = new HashMap<>();

    public static boolean present() { return ModList.get().isLoaded(MOD); }
    /** Whether there can be any crew at all. */
    static boolean possible() { return standIn != null || present(); }
    public static boolean real(Entity e) { ResourceLocation k = EntityType.getKey(e.getType()); return k.getNamespace().equals(MOD) && k.getPath().endsWith("_echo") && e instanceof Mob; }
    public static boolean is(Entity e) { return standIn != null && e.getType() == standIn || real(e); }
    public static UUID owner(Entity e) { return e instanceof OwnableEntity o ? o.getOwnerUUID() : null; }

    /** What an Echo is remembered by: its summoner, which outlives it, or else itself. */
    static String key(Mob m) {
        if (real(m)) try { Method f = method(SUMMONER, m, "getSummonerId"); if (f != null && f.invoke(m) instanceof UUID u) return "s" + u; } catch (ReflectiveOperationException | RuntimeException e) { warn(e); }
        return m.getStringUUID();
    }
    private static Method method(Map<Class<?>, Optional<Method>> cache, Object o, String name, Class<?>... args) {
        return cache.computeIfAbsent(o.getClass(), c -> { try { return Optional.of(c.getMethod(name, args)); } catch (NoSuchMethodException | LinkageError e) { return Optional.empty(); } }).orElse(null);
    }

    private static void prepare() {
        if (tried) return; tried = true; if (!present()) return;
        try { integer = Class.forName("com.yuriscat.echowarrior.config.TunerConfig").getMethod("integer", String.class); record = Class.forName("com.yuriscat.echowarrior.compat.entity.EchoPvp1211").getMethod("record", LivingEntity.class, DamageSource.class); }
        catch (ReflectiveOperationException | LinkageError e) { warn(e); }
    }
    private static boolean warned;
    private static void warn(Throwable e) { if (!warned) com.raftime.endlessocean.isles.Isles.LOG.warn("[Crews] This version of Echo Warrior answers differently than expected; crews keep the peace with players", e); warned = true; }
    /** The PvP style of the mod. Unreadable counts as peace; without the mod there is nothing to restrain. */
    public static int pvpStyle() {
        if (testStyle >= 0) return testStyle; if (!present()) return CONFLICT; prepare(); if (integer == null) return PEACE;
        try { return ((Number) integer.invoke(null, "pvpStyle")).intValue(); } catch (ReflectiveOperationException | RuntimeException e) { warn(e); return PEACE; }
    }
    /**
     * Tells the mod, through its own record of attacks, that somebody aboard an enemy ship is fighting the owner of an Echo. Only used in the
     * style "Conflict", for ships at war; the mod then judges for itself whether its Echo may strike (server PvP, teams, creative mode).
     */
    static boolean quarrel(ServerLevel l, Mob echo, LivingEntity foe) {
        prepare(); if (record == null || pvpStyle() != CONFLICT || !(owner(echo) instanceof UUID u) || !(l.getPlayerByUUID(u) instanceof ServerPlayer p)) return false;
        try { record.invoke(null, p, foe instanceof ServerPlayer q ? l.damageSources().playerAttack(q) : l.damageSources().mobAttack(foe)); return echo.canAttack(foe); } catch (ReflectiveOperationException | RuntimeException e) { warn(e); return false; }
    }

    private static final Map<String, String> BLOW = Map.of("roman_legionary_echo", "attack_first", "japanese_samurai_echo", "attack_first", "aztec_warrior_echo", "attack", "guandao_warrior_echo", "attack", "egyptian_archer_echo", "melee");
    /** Plays the creature's own attack movement. */
    static void swing(Mob m) {
        m.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true); String a = real(m) ? BLOW.get(EntityType.getKey(m.getType()).getPath()) : null; if (a == null) return;
        try { Method f = method(TRIGGER, m, "triggerAnim", String.class, String.class); if (f != null) f.invoke(m, "action", a); } catch (ReflectiveOperationException | RuntimeException e) { warn(e); }
    }
    static List<EntityType<?>> kinds() { List<EntityType<?>> out = new ArrayList<>(); if (present()) for (var e : BuiltInRegistries.ENTITY_TYPE.entrySet()) { ResourceLocation k = e.getKey().location(); if (k.getNamespace().equals(MOD) && k.getPath().endsWith("_echo")) out.add(e.getValue()); } return out; }
}
