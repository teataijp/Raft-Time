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
        return switch (n) { case "proof" -> new Proof(); case "clip1" -> new Surface(); case "dive" -> new Dive(); case "clip2" -> new Sails(); case "clip3" -> new Captain(); case "clip4" -> new Work(); case "clip5" -> new Ascent(); case "clip6" -> new Bow(); default -> throw new IllegalArgumentException(n); };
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

    /**
     * Under water ahead of her; she overtakes to starboard, bow, keel and rudder; the camera rises in her wake, breaks the surface and climbs behind
     * her masts until she lies low in the picture and the evening is the subject. Her course is west, a little to the south of the sun.
     */
    private static final class Surface extends Shot {
        Surface() { super("clip1", 15); runup = 5; }
        @Override long daytime() { return Long.getLong("endlessocean.filmtime", 11300); } @Override double waves() { return .6; } @Override double course() { return -108; } @Override double bump() { return .005; } @Override boolean reef() { return true; }
        private static double ease(double u) { u = Math.max(0, Math.min(1, u)); return u * u * (3 - 2 * u); }
        @Override double speed(double t) { return 19 - 9.5 * ease((t - 5.2) / 3.6); }
        // how far ahead of her middle the camera is, how far to port of her keel, its height over the resting sea; where it looks: turn to starboard, up; field of view
private final Path3 p = new Path3(new double[]{0, 60, 14, -9, 4, -19, 70}, new double[]{1.5, 35, 14, -8.9, 6, -8, 70}, new double[]{3, 10, 14, -8.7, 16, 7, 70}, new double[]{4.5, -17, 13, -8, 24, 9, 70}, new double[]{6, -43, 10, -6.4, 9, 9, 70}, new double[]{7.5, -57, 7.6, -3.8, 5, 11, 69}, new double[]{8.4, -61, 6.4, -1.7, 4, 9, 69}, new double[]{9, -62.5, 5.7, .5, 3, 6, 68}, new double[]{9.7, -62.5, 5, 4, 3, 1, 68}, new double[]{11, -60, 4, 14.5, 3, -6, 67}, new double[]{13, -54, 3, 32, 3, -9, 66}, new double[]{15, -48, 2, 45, 3, -7, 65});
        /** One clean moment of breaking the surface: the eye is in the water up to where the drawn wave stands. */
        @Override int wet(double[] e) { if (without("wet")) return -1; var l = Minecraft.getInstance().level; double y = com.raftime.endlessocean.ocean.Ocean.client().surface(l, e[0], e[2], Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)); return e[1] < (y < -1e6 ? 62.9 : y) ? 1 : 0; }
        @Override double[] survey(Reel.Hull h) { if (h == null) return null; Vec3 e = h.level(-20, 48, -90, line()); return look(e, h.level(0, -10, 60, line()), 110, 0, 0); }
        @Override double[] camera(Reel.Hull h, double t) {
            double[] k = p.at(t); Vec3 eye = place(t).add(Stage.ahead(k[0], -k[1])); eye = new Vec3(eye.x, 62.9 + k[2], eye.z);
            double a = Math.toRadians(k[3]), e = Math.toRadians(k[4]); Vec3 d = Stage.ahead(Math.cos(a) * Math.cos(e) * 50, Math.sin(a) * Math.cos(e) * 50); return look(eye, eye.add(d.x, Math.sin(e) * 50, d.z), k[5], t, 1.4);
        }
        @Override void set() {
            if (!without("night")) Stage.me.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, -1, 0, false, false)); var r = Stage.l.random;
            // a school of fish on the camera's way, to its left
            var kind = net.minecraft.world.entity.EntityType.TROPICAL_FISH; for (int i = 0; i < 46; i++) { boolean cod = i % 3 == 0; Mob f = cod ? net.minecraft.world.entity.EntityType.COD.create(Stage.l) : kind.create(Stage.l); if (f instanceof net.minecraft.world.entity.animal.TropicalFish q) { var tag = new net.minecraft.nbt.CompoundTag(); tag.putInt("Variant", net.minecraft.world.entity.animal.TropicalFish.COMMON_VARIANTS.get(i % 5).getPackedId()); q.readAdditionalSaveData(tag); } f.setPersistenceRequired(); school.add(f); spots.add(new Vec3(r.nextGaussian() * 2.6, r.nextGaussian() * 1.5, r.nextGaussian() * 4.5)); swim(f, i, -runup); Stage.l.addFreshEntity(f); }
        }
        private final List<Mob> school = new ArrayList<>(); private final List<Vec3> spots = new ArrayList<>();
        /** Just ahead of the camera, slowly crossing to its left. */
        private void swim(Mob f, int i, double t) { Vec3 q = spots.get(i), w = place(0).add(Stage.ahead(79 + 3.4 * t + q.z + Math.sin(t * 1.3 + i) * .3, -17 - 1.1 * t + q.x)); f.setPos(w.x, 55.5 + q.y + Math.sin(t * 1.7 + i * 2) * .25, w.z); float y = (float) -Math.toDegrees(line()) - 18 + (float) Math.sin(t * 2 + i) * 8; f.setYRot(y); f.setYBodyRot(y); f.setYHeadRot(y); f.setDeltaMovement(Vec3.ZERO); }
        private double now; @Override void tick(MinecraftServer s, double t) { super.tick(s, t); now = t; }
        @Override void tock(MinecraftServer s) {
            var v = Stage.ship; for (int i = 0; i < school.size(); i++) swim(school.get(i), i, now);
            // air dragged under along her sides and at the stern
            var r = Stage.l.random; for (int i = 0; i < 26; i++) { double z = -19 + r.nextDouble() * 38, w = 5.4 * Math.sqrt(Math.max(.05, 1 - Math.pow(Math.max(0, z) / 20, 2))); int side = r.nextBoolean() ? 1 : -1; Vec3 p = v.at.add(Stage.ahead(z, side * w)); Stage.l.sendParticles(Stage.me, net.minecraft.core.particles.ParticleTypes.BUBBLE, true, p.x, 60.2 + r.nextDouble() * 2, p.z, 2, .3, .4, .3, .02); }
            for (int i = 0; i < 10; i++) { Vec3 p = v.at.add(Stage.ahead(-20 - r.nextDouble() * 6, r.nextGaussian() * 1.6)); Stage.l.sendParticles(Stage.me, net.minecraft.core.particles.ParticleTypes.BUBBLE, true, p.x, 59.5 + r.nextDouble() * 3, p.z, 3, .4, .5, .4, .03); }
        }
    }

    /** No film but a question: does a player who dives beside the ship see the right water with a shader pack? Nothing of the recorder's camera, light or water is used. */
    private static final class Dive extends Shot {
        Dive() { super("dive", 10); } @Override long daytime() { return Long.getLong("endlessocean.filmtime", 11300); } @Override double speed(double t) { return 0; } @Override boolean own() { return true; } @Override double shallow() { return 45; }
        @Override void set() { com.raftime.endlessocean.ship.ShipControl.leave(Stage.me); Stage.me.setGameMode(net.minecraft.world.level.GameType.CREATIVE); Stage.me.getAbilities().flying = true; Stage.me.onUpdateAbilities(); Vec3 p = Stage.start.add(Stage.ahead(26, -14)); Stage.me.teleportTo(Stage.l, p.x, 52.5, p.z, 160, -8); }
        @Override double[] camera(Reel.Hull h, double t) { var c = Minecraft.getInstance().player; return new double[]{c.getX(), c.getEyeY(), c.getZ(), c.getYRot(), c.getXRot(), 70, 0}; }
        @Override void frame(Minecraft mc, Reel.Hull h, double t, float pt) {}
    }
    /**
     * Just above the water ahead of her, looking up at the tip of the bowsprit while she comes on and grows. Where the tip and the horizon lie in the picture
     * is laid down, view angle and tilt follow from it, so that she looms more and more and neither the tip nor the water is ever lost. The low sun stands behind the sails.
     */
    private static final class Bow extends Shot {
        Bow() { super("clip6", 8); } @Override long daytime() { return Long.getLong("endlessocean.filmtime", 10800); } @Override double waves() { return .7; } @Override double course() { return Integer.getInteger("endlessocean.filmcourse", 60); } @Override double speed(double t) { return 6; }
        // how far ahead of the tip the eye is; where the tip and, below the middle, the horizon lie: 0 the middle, 1 the edge; by how many degrees it stands to starboard
        private final Path3 p = new Path3(new double[]{0, 9.6, .46, .50, 18}, new double[]{2.5, 7.6, .52, .60, 20}, new double[]{5.5, 3.6, .70, .86, 28}, new double[]{8, 1.5, .80, .98, 40});
        @Override double swell() { return 1.9; }
        private BlockPos tip; private BlockPos tip() { if (tip == null) { for (BlockPos q : Stage.plan.places()) if (tip == null || q.getZ() > tip.getZ() || q.getZ() == tip.getZ() && q.getY() > tip.getY()) tip = q; Stage.say("the tip of the bow is at " + tip); } return tip; }
        /** The sea at a place, softened over a good second, and never less than a hand above it. */
        private static double ride(Vec3 e, float pt) { var o = com.raftime.endlessocean.ocean.Ocean.client(); var l = Minecraft.getInstance().level; double s = 0, now = o.surface(l, e.x, e.z, pt); int n = 0; for (int i = -12; i <= 12; i += 2) { s += o.surface(l, e.x, e.z, pt + i); n++; } return Math.max(s / n + .5, now + .33); }
        private static double angle(double a, double b, double e) { double lo = .05, hi = 3; for (int i = 0; i < 40; i++) { double m = (lo + hi) / 2; if (Math.atan(a * m) + Math.atan(b * m) < e) lo = m; else hi = m; } return lo; }
        @Override double[] survey(Reel.Hull h) { return h == null ? null : look(place(0).add(Stage.ahead(70, 30)).add(0, 45, 0), place(0), 110, 0, 0); }
        @Override double[] camera(Reel.Hull h, double t) {
            double[] k = p.at(Math.max(t, 0)); BlockPos b = tip(); Vec3 q = place(t).add(Stage.ahead(b.getZ() + .5, 0)); double side = Math.toRadians(k[3]), high = 59.95 + b.getY() + .5;
            Vec3 eye = q.add(Stage.ahead(Math.cos(side) * k[0], Math.sin(side) * k[0])); eye = new Vec3(eye.x, ride(eye, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)), eye.z);
            // the angle of view at which tip and horizon fall on their lines, and the tilt that belongs to it
            double up = Math.atan2(high - eye.y, k[0]), m = angle(k[1], k[2], up), tilt = Math.atan(k[2] * m); Vec3 to = q.add(Stage.ahead(-7, 0)).subtract(eye), d = new Vec3(to.x, 0, to.z).normalize();
            return look(eye, eye.add(d.x * Math.cos(tilt) * 50, Math.sin(tilt) * 50, d.z * Math.cos(tilt) * 50), Math.toDegrees(2 * Math.atan(m)), t, .8);
        }
        /** The captain has left the wheel and looks out from the bow. */
        @Override void set() {
            // a soft light at the bow, whose wood would be black against the sun
            int lamp = Integer.getInteger("endlessocean.filmlamp", 0), lit = 0; if (lamp > 0) for (int z = 16; z <= 27; z += 3) for (int y = 3; y <= 9; y += 3) for (int x = -9; x <= 9; x += 3) { BlockPos q = Stage.on(x, y, z); if (Stage.l.getBlockState(q).isAir()) { Stage.l.setBlock(q, net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, lamp), 2 | 16); lit++; } } if (lamp > 0) Stage.say("lights at the bow: " + lit);
            java.util.Map<BlockPos, Integer> top = new java.util.HashMap<>(); for (BlockPos q : Stage.plan.places()) if (q.getZ() > 6 && Math.abs(q.getX()) < 2) top.merge(new BlockPos(q.getX(), 0, q.getZ()), q.getY(), Math::max); var l = Stage.l;
            for (int z = 23; z > 6; z--) for (int x : new int[]{0, 1, -1}) {
                Integer a = top.get(new BlockPos(x, 0, z)); if (a == null || a > 16) continue; BlockPos f = Stage.on(x, a, z); if (!l.getBlockState(f).isCollisionShapeFullBlock(l, f) || !l.getBlockState(f.above()).isAir() || !l.getBlockState(f.above(2)).isAir()) continue;
                com.raftime.endlessocean.ship.ShipControl.leave(Stage.me); com.raftime.endlessocean.ship.ShipSpots.put(Stage.me, Stage.ship.sub(l), new Vec3(f.getX() + .5, f.getY() + 1, f.getZ() + .5)); Stage.say("the captain looks out at " + x + " " + z + ", height " + (a + 1) + " on " + l.getBlockState(f)); return;
            }
            Stage.say("no place at the bow");
        }
        /** White water that she pushes aside at the stem and that slides back along both bows. */
        @Override void tock(MinecraftServer s) {
            if (without("spray") || Stage.ship == null || !Reel.running()) return; var r = Stage.l.random; for (int i = 0; i < 16; i++) { double w = r.nextBoolean() ? 1 : -1, z = r.nextDouble() * r.nextDouble() * 9; Vec3 q = place(now).add(Stage.ahead(20.6 - z, w * (.5 + 5.2 * Math.sqrt(z / 9)))); double y = com.raftime.endlessocean.ocean.Ocean.of(Stage.l).surface(Stage.l, q.x, q.z, 0), v = .05 + r.nextDouble() * .05;
                Vec3 out = Stage.ahead(.03, w * v); Stage.l.sendParticles(Stage.me, net.minecraft.core.particles.ParticleTypes.CLOUD, true, q.x, y + .02 + r.nextDouble() * .12, q.z, 0, out.x, .015, out.z, 1); }
        }
        private double now; @Override void tick(MinecraftServer s, double t) { super.tick(s, t); now = t; }
        @Override void frame(Minecraft mc, Reel.Hull h, double t, float pt) { gaze(mc, t); mc.options.particles().set(net.minecraft.client.ParticleStatus.MINIMAL); }
    }

    private static final class Sails extends Along {
        // from astern of the main sail, a little below, into the evening sun: her course is west
        Sails() { super("clip2", 6, new double[]{0, 3.8, 8.6, -12, -2.2, 14.6, 0, 55}, new double[]{3, .9, 8.65, -12, -4.6, 14.7, 0, 55}, new double[]{6, -2.2, 8.7, -12, -7, 14.8, 0, 55}); }
        @Override double course() { return -80; }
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
        private void fly(double t) { double[] d = way.at(t); Vec3 w = place(t).add(Stage.ahead(d[2], d[0])); beast.setPos(w.x, 62.9 + d[1], w.z); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); beast.setXRot(0); call(beast, "setHovering", false); call(beast, "setFlying", true); }
        private double now; @Override void tick(MinecraftServer s, double t) { super.tick(s, t); now = t; } @Override void tock(MinecraftServer s) { work(k++); if (beast != null) fly(now); }
        /** The picture's own dragon is put exactly where this frame wants it, not where the last packet left it. */
        @Override void frame(Minecraft mc, Reel.Hull h, double t, float pt) {
            gaze(mc, t); if (beast == null || h == null || !(mc.level.getEntity(beast.getId()) instanceof Mob m)) return; Vec3 p = at(h, t), q = at(h, t + .05).subtract(p); m.setPos(p); m.xo = m.xOld = p.x; m.yo = m.yOld = p.y; m.zo = m.zOld = p.z; float y = (float) -Math.toDegrees(h.yaw()); m.setYRot(y); m.yRotO = m.yBodyRot = m.yBodyRotO = m.yHeadRot = m.yHeadRotO = y;
            if (t > CUT + .25 && !roared) { roared = true; try { call(m, "setAnimation", m.getClass().getField("ANIMATION_ROAR").get(null)); call(m, "setAnimationTick", 0); } catch (ReflectiveOperationException e) { Stage.say("FAIL roar: " + e); } Stage.say("roar"); }
        }
        private Vec3 at(Reel.Hull h, double t) { double[] d = way.at(t); return h.level(d[0], d[1], d[2], h.yaw()); }
        @Override double[] camera(Reel.Hull h, double t) {
            if (t < CUT - 1e-6) return super.camera(h, t); heading(h); double[] d = way.at(13.4); Vec3 eye = h.level(d[0] + 1.2, d[1] + 1.5, d[2], h.yaw()), head = at(h, t).add(0, 5, 0), to = head.subtract(eye); // it looks into the coming face, then up along the belly
            double z = to.horizontalDistance(); Vec3 look = z > 6 && h.level(0, 0, 0, h.yaw()).z < eye.z ? head : eye.add(0, 10, -4); return look(eye, look, 58, t, 1);
        }
    }
}
