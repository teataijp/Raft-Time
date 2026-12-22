package com.raftime.endlessocean.client;

import com.raftime.endlessocean.block.ShipWheelBlock;
import com.raftime.endlessocean.entity.HookEntity;
import com.raftime.endlessocean.item.PaddleItem;
import com.raftime.endlessocean.ship.Ships;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

/** Puts the crew's hands where their work is: on the wheel, on the rope and on the paddle. */
public final class CrewPoses {
    private CrewPoses() {}
    /** Helmsman's feet to the wheel block's centre, the rim's centre height, its distance ahead, and the grip radius. */
    public static final double STAND = 1.0, RIM_Y = 1.06, RIM_AHEAD = 0.68, GRIP = 0.36;
    private static final double PX = 0.9375 / 16, SHOULDER_Y = 22 * PX, SHOULDER_X = 5 * PX, ARM = 0.62;

    // ------------------------------------------------------------ the wheel

    /** The wheel this player is steering, or null. */
    public static BlockPos wheel(Entity e) {
        BlockPos p = ClientState.CREW.get(e.getUUID());
        return p != null && e.level().getBlockState(p).getBlock() instanceof ShipWheelBlock ? p : null;
    }

    private static Vec3 spot(BlockPos w, Direction f) { return new Vec3(w.getX() + 0.5 - f.getStepX() * STAND, w.getY(), w.getZ() + 0.5 - f.getStepZ() * STAND); }

    /** Walks the helmsman up to the wheel and keeps them there, facing it, however the ship moves. */
    public static void tick(Minecraft mc) {
        for (Player p : mc.level.players()) {
            BlockPos w = wheel(p);
            if (w == null || !(Ships.containing(mc.level, w) instanceof ClientSubLevel s)) continue;
            Direction f = mc.level.getBlockState(w).getValue(ShipWheelBlock.FACING);
            Vec3 dir = Ships.dirToWorld(s.logicalPose(), new Vec3(f.getStepX(), 0, f.getStepZ()));
            float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
            p.yBodyRotO = p.yBodyRot + Mth.wrapDegrees(p.yBodyRotO - p.yBodyRot);
            p.yBodyRot = p.yBodyRotO = yaw;
            if (p instanceof LocalPlayer me && !me.isPassenger()) approach(me, s, w, f);
        }
    }

    private static void approach(LocalPlayer p, ClientSubLevel s, BlockPos w, Direction f) {
        Vec3 to = spot(w, f), at = Ships.toLocal(s.logicalPose(), p.position());
        BlockPos feet = BlockPos.containing(to.x, to.y + 0.1, to.z);
        BlockState floor = p.level().getBlockState(feet.below());
        // no room behind the wheel: steer from where they stand
        if (floor.getCollisionShape(p.level(), feet.below()).isEmpty() || !open(p, feet) || !open(p, feet.above()) || at.distanceTo(to) > 5) return;
        Vec3 step = to.subtract(at); double d = step.length();
        Vec3 next = d < 0.02 ? to : at.add(step.scale(Math.min(1, Math.max(0.35, 0.12 / d))));
        Vec3 world = Ships.toWorld(s.logicalPose(), next);
        p.setPos(world.x, world.y, world.z); p.setDeltaMovement(Vec3.ZERO); p.fallDistance = 0;
    }
    private static boolean open(Player p, BlockPos b) { return p.level().getBlockState(b).getCollisionShape(p.level(), b).isEmpty(); }

    /** How far the wheel has turned, in degrees clockwise as the helmsman sees it. */
    public static float wheelTurn(float pt) { return Mth.lerp(pt, ClientState.rudderOld, ClientState.rudder) * 230; }

    /**
     * Where a hand holds the rim, from the helmsman's feet: right, up, ahead. Each hand rides along with the rim, then
     * lets go and reaches back for the next spoke, and the two never let go together.
     */
    public static Vec3 grip(int side, float turn) {
        double period = 90, hold = 0.78, c = turn / period + (side > 0 ? 0.28 : 0.5), k = c - Math.floor(c), half = period * hold / 2, a, back = 0;
        if (k < hold) a = -half + k * period;
        else { double r = (k - hold) / (1 - hold); a = half - 2 * half * r * r * (3 - 2 * r); back = Math.sin(r * Math.PI) * 0.12; }
        a = Math.toRadians(a + side * 52);
        return new Vec3(Math.sin(a) * GRIP, RIM_Y + Math.cos(a) * GRIP, RIM_AHEAD - back);
    }

    // ------------------------------------------------------------ rope and paddle

    public static float reelCycle(LivingEntity p, float pt) { return p.isUsingItem() && HookEntity.castBy(p) != null ? (p.getTicksUsingItem() + pt) * 0.42f : 0; }

    /** Where the rope leaves the thrower's fist, seen from outside, from the feet in body space: right, up, ahead. */
    private static Vec3 ropeHand(LivingEntity p, int side, float pt) { float c = reelCycle(p, pt); return new Vec3(side * 0.2, 1.22 + 0.05 * Mth.sin(c), 0.56 + 0.12 * Mth.cos(c)); }

    public static Vec3 ropeHandWorld(Player p, float pt) {
        int side = p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1; if (!(p.getMainHandItem().getItem() instanceof com.raftime.endlessocean.item.HookItem)) side = -side;
        Vec3 h = ropeHand(p, side, pt); float y = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        return p.getPosition(pt).add(-Mth.cos(y) * h.x - Mth.sin(y) * h.z, h.y - (p.isCrouching() ? 0.2 : 0), -Mth.sin(y) * h.x + Mth.cos(y) * h.z);
    }

    /** Stroke position: 1 with the blade furthest out, -1 closest in, and how deep it is. The blade bites close in and pushes outward. */
    public static float ahead(float ticks) { return -Mth.cos(phase(ticks)); }
    public static float depth(float ticks) { return Mth.sin(phase(ticks)); }
    private static float phase(float ticks) { return (ticks - PaddleItem.BITE) / PaddleItem.STROKE * Mth.TWO_PI; }

    /** Runs after vanilla has posed a player. */
    public static void pose(HumanoidModel<?> m, LivingEntity e) {
        if (!(e instanceof Player p)) return;
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        if (wheel(p) != null) {
            float turn = wheelTurn(pt);
            aim(m.rightArm, 1, grip(1, turn)); aim(m.leftArm, -1, grip(-1, turn));
            return;
        }
        boolean right = p.getMainArm() == HumanoidArm.RIGHT;
        if (p.isUsingItem() && p.getUseItem().getItem() instanceof PaddleItem) {
            float t = p.getTicksUsingItem() + pt, a = ahead(t), d = depth(t);
            boolean r = right == (p.getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND); int s = r ? 1 : -1;
            // lower hand on the shaft, upper hand on the grip
            aim(r ? m.rightArm : m.leftArm, s, new Vec3(s * 0.26, 0.98 - 0.12 * d, 0.42 + 0.14 * a));
            aim(r ? m.leftArm : m.rightArm, -s, new Vec3(s * 0.12, 1.36 - 0.08 * d, 0.46 + 0.07 * a));
            return;
        }
        if (HookEntity.castBy(p) != null) {
            boolean main = p.getMainHandItem().getItem() instanceof com.raftime.endlessocean.item.HookItem; int s = right == main ? 1 : -1;
            aim(s > 0 ? m.rightArm : m.leftArm, s, ropeHand(p, s, pt));
            if (p.isUsingItem()) { float c = reelCycle(p, pt) + Mth.PI; aim(s > 0 ? m.leftArm : m.rightArm, -s, new Vec3(s * 0.08, 1.14 + 0.05 * Mth.sin(c), 0.5 + 0.14 * Mth.cos(c))); }
        }
    }

    /** Turns an arm so its hand points at a spot given from the feet as right, up, ahead. */
    private static void aim(ModelPart arm, int side, Vec3 to) {
        Vec3 d = new Vec3(-(to.x - side * SHOULDER_X), -(to.y - SHOULDER_Y), -to.z).normalize();
        arm.xRot = (float) -Math.acos(Mth.clamp(d.y, -1, 1)); arm.yRot = (float) Math.atan2(-d.x, -d.z); arm.zRot = 0;
    }
}
