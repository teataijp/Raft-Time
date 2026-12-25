package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.boss.Encounter;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Makes water contact follow the moving surface instead of the flat block layer, on both sides alike. */
@Mixin(Entity.class)
public abstract class EntityFluidMixin {
    @Shadow private Level level;
    @Shadow private FluidType forgeFluidTypeOnEyes;
    @Shadow public abstract AABB getBoundingBox();
    @Shadow public abstract double getX();
    @Shadow public abstract double getY();
    @Shadow public abstract double getZ();
    @Shadow public abstract double getEyeY();
    @Shadow protected abstract void setFluidTypeHeight(FluidType t, double h);
    @Shadow public abstract net.minecraft.core.BlockPos blockPosition();

    @Unique private boolean eo$nearSurface() {
        Ocean o = Ocean.of(level);
        if (!o.appliesTo(level)) return false;
        double y = getY();
        return y > 40 && y < 100 && Math.abs(getX()) < 1.5e7 && o.follows(level, getX(), getY(), getZ());
    }

    @Unique private boolean eo$onLava() { double y = getY(); return y > 20 && y < 34 && Ocean.hot(level); }

    @Inject(method = "updateFluidHeightAndDoFluidPushing()V", at = @At("RETURN"))
    private void eo$followWaves(CallbackInfo ci) {
        if (eo$onLava()) {
            // a hull or a deck keeps the lava away from whoever stands on it; what has leaked in burns
            net.minecraft.world.phys.Vec3 at = ((Entity) (Object) this).position(); FluidType lava = NeoForgeMod.LAVA_TYPE.value(); if (((Entity) (Object) this).getFluidTypeHeight(lava) <= 0) return;
            double in = Ships.holdWater(level, at); if (!Double.isNaN(in)) setFluidTypeHeight(lava, Math.max(0, in - getBoundingBox().minY)); else if (Ships.isDry(level, at, 0)) setFluidTypeHeight(lava, 0);
            return;
        }
        if (!eo$nearSurface()) return;
        Entity self = (Entity) (Object) this;
        double s = Ocean.of(level).surface(level, getX(), getZ(), 0), bottom = getBoundingBox().minY;
        FluidType water = NeoForgeMod.WATER_TYPE.value();
        // air below the block sea level is a real air pocket, such as a sealed hull
        if (s > bottom && bottom < WaveModel.WATER_BLOCK_Y && self.getFluidTypeHeight(water) <= 0) return;
        double hold = Ships.holdWater(level, self.position()); if (!Double.isNaN(hold)) { setFluidTypeHeight(water, Math.max(0, hold - bottom)); return; }
        if (s <= bottom + 0.001) { setFluidTypeHeight(water, 0); return; }
        if (Ships.isDry(level, self.position(), 0)) { setFluidTypeHeight(water, 0); return; }
        setFluidTypeHeight(water, s - bottom);
    }

    @Inject(method = "updateFluidOnEyes", at = @At("RETURN"))
    private void eo$eyes(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!level.isClientSide && Encounter.isExposed(self)) { forgeFluidTypeOnEyes = NeoForgeMod.WATER_TYPE.value(); return; }
        if (eo$onLava()) { if (forgeFluidTypeOnEyes == NeoForgeMod.LAVA_TYPE.value() && Double.isNaN(Ships.holdWater(level, new net.minecraft.world.phys.Vec3(getX(), getEyeY(), getZ()))) && Ships.isDry(level, new net.minecraft.world.phys.Vec3(getX(), getEyeY(), getZ()), 0)) forgeFluidTypeOnEyes = NeoForgeMod.EMPTY_TYPE.value(); return; }
        if (!eo$nearSurface()) return;
        if (getEyeY() < WaveModel.WATER_BLOCK_Y && forgeFluidTypeOnEyes != NeoForgeMod.WATER_TYPE.value()) return;
        double hold = Ships.holdWater(level, new net.minecraft.world.phys.Vec3(getX(), getEyeY(), getZ()));
        boolean wet = !Double.isNaN(hold) ? getEyeY() < hold : getEyeY() < Ocean.of(level).surface(level, getX(), getZ(), 0) && !Ships.isDry(level, new net.minecraft.world.phys.Vec3(getX(), getEyeY(), getZ()), 0);
        forgeFluidTypeOnEyes = wet ? NeoForgeMod.WATER_TYPE.value() : NeoForgeMod.EMPTY_TYPE.value();
    }
}
