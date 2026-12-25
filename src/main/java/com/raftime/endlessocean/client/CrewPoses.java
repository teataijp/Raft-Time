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
    /** The arm's centre line at the shoulder, the length from there to the middle of the fist, and how far a shoulder leans in to reach. */
    private static final double PX = 0.9375 / 16, SHOULDER_Y = 22 * PX, SHOULDER_X = 6 * PX, REACH = 9 * PX, LEAN = 2 * PX;
    private static float lift, liftOld;
    private static int tries;

    // ------------------------------------------------------------ the wheel

    /** The wheel this player is steering, or null. */
    public static BlockPos wheel(Entity e) {
        BlockPos p = ClientState.CREW.get(e.getUUID());
        return p != null && e.level().getBlockState(p).getBlock() instanceof ShipWheelBlock ? p : null;
    }

    /** Whether this helmsman stands where the rim is in reach. They may still be walking up, or have no room behind the wheel. */
    public static boolean inReach(Player p, BlockPos w) {
        if (!(Ships.containing(p.level(), w) instanceof SubLevel s)) return false;
        Vec3 d = Ships.toLocal(s.logicalPose(), p.position()).subtract(spot(w, p.level().getBlockState(w).getValue(ShipWheelBlock.FACING)));
        return d.horizontalDistance() < 0.45 && Math.abs(d.y) < 0.6;
    }

    private static Vec3 spot(BlockPos w, Direction f) { return new Vec3(w.getX() + 0.5 - f.getStepX() * STAND, w.getY(), w.getZ() + 0.5 - f.getStepZ() * STAND); }

    /** The way a helmsman at this wheel faces, as a yaw in the world. */
    static float bearing(SubLevel s, Direction f) { Vec3 dir = Ships.dirToWorld(s.logicalPose(), new Vec3(f.getStepX(), 0, f.getStepZ())); return (float) Math.toDegrees(Math.atan2(-dir.x, dir.z)); }

    /** False while the player looks back over their shoulder, where their own arms would be out of sight. */
    public static boolean looksAtWheel(Player p, BlockPos w) {
        return Ships.containing(p.level(), w) instanceof SubLevel s && Math.abs(Mth.wrapDegrees(p.getYRot() - bearing(s, p.level().getBlockState(w).getValue(ShipWheelBlock.FACING)))) < 100;
    }

    /** Ticks spent turning the helmsman's view to the wheel on taking it. After that they look where they like. */
    private static int turned;

    /** Walks the helmsman up to the wheel and keeps them there, facing it, however the ship moves. */
    public static void tick(Minecraft mc) {
        liftOld = lift; lift += (Math.min(1, turning() * 60) - lift) * 0.4f;
        if (wheel(mc.player) == null) { tries = 0; turned = 0; }
        for (Player p : mc.level.players()) {
            BlockPos w = wheel(p);
            if (w == null || !(Ships.containing(mc.level, w) instanceof ClientSubLevel s)) continue;
            Direction f = mc.level.getBlockState(w).getValue(ShipWheelBlock.FACING);
            float yaw = bearing(s, f);
            p.yBodyRot = p.yBodyRotO + Mth.wrapDegrees(yaw - p.yBodyRotO);
            if (p == mc.player && turned < 14) {
                float off = Mth.wrapDegrees(yaw - p.getYRot());
                if (turned == 0 && Math.abs(off) < 50 || Math.abs(off) < 2) turned = 14; else { turned++; p.setYRot(p.getYRot() + off * 0.35f); }
            }
            if (p instanceof LocalPlayer me && !me.isPassenger()) approach(me, s, w, f);
        }
    }

    private static void approach(LocalPlayer p, ClientSubLevel s, BlockPos w, Direction f) {
        Vec3 to = spot(w, f), at = Ships.toLocal(s.logicalPose(), p.position());
        BlockPos feet = BlockPos.containing(to.x, to.y + 0.1, to.z);
        BlockState floor = p.level().getBlockState(feet.below());
        // no room behind the wheel: steer from where they stand
        if (floor.getCollisionShape(p.level(), feet.below()).isEmpty() || !open(p, feet) || !open(p, feet.above()) || at.distanceTo(to) > 7) return;
        // something is in the way and the server keeps putting them back: let them steer from there
        if (to.distanceTo(at) < 0.3) tries = 0; else if (++tries > 60) return;
        // from the bow side the way leads around the wheel, not through it
        double cx = w.getX() + 0.5, cz = w.getZ() + 0.5, fx = f.getStepX(), fz = f.getStepZ();
        double ahead = (at.x - cx) * fx + (at.z - cz) * fz, across = (at.x - cx) * -fz + (at.z - cz) * fx;
        if (ahead > -0.55) {
            boolean beside = Math.abs(across) > 0.64; double a = beside ? -STAND : ahead, c = beside ? across : across < 0 ? -0.7 : 0.7;
            to = new Vec3(cx + fx * a - fz * c, to.y, cz + fz * a + fx * c);
        }
        Vec3 step = to.subtract(at); double d = step.length();
        Vec3 next = d < 0.02 ? to : at.add(step.scale(Math.min(1, Math.max(0.35, 0.12 / d))));
        Vec3 world = Ships.toWorld(s.logicalPose(), next);
        p.setPos(world.x, world.y, world.z); p.setDeltaMovement(Vec3.ZERO); p.fallDistance = 0;
    }
    private static boolean open(Player p, BlockPos b) { return p.level().getBlockState(b).getCollisionShape(p.level(), b).isEmpty(); }

    /** How far the wheel has turned, in degrees clockwise as the helmsman sees it. */
    public static float wheelTurn(BlockPos wheel, float pt) { ClientState.Seen s = ClientState.at(wheel); return s == null ? 0 : Mth.lerp(pt, s.rudderOld, s.rudder) * 230; }
    private static float turning() { ClientState.Seen s = ClientState.mine(); return s == null ? 0 : Math.abs(s.rudder - s.rudderOld); }

    /**
     * Where a hand holds the rim, from the helmsman's feet: right, up, ahead. Each hand rides along with the rim, then
     * lets go and reaches back for the next spoke, and the two never let go together. On a still wheel both rest on the rim.
     */
    public static Vec3 grip(int side, float turn, float pt) {
        double period = 90, hold = 0.6, c = turn / period + (side > 0 ? 0.1 : 0.5), k = c - Math.floor(c), half = period * hold / 2, a, back = 0;
        if (k < hold) a = -half + k * period;
        else { double r = (k - hold) / (1 - hold); a = half - 2 * half * r * r * (3 - 2 * r); back = Math.sin(r * Math.PI) * 0.12 * Mth.lerp(pt, liftOld, lift); }
        a = Math.toRadians(a + side * 52);
        return new Vec3(Math.sin(a) * GRIP, RIM_Y + Math.cos(a) * GRIP, RIM_AHEAD - back);
    }

    // ------------------------------------------------------------ taking hold and letting go

    /** One player's hands on their way to the wheel or back: the wheel, and how many seconds of the way are done. */
    private static final class Grasp { BlockPos pos; double t; }
    private static final java.util.Map<java.util.UUID, Grasp> HANDS = new java.util.HashMap<>();
    /** Once a frame: hands reach out while their owner stands at a wheel and go back when they have left it. */
    static void hands(Minecraft mc, double dt) {
        for (Player p : mc.level.players()) {
            BlockPos w = wheel(p); Grasp g = HANDS.get(p.getUUID()); if (w != null && inReach(p, w)) { if (g == null || !g.pos.equals(w)) { g = new Grasp(); g.pos = w; HANDS.put(p.getUUID(), g); } g.t = Math.min(HelmCamera.REACH, g.t + dt); continue; }
            if (g == null) continue; boolean near = mc.level.getBlockState(g.pos).getBlock() instanceof ShipWheelBlock && inReach(p, g.pos);
            // the helmsman's own hands let go when their owner is back behind them, so that it is seen
            if (p == mc.player && near && HelmCamera.shown() > 0.02f) continue; if ((g.t -= dt * HelmCamera.REACH / HelmCamera.LET_GO) <= 0 || !near) HANDS.remove(p.getUUID());
        }
        if (HANDS.size() > 0) HANDS.keySet().removeIf(u -> mc.level.getPlayerByUUID(u) == null);
    }
    static void forget() { HANDS.clear(); }
    /** The wheel these hands are on, or on their way to or from. */
    public static BlockPos handsAt(Entity e) { Grasp g = HANDS.get(e.getUUID()); return g == null ? wheel(e) : g.pos; }
    /** 0 to 1 for both hands together. */
    static double grasp(Entity e) { Grasp g = HANDS.get(e.getUUID()); return g == null ? 0 : g.t / HelmCamera.REACH; }
    /** The same for one hand: the left one follows the right. */
    static double grasp(Entity e, int side) { double late = side > 0 ? 0 : 0.15; return Mth.clamp((grasp(e) - late) / 0.85, 0, 1); }
    /** Where a hand is on its way: up from the hip, over the rim, and down onto it from above. */
    static Vec3 reach(int side, double u, Vec3 grip) {
        if (u >= 1) return grip; double e = u * u * (3 - 2 * u), q = 1 - e; Vec3 hip = new Vec3(side * 0.36, 0.62, 0.14), out = new Vec3(side * 0.46, 0.98, 0.5), over = grip.add(side * 0.04, 0.24, -0.13);
        return hip.scale(q * q * q).add(out.scale(3 * q * q * e)).add(over.scale(3 * q * e * e)).add(grip.scale(e * e * e));
    }
    /** How far the fingers are closed: they spread on the way and close at the end, and open again whenever the hand moves on to the next spoke. */
    static double fist(int side, double u, float turn, float pt) {
        if (u < 1) return u < 0.5 ? 0.35 * (1 - u * 2) : Mth.clamp((u - 0.78) / 0.22, 0, 1);
        double c = turn / 90 + (side > 0 ? 0.1 : 0.5), k = c - Math.floor(c); return k < 0.6 ? 1 : 1 - Math.sin((k - 0.6) / 0.4 * Math.PI) * 0.9 * Mth.lerp(pt, liftOld, lift);
    }

    // ------------------------------------------------------------ rope and paddle

    public static float reelCycle(LivingEntity p, float pt) { return p.isUsingItem() && HookEntity.castBy(p) != null ? (p.getTicksUsingItem() + pt) * 0.42f : 0; }

    /** The way from the shoulders to a hook that holds, in body space: right, up, ahead. Null when nothing is held or they stand on their feet. */
    private static Vec3 pull(LivingEntity p, float pt) {
        HookEntity h = HookEntity.castBy(p); if (h == null || !h.held() || p.onGround()) return null; float y = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD, c = Mth.cos(y), s = Mth.sin(y);
        Vec3 d = h.getPosition(pt).subtract(p.getPosition(pt).add(0, SHOULDER_Y, 0)); return d.lengthSqr() < 0.25 ? null : new Vec3(-c * d.x - s * d.z, d.y, -s * d.x + c * d.z).normalize();
    }

    /** Where the rope leaves the thrower's fist, seen from outside, from the feet in body space: right, up, ahead. On a rope that holds, the arm points along it. */
    private static Vec3 ropeHand(LivingEntity p, int side, float pt) {
        Vec3 w = pull(p, pt); if (w != null) return new Vec3(side * SHOULDER_X * 0.7, SHOULDER_Y, 0).add(w.scale(REACH + 0.05 * Mth.sin(reelCycle(p, pt))));
        float c = reelCycle(p, pt); return new Vec3(side * 0.2, 1.22 + 0.05 * Mth.sin(c), 0.56 + 0.12 * Mth.cos(c)); }

    public static Vec3 ropeHandWorld(Player p, float pt) {
        int side = p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1; if (!(p.getMainHandItem().getItem() instanceof com.raftime.endlessocean.item.HookItem)) side = -side;
        Vec3 h = swimming(p, pt) ? new Vec3(side * 0.2, 0.4, 0.5) : fist(side, ropeHand(p, side, pt)); float y = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        return p.getPosition(pt).add(-Mth.cos(y) * h.x - Mth.sin(y) * h.z, h.y - (p.isCrouching() ? 0.31 : 0), -Mth.sin(y) * h.x + Mth.cos(y) * h.z);
    }

    private static boolean swimming(LivingEntity e, float pt) { return e.getSwimAmount(pt) > 0 || e.isFallFlying(); }

    /** Stroke position: 1 with the blade furthest out, -1 closest in, and how deep it is. The blade bites close in and pushes outward. */
    public static float ahead(float ticks) { return -Mth.cos(phase(ticks)); }
    public static float depth(float ticks) { return Mth.sin(phase(ticks)); }
    private static float phase(float ticks) { return (ticks - PaddleItem.BITE) / PaddleItem.STROKE * Mth.TWO_PI; }

    /** Runs after vanilla has posed a player. */
    public static void pose(HumanoidModel<?> m, LivingEntity e) {
        if (!(e instanceof Player p)) return;
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        BlockPos w = handsAt(p);
        if (w != null) {
            // the body stays square to the wheel, so the head only turns as far as a neck does
            m.head.yRot = Mth.clamp(Mth.wrapDegrees(m.head.yRot * Mth.RAD_TO_DEG), -80, 80) * Mth.DEG_TO_RAD; m.hat.copyFrom(m.head);
            if (!inReach(p, w)) return;
            // seen through their own eyes, a shader pack must not lay the shadow of these arms on the ones drawn in the same place
            Minecraft mc = Minecraft.getInstance(); if (p == mc.player && HelmCamera.ownEyes(mc) && IrisBridge.shadow()) return;
            float turn = wheelTurn(w, pt); for (int i = 1; i >= -1; i -= 2) { double u = grasp(p, i); if (u > 0) ease(i > 0 ? m.rightArm : m.leftArm, i, reach(i, u, grip(i, turn, pt)), (float) Mth.smoothstep(Math.min(1, u / 0.4))); }
            return;
        }
        if (swimming(p, pt)) return;
        boolean right = p.getMainArm() == HumanoidArm.RIGHT;
        if (p.isUsingItem() && p.getUseItem().getItem() instanceof PaddleItem) {
            float t = p.getTicksUsingItem() + pt, a = ahead(t), d = depth(t);
            boolean r = right == (p.getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND); int s = r ? 1 : -1;
            // lower hand on the shaft, upper hand on the grip
            aim(r ? m.rightArm : m.leftArm, s, new Vec3(s * 0.1, 0.98 - 0.12 * d, 0.42 + 0.14 * a));
            aim(r ? m.leftArm : m.rightArm, -s, new Vec3(s * (0.04 * a), 1.3, 0.57 + 0.11 * a));
            return;
        }
        if (HookEntity.castBy(p) != null) {
            boolean main = p.getMainHandItem().getItem() instanceof com.raftime.endlessocean.item.HookItem; int s = right == main ? 1 : -1;
            aim(s > 0 ? m.rightArm : m.leftArm, s, ropeHand(p, s, pt));
            Vec3 way = pull(p, pt);
            if (way != null) { // both hands on the rope, legs trailing instead of running on the air
                aim(s > 0 ? m.leftArm : m.rightArm, -s, new Vec3(0, SHOULDER_Y, 0).add(way.scale(REACH * (0.72 + 0.12 * Mth.sin(reelCycle(p, pt) + Mth.PI)))));
                Vec3 v = p.getPosition(1).subtract(p.getPosition(0)); float y = p.yBodyRot * Mth.DEG_TO_RAD, go = (float) Mth.clamp((-Mth.sin(y) * v.x + Mth.cos(y) * v.z) * 0.7, -0.6, 0.6);
                m.rightLeg.xRot = go + 0.18f; m.leftLeg.xRot = go - 0.12f; m.rightLeg.yRot = m.leftLeg.yRot = 0; return;
            }
            if (p.isUsingItem()) { float c = reelCycle(p, pt) + Mth.PI; aim(s > 0 ? m.leftArm : m.rightArm, -s, new Vec3(s * 0.08, 1.14 + 0.05 * Mth.sin(c), 0.5 + 0.14 * Mth.cos(c))); }
        }
    }

    /** The shoulder a hand reaches from: it leans in a little for anything beyond the arm's length. */
    private static Vec3 shoulder(int side, Vec3 to) { return new Vec3(side * SHOULDER_X, SHOULDER_Y, Mth.clamp(to.distanceTo(new Vec3(side * SHOULDER_X, SHOULDER_Y, 0)) - REACH, 0, LEAN)); }
    /** Where the fist really ends up when aimed at a spot. */
    private static Vec3 fist(int side, Vec3 to) { Vec3 s = shoulder(side, to); return s.add(to.subtract(s).normalize().scale(REACH)); }

    /** The same part of the way from however the arm hung before. */
    private static void ease(ModelPart a, int side, Vec3 to, float k) {
        float x = a.x, z = a.z, rx = a.xRot, ry = a.yRot, rz = a.zRot; aim(a, side, to); if (k >= 1) return; a.x = Mth.lerp(k, x, a.x); a.z = Mth.lerp(k, z, a.z); a.xRot = Mth.lerp(k, rx, a.xRot); a.yRot = Mth.lerp(k, ry, a.yRot); a.zRot = Mth.lerp(k, rz, a.zRot);
    }
    /** Turns an arm so its hand points at a spot given from the feet as right, up, ahead. */
    private static void aim(ModelPart arm, int side, Vec3 to) {
        Vec3 s = shoulder(side, to), d = s.subtract(to).normalize();
        arm.x = -5 * side; arm.z = (float) (-s.z / PX);
        arm.xRot = (float) -Math.acos(Mth.clamp(d.y, -1, 1)); arm.yRot = (float) Math.atan2(-d.x, -d.z); arm.zRot = 0;
    }
}
