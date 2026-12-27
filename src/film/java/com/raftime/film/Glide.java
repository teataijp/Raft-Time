package com.raftime.film;

import com.raftime.endlessocean.client.ClientState;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.companion.math.*;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.*;

import java.lang.Math;
import java.util.*;

/**
 * For the length of one picture the ship lies exactly on a smooth line: way made good by the shot's plan, heave, pitch and roll from the very
 * wave that is drawn. The real ship sails the same line, but her pose comes in packets and is eased between them, which shows as a judder.
 * Whoever stands on her keeps their place on deck. After the picture all is put back, so the game itself never knows.
 */
final class Glide {
    private Glide() {}
    private record Pose(Vector3d at, Quaterniond turn) { static Pose of(Pose3d p) { return new Pose(new Vector3d(p.position()), new Quaterniond(p.orientation())); } void to(Pose3d p) { p.position().set(at); p.orientation().set(turn); } }
    private record Hand(Entity e, Vec3 pos, double xo, double yo, double zo, double xOld, double yOld, double zOld) {}
    private static final List<Hand> HANDS = new ArrayList<>(); private static ClientSubLevel ship; private static Pose now, last; private static double height = Double.NaN; private static double sum; private static int seen;

    static void put(Minecraft mc, Shot shot, double t, float pt) {
        back(mc); if (Shot.without("glide")) return; ClientState.Seen q = shot.ship == null ? null : ClientState.FLEET.get(shot.ship); ClientSubLevel s = q == null ? null : q.sub(); if (s == null || !(s.logicalPose() instanceof Pose3d a) || !((Object) s.lastPose() instanceof Pose3d b)) return;
        Vec3 core = q.is.core().getCenter(); if (t < 0) { double y = Ships.toWorld(a, core).y - wave(mc, shot.place(t), pt, shot.heading(t))[0]; sum += y; seen++; height = sum / seen; String fix = System.getProperty("endlessocean.filmheight"); if (fix != null) height = Double.parseDouble(fix); if (seen == 60) System.out.println("[FILM] she floats at " + sum / seen); } if (Double.isNaN(height)) return; // how high she really floats, learned in the run-up
        ship = s; now = Pose.of(a); last = Pose.of(b);
        List<Vec3[]> local = new ArrayList<>(); for (Entity e : mc.level.entitiesForRendering()) if (Ships.under(e) == s) { HANDS.add(new Hand(e, e.position(), e.xo, e.yo, e.zo, e.xOld, e.yOld, e.zOld)); local.add(new Vec3[]{Ships.toLocal(b, new Vec3(e.xOld, e.yOld, e.zOld)), Ships.toLocal(a, e.position())}); }
        Vec3 p = shot.place(t); double[] w = wave(mc, p, pt, shot.heading(t)); Quaterniond turn = new Quaterniond().rotateY(shot.heading(t)).rotateX(w[1]).rotateZ(w[2]); Vector3d arm = turn.transform(new Vector3d(core.x, core.y, core.z).sub(a.rotationPoint()));
        for (Pose3d o : new Pose3d[]{a, b}) { o.position().set(p.x - arm.x, height + w[0] - arm.y, p.z - arm.z); o.orientation().set(turn); } set = Pose.of(a); fresh(s, pt);
        for (int i = 0; i < local.size(); i++) { Entity e = HANDS.get(i).e; Vec3 o = Ships.toWorld(a, local.get(i)[0]), n = Ships.toWorld(a, local.get(i)[1]); e.setPosRaw(n.x, n.y, n.z); e.xo = e.xOld = o.x; e.yo = e.yOld = o.y; e.zo = e.zOld = o.z; }
    }
    /** Heave, pitch and roll: the mean of the sea under her, and how it leans from stern to bow and from side to side, softened by her weight. */
    private static double[] wave(Minecraft mc, Vec3 p, float pt, double c) {
        Ocean o = Ocean.client(); double sum = 0, fore = 0, side = 0; int n = 0; for (int a = -16; a <= 16; a += 4) for (int r = -4; r <= 4; r += 4) { Vec3 q = p.add(Math.sin(c) * a - Math.cos(c) * r, 0, Math.cos(c) * a + Math.sin(c) * r); double y = o.surface(mc.level, q.x, q.z, pt); if (y < -1e6) y = Ocean.rest(mc.level); y -= Ocean.rest(mc.level); sum += y; fore += y * a; side += y * r; n++; }
        return new double[]{sum / n * .9, -fore / (n * 106.7) * .9, side / (n * 10.7) * .3};
    }
    private static Pose set;
    /** The pose for drawing is worked out once for each moment and kept; asking for another moment first makes it be worked out anew. */
    private static void fresh(ClientSubLevel s, float pt) { s.renderPose(pt > .5f ? pt - .1f : pt + .1f); s.renderPose(pt); }
    static void back(Minecraft mc) {
        if (ship == null) return; if (!((Pose3d) ship.logicalPose()).position().equals(set.at)) System.out.println("[FILM] FAIL somebody else moved the ship"); now.to((Pose3d) ship.logicalPose()); last.to((Pose3d) (Object) ship.lastPose()); for (Hand h : HANDS) { h.e.setPosRaw(h.pos.x, h.pos.y, h.pos.z); h.e.xo = h.xo; h.e.yo = h.yo; h.e.zo = h.zo; h.e.xOld = h.xOld; h.e.yOld = h.yOld; h.e.zOld = h.zOld; } HANDS.clear(); ship = null;
    }
}
