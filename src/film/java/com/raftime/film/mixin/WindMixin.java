package com.raftime.film.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** A fresher, gustier wind in the cloth than the game's calm weather has, for the film. */
@Mixin(targets = "com.raftime.endlessocean.client.BlockRenderers$Sail")
public abstract class WindMixin {
    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lcom/raftime/endlessocean/client/BlockRenderers$Sail;cloth(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;I[FFFFF)V"), index = 6)
    private float film$note(float time) { film$time = time; return time; }
    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lcom/raftime/endlessocean/client/BlockRenderers$Sail;cloth(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;I[FFFFF)V"), index = 7)
    private float film$gust(float wind) { return wind + .1f + (float) (.13 * Math.sin(film$time * 1.5) + .07 * Math.sin(film$time * 2.7 + 1)); }
    /** Shader packs let no sun through a cloth. For the one shot against the sun a little warm lamp light stands in for it. */
    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lcom/raftime/endlessocean/client/BlockRenderers$Sail;cloth(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;I[FFFFF)V"), index = 2)
    private int film$glow(int light) { return "clip2".equals(System.getProperty("endlessocean.film")) ? light & ~0xffff | Math.max(light & 0xffff, Integer.getInteger("endlessocean.filmglow", 7) << 4) : light; }
    @ModifyConstant(method = "cloth", constant = @Constant(floatValue = .035f)) private static float film$ripple(float f) { return .065f; }
    private static float film$time;
}
