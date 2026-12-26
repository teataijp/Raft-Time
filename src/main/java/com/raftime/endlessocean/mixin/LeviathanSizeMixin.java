package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The size attribute only grows the Leviathan's picture and its main hit box. Its head and tail boxes, the reach of its
 * attacks and the places where it holds people are fixed numbers, so they grow by the same factor here. Only the guardian of the End temple is touched.
 */
@Pseudo
@Mixin(targets = "com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Leviathan.The_Leviathan_Entity", remap = false)
public abstract class LeviathanSizeMixin {
    /** Head, tail and tail tip: how far along the body, and how far up or down when it pitches. */
    @Unique private static final double[][] EO_PARTS = {{-3.8, 3}, {3.3, -5}, {4.7, -8}};
    @Unique private LivingEntity eo$self() { return (LivingEntity) (Object) this; }
    @Unique private float eo$size() { return com.raftime.endlessocean.boss.Guardian.is(eo$self()) ? eo$self().getScale() : 1; }

    @Inject(method = "tick", at = @At("TAIL"))
    private void eo$parts(CallbackInfo ci) {
        LivingEntity e = eo$self(); if (!com.raftime.endlessocean.boss.Guardian.is(e)) return;
        var parts = e.getParts();
        if (parts == null) return;
        for (var p : parts) if (Math.abs(p.getBbWidth() - p.getDimensions(p.getPose()).width()) > 0.01) p.refreshDimensions();
        // Cataclysm leaves the boxes behind while its own mind is switched off, as it is during the surface attacks
        if (!(e instanceof Mob m) || !m.isNoAi() || parts.length != EO_PARTS.length) return;
        float yaw = e.getYRot() * Mth.DEG_TO_RAD, pitch = e.getXRot() * Mth.DEG_TO_RAD, flat = 1 - Math.abs(e.getXRot() / 90);
        for (int i = 0; i < parts.length; i++) {
            var p = parts[i];
            p.xo = p.xOld = p.getX(); p.yo = p.yOld = p.getY(); p.zo = p.zOld = p.getZ();
            double along = EO_PARTS[i][0] * eo$size(), up = -pitch * EO_PARTS[i][1] * eo$size();
            p.setPos(e.getX() + Mth.sin(yaw) * flat * along, e.getY() + up, e.getZ() - Mth.cos(yaw) * flat * along);
        }
    }

    @ModifyVariable(method = "setPartPosition", at = @At("HEAD"), argsOnly = true, ordinal = 0) private double eo$partX(double v) { return v * eo$size(); }
    @ModifyVariable(method = "setPartPosition", at = @At("HEAD"), argsOnly = true, ordinal = 1) private double eo$partY(double v) { return v * eo$size(); }
    @ModifyVariable(method = "setPartPosition", at = @At("HEAD"), argsOnly = true, ordinal = 2) private double eo$partZ(double v) { return v * eo$size(); }

    /** Bites and tentacles reach as far as they are seen to reach. */
    @ModifyVariable(method = {"biteattack", "Tentacleattack", "TentacleHoldattack"}, at = @At("HEAD"), argsOnly = true, ordinal = 0) private float eo$reach(float v) { return v * eo$size(); }
    @ModifyConstant(method = "TailWhips", constant = @Constant(doubleValue = 7.0)) private double eo$tail(double v) { return v * eo$size(); }

    /** Someone it is holding stays in its grip, and the tongue still starts in its mouth. */
    @ModifyConstant(method = "positionRider", constant = {@Constant(floatValue = -8.25f), @Constant(floatValue = 6.0f)}) private float eo$held(float v) { return v * eo$size(); }
    @ModifyReturnValue(method = "getTonguePosition", at = @At("RETURN")) private Vec3 eo$tongue(Vec3 v) { Vec3 at = eo$self().position(); return at.add(v.subtract(at).scale(eo$size())); }
    @ModifyVariable(method = {"SwingParticles", "Tailswing"}, at = @At("STORE"), ordinal = 0) private Vec3 eo$swing(Vec3 v) { Vec3 at = eo$self().position(); return v == null ? null : at.add(v.subtract(at).scale(eo$size())); }
}
