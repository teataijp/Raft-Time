package com.raftime.endlessocean.item;

import com.raftime.endlessocean.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

import java.util.List;

/** A legendary find. Eating it adds two hearts for good: they survive death, logging out and restarts. */
public class TidalHeartItem extends Item {
    private static final String KEY = "endlessocean_hearts";
    private static final ResourceLocation BONUS = ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "tidal_hearts");
    public static final int HEARTS = 2;
    public TidalHeartItem(Properties p) { super(p); }

    /** Kept in the part of a player's data that is copied to their next life. */
    public static int hearts(Player p) { return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getInt(KEY); }

    /** The same count on either side. Clients only know it from the synced health bonus. */
    private static int known(Player p) {
        if (!p.level().isClientSide) return hearts(p);
        AttributeInstance a = p.getAttribute(Attributes.MAX_HEALTH);
        AttributeModifier m = a == null ? null : a.getModifier(BONUS);
        return m == null ? 0 : (int) Math.round(m.amount() / 2);
    }

    /** Applies the hearts a player has eaten, up to the configured most. What was eaten stays on record if that limit is lowered. */
    public static void refresh(ServerPlayer p, boolean heal) {
        AttributeInstance a = p.getAttribute(Attributes.MAX_HEALTH);
        int n = Math.min(hearts(p), EOConfig.MAX_HEARTS.get());
        if (a == null) return;
        a.removeModifier(BONUS);
        if (n > 0) a.addPermanentModifier(new AttributeModifier(BONUS, n * 2.0, AttributeModifier.Operation.ADD_VALUE));
        if (heal) p.setHealth(p.getMaxHealth());
    }

    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack s, LivingEntity e) { return 40; }
    @Override public SoundEvent getDrinkingSound() { return SoundEvents.HONEY_DRINK; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h);
        if (known(p) + HEARTS > EOConfig.MAX_HEARTS.get()) { if (!l.isClientSide) p.displayClientMessage(Component.translatable("endlessocean.heart.full"), true); return InteractionResultHolder.fail(s); }
        p.startUsingItem(h);
        return InteractionResultHolder.consume(s);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack s, Level l, LivingEntity e) {
        if (!(e instanceof ServerPlayer p) || hearts(p) + HEARTS > EOConfig.MAX_HEARTS.get()) return s;
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.putInt(KEY, kept.getInt(KEY) + HEARTS);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        refresh(p, false);
        p.heal(HEARTS * 2);
        ((ServerLevel) l).sendParticles(ParticleTypes.HEART, p.getX(), p.getY(1), p.getZ(), 10, 0.5, 0.4, 0.5, 0);
        l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 0.8f);
        p.displayClientMessage(Component.translatable("endlessocean.heart.gained", HEARTS), true);
        s.consume(1, p);
        return s;
    }

    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { t.add(Component.translatable("item.endlessocean.tidal_heart.desc", HEARTS).withStyle(ChatFormatting.AQUA)); }
}
