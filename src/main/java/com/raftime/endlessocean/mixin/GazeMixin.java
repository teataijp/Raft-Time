package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Four of the Echo Warrior mod's people look every tick whether any player of the world, however far away, looks them in the eye, and load
 * or make every chunk between them to find out. At sea players are thousands of blocks apart and the server stands still. Beyond 64 blocks
 * nobody meets anybody's eye. Does nothing without that mod or when it has changed.
 */
@Pseudo
@Mixin(targets = {"com.yuriscat.echowarrior.compat.entity.EgyptianArcherEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.AztecWarriorEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.RomanLegionaryEchoEntity1211", "com.yuriscat.echowarrior.compat.entity.GuandaoVisualBehavior1211"}, remap = false)
public abstract class GazeMixin {
    @WrapOperation(method = {"hasClearViewFromPlayer", "samplePlayerHeadGaze"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"), require = 0)
    private BlockHitResult endlessocean$near(Level l, ClipContext c, Operation<BlockHitResult> o) { return c.getFrom().distanceToSqr(c.getTo()) > 4096 ? new BlockHitResult(c.getFrom(), Direction.UP, BlockPos.containing(c.getFrom()), false) : o.call(l, c); }
}
