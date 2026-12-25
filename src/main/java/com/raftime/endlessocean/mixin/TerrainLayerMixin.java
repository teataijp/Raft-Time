package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.client.SeaRenderer;
import net.minecraft.client.renderer.*;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The moving sea is drawn as the first of the translucent terrain. Applied late, so it still finds the method when Sodium has replaced its body. */
@Mixin(value = LevelRenderer.class, priority = 1500)
public abstract class TerrainLayerMixin {
    @Inject(method = "renderSectionLayer", at = @At("HEAD"))
    private void eo$sea(RenderType type, double x, double y, double z, Matrix4f view, Matrix4f projection, CallbackInfo ci) { SeaRenderer.layer(type, x, y, z, view, projection); }
}
