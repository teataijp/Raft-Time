package com.raftime.endlessocean.crew;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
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
    /** Ours count as well: they are warriors of that mod in everything but their looks. */
    public static boolean real(Entity e) { ResourceLocation k = EntityType.getKey(e.getType()); return (k.getNamespace().equals(MOD) && k.getPath().endsWith("_echo") || ours(e)) && e instanceof Mob; }
    static boolean ours(Entity e) { return e instanceof com.raftime.endlessocean.echo.Performer; }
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
        if (m instanceof com.raftime.endlessocean.skill.Caster c) { Sailor s = Crews.sailor(m); boolean gun = s == null || s.job == Sailor.Job.GUN; c.act(gun ? "fire" : "mend", gun ? 16 : 20); return; }
        m.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true); String a = real(m) ? BLOW.get(EntityType.getKey(m.getType()).getPath()) : null; if (a == null) return;
        try { Method f = method(TRIGGER, m, "triggerAnim", String.class, String.class); if (f != null) f.invoke(m, "action", a); } catch (ReflectiveOperationException | RuntimeException e) { warn(e); }
    }
    static List<EntityType<?>> kinds() { List<EntityType<?>> out = new ArrayList<>(); if (present()) for (var e : BuiltInRegistries.ENTITY_TYPE.entrySet()) { ResourceLocation k = e.getKey().location(); if (k.getNamespace().equals(MOD) && k.getPath().endsWith("_echo")) out.add(e.getValue()); } return out; }

    // ---------------------------------------------------------------- summoners in the ship's berths

    private static final String P = "com.yuriscat.echowarrior.compat.", ITEM = P + "item.EchoSummonerItem1211", BIND = P + "binding.EchoBindingSystem1211", MENU = P + "menu.SummonerMenu1211";
    private static final Map<String, Optional<Method>> OPEN = new HashMap<>();
    /** One of the mod's own public functions, found by name and by what it takes. Null when it is not there, or failed. */
    private static Object ask(String cls, String name, Object... a) {
        StringBuilder k = new StringBuilder(cls).append(name); for (Object o : a) k.append(o.getClass().getName());
        Method m = OPEN.computeIfAbsent(k.toString(), x -> {
            try { for (Method q : Class.forName(cls).getMethods()) { Class<?>[] t = q.getParameterTypes(); boolean fits = q.getName().equals(name) && java.lang.reflect.Modifier.isStatic(q.getModifiers()) && t.length == a.length; for (int i = 0; fits && i < t.length; i++) fits = t[i].isPrimitive() || t[i].isInstance(a[i]); if (fits) return Optional.of(q); } } catch (ReflectiveOperationException | LinkageError e) { warn(e); }
            return Optional.empty();
        }).orElse(null);
        if (m == null) { warn(new NoSuchMethodException(cls + "." + name)); return null; }
        try { return m.invoke(null, a); } catch (ReflectiveOperationException | RuntimeException e) { warn(e); return null; }
    }
    /** The thing an Echo is summoned with, which holds its relic, equipment, fuel and cooldowns. */
    public static boolean summoner(ItemStack s) { return !s.isEmpty() && SUMMONER_ID.equals(BuiltInRegistries.ITEM.getKey(s.getItem())); }
    private static final ResourceLocation SUMMONER_ID = ResourceLocation.fromNamespaceAndPath(MOD, "test_echo_summoner");
    /** The lasting name of a summoner. It gets one when it has none yet. */
    public static UUID id(ItemStack s) { return ask(ITEM, "getOrCreateSummonerId", s) instanceof UUID u ? u : null; }
    /** A copy gets a name of its own, as the mod does with copies. */
    static void rename(ItemStack s) { ask(ITEM, "replaceSummonerIdForDuplicate", s); }
    /** The relic as the mod's own records know it; the one in the item is only a picture of it. */
    static ItemStack relic(ServerLevel l, ItemStack s) { if (ask(BIND, "relic", l, id(s)) instanceof ItemStack r && !r.isEmpty()) return r; return ask(ITEM, "relicStack", s) instanceof ItemStack r ? r : ItemStack.EMPTY; }
    public static boolean active(ServerLevel l, ItemStack s) { return ask(BIND, "isActive", l, id(s)) == Boolean.TRUE; }
    /** Seconds until a fallen Echo can be called again. */
    static int recovery(ServerLevel l, ItemStack s) { ItemStack r = relic(l, s); return !r.isEmpty() && ask(BIND, "respawnWait", r, l.getGameTime()) instanceof Integer n ? n : 0; }
    /** The creature this summoner has called, if it is around. */
    public static Mob called(ServerLevel l, ItemStack s) {
        var d = s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA); CompoundTag t = d == null ? null : d.copyTag(); if (t == null || !t.hasUUID("EchoWarriorSpiritId")) return null;
        for (ServerLevel o : l.getServer().getAllLevels()) if (o.getEntity(t.getUUID("EchoWarriorSpiritId")) instanceof Mob m && m.isAlive() && real(m) && key(m).equals("s" + id(s))) return m; return null;
    }
    /**
     * Calls an Echo as a hand of the ship, for its owner, who need not be near or even in the game. The mod looks for firm ground around a
     * player and knows nothing of ships, whose blocks lie elsewhere in the world, so somebody with the owner's name stands there for this one
     * call. A ship's crew costs no fuel and is not held back by the limits a server sets for Echoes that follow people; how long a fallen one
     * has to recover stays as the server has it. The answer is the mod's own: SUMMONED, RECALLED, COOLDOWN, NO_RELIC, NOT_ENOUGH_FUEL,
     * NO_SAFE_POSITION, LIMIT_REACHED, CREATE_FAILED.
     */
    static String call(ServerLevel l, com.mojang.authlib.GameProfile owner, ItemStack s, Vec3 at) {
        var p = net.neoforged.neoforge.common.util.FakePlayerFactory.get(l, owner); p.setPos(at.x, at.y, at.z); String[] said = {"CREATE_FAILED"}; boolean[] ran = {false}; Runnable r = () -> { ran[0] = true; said[0] = String.valueOf(ask(ITEM, "summonFromMenu", p, s)); };
        try {
            Object now = ask(TUNER, "server"); Map<String, Double> set = new HashMap<>(); if (now != null && now.getClass().getMethod("overrides").invoke(now) instanceof Map<?, ?> m) m.forEach((k, v) -> set.put((String) k, (Double) v));
            set.put("summonCost", 0.0); set.put("maxLivingEchoesPerController", 0.0); set.put("maxSame", 0.0); ask(TUNER, "withTestValues", set, r);
        } catch (ReflectiveOperationException | RuntimeException e) { warn(e); }
        if (!ran[0]) r.run(); return said[0];
    }
    private static final String TUNER = "com.yuriscat.echowarrior.config.TunerConfig", FUEL = P + "item.SummonerFuel1211";
    /** Fuel in a summoner, after the mod has brought the item up to date. */
    static int fuel(ServerLevel l, ItemStack s) { ask(BIND, "synchronize", l, s); return ask(FUEL, "amount", s) instanceof Integer n ? n : 0; }
    static void refuel(ServerLevel l, ItemStack s, int n) { if (n > 0) ask(BIND, "addFuel", l, s, n); }
    /** A relic by itself, which holds a hero but cannot call one. */
    static boolean relicAlone(ItemStack s) { ResourceLocation k = BuiltInRegistries.ITEM.getKey(s.getItem()); return !s.isEmpty() && (k.getNamespace().equals(MOD) || k.getNamespace().equals(com.raftime.endlessocean.EndlessOcean.ID)) && k.getPath().endsWith("_relic"); }
    /** For the tests: what the mod itself says when this player uses this summoner where they stand. */
    public static String plain(ServerPlayer p, ItemStack s) { return String.valueOf(ask(ITEM, "summonFromMenu", p, s)); }
    /** Sends the Echo home and brings the item up to date with all it carried. */
    static void home(ServerLevel l, ItemStack s) { ask(BIND, "synchronize", l, s); ask(BIND, "dismiss", l, s); }
    private static java.lang.reflect.Constructor<?> menu;
    /** The mod's own window for a summoner that lies in a slot of the player's inventory, or is lent to it. */
    static AbstractContainerMenu menu(int id, Inventory inv, int slot, ItemStack s) {
        try { if (menu == null) menu = Class.forName(MENU).getConstructor(int.class, Inventory.class, int.class, ItemStack.class); return (AbstractContainerMenu) menu.newInstance(id, inv, slot, s); } catch (ReflectiveOperationException | RuntimeException e) { warn(e); return null; }
    }
    static final int DISMISSED = 2, TOO_LITTLE_FUEL = 6, NO_GROUND = 7, TOO_MANY = 13;
    /** The latest answer in that window: a running number and, in the lowest eight bits, what happened. */
    static int answer(AbstractContainerMenu m) { try { return ((Number) m.getClass().getMethod("actionFeedbackValue").invoke(m)).intValue(); } catch (ReflectiveOperationException | RuntimeException e) { warn(e); return 0; } }
}
