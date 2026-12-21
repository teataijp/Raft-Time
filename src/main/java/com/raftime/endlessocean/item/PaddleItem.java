package com.raftime.endlessocean.item;

import com.raftime.endlessocean.ship.ShipControl;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

public class PaddleItem extends Item {
    /** One full stroke, and the moment in it when the blade bites. */
    public static final int STROKE = 16, BITE = 7;
    public PaddleItem(Properties p) { super(p); }
    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.CUSTOM; }
    @Override public int getUseDuration(ItemStack s, LivingEntity e) { return 72000; }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) { p.startUsingItem(h); return InteractionResultHolder.consume(p.getItemInHand(h)); }
    @Override
    public void onUseTick(Level level, LivingEntity e, ItemStack s, int left) {
        if (e instanceof ServerPlayer p && (getUseDuration(s, e) - left) % STROKE == BITE) ShipControl.stroke(p.serverLevel(), p);
    }
}
