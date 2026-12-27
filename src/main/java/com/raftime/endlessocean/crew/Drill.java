package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.entity.ShipProjectile;
import com.raftime.endlessocean.ship.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;

/** What a ship's crew papers do for the hands signed on her: harder blows and more health, wherever they fight for her. */
@EventBusSubscriber(modid = EndlessOcean.ID)
public final class Drill {
    private Drill() {}
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "crew_papers");

    /** 1 for everybody who is no hand of a player's ship. */
    public static double factor(Entity e) { Sailor s = Crews.sailor(e); return s == null || s.ghost || !(e.level() instanceof ServerLevel l) ? 1 : Upgrades.factor(Fleet.of(l).get(s.home), Upgrades.Kind.CREW); }

    /** Brings somebody's health to what the ship gives now. The share that is left of it stays the same. */
    static void tune(LivingEntity e, double k) {
        AttributeInstance a = e.getAttribute(Attributes.MAX_HEALTH); if (a == null) return; AttributeModifier m = a.getModifier(ID); double was = m == null ? 0 : m.amount(), now = k - 1; if (Math.abs(was - now) < 1e-9) return;
        float share = Mth.clamp(e.getHealth() / e.getMaxHealth(), 0, 1); a.removeModifier(ID); if (now > 0) a.addPermanentModifier(new AttributeModifier(ID, now, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)); if (e.isAlive()) e.setHealth(Math.max(0.5f, share * e.getMaxHealth()));
    }
    /** Twice a second for every crew. */
    static void tick(Company c, Vessel v) { double k = Upgrades.factor(v, Upgrades.Kind.CREW); for (Sailor s : c.hands.values()) if (!s.ghost && s.here()) tune(s.mob, k); }

    /** Somebody whose ship went down or was left while they were not loaded. */
    @SubscribeEvent public static void join(EntityJoinLevelEvent e) { if (!e.getLevel().isClientSide && e.getEntity() instanceof Mob m && m.getAttribute(Attributes.MAX_HEALTH) instanceof AttributeInstance a && a.hasModifier(ID) && Crews.sailor(m) == null) tune(m, 1); }
    /** Blows and arrows of a hand. Shots of the ship's guns are the business of the cannon papers. */
    @SubscribeEvent public static void strike(LivingIncomingDamageEvent e) { if (e.getSource().getEntity() instanceof Mob m && !(e.getSource().getDirectEntity() instanceof ShipProjectile)) { double k = factor(m); if (k > 1) e.setAmount((float) (e.getAmount() * k)); } }
    /** The game knows no more than 1,024 health. What goes beyond is taken off every wound instead. */
    @SubscribeEvent(priority = EventPriority.LOW) public static void wound(LivingDamageEvent.Pre e) {
        double k = factor(e.getEntity()); if (k <= 1 || e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return; AttributeInstance a = e.getEntity().getAttribute(Attributes.MAX_HEALTH); if (a == null || !(a.getAttribute().value() instanceof RangedAttribute r)) return;
        double want = a.getBaseValue(); for (AttributeModifier m : a.getModifiers()) if (m.operation() == AttributeModifier.Operation.ADD_VALUE) want += m.amount(); double sum = 1; for (AttributeModifier m : a.getModifiers()) if (m.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) sum += m.amount(); want *= sum; for (AttributeModifier m : a.getModifiers()) if (m.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) want *= 1 + m.amount();
        if (want > r.getMaxValue()) e.setNewDamage((float) (e.getNewDamage() * r.getMaxValue() / want));
    }
}
