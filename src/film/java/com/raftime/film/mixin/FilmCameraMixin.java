package com.raftime.film.mixin;

import com.raftime.film.Reel;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the camera where the shot wants it, last of all, and lets the captain be seen. */
@Mixin(value = Camera.class, priority = 2500)
public abstract class FilmCameraMixin {
    @Shadow private float xRot;
    @Shadow private float yRot;
    @Shadow private boolean detached;
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f forwards;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Inject(method = "setup", at = @At("TAIL"))
    private void film$place(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float pt, CallbackInfo ci) {
        double[] v = Reel.view(); if (v == null || Reel.own()) return; float deg = (float) (java.lang.Math.PI / 180);
        setPosition(v[0], v[1], v[2]); yRot = (float) v[3]; xRot = (float) v[4]; this.detached = true;
        rotation.rotationYXZ((float) java.lang.Math.PI - yRot * deg, -xRot * deg, (float) -v[6] * deg);
        forwards.set(0, 0, -1).rotate(rotation); up.set(0, 1, 0).rotate(rotation); left.set(-1, 0, 0).rotate(rotation);
    }
}
