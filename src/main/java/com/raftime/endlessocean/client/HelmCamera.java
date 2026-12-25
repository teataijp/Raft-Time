package com.raftime.endlessocean.client;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.client.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.*;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

/**
 * The view from the helm. Hands take the wheel in first person, then the camera rises to a bird's-eye view of the whole ship; HelmRig
 * works out where it belongs. All of it is this client's own affair. While it is up the game is told that it is in third person, so every
 * other mod treats the player's body, hands and overlays as it does there.
 */
public final class HelmCamera {
    private HelmCamera() {}
    /** Seconds the hands take to close around the wheel, and to let go. */
    static final double REACH = 0.8, LET_GO = 0.4;
    private static final HelmRig RIG = new HelmRig();
    /** 0 in the player's eyes, 1 at the bird's; how long the wheel has been held; whether the bird is wanted at all. */
    private static double out, held; private static boolean bird = true, done; private static BlockPos wheel;
    /** The camera type the game goes back to, or null while it is left alone. */
    private static CameraType before; private static boolean apart; private static Vec3 eye = Vec3.ZERO, at = Vec3.ZERO; private static UUID ship; private static float health;
    private static long ticks; private static double then; private static boolean stepped; private static double dt, real;
    /** For the tests: seconds the way up and down moves on with every frame, or 0 for real time. */
    public static double pace;

    /** Up and away from the player's eyes, or on the way there or back. */
    public static boolean active() { return out > 0; }
    /** Whether the player's own hands on the wheel are to be drawn as seen by themselves. */
    static boolean ownEyes(Minecraft mc) { return !apart && (before != null ? before : mc.options.getCameraType()).isFirstPerson(); }
    /** Whether the mouse moves the camera and not the player's head. */
    public static boolean orbits() { return bird && wheel != null && out > 0; }
    /** 0 to 1, for the overlay. */
    static float shown() { return (float) HelmRig.ease(out); }
    static double held() { return wheel == null ? 0 : held; }
    /** For the tests. */
    public static String report() { return String.format(Locale.ROOT, "out %.2f apart %s type %s wheel %s zoom %.2f orbit %.1f behind %.1f step %.3f away %.1f pitch %.1f seen %.2f", out, apart, Minecraft.getInstance().options.getCameraType(), wheel != null, RIG.zoom, RIG.orbit, HelmRig.wrap(RIG.shipYaw + RIG.orbit - RIG.yaw), real, RIG.shape == null ? 0 : RIG.away(), RIG.pitch, RIG.shape == null ? 0 : RIG.seen()); }
    /** Left, right, bottom and top of the ship on the screen, -1 to 1; null while the bird is not up. For the tests. */
    public static double[] extent() { if (out < 1 || RIG.shape == null) return null; double[] b = {9, -9, 9, -9}, p = RIG.shape.outline(); for (int i = 0; i < p.length; i += 3) { double[] q = RIG.screen(p[i], p[i + 1], p[i + 2]); if (q == null) return null; b[0] = Math.min(b[0], q[0]); b[1] = Math.max(b[1], q[0]); b[2] = Math.min(b[2], q[1]); b[3] = Math.max(b[3], q[1]); } return b; }

    // ------------------------------------------------------------ taking and leaving the wheel

    /** Before the game looks at its keys: the perspective key switches between the bird and the helmsman's own eyes. */
    public static void before(ClientTickEvent.Pre e) {
        ticks++; Minecraft mc = Minecraft.getInstance(); LocalPlayer p = mc.player; if (p == null || mc.level == null) return;
        BlockPos w = p.isAlive() && !p.isSpectator() && mc.getCameraEntity() == p ? CrewPoses.wheel(p) : null;
        if (w != null && !w.equals(wheel)) { held = 0; bird = true; done = false; if (out <= 0) RIG.reset(); RIG.zoom = EOConfig.HELM_ZOOM.get(); }
        if (w == null && wheel != null && Math.abs(RIG.zoom - EOConfig.HELM_ZOOM.get()) > 0.01) { EOConfig.HELM_ZOOM.set(Math.round(RIG.zoom * 100) / 100.0); EOConfig.HELM_ZOOM.save(); }
        // a hard blow tears the hands off
        if (w != null && wheel != null && health - p.getHealth() >= 6) PacketDistributor.sendToServer(new Net.Input(false, false, false, true, p.getYRot(), p.getXRot()));
        health = p.getHealth(); wheel = w;
        if (w != null && EOConfig.HELM_VIEW.get()) while (mc.options.keyTogglePerspective.consumeClick()) if (bird) home(mc); else bird = true;
        if (w == null || !(Ships.containing(mc.level, w) instanceof ClientSubLevel s)) return;
        float ahead = CrewPoses.bearing(s, mc.level.getBlockState(w).getValue(ShipWheelBlock.FACING));
        // the hands are shown at work: the eyes go down to the wheel, and up to the horizon once nobody looks through them
        if (bird && EOConfig.HELM_VIEW.get() && !done) { float x = p.getXRot(); p.setXRot(x + (Mth.clamp(x, 30, 48) - x) * 0.3f); done = out >= 1; }
        if (out >= 1 && bird) { p.setYRot(p.getYRot() + Mth.wrapDegrees(ahead - p.getYRot()) * 0.3f); p.setXRot(p.getXRot() + (18 - p.getXRot()) * 0.2f); }
    }

    /** Back into the helmsman's own eyes, though the wheel is still held. */
    private static void home(Minecraft mc) { bird = false; boolean way = out > 0; before = way ? CameraType.FIRST_PERSON : null; mc.options.setCameraType(way ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON); }

    /** Everything that moves on its own does so here, once a frame. */
    public static void frame(RenderFrameEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance(); double now = ticks + (double) mc.getTimer().getGameTimeDeltaPartialTick(true); real = mc.isPaused() ? 0 : Mth.clamp((now - then) / 20, 0, 2); then = now; // the clock the ships are drawn by, not another one
        // a frame that took long moves the picture on by a tenth of a second at most: slow computers see the whole way too
        dt = real <= 0 ? 0 : pace > 0 ? pace : Math.min(real, 0.1); stepped = false; if (mc.player == null || mc.level == null) return; CrewPoses.hands(mc, dt);
        boolean on = EOConfig.HELM_VIEW.get(), up = on && bird && wheel != null && (before == null || mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK);
        if (wheel != null) held += dt; boolean ready = CrewPoses.grasp(mc.player) >= 1 || held > REACH + 1.4;
        double time = EOConfig.HELM_REDUCE.get() ? 0.35 : EOConfig.HELM_TIME.get() * (RIG.shape == null ? 1 : Mth.clamp(eye.distanceTo(new Vec3(RIG.x, RIG.y, RIG.z)) / 12, 0.35, 1));
        if (up && (ready || out > 0)) out = Math.min(1, out + dt / time); else if (out > 0) out = Math.max(0, out - dt / (time * 0.75));
        if (out > 0 && before == null && mc.options.getCameraType().isFirstPerson()) { before = CameraType.FIRST_PERSON; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); }
        // another camera was chosen meanwhile, by a key or a mod: that is where the way back ends
        if (before != null && mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) { before = null; bird = false; }
        if (out <= 0) release(mc);
    }
    private static void release(Minecraft mc) { out = 0; apart = false; if (before != null && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(before); before = null; }
    public static void reset() { release(Minecraft.getInstance()); wheel = null; ship = null; held = 0; RIG.shape = null; outline = null; of = null; RIG.reset(); }

    // ------------------------------------------------------------ the camera

    /** Whether the game should place its camera in the player's eyes although it believes to be in third person. */
    public static boolean fromEyes() { return before != null && before.isFirstPerson(); }

    /** Called when the game has placed its camera. Gives x, y, z, yaw, pitch, roll to use instead, or null; the seventh number is 1 where the player's body is to be seen. */
    public static double[] view(Vec3 from, float yaw, float pitch, float roll, float pt) {
        eye = from; Minecraft mc = Minecraft.getInstance(); if (out <= 0 || mc.level == null) return null;
        // carried off, by a portal or a respawn: nothing to come back to slowly
        if (at.distanceToSqr(from) > 200 * 200 && at != Vec3.ZERO) { at = Vec3.ZERO; if (wheel == null) { release(mc); return null; } }
        ClientState.Seen q = wheel != null ? ClientState.at(wheel) : ship == null ? null : ClientState.FLEET.get(ship); ClientSubLevel s = q == null ? null : q.sub();
        if (s != null) { UUID id = s.getUniqueId(); if (!id.equals(ship)) { ship = id; RIG.reset(); outline = null; } if (!stepped) step(mc, q, s, pt); }
        else if (RIG.shape == null) { release(mc); return null; } else if (!stepped && wheel == null) out = Math.max(0, out - dt); // the ship is gone: quickly home
        stepped = true; if (RIG.shape == null) return null; double[] b = HelmRig.blend(new double[]{from.x, from.y, from.z, yaw, pitch, roll}, new double[]{RIG.x, RIG.y, RIG.z, RIG.yaw, RIG.pitch, 0}, out);
        at = new Vec3(b[0], b[1], b[2]); boolean first = before == null ? mc.options.getCameraType().isFirstPerson() : before.isFirstPerson(); apart = !first || at.distanceToSqr(from) > 0.17;
        return new double[]{b[0], b[1], b[2], b[3], b[4], b[5], apart ? 1 : 0};
    }

    /** The helmsman's eyes in the ship's own blocks. */
    private static Vec3 headAt(Direction f) { return new Vec3(wheel.getX() + 0.5 - f.getStepX() * CrewPoses.STAND, wheel.getY() + 1.62, wheel.getZ() + 0.5 - f.getStepZ() * CrewPoses.STAND); }
    private static void step(Minecraft mc, ClientState.Seen q, ClientSubLevel s, float pt) {
        shape(mc, q, s); if (RIG.shape == null) return; RIG.shipYaw = -Math.toDegrees(ShipPhysics.heading(s.renderPose(pt), q.facing())); RIG.speed = q.speed;
        // taken from the very pose the ship is drawn with in this frame, and from her middle at the height of her centre of gravity, the point that moves least when she rolls and pitches
        var pose = s.renderPose(pt); BlockPos o = q.is.core(); Direction f = q.facing(), r = f.getClockWise(); double mx = (RIG.shape.x0 + RIG.shape.x1) / 2, mz = (RIG.shape.z0 + RIG.shape.z1) / 2, my = pose.rotationPoint().y() - o.getY(), h = Math.toRadians(RIG.shipYaw);
        Vec3 m = Ships.toWorld(pose, new Vec3(o.getX() + 0.5 + r.getStepX() * mx + f.getStepX() * mz, o.getY() + my, o.getZ() + 0.5 + r.getStepZ() * mx + f.getStepZ() * mz)), c = m.add(Math.cos(h) * mx + Math.sin(h) * mz, -my, Math.sin(h) * mx - Math.cos(h) * mz);
        RIG.coreX = c.x; RIG.coreY = c.y; RIG.coreZ = c.z;
        if (wheel != null) { Vec3 e = headAt(mc.level.getBlockState(wheel).getValue(ShipWheelBlock.FACING)); e = Ships.toWorld(pose, e).subtract(c); double a = Math.toRadians(RIG.shipYaw), sin = Math.sin(a), cos = Math.cos(a); RIG.helmX = -cos * e.x - sin * e.z; RIG.helmY = e.y; RIG.helmZ = -sin * e.x + cos * e.z; }
        RIG.fov = mc.options.fov().get(); RIG.aspect = (double) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
        RIG.most = mc.options.getEffectiveRenderDistance() * 16 * 0.65; RIG.factor = EOConfig.HELM_DISTANCE.get(); RIG.recentre = EOConfig.HELM_RECENTRE.get(); RIG.calm = EOConfig.HELM_REDUCE.get();
        RIG.steering = wheel != null && mc.screen == null && mc.options.keyLeft.isDown() != mc.options.keyRight.isDown(); RIG.world = WORLD; RIG.step(real);
    }

    private static final HelmRig.World WORLD = new HelmRig.World() {
        private final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // ships keep their blocks far away, so nothing of them is ever met here
        @Override public boolean solid(int x, int y, int z) { var l = Minecraft.getInstance().level; if (l == null || l.isOutsideBuildHeight(y)) return false; BlockState s = l.getBlockState(p.set(x, y, z)); return !s.isAir() && s.blocksMotion(); }
        @Override public double sea(double x, double z, double in) { var l = Minecraft.getInstance().level; if (l == null) return -1e9; if (!Ocean.client().appliesTo(l)) return Ocean.hot(l) ? Ocean.rest(l) : -1e9; return Ocean.client().surface(l, x, z, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false) + (float) in * 20); }
        @Override public double waves() { var l = Minecraft.getInstance().level; Ocean o = Ocean.client(); return l == null || !o.appliesTo(l) ? 0 : o.state.waveHeight * (1 + o.local(l, RIG.coreX, RIG.coreZ) * (o.boost() - 1)); }
        @Override public double rest() { var l = Minecraft.getInstance().level; return l != null && (Ocean.hot(l) || Ocean.client().appliesTo(l)) ? Ocean.rest(l) : -1e9; }
    };

    // ------------------------------------------------------------ the outline of the ship

    private static HelmRig.Shape outline; private static HullProfile of; private static final List<SailBlockEntity> SAILS = new ArrayList<>(); private static double canvas; private static long looked;
    /** Read from the hull's columns whenever blocks have changed, and again while sails are being set. */
    private static void shape(Minecraft mc, ClientState.Seen q, ClientSubLevel s) {
        HullProfile h = Ships.profile(s); long now = mc.level.getGameTime(); boolean fresh = outline == null || h != of || !s.getUniqueId().equals(searched);
        if (fresh || Math.abs(now - looked) >= 20) find(s, now);
        double set = SAILS.size(); for (SailBlockEntity x : SAILS) set += x.shown * 0.99 + x.getBlockPos().asLong() * 1e-14; if (!fresh && Math.abs(set - canvas) < 1e-3) return;
        of = h; canvas = set; Direction f = q.facing(), r = f.getClockWise(); BlockPos c = q.is.core(); double cx = c.getX() + 0.5, cy = c.getY(), cz = c.getZ() + 0.5; var b = s.getPlot().getBoundingBox(); if (b == null || b.maxX() < b.minX()) return;
        double[] z = {along(f, b.minX() - cx, b.minZ() - cz), along(f, b.maxX() + 1 - cx, b.maxZ() + 1 - cz)}; HelmRig.Shape o = new HelmRig.Shape(Math.min(z[0], z[1]), Math.max(z[0], z[1]));
        double deck = 0; int n = 0; Set<Long> masts = new HashSet<>(); for (SailBlockEntity x : SAILS) masts.add(BlockPos.asLong(x.getBlockPos().getX(), 0, x.getBlockPos().getZ()));
        for (int i = 0; i < h.sizeX; i++) for (int k = 0; k < h.sizeZ; k++) {
            int j = i * h.sizeZ + k; if (h.bottom[j] == Float.MAX_VALUE) continue; double x0 = h.minX + i - cx, z0 = h.minZ + k - cz; boolean mast = masts.contains(BlockPos.asLong(h.minX + i, 0, h.minZ + k)); if (!mast) { deck += h.top[j] - cy; n++; }
            for (int m = 0; m < 4; m++) { double px = x0 + (m & 1), pz = z0 + (m >> 1); o.add(along(r, px, pz), h.bottom[j] - cy, along(f, px, pz)); o.add(along(r, px, pz), h.top[j] - cy, along(f, px, pz)); }
        }
        if (n == 0) o.box(Math.min(along(r, b.minX() - cx, b.minZ() - cz), along(r, b.maxX() + 1 - cx, b.maxZ() + 1 - cz)), b.minY() - cy, Math.min(z[0], z[1]), Math.max(along(r, b.minX() - cx, b.minZ() - cz), along(r, b.maxX() + 1 - cx, b.maxZ() + 1 - cz)), b.maxY() + 1 - cy, Math.max(z[0], z[1]));
        o.deck = n == 0 ? 1 : deck / n; o.room = outline == null ? 3.2 : outline.room; if (wheel != null) o.room = room(mc, mc.level.getBlockState(wheel).getValue(ShipWheelBlock.FACING));
        double[] ends = new double[SAILS.size() * 12]; int i = 0;
        for (SailBlockEntity x : SAILS) {
            float[][] rig = BlockRenderers.Sail.rig(x.size()); float[] low = rig[rig.length - 1]; double open = Mth.clamp(x.shown, 0, 1), y = x.getBlockPos().getY() - cy, sx = along(r, x.getBlockPos().getX() + 0.5 - cx, x.getBlockPos().getZ() + 0.5 - cz), sz = along(f, x.getBlockPos().getX() + 0.5 - cx, x.getBlockPos().getZ() + 0.5 - cz), head = y + rig[0][0], foot = y + low[0] - low[1] * open;
            Direction a = x.getBlockState().getValue(SailBlock.FACING).getClockWise(); double wx = along(r, a.getStepX(), a.getStepZ()), wz = along(f, a.getStepX(), a.getStepZ()), w = low[2] + (low[3] - low[2]) * open;
            for (int k = 0; k < 4; k++) { double side = k % 2 == 0 ? 1 : -1, m = side * (k < 2 ? rig[0][2] + 0.35 : w); ends[i * 12 + k * 3] = sx + wx * m; ends[i * 12 + k * 3 + 1] = k < 2 ? head : foot; ends[i * 12 + k * 3 + 2] = sz + wz * m; } i++;
        }
        RIG.shape = outline = o.finish(ends);
    }
    /** Blocks between the helmsman's head and whatever is built behind it, so that the close view does not end up in a cabin wall. */
    private static double room(Minecraft mc, Direction f) {
        Vec3 e = headAt(f).add(0, 0.7, 0); BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (double d = 0.3; d < 3.6; d += 0.2) if (mc.level.getBlockState(p.set(e.x - f.getStepX() * d, e.y, e.z - f.getStepZ() * d)).blocksMotion()) return Math.max(0.9, d - 0.5); return 3.2;
    }
    private static UUID searched;
    private static void find(ClientSubLevel s, long now) { looked = now; searched = s.getUniqueId(); SAILS.clear(); for (PlotChunkHolder c : s.getPlot().getLoadedChunks()) for (BlockEntity b : c.getChunk().getBlockEntities().values()) if (b instanceof SailBlockEntity x) SAILS.add(x); }
    /** How many sails are set, and how many there are. */
    static int[] sails(Minecraft mc, ClientSubLevel s) { long now = mc.level.getGameTime(); if (!s.getUniqueId().equals(searched) || Math.abs(now - looked) >= 20) find(s, now); int n = 0; for (SailBlockEntity x : SAILS) if (x.isOpen()) n++; return new int[]{n, SAILS.size()}; }
    private static double along(Direction d, double x, double z) { return d.getStepX() * x + d.getStepZ() * z; }

    // ------------------------------------------------------------ mouse, ears and overlays

    /** Whether a player stands here while the bird is up. */
    public static boolean stands(BlockPos p) { var l = Minecraft.getInstance().level; if (out <= 0 || l == null) return false; for (var q : l.players()) if (q.blockPosition().equals(p)) return true; return false; }

    /** Mouse movement in degrees, as the player's head would have turned. True when the camera took it. */
    public static boolean turn(double yaw, double pitch) { if (!orbits()) return false; if (out > 0.5) RIG.look(yaw, pitch); return true; }
    /** From far off to right behind the helmsman, and one step further into their own eyes. The hotbar stays as it is. */
    public static void scroll(InputEvent.MouseScrollingEvent e) {
        Minecraft mc = Minecraft.getInstance(); double d = Mth.clamp(e.getScrollDeltaY(), -4, 4); if (wheel == null || mc.screen != null || d == 0 || !EOConfig.HELM_VIEW.get()) return; e.setCanceled(true);
        if (!bird) { if (d < 0) { bird = true; RIG.zoom = -1; } } else if (d > 0 && RIG.zoom <= -0.999) home(mc); else RIG.scroll(d);
    }
    /** The picture is taken from far off, but the ears stay close to the ship, or nobody at the helm would hear her: at most eight blocks from the player towards the camera. */
    public static Vec3 ear(Vec3 camera) { if (out <= 0) return camera; Vec3 d = camera.subtract(eye); double l = d.length(); return l <= 8 ? camera : eye.add(d.scale(8 / l)); }
    /** The swing of a walker's head and the jolt of a blow belong to the eyes, too: none of it for a camera in the air, and no steps for hands that hold a wheel. */
    public static boolean steady(boolean blow) { return out > 0 || !blow && wheel != null; }
    /** Nothing that lies on the player's own eyes belongs on this picture: no water, no fire, no crosshair, no outline around a block. */
    public static void eyes(RenderBlockScreenEffectEvent e) { if (apart) e.setCanceled(true); }
    public static void layers(RenderGuiLayerEvent.Pre e) { if (out > 0 && (e.getName().equals(VanillaGuiLayers.CROSSHAIR) || apart && e.getName().equals(VanillaGuiLayers.CAMERA_OVERLAYS))) e.setCanceled(true); }
    public static void outline(RenderHighlightEvent.Block e) { if (out > 0) e.setCanceled(true); }
    /** A little wider at speed. */
    public static void widen(ViewportEvent.ComputeFov e) { if (out > 0 && e.usedConfiguredFov() && !EOConfig.HELM_REDUCE.get()) e.setFOV(e.getFOV() + 4 * HelmRig.ease(out) * RIG.wide); }
}
