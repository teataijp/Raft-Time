package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.client.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Underwater fog starts at the real wave surface. */
@Mixin(value = Camera.class, priority = 1500) // after Sable, which has its own idea of dry places
public abstract class CameraFluidMixin {
    @Shadow private Vec3 position;
    @Inject(method = "getFluidInCamera", at = @At("RETURN"), cancellable = true)
    private void eo$waves(CallbackInfoReturnable<FogType> c) {
        Level l = Minecraft.getInstance().level;
        if (l != null && c.getReturnValue() == FogType.LAVA && position.y > 20 && position.y < 34 && Ocean.hot(l) && Double.isNaN(Ships.holdWater(l, position)) && Ships.isDry(l, position, 0)) { c.setReturnValue(FogType.NONE); return; }
        if (l == null || c.getReturnValue() != FogType.NONE && c.getReturnValue() != FogType.WATER) return;
        // water in a leaking hold, on whatever sea the ship floats
        double hold = Ships.holdWater(l, position); if (!Double.isNaN(hold)) { c.setReturnValue(position.y >= hold ? FogType.NONE : Ocean.hot(l) ? FogType.LAVA : FogType.WATER); return; }
        Ocean o = Ocean.of(l);
        if (!o.appliesTo(l) || position.y < 40 || position.y > 100 || !o.follows(l, position.x, position.y, position.z)) return;
        if (position.y < 62 && c.getReturnValue() == FogType.NONE) return;
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        c.setReturnValue(position.y < o.surface(l, position.x, position.z, pt) && !Ships.isDry(l, position, pt) ? FogType.WATER : FogType.NONE);
    }
}
