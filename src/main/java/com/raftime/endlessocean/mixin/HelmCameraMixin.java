package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.client.HelmCamera;
import net.minecraft.client.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Moves the camera between the helmsman's eyes and the bird's-eye view, after everybody else has placed it. Culling, fog, sound and the sea all ask the camera where it is. */
@Mixin(value = Camera.class, priority = 1600)
public abstract class HelmCameraMixin {
    @Shadow private Vec3 position;
    @Shadow private float xRot;
    @Shadow private float yRot;
    @Shadow private boolean detached;
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f forwards;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Shadow protected abstract void setPosition(double x, double y, double z);

    @ModifyVariable(method = "setup", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean eo$eyes(boolean detached) { return detached && !HelmCamera.fromEyes(); }

    @Inject(method = "setup", at = @At("TAIL"))
    private void eo$bird(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float pt, CallbackInfo ci) {
        if (entity != Minecraft.getInstance().player) return;
        float deg = (float) (java.lang.Math.PI / 180), roll = -rotation.getEulerAnglesYXZ(new Vector3f()).z / deg; double[] v = HelmCamera.view(position, yRot, xRot, roll, pt); if (v == null) return;
        setPosition(v[0], v[1], v[2]); yRot = (float) v[3]; xRot = (float) v[4]; this.detached = v[6] > 0;
        rotation.rotationYXZ((float) java.lang.Math.PI - yRot * deg, -xRot * deg, (float) -v[5] * deg);
        forwards.set(0, 0, -1).rotate(rotation); up.set(0, 1, 0).rotate(rotation); left.set(-1, 0, 0).rotate(rotation);
    }
}
