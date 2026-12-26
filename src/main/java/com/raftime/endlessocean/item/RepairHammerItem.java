package com.raftime.endlessocean.item;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.ship.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.Tags;

import java.util.function.Predicate;

/** Look at a ship block to read its hit points; hold right-click to hammer it back together with matching material. */
public class RepairHammerItem extends Item {
    private static final int STRIKE = 10;
    public RepairHammerItem(Properties p) { super(p); }
    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.CUSTOM; }
    @Override public int getUseDuration(ItemStack s, LivingEntity e) { return 72000; }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) { p.startUsingItem(h); return InteractionResultHolder.consume(p.getItemInHand(h)); }

    private static BlockPos aimed(Player p) {
        HitResult r = p.pick(p.blockInteractionRange(), 0, false);
        return r instanceof BlockHitResult b && r.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : null;
    }

    @Override
    public void inventoryTick(ItemStack s, Level level, Entity e, int slot, boolean held) {
        if (!held || !(e instanceof ServerPlayer p) || p.tickCount % 5 != 0) return;
        BlockPos pos = aimed(p);
        if (pos == null || Ships.containing(level, pos) == null) return;
        BlockState st = level.getBlockState(pos);
        float max = ShipDurability.maxHp(Fleet.at(p.serverLevel(), pos), st);
        if (Float.isInfinite(max)) { p.displayClientMessage(Component.translatable("endlessocean.hammer.core"), true); return; }
        float hp = ShipDurability.hp(p.serverLevel(), pos);
        // the readout would otherwise cover the reason why nothing is being repaired
        if (hp < max && p.isUsingItem() && p.getUseItem() == s && !p.hasInfiniteMaterials() && supply(p, st) < 0) { p.displayClientMessage(Component.translatable("endlessocean.hammer.no_material"), true); return; }
        p.displayClientMessage(st.getBlock().getName().append(": " + Math.round(hp) + " / " + Math.round(max) + " HP").withStyle(hp >= max ? ChatFormatting.GREEN : hp > max / 2 ? ChatFormatting.YELLOW : ChatFormatting.RED), true);
    }

    @Override
    public void onUseTick(Level level, LivingEntity e, ItemStack s, int left) {
        int t = getUseDuration(s, e) - left;
        if (t % STRIKE != 6 || !(e instanceof ServerPlayer p)) return;
        BlockPos pos = aimed(p);
        if (pos != null) strike((ServerLevel) level, p, pos, s);
    }

    /** One hammer blow. Costs one matching item per blow and restores a quarter of the block, at least 25 HP. */
    public static boolean strike(ServerLevel level, ServerPlayer p, BlockPos pos, ItemStack hammer) {
        BlockState st = level.getBlockState(pos);
        Vessel v = Fleet.at(level, pos); if (v == null || v.worn(pos) <= 0) return false;
        if (!p.hasInfiniteMaterials()) {
            int slot = supply(p, st);
            if (slot < 0) { p.displayClientMessage(Component.translatable("endlessocean.hammer.no_material"), true); return false; }
            p.getInventory().getItem(slot).shrink(1);
        }
        ShipDurability.repair(level, pos, Math.max(25, ShipDurability.maxHp(v, st) / 4));
        Vec3 w = Ships.worldCenter(level, pos);
        level.playSound(null, w.x, w.y, w.z, Reg.SOUND_HAMMER.get(), SoundSource.PLAYERS, 0.8f, 0.9f + level.random.nextFloat() * 0.2f);
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, st), w.x, w.y + 0.5, w.z, 8, 0.3, 0.1, 0.3, 0.05);
        hammer.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        return true;
    }

    /** Inventory slot holding something that can mend this block, or -1. */
    private static int supply(ServerPlayer p, BlockState st) {
        Predicate<ItemStack> m = material(st);
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (m.test(p.getInventory().getItem(i))) return i;
        return -1;
    }

    /** What mends a block: planks for wood, iron for metal, stone for stone, or simply another of the same. */
    public static Predicate<ItemStack> material(BlockState s) {
        Item self = s.getBlock().asItem();
        if (s.is(Reg.FOUNDATION.get()) || s.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE) && s.getBlock().asItem() instanceof BlockItem && !s.is(net.minecraft.tags.BlockTags.LOGS)) return i -> i.is(ItemTags.PLANKS) || !i.isEmpty() && i.is(self);
        if (s.getBlock() instanceof com.raftime.endlessocean.block.WeaponBlock || s.is(Reg.REINFORCED_FOUNDATION.get()) || s.is(Reg.ANCHOR_WINCH.get()) || s.getSoundType() == net.minecraft.world.level.block.SoundType.METAL)
            return i -> i.is(Tags.Items.INGOTS_IRON) || !i.isEmpty() && i.is(self);
        if (s.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE)) return i -> i.is(ItemTags.STONE_TOOL_MATERIALS) || !i.isEmpty() && i.is(self);
        return i -> !i.isEmpty() && i.is(self);
    }
}
