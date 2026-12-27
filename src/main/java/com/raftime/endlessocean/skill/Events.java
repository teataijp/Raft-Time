package com.raftime.endlessocean.skill;

import com.raftime.endlessocean.entity.ShipProjectile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

import java.util.*;

/** What happens when somebody is hurt, falls, shoots, drinks or learns near an Echo with skills. */
public final class Events {
    private Events() {}
    private static boolean idle() { return Skills.HANDS.isEmpty() && Harm.ALL.isEmpty(); }
    private static List<Hand> near(LivingEntity e, double r) { List<Hand> o = new ArrayList<>(); for (Hand h : Skills.HANDS.values()) if (h.body().level() == e.level() && h.body().isAlive() && h.body().distanceToSqr(e) <= r * r) o.add(h); return o; }

    @SubscribeEvent
    public static void hurt(LivingIncomingDamageEvent e) {
        LivingEntity x = e.getEntity(); DamageSource s = e.getSource(); if (x.level().isClientSide || idle() || s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        LivingEntity by = s.getEntity() instanceof LivingEntity a && a != x ? a : null; Hand.Blow b = Hand.blow != null && Hand.blow.on() == x ? Hand.blow : null; Hand me = Skills.hand(x); Harm mine = Harm.at(x), his = by == null ? null : Harm.at(by); boolean flying = s.is(DamageTypeTags.IS_PROJECTILE); float f = 1;
        if (his != null) { if (b == null && (his.stunned() || his.fails())) { e.setCanceled(true); return; } f *= (1 + his.stat("damage") / 100) * (1 - his.handicap("weaken") / 100); }
        if (me != null && !me.takes(s, by, e.getAmount(), flying)) { e.setCanceled(true); return; }
        // a pawn of light steps in front
        if (by != null && e.getAmount() >= 1) for (Hand h : near(x, 6)) if (h.friend(x)) for (Hand.Passive p : h.passives("orbit")) if (p.step().is("what", "hit") && h.spend(p.step())) { SkillNet.line(h.level(), h.kit.colours[1], h.body(), x, 10); SkillNet.puff(h.level(), SkillNet.BLOCK, h.kit.colours[1], x, null, 1, 12); e.setCanceled(true); return; }
        if (mine != null) { f *= 1 + mine.handicap("expose") / 100; if (by != null && (b == null || !b.dot())) f *= 1 + mine.marked(by) / 100; float w = mine.stat("ward"); if (flying) w += mine.stat("missile_ward"); if (s.is(DamageTypeTags.IS_EXPLOSION)) w += mine.stat("blast_ward"); if (s.is(DamageTypeTags.IS_FREEZING)) w += mine.stat("cold_ward"); f *= 1 - Math.min(60, w) / 100; }
        if (me != null) f *= me.ward(s, by); if (f != 1) e.setAmount(e.getAmount() * f);
        if (b != null && b.ignore() > 0) { float part = 1 - Math.min(100, b.ignore()) / 100; e.addReductionModifier(DamageContainer.Reduction.ARMOR, (c, r) -> r * part); }
    }
    /** Not One Sailor: before any totem has to be used up. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void last(LivingDamageEvent.Pre e) {
        LivingEntity x = e.getEntity(); if (x.level().isClientSide || Skills.HANDS.isEmpty() || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || e.getNewDamage() < x.getHealth() + x.getAbsorptionAmount()) return;
        for (Hand h : near(x, 8)) if (h.body() != x && h.friend(x)) for (Hand.Passive p : h.passives("rescue")) if (p.step().is("what", "fall") && h.ready(p.step())) { h.pause(p.step()); e.setNewDamage(Math.max(0, x.getHealth() + x.getAbsorptionAmount() - 1)); SkillNet.line(h.level(), h.kit.colours[1], h.body(), x, 20); SkillNet.puff(h.level(), SkillNet.BURST, h.kit.colours[1], x, null, 1.4f, 20); return; }
    }
    private static int deep;
    @SubscribeEvent
    public static void hurt(LivingDamageEvent.Post e) {
        LivingEntity x = e.getEntity(); if (x.level().isClientSide || Skills.HANDS.isEmpty() || e.getNewDamage() <= 0 || deep > 2) return; LivingEntity by = e.getSource().getEntity() instanceof LivingEntity a && a != x ? a : null; boolean dot = Hand.blow != null && Hand.blow.dot() && Hand.blow.on() == x; Hand me = Skills.hand(x);
        if (me != null || x instanceof Player || Sides.owner(x) != null) Harm.of(x).lose(e.getNewDamage()); if (by == null) return; deep++;
        try { // stings and thorns answer no stings
            boolean hand = !e.getSource().is(DamageTypeTags.IS_PROJECTILE) && e.getSource().getDirectEntity() == by; for (Hand h : near(x, 16)) { if (!dot && (h == me || h.friend(x))) h.answers(x, by, e.getNewDamage(), hand);
                if (h.friend(by)) for (Hand.Passive p : h.passives("mark")) if (p.step().is("of", "allies") && h.foe(x)) { Harm.of(x).reveal(p.step().ticks("seconds", 5)); if (h.now() % 20 < 4) SkillNet.puff(h.level(), SkillNet.MARK, h.kit.colours[1], x, null, 0.6f, 30); } } } finally { deep--; }
    }
    @SubscribeEvent
    public static void died(LivingDeathEvent e) { LivingEntity x = e.getEntity(); if (x.level().isClientSide || Skills.HANDS.isEmpty() || !(e.getSource().getEntity() instanceof LivingEntity by)) return; for (Hand h : List.copyOf(Skills.HANDS.values())) if (h.body() == by) h.killed(x, true); else if (h.body().level() == x.level() && h.friend(by)) h.killed(x, false); }
    /** Skills that hurt many at once throw nobody about unless they say so. */
    @SubscribeEvent
    public static void thrown(LivingKnockBackEvent e) { if (Hand.blow != null && Hand.blow.on() == e.getEntity() && !Hand.blow.basic()) e.setCanceled(true); Harm h = Harm.at(e.getEntity()); if (h != null && !e.getEntity().level().isClientSide && (h.stat("steady") > 0 || h.held())) e.setCanceled(true); }
    @SubscribeEvent
    public static void shot(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel) || Harm.ALL.isEmpty() || !(e.getEntity() instanceof Projectile p) || p instanceof ShipProjectile || !(p.getOwner() instanceof LivingEntity o)) return; Harm h = Harm.at(o); if (h == null) return;
        float k = (1 + h.stat("missile_speed") / 100) * (h.stat("short") > 0 ? 0.5f : 1); if (k != 1) { p.setDeltaMovement(p.getDeltaMovement().scale(k)); p.hurtMarked = true; }
    }
    @SubscribeEvent
    public static void learnt(PlayerXpEvent.PickupXp e) { Harm h = Harm.at(e.getEntity()); if (h != null && h.stat("xp") > 0 && !e.getEntity().level().isClientSide) { float n = e.getOrb().value * (1 + h.stat("xp") / 100); e.getOrb().value = (int) n + (e.getEntity().getRandom().nextFloat() < n - (int) n ? 1 : 0); } }
    private static boolean longer;
    /** Good potions last longer. Those that come again and again, as from beacons, do not. */
    @SubscribeEvent
    public static void drunk(MobEffectEvent.Added e) {
        LivingEntity x = e.getEntity(); if (longer || !(x.level() instanceof ServerLevel l) || !(x instanceof Player)) return; Harm h = Harm.at(x); MobEffectInstance i = e.getEffectInstance(); if (h == null || h.stat("potion") <= 0 || i == null || i.isAmbient() || i.isInfiniteDuration() || i.getDuration() < 200 || i.getEffect().value().getCategory() != MobEffectCategory.BENEFICIAL || e.getOldEffectInstance() != null && e.getOldEffectInstance().getAmplifier() >= i.getAmplifier()) return;
        int d = Math.round(i.getDuration() * (1 + h.stat("potion") / 100)); Skills.later(l, 1, () -> { longer = true; try { if (x.hasEffect(i.getEffect())) x.addEffect(new MobEffectInstance(i.getEffect(), d, i.getAmplifier(), false, i.isVisible(), i.showIcon())); } finally { longer = false; } });
    }
}
