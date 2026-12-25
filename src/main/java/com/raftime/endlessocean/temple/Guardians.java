package com.raftime.endlessocean.temple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/** Who guards a temple: ownerless Echoes where Echo Warrior is installed, otherwise the game's own fighters. */
final class Guardians {
    private Guardians() {}
    private static final String[] BLADES = {"roman_legionary_echo", "viking_berserker_echo", "japanese_samurai_echo", "aztec_warrior_echo"};

    @Nullable private static EntityType<?> echo(String n) { return BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("echo_warrior", n)).orElse(null); }
    private static EntityType<?> kind(ServerLevel l, String role) {
        EntityType<?> e = switch (role) { case "soldier" -> echo(BLADES[l.random.nextInt(BLADES.length)]); case "archer" -> echo("egyptian_archer_echo"); case "captain" -> echo("guandao_warrior_echo"); default -> null; }; if (e != null) return e;
        return switch (role) { case "drowned" -> EntityType.DROWNED; case "guardian" -> EntityType.GUARDIAN; case "archer" -> EntityType.PILLAGER; default -> EntityType.VINDICATOR; };
    }
    /** Puts one guardian in place, or returns null when it could not be made. */
    @Nullable static Mob stand(ServerLevel l, BlockPos p, String role, String mark) {
        Entity e = kind(l, role).create(l); if (!(e instanceof Mob m)) return null; m.moveTo(p.getX() + .5, p.getY() + .05, p.getZ() + .5, l.random.nextFloat() * 360, 0);
        if (m instanceof Enemy) EventHooks.finalizeMobSpawn(m, l, l.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null); m.setPersistenceRequired(); m.setCanPickUpLoot(false); m.addTag(mark);
        if (role.equals("captain")) {
            m.addTag("eo_captain"); m.setCustomName(Component.translatable("endlessocean.temple.captain")); m.setCustomNameVisible(true); AttributeInstance h = m.getAttribute(Attributes.MAX_HEALTH); if (h != null) h.setBaseValue(Math.max(80, h.getBaseValue() * 2)); m.setHealth(m.getMaxHealth());
            if (m instanceof Enemy) { m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)); for (EquipmentSlot q : EquipmentSlot.values()) m.setDropChance(q, 0); }
        }
        return l.addFreshEntity(m) ? m : null;
    }
    /** Echoes without a master look for nobody by themselves: point them at the nearest player, and make sure that being caught by one hurts. */
    static void drive(List<Mob> all, List<ServerPlayer> near, long t) {
        for (Mob m : all) {
            if (m instanceof Enemy) continue; ServerPlayer best = null; double d = 24 * 24; for (ServerPlayer p : near) if (!p.isCreative() && !p.isSpectator() && p.isAlive() && m.distanceToSqr(p) < d) { d = m.distanceToSqr(p); best = p; }
            if (m.getTarget() != best) m.setTarget(best); if (best == null) continue; if (t % 10 == 0 && d > 4) m.getNavigation().moveTo(best, 1.1); if ((t + m.getId()) % 25 == 0 && d < 6.3 && m.hasLineOfSight(best)) best.hurt(m.damageSources().mobAttack(m), m.getTags().contains("eo_captain") ? 8 : 5);
        }
    }
}
