package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Slow vanilla boats that ride the swell. */
@Mixin(Boat.class)
public abstract class BoatMixin extends Entity {
    @Shadow private double waterLevel;
    private BoatMixin(EntityType<?> t, Level l) { super(t, l); }
    @Unique private boolean eo$sea() { Ocean o = Ocean.of(level()); return o.appliesTo(level()) && getY() > 50 && getY() < 100 && o.isSeaColumn(level(), getX(), getZ()); }

    @ModifyConstant(method = "controlBoat", constant = @Constant(floatValue = 0.04F))
    private float eo$slow(float f) { return Ocean.of(level()).appliesTo(level()) ? f * EOConfig.BOAT_SPEED.get().floatValue() : f; }

    @Inject(method = "checkInWater", at = @At("HEAD"), cancellable = true)
    private void eo$float(CallbackInfoReturnable<Boolean> c) {
        if (!eo$sea()) return;
        // stowed on a deck or in a hold: the sea outside must not float it
        if (Ships.isDry(level(), position(), 0)) { c.setReturnValue(false); return; }
        waterLevel = Ocean.of(level()).surface(level(), getX(), getZ(), 0);
        c.setReturnValue(getBoundingBox().minY < waterLevel);
    }
    @Inject(method = "isUnderwater", at = @At("HEAD"), cancellable = true)
    private void eo$under(CallbackInfoReturnable<Boat.Status> c) {
        if (eo$sea() && (getBoundingBox().maxY > Ocean.of(level()).surface(level(), getX(), getZ(), 0) - 1.2 || Ships.isDry(level(), position(), 0))) c.setReturnValue(null);
    }
    @Inject(method = "getWaterLevelAbove", at = @At("HEAD"), cancellable = true)
    private void eo$level(CallbackInfoReturnable<Float> c) { if (eo$sea()) c.setReturnValue((float) Ocean.of(level()).surface(level(), getX(), getZ(), 0)); }
}
