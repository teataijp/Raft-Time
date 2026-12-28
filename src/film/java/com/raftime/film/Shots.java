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
        return switch (n) { case "proof" -> new Proof(); case "clip1" -> new Surface(); case "dive" -> new Dive(); case "clip2" -> new Sails(); case "clip3" -> new Captain(); case "clip4" -> new Work(); case "clip5" -> new Ascent(); case "clip7" -> new Away(); default -> throw new IllegalArgumentException(n); };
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
        Dive() { super("dive", 10); } @Override long daytime() { return 11300; } @Override double speed(double t) { return 0; } @Override boolean own() { return true; } @Override double shallow() { return 45; }
        @Override void set() { com.raftime.endlessocean.ship.ShipControl.leave(Stage.me); Stage.me.setGameMode(net.minecraft.world.level.GameType.CREATIVE); Stage.me.getAbilities().flying = true; Stage.me.onUpdateAbilities(); Vec3 p = Stage.start.add(Stage.ahead(26, -14)); Stage.me.teleportTo(Stage.l, p.x, 52.5, p.z, 160, -8); }
        @Override double[] camera(Reel.Hull h, double t) { var c = Minecraft.getInstance().player; return new double[]{c.getX(), c.getEyeY(), c.getZ(), c.getYRot(), c.getXRot(), 70, 0}; }
        @Override void frame(Minecraft mc, Reel.Hull h, double t, float pt) {}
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

    /** One hand's place in the film: where it stands and what it looks at, in the ship's own plan (x to port, y up from the keel, z ahead), and its movements in turn, each with its length in ticks. */
    private record Station(String who, BlockPos stand, BlockPos at, Object... moves) {}
    private static BlockPos p(int x, int y, int z) { return new BlockPos(x, y, z); }
    // the camera passes along the port side, so nearly everybody faces it or stands in profile
    private static final Station[] WATCH = {
        new Station("rusk_calder", p(3, 7, -5), p(4, 6, 1), "mend", 96),
        new Station("mab_thistledown", p(4, 7, -3), p(9, 8, -6), "fire", 34, "", 16, "signal", 24, "", 14),
        new Station("dorrit_vane", p(-3, 7, -3), p(-1, 7, -3), "mend", 96),
        new Station("nella_coil", p(1, 7, 1), p(1, 8, -6), "haul", 88),
        new Station("tobin_reyl", p(1, 7, 3), p(1, 8, -6), "haul", 88),
        new Station("lucerne_hale", p(4, 7, 3), p(9, 9, 4), "signal", 24, "", 26),
        new Station("brin_tallow", p(-4, 7, 1), p(0, 7, 2), "mend", 96),
        new Station("finch_arbor", p(4, 7, 7), p(9, 9, 8), "signal", 24, "", 34),
        new Station("sorrel_knox", p(3, 8, 15), p(9, 9, 19), "lookout", 160)};
    private static String[] names() { return Arrays.stream(WATCH).map(Station::who).toArray(String[]::new); }
    private static Station of(Mob m) { if (m instanceof com.raftime.endlessocean.echo.Performer q) for (Station s : WATCH) if (s.who.equals(q.who())) return s; return null; }
    private static void put() { for (Mob m : Crews.hands(Stage.ship.id)) { Station s = of(m); if (s != null) com.raftime.endlessocean.ship.Crew.transfer(Stage.l, m, Stage.ship, Stage.on(s.stand)); } }
    /** Every tick: the orders are the crew's own, the movements the Echoes' own; which hand does what, and for how long, is the film's choice. */
    private static void work(int tick) {
        for (Mob m : Crews.hands(Stage.ship.id)) {
            Station s = of(m); if (s == null) continue; Stage.order(m, "GUN", Stage.on(s.at), Stage.on(s.stand)); int all = 0; for (int i = 1; i < s.moves.length; i += 2) all += (int) s.moves[i]; int t = (tick + (s.moves[0].equals("haul") ? 0 : Math.abs(s.who.hashCode() % 23))) % all; /* all who haul pull together */
            for (int i = 0; i < s.moves.length; i += 2) { if (t == 0 && !s.moves[i].equals("")) ((com.raftime.endlessocean.skill.Caster) m).act((String) s.moves[i], (int) s.moves[i + 1] + (s.moves.length == 2 ? 20 : 0)); /* called anew before it ends */ t -= (int) s.moves[i + 1]; if (t < 0) break; }
        }
    }
    private static final class Work extends Along {
        Work() { super("clip4", 8, new double[]{0, -8.4, 8.15, -6.2, -1.6, 3.75, -3.8, 50}, new double[]{2.4, -8.2, 8.05, -2, -1.6, 3.75, -.3, 50}, new double[]{4, -7.9, 7.95, 1, -2.2, 4.05, 2.2, 50}, new double[]{5, -7.6, 7.85, 2.5, -2.8, 4.25, 3.3, 50}, new double[]{6.2, -7.6, 7.85, 4, -2.8, 4.25, 4.4, 50}, new double[]{8, -7.9, 7.95, 7.6, -1.8, 4.15, 8, 50}); }
        // the low sun stands to the left of the camera, which looks to starboard, and a little behind it, so that it lights the faces; the cap of the port rail is taken off for this shot
        @Override double course() { return -95; } @Override void set() { for (int z = -8; z <= 9; z++) { BlockPos q = Stage.on(5, 8, z); if (Stage.l.getBlockState(q).getBlock() instanceof net.minecraft.world.level.block.SlabBlock) Stage.l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16); } }
        @Override void frame(Minecraft mc, Reel.Hull h, double t, float pt) { super.frame(mc, h, t, pt); mc.options.particles().set(net.minecraft.client.ParticleStatus.MINIMAL); }
        private int k; @Override String[] cast() { return names(); } @Override void places() { put(); } @Override double rides() { return .7; } @Override void tock(MinecraftServer s) { work(k++); }
    }

    /** Out and up behind the working ship; a dragon overtakes above her; then its head from the front, and its body over the camera. */
    private static final class Ascent extends Along {
        private static final double CUT = 11;
Ascent() { super("clip5", 15, new double[]{0, 14, 15, -27, 0, 6, 1, 60}, new double[]{2.5, 14.6, 15.6, -28.6, 0, 6, 1, 60}, new double[]{5, 16, 18.5, -33, 0, 6, 2, 60}, new double[]{6, 16.5, 31, -41, 0, 7, 2, 60}, new double[]{7, 16.5, 45, -50, 0, 9, 3, 60}, new double[]{8, 16, 54, -57, -.5, 12.5, 4, 60}, new double[]{9.5, 16, 58, -62, -1, 17, 5, 60}, new double[]{11, 17, 59.5, -65, -1, 18, 6, 60}); }
        /** The dragon's way in the ship's frame: starboard, up, ahead. */
        private final Path3 way = new Path3(new double[]{0, -30, 100, -230}, new double[]{5, -22, 86, -150}, new double[]{7, -13, 70, -83}, new double[]{8, -8, 50, -44}, new double[]{9, -4, 35, -13}, new double[]{10, -2, 32, 5}, new double[]{11, 0, 33, 20}), after = new Path3(new double[]{11, 0, 52, 20}, new double[]{13, 0, 52, 46}, new double[]{15, 0, 52, 74});
        private double[] flight(double t) { return t < CUT - 1e-6 ? way.at(t) : after.at(t); }
        /** After the cut the camera flies along with him. From his head: to starboard, up, ahead; and, from thirteen seconds on, from the middle of his body, under which it ends. */
        private final Path3 face = new Path3(new double[]{11, 5, -1.7, 9.2}, new double[]{12, 4.2, -2.1, 8.4}, new double[]{12.7, 3, -2.8, 7}, new double[]{13.2, 1.2, -4, 2}, new double[]{15, 0, -4, -4}), under = new Path3(new double[]{12.6, 1, -1, 9}, new double[]{13.4, .5, 1.2, 4}, new double[]{14, .3, 2.7, .8}, new double[]{14.4, 0, 3.7, 0}, new double[]{15, 0, 4.6, -.4});
        private net.minecraft.world.entity.Mob beast; private int k; private boolean roared; private double yaw = Double.NaN;
        @Override String[] cast() { return names(); } @Override void places() { put(); } @Override boolean cuts(int f) { return f == Math.round(CUT * Reel.FPS); }
        private static Object call(Object o, String n, Object... a) { try { for (var m : o.getClass().getMethods()) if (m.getName().equals(n) && m.getParameterCount() == a.length) return m.invoke(o, a); } catch (ReflectiveOperationException e) { Stage.say("FAIL dragon " + n + ": " + e.getCause()); } Stage.say("FAIL no " + n); return null; }
        @Override void set() {
            var e = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(net.minecraft.resources.ResourceLocation.parse("iceandfire:fire_dragon")).map(t -> t.create(Stage.l)).orElse(null); if (!(e instanceof Mob m)) { Stage.say("FAIL no dragon here"); return; }
            beast = m; call(m, "setGender", true); call(m, "setAgeInDays", 125); call(m, "setAgeInTicks", 125 * 24000); call(m, "setVariant", "red"); m.setNoAi(true); m.setNoGravity(true); m.setInvulnerable(true); m.setPersistenceRequired(); fly(-runup); Stage.say("dragon comes: " + Stage.l.addFreshEntity(m) + ", stage " + call(m, "getDragonStage") + ", box " + m.getBoundingBox());
        }
        private void fly(double t) { double[] d = flight(t); Vec3 w = place(t).add(Stage.ahead(d[2], d[0])); beast.setPos(w.x, 62.9 + d[1], w.z); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); beast.setXRot(0); call(beast, "setHovering", false); call(beast, "setFlying", true); }
        private double now; @Override void tick(MinecraftServer s, double t) { super.tick(s, t); now = t; } @Override void tock(MinecraftServer s) { work(k++); if (beast != null) fly(now); }
        /** The picture's own dragon is put exactly where this frame wants it, not where the last packet left it. */
        @Override void frame(Minecraft mc, Reel.Hull h, double t, float pt) {
            gaze(mc, t); if (beast == null || h == null || !(mc.level.getEntity(beast.getId()) instanceof Mob m)) return; Vec3 p = at(h, t), q = at(h, t + .05).subtract(p); m.setPos(p); m.xo = m.xOld = p.x; m.yo = m.yOld = p.y; m.zo = m.zOld = p.z; float y = (float) -Math.toDegrees(h.yaw()); m.setYRot(y); m.yRotO = m.yBodyRot = m.yBodyRotO = m.yHeadRot = m.yHeadRotO = y;
            if (t > CUT + .15 && !roared) { roared = true; try { call(m, "setAnimation", m.getClass().getField("ANIMATION_ROAR").get(null)); call(m, "setAnimationTick", 0); } catch (ReflectiveOperationException e) { Stage.say("FAIL roar: " + e); } Stage.say("roar"); }
            // the jaw opens for the roar and shuts again as he passes over
            float o = t < CUT ? 0 : (float) Math.max(0, Math.min(1, Math.min((t - CUT - .3) / .45, (CUT + 2.2 - t) / .5))); o = o * o * (3 - 2 * o); Jaw.open = o * Float.parseFloat(System.getProperty("endlessocean.filmjaw", "-0.75")); if (o > 0) Jaw.tell();
        }
        private Vec3 at(Reel.Hull h, double t) { double[] d = flight(t); return h.level(d[0], d[1], d[2], h.yaw()); }
        @Override double[] camera(Reel.Hull h, double t) {
            if (t < CUT - 1e-6) return super.camera(h, t); heading(h); Vec3 body = at(h, t), head = body.add(h.level(0, 0, 0, h.yaw()).subtract(h.level(0, 0, -18.4, h.yaw()))).add(0, 8.8, 0);
            soft = head.subtract(body); // where the model has its head; the entity's own answer jumps by nine blocks while it roars
            double u = Math.max(0, Math.min(1, (t - 12.75) / .85)); u = u * u * (3 - 2 * u); double[] f = face.at(t), g = under.at(Math.max(t, 12.6)); Vec3 eye = off(h, head, f).lerp(off(h, body, g), u), look = off(h, head, new double[]{0, -.6, 1}).lerp(off(h, body, new double[]{0, 16, 3}), u); return look(eye, look, 55, t, 1);
        }
        private Vec3 soft; private static Vec3 off(Reel.Hull h, Vec3 from, double[] d) { return from.add(h.level(d[0], d[1], d[2], h.yaw()).subtract(h.level(0, 0, 0, h.yaw()))); }
    }

    /**
     * What follows clip 5: under his belly, where that one ends, he flies on, the camera falls back until he is whole; the ship comes in beneath him, and both curve
     * away to starboard into the low sun, while the camera comes to rest. Places are blocks from where the ship lies at the cut: x to the east, z to the south.
     */
    private static final class Away extends Shot {
        Away() { super("clip7", 20); }
        private static double ease(double u) { u = Math.max(0, Math.min(1, u)); return u * u * (3 - 2 * u); }
        /** Her heading at a time: straight on, then a wide turn into the west. */
        @Override double heading(double t) { return Math.toRadians(-92 * ease((t - 3) / 13)); }
        /** The breeze freshens, she runs on. */
        @Override double speed(double t) { return 9 + 3.5 * ease((t - 7) / 6); } @Override double bump() { return .01; }
        private static final double STEP = 1 / 240.; private double[][] line;
        @Override Vec3 place(double t) {
            if (line == null) { int n = (int) (22 / STEP); double[][] l = new double[n][2]; for (int i = 1; i < n; i++) { double u = (i - .5) * STEP, a = heading(u), v = speed(u) * STEP; l[i][0] = l[i - 1][0] + v * Math.sin(a); l[i][1] = l[i - 1][1] + v * Math.cos(a); } line = l; }
            Vec3 o = Stage.start.add(0, 0, 9 * runup); if (t <= 0) return o.add(0, 0, 9 * t); double k = Math.min(line.length - 2, t / STEP); int i = (int) k; double f = k - i; return o.add(line[i][0] + (line[i + 1][0] - line[i][0]) * f, 0, line[i][1] + (line[i + 1][1] - line[i][1]) * f);
        }
        /** The dragon's own flight: his speed, his height, and a wide turn into the west. */
        private final Path3 wing = new Path3(new double[]{0, 22.7, 52}, new double[]{1, 22.2, 52.2}, new double[]{2, 20.4, 52.8}, new double[]{3, 18.5, 53.8}, new double[]{6, 17.5, 57}, new double[]{10, 17, 60.3}, new double[]{14, 16.2, 62.8}, new double[]{20, 15.5, 66}); private double[][] air;
        private final Path3 back = new Path3(new double[]{0, 0.00, 56.60, 73.60, -73.40, 0.00, 55.00}, new double[]{0.5, 0.02, 56.60, 85.00, -73.20, -0.13, 54.85}, new double[]{1, 0.00, 56.50, 95.80, -72.00, -0.22, 54.75}, new double[]{1.5, -0.08, 56.40, 105.60, -66.00, -0.22, 54.74}, new double[]{2.2, 0.00, 55.60, 115.50, -53.00, 0.00, 55.00}, new double[]{3.2, 1.00, 53.40, 117.60, -32.00, 1.00, 56.00}, new double[]{4.5, 3.00, 50.60, 106.50, -12.00, 4.00, 58.00}, new double[]{6, 7.00, 49.60, 84.00, 2.00, 10.00, 61.00}, new double[]{8, 14.00, 50.00, 50.00, 16.00, 20.00, 65.00}, new double[]{10, 23.00, 52.40, 24.00, 19.60, 30.00, 66.50}, new double[]{12, 33.00, 55.00, 6.00, 17.50, 39.50, 66.00}, new double[]{15, 48.00, 57.60, -10.00, 12.50, 51.00, 63.00}, new double[]{18, 57.00, 58.80, -18.00, 9.50, 58.50, 60.00}, new double[]{20, 59.00, 59.10, -19.60, 9.00, 60.50, 59.00});
        private Vec3 at(double t) {
            if (air == null) { int n = (int) (22 / STEP); double[][] l = new double[n][2]; l[0][1] = 74; for (int i = 1; i < n; i++) { double u = (i - .5) * STEP, a = Math.toRadians(-94 * ease((u - 3) / 13)), v = wing.at(u)[0] * STEP; l[i][0] = l[i - 1][0] + v * Math.sin(a); l[i][1] = l[i - 1][1] + v * Math.cos(a); } air = l; }
            Vec3 o = place(0); double y = 62.9 + wing.at(Math.max(t, 0))[1]; if (t <= 0) return new Vec3(o.x, y, o.z + 74 + 22.7 * t); double k = Math.min(air.length - 2, t / STEP); int i = (int) k; double f = k - i; return new Vec3(o.x + air[i][0] + (air[i + 1][0] - air[i][0]) * f, y, o.z + air[i][1] + (air[i + 1][1] - air[i][1]) * f);
        }
        private float facing(double t) { Vec3 v = at(t + .1).subtract(at(t - .1)); return (float) -Math.toDegrees(Math.atan2(v.x, v.z)); }
        private Mob beast; private int k; private double now;
        @Override String[] cast() { return names(); } @Override void places() { put(); }
        private static Object call(Object o, String n, Object... a) { try { for (var m : o.getClass().getMethods()) if (m.getName().equals(n) && m.getParameterCount() == a.length) return m.invoke(o, a); } catch (ReflectiveOperationException e) { Stage.say("FAIL dragon " + n + ": " + e.getCause()); } Stage.say("FAIL no " + n); return null; }
        /** A ruin with lamps lies on the sea bed just where the picture comes to rest, and shines through the water. */
        private static void clear() {
            Vec3 o = Stage.start; int n = 0; Map<String, Integer> what = new TreeMap<>(); var water = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(); for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(o.x - 62, 34, o.z + 58), BlockPos.containing(o.x - 2, 62, o.z + 118))) {
                var b = Stage.l.getBlockState(q); if (b.is(net.minecraft.tags.BlockTags.SAND) || b.is(net.minecraft.tags.BlockTags.DIRT) || b.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || b.is(net.minecraft.world.level.block.Blocks.GRAVEL) || b.is(net.minecraft.world.level.block.Blocks.CLAY) || b.is(net.minecraft.world.level.block.Blocks.WATER) || b.is(net.minecraft.world.level.block.Blocks.SEAGRASS) || b.is(net.minecraft.world.level.block.Blocks.TALL_SEAGRASS) || b.is(net.minecraft.world.level.block.Blocks.KELP) || b.is(net.minecraft.world.level.block.Blocks.KELP_PLANT) || b.is(net.minecraft.world.level.block.Blocks.SANDSTONE)) continue;
                what.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath(), 1, Integer::sum); Stage.l.setBlock(q.immutable(), water, 2 | 16 | 32); n++; }
            Stage.say("taken off the sea bed: " + n + " " + what);
        }
        @Override void set() {
            clear();
            var e = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(net.minecraft.resources.ResourceLocation.parse("iceandfire:fire_dragon")).map(t -> t.create(Stage.l)).orElse(null); if (!(e instanceof Mob m)) { Stage.say("FAIL no dragon here"); return; }
            beast = m; call(m, "setGender", true); call(m, "setAgeInDays", 125); call(m, "setAgeInTicks", 125 * 24000); call(m, "setVariant", "red"); m.setNoAi(true); m.setNoGravity(true); m.setInvulnerable(true); m.setPersistenceRequired(); fly(-runup); Stage.say("dragon comes: " + Stage.l.addFreshEntity(m));
        }
        private void fly(double t) { Vec3 w = at(t); beast.setPos(w); float y = facing(t); beast.setYRot(y); beast.setYBodyRot(y); beast.setYHeadRot(y); beast.setXRot(0); call(beast, "setHovering", false); call(beast, "setFlying", true); }
        @Override void tick(MinecraftServer s, double t) { Stage.course = heading(t); super.tick(s, t); now = t; } @Override void tock(MinecraftServer s) { work(Reel.running() ? (int) Math.round((now + 100) * 20) : k++); if (beast != null) fly(now); }
        @Override void frame(Minecraft mc, Reel.Hull h, double t, float pt) {
            gaze(mc, t); if (beast == null || !(mc.level.getEntity(beast.getId()) instanceof Mob m)) return; Vec3 p = at(t); m.setPos(p); m.xo = m.xOld = p.x; m.yo = m.yOld = p.y; m.zo = m.zOld = p.z; float y = facing(t); m.setYRot(y); m.yRotO = m.yBodyRot = m.yBodyRotO = m.yHeadRot = m.yHeadRotO = y; Jaw.open = 0;
        }
        @Override double[] survey(Reel.Hull h) { Vec3 o = place(0); return look(o.add(20, 60, -20), o.add(-60, 0, 60), 110, 0, 0); }
        @Override double[] camera(Reel.Hull h, double t) {
            double[] b = back.at(Math.max(t, 0)); if (t < 0) { b = b.clone(); b[2] += 22.8 * t; } Vec3 eye = place(0).add(b[0], 0, b[2]); eye = new Vec3(eye.x, 62.9 + b[1], eye.z); double p = Math.toRadians(b[3]), y = Math.toRadians(b[4]);
            return look(eye, eye.add(-Math.sin(y) * Math.cos(p) * 50, -Math.sin(p) * 50, Math.cos(y) * Math.cos(p) * 50), b[5], t + 15, 1 - .5 * ease((t - 12) / 7)); // the hand goes on where clip 5 left it
        }
    }
}
