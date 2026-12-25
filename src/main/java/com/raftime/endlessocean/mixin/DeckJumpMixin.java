package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.ship.Ships;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LivingEntityMovementExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * Keeps a jump attached to the deck it started from. The structure library already hands over the deck's momentum;
 * this refreshes it each tick from the deck's real motion under the jumper, so drag and turning do not steal ground.
 */
@Mixin(LivingEntity.class)
public abstract class DeckJumpMixin extends Entity {
    private DeckJumpMixin(EntityType<?> t, Level l) { super(t, l); }
    @Unique private UUID eo$deck;
    @Unique private int eo$air;

    @Inject(method = "travel", at = @At("HEAD"))
    private void eo$stay(Vec3 input, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (onGround()) { SubLevel s = Sable.HELPER.getTrackingSubLevel(this); eo$deck = s == null ? null : s.getUniqueId(); eo$air = 0; return; }
        if (eo$deck == null) return;
        if (com.raftime.endlessocean.grapple.Grapple.of(self) instanceof com.raftime.endlessocean.grapple.Rider r && r.carries()) { eo$deck = null; return; }
        if (++eo$air > 60 || isInWater() || isPassenger() || self.isFallFlying() || self.onClimbable() || self instanceof Player p && p.getAbilities().flying) { eo$deck = null; return; }
        SubLevel s = Ships.byId(level(), eo$deck);
        if (s == null || s.isRemoved()) { eo$deck = null; return; }
        Vec3 was = s.lastPose().transformPositionInverse(position());
        var h = Ships.profile(s);
        // beyond the rail the sea takes over and ordinary momentum applies
        if (!h.covers(was.x, was.z) && !h.covers(was.x + 1, was.z) && !h.covers(was.x - 1, was.z) && !h.covers(was.x, was.z + 1) && !h.covers(was.x, was.z - 1)) { eo$deck = null; return; }
        Vec3 v = s.logicalPose().transformPosition(was).subtract(position());
        if (v.horizontalDistanceSqr() > 400) return; // a teleport, not a lag spike
        Vector3d carried = ((LivingEntityMovementExtension) self).sable$getInheritedVelocity();
        carried.x = v.x; carried.z = v.z;
    }
}
