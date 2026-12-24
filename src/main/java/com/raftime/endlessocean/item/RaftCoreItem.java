package com.raftime.endlessocean.item;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.*;

/** Used on water, or on the shore right beside it, this launches a raft of nine blocks. The bow points the way the player looks. */
public class RaftCoreItem extends BlockItem {
    public RaftCoreItem(Block b, Properties p) { super(b, p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand); BlockHitResult hit = getPlayerPOVHitResult(level, p, ClipContext.Fluid.ANY);
        return hit.getType() == HitResult.Type.BLOCK ? new InteractionResultHolder<>(launch(level, p, s, hit.getLocation()), s) : InteractionResultHolder.pass(s);
    }
    @Override public InteractionResult useOn(UseOnContext c) { return c.getPlayer() == null ? InteractionResult.FAIL : launch(c.getLevel(), c.getPlayer(), c.getItemInHand(), c.getClickLocation()); }

    private InteractionResult launch(Level level, Player p, ItemStack s, Vec3 at) {
        if (!(level instanceof ServerLevel l) || !(p instanceof ServerPlayer sp)) return InteractionResult.sidedSuccess(level.isClientSide);
        if (Ships.isStorage(l, at)) return no(sp, "endlessocean.core.on_ship");
        BlockPos berth = Shipyard.berth(l, at); if (berth == null) return no(sp, Ocean.hot(l) ? "endlessocean.core.no_lava" : "endlessocean.core.no_water");
        Vessel v = Shipyard.launch(l, berth, p.getDirection(), sp); if (v == null) return no(sp, "endlessocean.core.no_water");
        s.consume(1, p); p.awardStat(Stats.ITEM_USED.get(this));
        l.playSound(null, berth, Reg.SOUND_HAMMER.get(), SoundSource.BLOCKS, 1, 0.8f); l.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH, berth.getX() + 0.5, berth.getY() + 1, berth.getZ() + 0.5, 60, 1.4, 0.2, 1.4, 0.2);
        sp.displayClientMessage(Component.translatable("endlessocean.core.launched"), true);
        return InteractionResult.CONSUME;
    }
    private static InteractionResult no(ServerPlayer p, String key) { p.displayClientMessage(Component.translatable(key), true); return InteractionResult.FAIL; }
}
