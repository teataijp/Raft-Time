package com.raftime.film;

import com.raftime.endlessocean.client.ClientState;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.companion.math.*;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.*;

import java.io.*;
import java.lang.Math;
import java.util.*;

/**
 * The first draft of clip 1, frame by frame as it was logged: where the camera stood and where the ship was drawn. A new recording puts both exactly there,
 * whichever frames it draws, and sets the world's clock to the draft's, so that waves and sails fall as they did.
 */
final class Track {
    private Track() {}
    /** World time at the first picture, found from how the draft's ship rose and fell on the waves. */
    static final long TIME = Long.getLong("endlessocean.filmworld", 10186);
    private static final List<double[]> ROW = read("draft1.csv"), LEAN = read("draft1_lean.csv");
    private static List<double[]> read(String n) {
        List<double[]> o = new ArrayList<>(); var in = Track.class.getResourceAsStream("/assets/eofilm/" + n); if (in == null) return o;
        try (var r = new BufferedReader(new InputStreamReader(in))) { r.readLine(); for (String s; (s = r.readLine()) != null; ) o.add(Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray()); } catch (IOException e) { throw new UncheckedIOException(e); } return o;
    }
    /** Column of a frame; before the first and after the last it goes straight on. */
    private static double at(List<double[]> l, int f, int c) { int n = l.size(); return f < 0 ? l.get(0)[c] + (l.get(1)[c] - l.get(0)[c]) * f : f >= n ? l.get(n - 1)[c] + (l.get(n - 1)[c] - l.get(n - 2)[c]) * (f - n + 1) : l.get(f)[c]; }
    static Vec3 ship(int f) { return new Vec3(at(ROW, f, 4), at(ROW, f, 5), at(ROW, f, 6)); }
    static double[] eye(int f) { return new double[]{at(ROW, f, 8), at(ROW, f, 9) + (f == LIFT ? -.06 : 0), at(ROW, f, 10), at(ROW, f, 11), at(ROW, f, 12)}; }
    /** The one picture in which the eye stood in the very skin of the water and half the sky was missing. */
    private static final int LIFT = Integer.getInteger("endlessocean.filmlift", -999);

    private record Pose(Vector3d at, Quaterniond turn) { static Pose of(Pose3d p) { return new Pose(new Vector3d(p.position()), new Quaterniond(p.orientation())); } void to(Pose3d p) { p.position().set(at); p.orientation().set(turn); } }
    private record Hand(Entity e, Vec3 pos, double xo, double yo, double zo, double xOld, double yOld, double zOld) {}
    private static final List<Hand> HANDS = new ArrayList<>(); private static ClientSubLevel ship; private static Pose now, last;
    static final StringBuilder LOG = new StringBuilder("frame,x,y,z,qx,qy,qz,qw,time\n");

    /** For the length of one picture the ship lies where the draft had her; whoever stands on her keeps their place on deck. */
    static void put(Minecraft mc, UUID id, int f, float pt) {
        back(); ClientState.Seen q = id == null ? null : ClientState.FLEET.get(id); ClientSubLevel s = q == null ? null : q.sub(); if (s == null || !(s.logicalPose() instanceof Pose3d a) || !((Object) s.lastPose() instanceof Pose3d b)) return;
        Vec3 core = q.is.core().getCenter(); var own = s.renderPose(pt); Vec3 w = Ships.toWorld(own, core); Quaterniond turn = new Quaterniond(own.orientation());
        LOG.append(String.format(Locale.ROOT, "%d,%.4f,%.4f,%.4f,%.7f,%.7f,%.7f,%.7f,%.3f\n", f, w.x, w.y, w.z, turn.x, turn.y, turn.z, turn.w, mc.level.getGameTime() + pt));
        if (!LEAN.isEmpty()) { int o = (int) -LEAN.get(0)[0]; turn.set(at(LEAN, f + o, 1), at(LEAN, f + o, 2), at(LEAN, f + o, 3), at(LEAN, f + o, 4)).normalize(); }
        ship = s; now = Pose.of(a); last = Pose.of(b); List<Vec3[]> local = new ArrayList<>(); for (Entity e : mc.level.entitiesForRendering()) if (Ships.under(e) == s) { HANDS.add(new Hand(e, e.position(), e.xo, e.yo, e.zo, e.xOld, e.yOld, e.zOld)); local.add(new Vec3[]{Ships.toLocal(b, new Vec3(e.xOld, e.yOld, e.zOld)), Ships.toLocal(a, e.position())}); }
        Vec3 p = ship(f); Vector3d arm = turn.transform(new Vector3d(core.x, core.y, core.z).sub(a.rotationPoint())); for (Pose3d o : new Pose3d[]{a, b}) { o.position().set(p.x - arm.x, p.y - arm.y, p.z - arm.z); o.orientation().set(turn); }
        s.renderPose(pt > .5f ? pt - .1f : pt + .1f); s.renderPose(pt); // the pose for drawing is kept for each moment; asking for another first makes it be worked out anew
        for (int i = 0; i < local.size(); i++) { Entity e = HANDS.get(i).e; Vec3 o = Ships.toWorld(a, local.get(i)[0]), n = Ships.toWorld(a, local.get(i)[1]); e.setPosRaw(n.x, n.y, n.z); e.xo = e.xOld = o.x; e.yo = e.yOld = o.y; e.zo = e.zOld = o.z; }
    }
    static void back() {
        if (ship == null) return; now.to((Pose3d) ship.logicalPose()); last.to((Pose3d) (Object) ship.lastPose()); for (Hand h : HANDS) { h.e.setPosRaw(h.pos.x, h.pos.y, h.pos.z); h.e.xo = h.xo; h.e.yo = h.yo; h.e.zo = h.zo; h.e.xOld = h.xOld; h.e.yOld = h.yOld; h.e.zOld = h.zOld; } HANDS.clear(); ship = null;
    }
}
