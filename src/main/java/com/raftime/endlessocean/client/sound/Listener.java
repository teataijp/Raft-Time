package com.raftime.endlessocean.client.sound;

import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.Ships;
import dev.ryanhcode.sable.Sable;
import net.minecraft.client.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.*;

/**
 * What surrounds the ear, which is the camera: how closed in it is, what is overhead, whether it is under water and where
 * the sea lies. A few probes run each tick and every probe keeps its last answer, so the picture is always complete.
 */
public final class Listener {
    private Listener() {}
    /** 0 in the open, 1 shut in. A doorway already lets a good part of the outside back in. */
    public static float enclosure;
    /** 0 under the open sky, 1 under a roof. */
    public static float roof;
    /** 0 near the surface, 1 where many blocks of ground lie overhead and rain can no longer be heard. */
    public static float depth;
    public static boolean wet, aboard, overSea;
    /** Horizontal distance to the sea (0 on it) and to the closest shoreline seen from either side. FAR when there is none in reach. */
    public static double sea, shore, height;
    public static Vec3 ear = Vec3.ZERO, shoreAt = Vec3.ZERO;
    public static final double FAR = 120;

    // ---- surroundings: 24 rays near the horizon, 12 half way up, 8 steep and 4 nearly straight up
    private static final int RAYS = 48, RAYS_PER_TICK = 6, TURNS = 3; private static final double REACH = 20;
    private static final double[] DX = new double[RAYS * TURNS], DY = new double[RAYS], DZ = new double[RAYS * TURNS];
    private static final float[] WEIGHT = new float[RAYS], UP = new float[RAYS], closed = new float[RAYS], over = new float[RAYS];
    // ---- sea: marched outward in 24 directions
    private static final int DIRS = 24, DIRS_PER_TICK = 2; private static final double[] RINGS = {3, 6, 10, 14, 19, 25, 32, 40, 50, 61, 74, 90, 110};
    private static final double[] shoreX = new double[DIRS], shoreZ = new double[DIRS]; private static final boolean[] found = new boolean[DIRS];
    private static int ray, turn, dir; private static Level last; private static boolean loaded; private static Vec3 before = Vec3.ZERO;

    static {
        for (int i = 0; i < RAYS; i++) {
            double az, el;
            if (i < 24) { az = i * 15; el = (i & 1) == 0 ? -2 : 14; WEIGHT[i] = 0.45f / 24; }
            else if (i < 36) { az = (i - 24) * 30 + 7.5; el = 36; WEIGHT[i] = 0.27f / 12; }
            else if (i < 44) { az = (i - 36) * 45 + 11; el = 60; WEIGHT[i] = 0.18f / 8; UP[i] = 0.4f / 8; }
            else { az = (i - 44) * 90 + 30; el = 82; WEIGHT[i] = 0.10f / 4; UP[i] = 0.6f / 4; }
            double e = Math.toRadians(el); DY[i] = Math.sin(e);
            // every round is turned by five degrees, so a doorway cannot hide between two rays while the ship swings
            for (int k = 0; k < TURNS; k++) { double a = Math.toRadians(az + k * 5); DX[i + k * RAYS] = Math.cos(a) * Math.cos(e); DZ[i + k * RAYS] = Math.sin(a) * Math.cos(e); }
        }
    }

    static void forget() { last = null; loaded = false; enclosure = roof = depth = 0; wet = aboard = overSea = false; sea = shore = FAR; height = 0; }

    static void tick(Minecraft mc) {
        Level l = mc.level; LocalPlayer p = mc.player; Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 eye = p.getEyePosition();
        // right after a teleport the camera still stands where the last frame was drawn
        boolean camera = cam.isInitialized() && (mc.getCameraEntity() != p || cam.getPosition().distanceToSqr(eye) < 1024);
        ear = camera ? cam.getPosition() : eye;
        // up in the bird's-eye view of the helm the ears stay with the ship, and out of the water
        if (com.raftime.endlessocean.client.HelmCamera.active() && cam.isInitialized() && cam.getEntity() == p) { ear = com.raftime.endlessocean.client.HelmCamera.ear(cam.getPosition()); camera = false; }
        BlockPos at = BlockPos.containing(ear); boolean ready = l.hasChunkAt(at);
        boolean fresh = l != last || ready && !loaded || ear.distanceToSqr(before) > 256;
        last = l; loaded = ready; before = ear;

        wet = camera && cam.getFluidInCamera() == FogType.WATER;
        aboard = Ships.under(p) != null;
        height = ear.y - WaveModel.SEA_SURFACE;
        surroundings(l, p, at, ready, fresh);
        shores(l, fresh);
    }

    private static void surroundings(Level l, LocalPlayer p, BlockPos at, boolean ready, boolean fresh) {
        for (int n = fresh ? RAYS : RAYS_PER_TICK; n > 0; n--) {
            // 29 shares no factor with 48, so consecutive rays point in very different directions
            ray = (ray + 29) % RAYS; if (ray == 0) turn = (turn + 1) % TURNS;
            int q = ray + turn * RAYS;
            HitResult h = l.clip(new ClipContext(ear, ear.add(DX[q] * REACH, DY[ray] * REACH, DZ[q] * REACH), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            boolean hit = h.getType() != HitResult.Type.MISS; float w = fresh ? 1 : 0.5f;
            closed[ray] += ((hit ? (float) Mth.clampedMap(world(l, h.getLocation()).distanceTo(ear), 8, REACH, 1, 0.5) : 0) - closed[ray]) * w;
            over[ray] += ((hit ? 1 : 0) - over[ray]) * w;
        }
        float shut = 0, up = 0;
        for (int i = 0; i < RAYS; i++) { shut += closed[i] * WEIGHT[i]; up += over[i] * UP[i]; }
        // sound pours through small openings: half of the view free is as good as outside, a doorway already gives a third
        float e = 1 - (float) Math.pow(Mth.clamp((1 - shut) / 0.5, 0, 1), 0.4), deep = 0;
        if (ready) {
            int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
            deep = (float) Mth.clamp((top - ear.y - 4) / 16, 0, 1);
            // a cavern too wide for the rays still knows no daylight
            if (!wet && top - ear.y > 3) { float dark = 1 - l.getBrightness(LightLayer.SKY, at) / 6f; if (dark > 0) { e = Math.max(e, 0.95f * dark); up = Math.max(up, dark); } }
        }
        float k = fresh ? 1 : 0.35f;
        enclosure += (e - enclosure) * k; roof += (up - roof) * k; depth += (deep - depth) * k;
        if (enclosure < 0.002f) enclosure = 0; if (roof < 0.002f) roof = 0;
    }

    /** Ship blocks are stored far away; whichever way the hit is reported, this is the place in the world. */
    static Vec3 world(Level l, Vec3 p) { return p.distanceToSqr(ear) < 250_000 ? p : Sable.HELPER.projectOutOfSubLevel(l, p); }

    // ------------------------------------------------------------ sea

    private static boolean water(Level l, double x, double z) { return Ocean.client().isSeaColumn(l, x, z); }
    private static boolean known(Level l, double x, double z) { return l.hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4); }
    /** Ponds are no sea and single rocks are no coast: at least half of the neighbourhood has to agree. */
    private static boolean broad(Level l, double x, double z, boolean sea) {
        int n = 0;
        for (int i = 0; i < 4; i++) { double a = x + (i == 0 ? 7 : i == 1 ? -7 : 0), b = z + (i == 2 ? 7 : i == 3 ? -7 : 0); if (!known(l, a, b) || water(l, a, b) == sea) n++; }
        return n >= 2;
    }

    private static void shores(Level l, boolean fresh) {
        overSea = water(l, ear.x, ear.z) && broad(l, ear.x, ear.z, true);
        for (int n = fresh ? DIRS : DIRS_PER_TICK; n > 0; n--) { dir = (dir + 7) % DIRS; march(l, dir); }
        int best = -1; double d = Double.MAX_VALUE;
        for (int i = 0; i < DIRS; i++) if (found[i]) { double q = Mth.square(shoreX[i] - ear.x) + Mth.square(shoreZ[i] - ear.z); if (q < d) { d = q; best = i; } }
        shore = best < 0 ? FAR : Math.min(FAR, Math.sqrt(d));
        sea = overSea ? 0 : shore;
        if (best < 0) return;
        double x = shoreX[best], z = shoreZ[best];
        // the surf breaks a little way out; this also keeps it from jumping from ear to ear at the waterline
        if (!overSea && shore > 0.5) { x += (x - ear.x) / shore * 5; z += (z - ear.z) / shore * 5; }
        Vec3 to = new Vec3(x, WaveModel.SEA_SURFACE + 0.5, z);
        shoreAt = fresh || shoreAt.distanceToSqr(to) > 10_000 ? to : shoreAt.lerp(to, 0.08);
    }

    private static void march(Level l, int i) {
        double a = i * Math.PI * 2 / DIRS, dx = Math.cos(a), dz = Math.sin(a), inner = 0;
        found[i] = false;
        for (double r : RINGS) {
            double x = ear.x + dx * r, z = ear.z + dz * r;
            if (!known(l, x, z)) return;
            boolean w = water(l, x, z);
            if (w == overSea) { inner = r; continue; }
            if (!broad(l, x, z, w)) continue;
            double outer = r;
            for (int k = 0; k < 4; k++) { double m = (inner + outer) / 2; if (water(l, ear.x + dx * m, ear.z + dz * m) == overSea) inner = m; else outer = m; }
            shoreX[i] = ear.x + dx * outer; shoreZ[i] = ear.z + dz * outer; found[i] = true; return;
        }
    }
}
