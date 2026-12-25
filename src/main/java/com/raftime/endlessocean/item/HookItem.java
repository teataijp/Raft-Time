package com.raftime.endlessocean.item;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.entity.HookEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

import java.util.*;

/**
 * Press and release to throw, a little harder when held for a moment. Things adrift and creatures are wound in with the button held.
 * A hook that has bitten into a block holds: then the button winds the thrower in, see grapple/Rider. Sneak and click pulls it back empty.
 */
public class HookItem extends Item {
    private static final Set<UUID> REELING = new HashSet<>();
    public final int tier;
    public HookItem(int tier, Properties p) { super(p); this.tier = tier; }
    /** 0 to 2 for wood, iron and diamond, 3 for the Long Arm. */
    public static int grade(ItemStack s) {
        if (!(s.getItem() instanceof HookItem h)) return 0; var n = s.get(DataComponents.ITEM_NAME);
        return n != null && n.getContents() instanceof TranslatableContents t && t.getKey().equals("endlessocean.legend.long_arm") ? 3 : h.tier;
    }
    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.SPEAR; }
    @Override public int getUseDuration(ItemStack s, LivingEntity e) { return 72000; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!level.isClientSide) {
            HookEntity h = HookEntity.of(p);
            // hanging from it, sneaking lets out rope and must not drop them
            if (h != null && p.isShiftKeyDown() && !(h.held() && !p.onGround() && !p.isInWater())) { h.discard(); return InteractionResultHolder.success(s); }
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
        throwHook(p, s, Math.min(1f, (getUseDuration(s, e) - left) / 10f));
    }

    public HookEntity throwHook(ServerPlayer p, ItemStack s, float power) {
        HookEntity h = new HookEntity(Reg.HOOK.get(), p.level());
        h.launch(p, power, grade(s));
        p.level().addFreshEntity(h);
        p.level().playSound(null, p.blockPosition(), Reg.SOUND_HOOK_THROW.get(), SoundSource.PLAYERS, 0.8f, 0.9f + power * 0.3f);
        s.hurtAndBreak(1, p, LivingEntity.getSlotForHand(p.getUsedItemHand()));
        return h;
    }
}
