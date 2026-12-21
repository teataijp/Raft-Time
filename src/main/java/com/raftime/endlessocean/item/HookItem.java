package com.raftime.endlessocean.item;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.entity.HookEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

import java.util.*;

/** Hold to charge and release to throw. Hold again to reel, release to pause, sneak and click to pull it back empty. */
public class HookItem extends Item {
    private static final Set<UUID> REELING = new HashSet<>();
    public final int tier;
    public HookItem(int tier, Properties p) { super(p); this.tier = tier; }
    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.SPEAR; }
    @Override public int getUseDuration(ItemStack s, LivingEntity e) { return 72000; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!level.isClientSide) {
            HookEntity h = HookEntity.of(p);
            if (h != null && p.isShiftKeyDown()) { h.discard(); return InteractionResultHolder.success(s); }
            if (h != null) REELING.add(p.getUUID()); else REELING.remove(p.getUUID());
        }
        p.startUsingItem(hand);
        return InteractionResultHolder.consume(s);
    }

    @Override
    public void onUseTick(Level level, LivingEntity e, ItemStack s, int left) {
        if (e instanceof ServerPlayer p && REELING.contains(p.getUUID())) { HookEntity h = HookEntity.of(p); if (h != null) h.reel(p); }
    }

    @Override
    public void releaseUsing(ItemStack s, Level level, LivingEntity e, int left) {
        if (!(e instanceof ServerPlayer p) || REELING.remove(p.getUUID()) || HookEntity.of(p) != null) return;
        throwHook(p, s, Math.min(1f, (getUseDuration(s, e) - left) / 22f));
    }

    public HookEntity throwHook(ServerPlayer p, ItemStack s, float power) {
        HookEntity h = new HookEntity(Reg.HOOK.get(), p.level());
        h.launch(p, power, tier);
        p.level().addFreshEntity(h);
        p.level().playSound(null, p.blockPosition(), Reg.SOUND_HOOK_THROW.get(), SoundSource.PLAYERS, 0.8f, 0.9f + power * 0.3f);
        s.hurtAndBreak(1, p, LivingEntity.getSlotForHand(p.getUsedItemHand()));
        return h;
    }
}
