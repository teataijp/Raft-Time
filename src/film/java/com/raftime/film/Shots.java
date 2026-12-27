package com.raftime.film;

import com.raftime.endlessocean.crew.Crews;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** The five shots, and one of twenty pictures that proves the recorder. Places are starboard, up from the resting sea, ahead of the ship's middle. */
final class Shots {
    private Shots() {}
    static Shot of(String n) {
        return switch (n) { case "proof" -> new Proof(); case "clip1" -> new Surface(); case "clip2" -> new Sails(); case "clip3" -> new Captain(); case "clip4" -> new Work(); case "clip5" -> new Ascent(); default -> throw new IllegalArgumentException(n); };
    }
    /** A path that rides along with the ship. */
    private abstract static class Along extends Shot {
        final Path3 path; double hand = 1; private double sway;
        /** Keys: time, eye (starboard, up, ahead), look (the same), field of view. */
        Along(String n, double length, double[]... keys) { super(n, length); path = new Path3(keys); }
        /** How much of the ship's own rise and fall the camera takes over. */
        double rides() { return 0; }
        @Override double[] camera(Reel.Hull h, double t) { double[] k = path.at(t); double y = heading(h); if (rides() > 0) { double d = h.at().y - 62.9 - rest(h); sway += (d - sway) / 10; } double up = sway * rides(); return look(h.level(k[0], k[1] + up, k[2], y), h.level(k[3], k[4] + up, k[5], y), k[6], t, hand); }
        private double low = Double.NaN; private double rest(Reel.Hull h) { double d = h.at().y - 62.9; if (Double.isNaN(low)) low = d; return low; }
    }

    private static final class Proof extends Along {
        Proof() { super("proof", 20 / 30.0, new double[]{0, 24, 8, 26, 0, 7, 2, 55}, new double[]{1, 24, 8, 26, 0, 7, 2, 55}); runup = 6; }
    }

    /** Under water beside her course; she overtakes, and the camera rises behind her into the open. */
    private static final class Surface extends Shot {
        /** Along the course, with the ship's middle at zero when the reel begins. */
        private double camAt = Double.NaN;
        Surface() { super("clip1", 15); runup = 3; }
        @Override long daytime() { return 10800; } @Override double waves() { return .7; }
        // the hull runs by from the third to the sixth second: about fifteen blocks a second faster than the camera
        @Override double speed(double t) { return t < 5.6 ? 18 : 18 - 7.5 * ease((t - 5.6) / 4); }
        private static double ease(double u) { u = Math.max(0, Math.min(1, u)); return u * u * (3 - 2 * u); }
        // speed of the camera along the course, its height, its distance to port of her keel, and where it looks: turn to starboard, up or down
        private final Path3 p = new Path3(new double[]{0, 2.6, -7.5, 14, 6, 3, 70}, new double[]{2, 2.6, -7.4, 14, 14, 2, 70}, new double[]{4, 2.8, -6.6, 14, 22, 6, 70}, new double[]{6, 4, -5, 13.6, 12, 12, 70}, new double[]{7.6, 6.5, -2.6, 13, 9, 12, 69}, new double[]{9, 9, .4, 12, 9, 4, 68}, new double[]{10.5, 10, 5, 10.6, 9, -3, 67}, new double[]{12.5, 10.4, 11.5, 8.6, 7, -7, 66}, new double[]{15, 10.5, 17, 7, 5, -8, 65});
        @Override double[] survey(Reel.Hull h) { return h == null ? null : new double[]{h.at().x + 10, 110, h.at().z - 60, 0, 25, 105, 0}; }
        private double from = Double.NaN, last = 0;
        /** The draft's own places; view angle and the hand's roll follow from the time as they did then. */
        @Override double[] camera(Reel.Hull h, double t) { double[] e = Track.eye((int) Math.round(t * 30)); return new double[]{e[0], e[1], e[2], e[3], e[4], p.at(Math.max(t, 0))[5], Math.sin(t * .61 + 5) * .12 * 1.6}; }
        private double[] made(Reel.Hull h, double t) {
            double[] k = p.at(Math.max(t, 0)); if (Double.isNaN(camAt)) { camAt = 0; last = t; } if (t > 0) camAt += k[0] * (t - last); last = t; if (t <= 0) from = h.at().z + 18 * -t + 18 * 3 + 27 - 2.7 * 3 - 5; // her stem is abreast at three seconds
            Vec3 eye = new Vec3(Stage.start.x + k[2], 62.9 + k[1], from + camAt); double a = Math.toRadians(k[3]), e = Math.toRadians(k[4]); return look(eye, eye.add(-Math.sin(a) * Math.cos(e) * 50, Math.sin(e) * 50, Math.cos(a) * Math.cos(e) * 50), k[5], t, 1.6);
        }
    }

    private static final class Sails extends Along {
        // sun in the west, on her starboard side; the camera goes to its own left
        Sails() { super("clip2", 6, new double[]{0, 19, 13, 28, -2, 12.5, 2, 50}, new double[]{3, 20.7, 13.1, 26.8, -.3, 12.5, .8, 50}, new double[]{6, 22.6, 13.2, 25.4, 1.6, 12.6, -.6, 50}); }
        @Override double rides() { return .6; }
    }

    private static final class Captain extends Shot {
        Captain() { super("clip3", 6); } private Vec3 soft; @Override double waves() { return .4; }
        private final Path3 p = new Path3(new double[]{0, 24, 2.15, .5, 45}, new double[]{2, 36, 2.1, .44, 45}, new double[]{4, 62, 2.05, .3, 45}, new double[]{6, 88, 2.05, .16, 45});
        @Override double[] camera(Reel.Hull h, double t) {
            double[] k = p.at(t); double y = heading(h), a = Math.toRadians(k[0]); BlockPos s = Stage.plan.posts().helmStand(); Vec3 head = Ships.toWorld(h.pose(), new Vec3(h.core().getX() + s.getX() + .5, h.core().getY() + s.getY() + 1.42 + .1, h.core().getZ() + s.getZ() + .5)), rel = head.subtract(h.at()); soft = soft == null ? rel : soft.add(rel.subtract(soft).scale(.12)); Vec3 to = h.at().add(soft);
            double side = Math.sin(a) * k[1], ahead = Math.cos(a) * k[1] + .3; Vec3 eye = to.add(-Math.cos(y) * side + Math.sin(y) * ahead, k[2], Math.sin(y) * side + Math.cos(y) * ahead); return look(eye, to.add(Math.sin(y) * .22, -.08, Math.cos(y) * .22), k[3], t, .7);
        }
        @Override void frame(Minecraft mc, Reel.Hull h, double t, float pt) { mc.options.keyLeft.setDown(t > .4 && t < 1.5 || t > 4.3 && t < 5); mc.options.keyRight.setDown(t > 2.3 && t < 3.6); mc.player.setYRot((float) (-Math.toDegrees(h.yaw()) + 14 * Math.sin(t * .7 + .4))); mc.player.setXRot((float) (3 + 3 * Math.sin(t * .9))); }
    }

    /** Stations for the crew. The orders are the ones the game gives; which hand goes where is the film's choice. */
    private static void work(int tick) {
        List<Mob> m = Crews.hands(Stage.ship.id); var guns = Stage.plan.posts().guns(); int n = 0;
        for (var g : guns) { if (n >= 3 || n >= m.size()) break; if (g.side() == com.raftime.endlessocean.ship.EnemyYard.Side.STARBOARD && n > 1) continue; Stage.order(m.get(n), "GUN", Stage.on(g.gun()), Stage.on(g.stand())); n++; }
        BlockPos[][] jobs = {{new BlockPos(1, 8, 0), new BlockPos(1, 7, 1)}, {new BlockPos(1, 8, 10), new BlockPos(1, 7, 9)}, {new BlockPos(-4, 8, 1), new BlockPos(-3, 7, 1)}, {new BlockPos(3, 7, -5), new BlockPos(3, 7, -4)}};
        for (int i = 0; i < jobs.length && n < m.size(); i++, n++) { Stage.order(m.get(n), "REST", jobs[i][0], jobs[i][1]); if ((tick + i * 7) % 24 == 0) Stage.swing(m.get(n)); }
    }
    private static final class Work extends Along {
        Work() { super("clip4", 8, new double[]{0, -9, 7.6, -7, 1, 4.4, -3, 50}, new double[]{4, -8.6, 7.2, 1, 1, 4.4, 3.4, 50}, new double[]{8, -8.4, 7, 9, 1, 4.6, 10, 50}); }
        private int k; @Override int hands() { return 10; } @Override double rides() { return .7; } @Override void tock(MinecraftServer s) { work(k++); }
    }

    /** Out and up behind the working ship; a dragon overtakes above her; then its head from the front, and its body over the camera. */
    private static final class Ascent extends Along {
        private static final double CUT = 11;
        Ascent() { super("clip5", 15, new double[]{0, 6, 11, -34, 0, 9, 4, 60}, new double[]{2.5, 6.3, 11.3, -35.5, 0, 9, 4, 60}, new double[]{5, 7, 13, -39, 0, 9, 4, 60}, new double[]{7, 10, 34, -52, 0, 9, 4, 60}, new double[]{9, 14, 74, -68, 0, 12, 6, 60}, new double[]{11, 18, 112, -80, 0, 14, 8, 60}); }
        /** The dragon's way in the ship's frame: starboard, up, ahead. */
        private final Path3 way = new Path3(new double[]{0, -30, 96, -190}, new double[]{5, -26, 84, -120}, new double[]{7, -14, 66, -72}, new double[]{9, -5, 54, -34}, new double[]{11, 0, 50, -4}, new double[]{13, 0, 50, 22}, new double[]{15, 0, 50, 48});
        private net.minecraft.world.entity.Mob beast; private int k; private boolean roared; private double yaw = Double.NaN;
        @Override int hands() { return 10; } @Override boolean cuts(int f) { return f == Math.round(CUT * Reel.FPS); }
        private static Object call(Object o, String n, Object... a) { try { for (var m : o.getClass().getMethods()) if (m.getName().equals(n) && m.getParameterCount() == a.length) return m.invoke(o, a); } catch (ReflectiveOperationException e) { Stage.say("FAIL dragon " + n + ": " + e.getCause()); } Stage.say("FAIL no " + n); return null; }
        @Override void set() {
            var e = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(net.minecraft.resources.ResourceLocation.parse("iceandfire:fire_dragon")).map(t -> t.create(Stage.l)).orElse(null); if (!(e instanceof Mob m)) { Stage.say("FAIL no dragon here"); return; }
            beast = m; call(m, "setGender", true); call(m, "setAgeInDays", 125); call(m, "setAgeInTicks", 125 * 24000); call(m, "setVariant", "red"); m.setNoAi(true); m.setNoGravity(true); m.setInvulnerable(true); m.setPersistenceRequired(); fly(-runup); Stage.say("dragon comes: " + Stage.l.addFreshEntity(m) + ", stage " + call(m, "getDragonStage") + ", box " + m.getBoundingBox());
        }
        private void fly(double t) { double[] d = way.at(t); var v = Stage.ship; beast.setPos(v.at.x - d[0], 62.9 + d[1], v.at.z + d[2]); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); beast.setXRot(0); call(beast, "setHovering", false); call(beast, "setFlying", true); }
        private double now; @Override void tick(MinecraftServer s, double t) { super.tick(s, t); now = t; } @Override void tock(MinecraftServer s) { work(k++); if (beast != null) fly(now); }
        /** The picture's own dragon is put exactly where this frame wants it, not where the last packet left it. */
        @Override void frame(Minecraft mc, Reel.Hull h, double t, float pt) {
            if (beast == null || h == null || !(mc.level.getEntity(beast.getId()) instanceof Mob m)) return; Vec3 p = at(h, t), q = at(h, t + .05).subtract(p); m.setPos(p); m.xo = m.xOld = p.x; m.yo = m.yOld = p.y; m.zo = m.zOld = p.z; float y = (float) -Math.toDegrees(h.yaw()); m.setYRot(y); m.yRotO = m.yBodyRot = m.yBodyRotO = m.yHeadRot = m.yHeadRotO = y;
            if (t > CUT + .25 && !roared) { roared = true; try { call(m, "setAnimation", m.getClass().getField("ANIMATION_ROAR").get(null)); call(m, "setAnimationTick", 0); } catch (ReflectiveOperationException e) { Stage.say("FAIL roar: " + e); } Stage.say("roar"); }
        }
        private Vec3 at(Reel.Hull h, double t) { double[] d = way.at(t); return h.level(d[0], d[1], d[2], h.yaw()); }
        @Override double[] camera(Reel.Hull h, double t) {
            if (t < CUT - 1e-6) return super.camera(h, t); heading(h); double[] d = way.at(13.4); Vec3 eye = h.level(d[0] + 1.2, d[1] + 1.5, d[2], h.yaw()), head = at(h, t).add(0, 5, 0), to = head.subtract(eye); // it looks into the coming face, then up along the belly
            double z = to.horizontalDistance(); Vec3 look = z > 6 && h.level(0, 0, 0, h.yaw()).z < eye.z ? head : eye.add(0, 10, -4); return look(eye, look, 58, t, 1);
        }
    }
}
