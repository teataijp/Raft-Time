package com.raftime.endlessocean.echo;

import com.yuriscat.echowarrior.compat.EchoHeroType1211;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1211;
import com.yuriscat.echowarrior.compat.item.*;
import com.yuriscat.echowarrior.config.TunerConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

import java.util.*;

/** Everything that names a class of Echo Warrior and is not the creature itself. Only touched once {@link Join#ready} has said yes. */
public final class Heroes {
    private Heroes() {}
    private static final Map<EchoHeroType1211, Cast.Hero> OURS = new EnumMap<>(EchoHeroType1211.class);
    static void check() { for (Cast.Hero h : Cast.ALL) { EchoHeroType1211 t = EchoHeroType1211.valueOf(h.id()); if (!t.id().equals(h.id()) || t.skillCount() != Cast.SKILLS || EchoHeroType1211.values()[t.ordinal()] != t) throw new IllegalStateException(h.id()); OURS.put(t, h); } }

    public static Cast.Hero of(EchoHeroType1211 t) { return t == null ? null : OURS.get(t); }
    public static Cast.Hero of(ItemStack s) { return s.getItem() instanceof EchoRelicItem1211 r ? of(r.heroType()) : null; }
    /** Whose relic a summoner holds, if it is one of ours. */
    static Cast.Hero inside(ItemStack s) { return s.getItem() instanceof EchoSummonerItem1211 ? of(EchoSummonerItem1211.relicStack(s)) : null; }
    static EchoHeroType1211 type(Cast.Hero h) { return EchoHeroType1211.valueOf(h.id()); }
    // ---- how far the active skill of an Echo that is about has recovered, by the name of its relic. The mod asks for it with the relic in hand.
    private static final Map<String, Float> GAUGE = new HashMap<>();
    static void gauge(String relic, float share) { if (!relic.isEmpty()) { if (share >= 1) GAUGE.remove(relic); else GAUGE.put(relic, share); } }
    public static int gauge(ItemStack relic, long now) { return Math.round(1000 * GAUGE.getOrDefault(EchoRelicState1211.relicId(relic), 1f)); }
    /** The mod's own rule for when wounds begin to close. */
    static boolean rested(LivingEntity e, long now, long last) { return e.tickCount - Math.max(e.getLastHurtByMobTimestamp(), e.getLastHurtMobTimestamp()) >= TunerConfig.integer("restDelay") * 20 && now - last >= Math.round(TunerConfig.value("healPeriod") * 20); }

    static Item relic(Item.Properties p, Cast.Hero h) { return new EchoRelicItem1211(p, type(h)); }

    /** The creature for a relic of ours, or null when it is one of the mod's own. */
    public static EchoWarriorEntity1211 create(Level l, Cast.Hero h) { return h != null && EchoReg.ECHO.get().create(l) instanceof PirateEcho e ? e.become(h.id()) : null; }

    /** One without a summoner, for the tests. */
    public static Mob stray(Level l, String who, UUID owner) { PirateEcho e = (PirateEcho) create(l, Cast.of(who)); e.belong(owner); return e; }
    @SuppressWarnings("unchecked") static Entity make(EntityType<Entity> t, Level l) { return new PirateEcho((EntityType<? extends PathfinderMob>) (EntityType<?>) t, l); }
    static net.minecraft.world.entity.ai.attributes.AttributeSupplier attributes() { return PirateEcho.attributes().build(); }
}
