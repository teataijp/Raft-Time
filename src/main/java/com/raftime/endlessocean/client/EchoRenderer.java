package com.raftime.endlessocean.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.raftime.endlessocean.echo.Performer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import org.joml.*;

import java.lang.Math;

/** Draws our Echoes: one figure for each, bent by {@link EchoPoses}, with hair and cloth that follow and pieces that shine. */
public final class EchoRenderer extends EntityRenderer<Entity> {
    EchoRenderer(EntityRendererProvider.Context c) { super(c); shadowRadius = 0.45f; }
    /** Nanoseconds spent here since the last look, and figures drawn, for the tests. */
    static long spent; static int drawn;
    public static String cost() { String s = String.format(java.util.Locale.ROOT, "%d figures drawn, %.3f ms each", drawn, drawn == 0 ? 0 : spent / 1e6 / drawn); spent = 0; drawn = 0; return s; }
    private static final int MOST = 64; private final Matrix4f[] at = new Matrix4f[MOST]; private final float[] add = new float[EchoPoses.N]; { for (int i = 0; i < MOST; i++) at[i] = new Matrix4f(); }
    private final Matrix4f whole = new Matrix4f(); private final Matrix3f turn = new Matrix3f(); private final Vector3f n = new Vector3f(), ahead = new Vector3f(), high = new Vector3f(); private final Quaternionf aim = new Quaternionf(), still = new Quaternionf(), stand = new Quaternionf();

    /** Who stands on stilts throws a wider shadow. */
    @Override protected float getShadowRadius(Entity e) { return e instanceof Performer p && p.who().equals("pim_nettle") ? 1 : super.getShadowRadius(e); }

    private static EchoModel model(Performer p) { var r = net.minecraft.client.Minecraft.getInstance().getResourceManager(); EchoModel m = EchoModel.of(r, p.who()); return m != null ? m : EchoModel.of(r, "lucerne_hale"); }
    @Override public ResourceLocation getTextureLocation(Entity e) { EchoModel m = e instanceof Performer p ? model(p) : null; return m == null ? net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getLocation() : m.skin; }

    /** The one that draws the people of the settlements, who are villagers to the game. */
    static EchoRenderer people;
    @Override public void render(Entity e, float yaw, float part, PoseStack ps, MultiBufferSource to, int light) { draw(e, e instanceof Performer p ? p : null, yaw, part, ps, to, light); }
    void draw(Entity e, Performer p, float yaw, float part, PoseStack ps, MultiBufferSource to, int light) {
        if (e instanceof LivingEntity l && p != null && !e.isInvisible() && model(p) instanceof EchoModel m && m.bones.length <= MOST) {
            long t0 = System.nanoTime(); ps.pushPose(); if (l.hasPose(Pose.SLEEPING)) { var d = l.getBedOrientation(); if (d != null) { float h = l.getEyeHeight(Pose.STANDING) - 0.1f; ps.translate(-d.getStepX() * h, 0, -d.getStepZ() * h); } ps.mulPose(Axis.YP.rotationDegrees(d == null ? l.yBodyRot : switch (d) { case SOUTH -> 90; case NORTH -> 270; case EAST -> 180; default -> 0; })); ps.mulPose(Axis.ZP.rotationDegrees(90)); ps.mulPose(Axis.YP.rotationDegrees(90)); }
            else ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(part, l.yBodyRotO, l.yBodyRot)));
            if (l.deathTime > 0) ps.mulPose(Axis.ZP.rotationDegrees(90 * Math.min(1, Mth.sqrt(Math.max(0, (l.deathTime + part - 1) / 20 * 1.6f)))));
            pose(m, l, p, part); PoseStack.Pose base = ps.last();
            // in the world the eye is where the stack begins, so faces turned away can be left out before they are made; in a window it is somewhere else
            Matrix4f o = base.pose(); double far = entityRenderDispatcher.camera == null ? -9 : entityRenderDispatcher.camera.getPosition().distanceTo(new net.minecraft.world.phys.Vec3(Mth.lerp(part, e.xo, e.getX()), Mth.lerp(part, e.yo, e.getY()), Mth.lerp(part, e.zo, e.getZ()))); seen = Math.abs(Math.sqrt(o.m30() * o.m30() + o.m31() * o.m31() + o.m32() * o.m32()) - far) < 0.6 && !IrisBridge.shadow(); int over = LivingEntityRenderer.getOverlayCoords(l, 0); boolean acting = p.moveTime(part) < p.moveTicks() && !p.move().equals("hurt") && !EchoPoses.work(p.move());
            VertexConsumer c = to.getBuffer(RenderType.entityCutout(m.skin)); boolean lies = p.civil() && l.isSleeping(); for (int i = 0; i < m.bones.length; i++) if ((m.bones[i].kind() != EchoModel.Kind.FLOATING || acting) && !(lies && put(m.bones[i]))) draw(m.bones[i], at[i], base, c, light, over, false);
            VertexConsumer g = to.getBuffer(RenderType.entityTranslucentEmissive(m.glow)); for (int i = 0; i < m.bones.length; i++) if (m.bones[i].shines() && !(lies && put(m.bones[i])) && (m.bones[i].kind() != EchoModel.Kind.FLOATING || acting)) draw(m.bones[i], at[i], base, g, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, true);
            if (p.work().equals("haul") && p.working(part) > 0.5f) rope(m, l, part, base, to, light);
            ps.popPose(); spent += System.nanoTime() - t0; drawn++;
        }
        super.render(e, yaw, part, ps, to, light);
    }

    // ---------------------------------------------------------------- the rope they haul on

    private static final ResourceLocation ROPE = ResourceLocation.fromNamespaceAndPath(com.raftime.endlessocean.EndlessOcean.ID, "textures/entity/rope.png");
    private record Mast(long looked, net.minecraft.core.BlockPos at) {}
    private static final java.util.Map<Integer, Mast> MASTS = new java.util.HashMap<>();
    /** The nearest mast within six blocks, ahead rather than behind, where its block lies; null without one. Looked for once a second. */
    private static net.minecraft.core.BlockPos mast(LivingEntity e, dev.ryanhcode.sable.sublevel.SubLevel s) {
        long now = e.level().getGameTime(); Mast m = MASTS.get(e.getId()); if (m != null && now - m.looked < 20 && now >= m.looked) return m.at; if (MASTS.size() > 200) MASTS.clear();
        net.minecraft.world.phys.Vec3 here = s == null ? e.position() : com.raftime.endlessocean.ship.Ships.toLocal(s.logicalPose(), e.position()), look = net.minecraft.world.phys.Vec3.directionFromRotation(0, e.yBodyRot); if (s != null) { var a = com.raftime.endlessocean.ship.Ships.toLocal(s.logicalPose(), e.position().add(look)); look = a.subtract(here); }
        net.minecraft.core.BlockPos c = net.minecraft.core.BlockPos.containing(here.x, here.y + 0.3, here.z), best = null; double least = 1e9; for (net.minecraft.core.BlockPos q : net.minecraft.core.BlockPos.betweenClosed(c.offset(-6, 0, -6), c.offset(6, 2, 6))) if (e.level().getBlockState(q).getBlock() instanceof com.raftime.endlessocean.block.SailBlock) { double x = q.getX() + 0.5 - here.x, z = q.getZ() + 0.5 - here.z, d = Math.hypot(x, z), k = d + (x * look.x + z * look.z < 0.5 * d ? 5 : 0); if (d > 0.7 && k < least) { least = k; best = q.immutable(); } }
        MASTS.put(e.getId(), new Mast(now, best)); return best;
    }
    private void rope(EchoModel m, LivingEntity e, float part, PoseStack.Pose base, MultiBufferSource to, int light) {
        Integer r = m.index.get("forearm_right"), l = m.index.get("forearm_left"); if (r == null || l == null) return; Vector3f a = at[r].transformPosition(new Vector3f(-5 / 16f, 9.6f / 16, 0)), b = at[l].transformPosition(new Vector3f(5 / 16f, 9.6f / 16, 0)), high = a.y > b.y ? a : b, low = high == a ? b : a, top = new Vector3f(0, 4.4f, 2.2f);
        var s = com.raftime.endlessocean.ship.Ships.under(e); net.minecraft.core.BlockPos q = mast(e, s);
        if (q != null) { // up to a block on the mast, from the side they stand on
            net.minecraft.world.phys.Vec3 w = new net.minecraft.world.phys.Vec3(q.getX() + 0.5, q.getY() + 4.2, q.getZ() + 0.5); if (s != null) w = com.raftime.endlessocean.ship.Ships.toWorld(s instanceof dev.ryanhcode.sable.sublevel.ClientSubLevel c ? c.renderPose(part) : s.logicalPose(), w); w = w.subtract(e.getPosition(part));
            top.set((float) w.x, (float) w.y, (float) w.z).rotateY(Mth.rotLerp(part, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD); float d = (float) Math.hypot(top.x, top.z), near = Math.max(0, d - 0.35f) / Math.max(0.01f, d); top.x *= near; top.z *= near;
        }
        VertexConsumer c = to.getBuffer(RenderType.entityCutoutNoCull(ROPE)); float v = piece(c, base, top, high, 0, light); v = piece(c, base, high, low, v, light);
        Vector3f floor = new Vector3f(low.x + 0.12f, 0.04f, low.z - 0.05f), last = low, next; for (int i = 1; i <= 5; i++) { float k = i / 5f; next = new Vector3f(Mth.lerp(k * k, low.x, floor.x), Mth.lerp(k, low.y, floor.y), low.z + Mth.sin(k * Mth.PI) * 0.1f + (floor.z - low.z) * k); v = piece(c, base, last, next, v, light); last = next; }
        for (int i = 1; i <= 9; i++) { float k = i * 0.75f, w = 0.2f + i * 0.008f; next = new Vector3f(floor.x + 0.2f - Mth.cos(k) * w, 0.04f + i * 0.004f, floor.z + Mth.sin(k) * w); v = piece(c, base, last, next, v, light); last = next; }
    }
    /** A straight piece of rope with four sides; gives back where the next one goes on in the picture. */
    private float piece(VertexConsumer c, PoseStack.Pose base, Vector3f a, Vector3f b, float v, int light) {
        Vector3f d = new Vector3f(b).sub(a); float len = d.length(); if (len < 1e-3f) return v; d.div(len); Vector3f x = new Vector3f(d).cross(Math.abs(d.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize(), y = new Vector3f(d).cross(x); float h = 0.032f, u = v + len * 4;
        for (int i = 0; i < 4; i++) { float p = i == 0 || i == 3 ? -h : h, q = i < 2 ? -h : h, p2 = i < 2 ? h : -h, q2 = i == 0 || i == 3 ? -h : h; Vector3f o1 = new Vector3f(x).mul(p).add(new Vector3f(y).mul(q)), o2 = new Vector3f(x).mul(p2).add(new Vector3f(y).mul(q2)), nn = base.normal().transform(new Vector3f(o1).add(o2).normalize());
            for (int k = 0; k < 4; k++) { Vector3f w = new Vector3f(k < 2 ? a : b).add(k == 0 || k == 3 ? o1 : o2); base.pose().transformPosition(w); c.addVertex(w.x, w.y, w.z, -1, k == 0 || k == 3 ? 0 : 1, k < 2 ? v : u, OverlayTexture.NO_OVERLAY, light, nn.x, nn.y, nn.z); } }
        return u;
    }

    /** What is put aside for the night. */
    private static boolean put(EchoModel.Bone b) { return b.kind() == EchoModel.Kind.HELD || b.kind() == EchoModel.Kind.COMPANY; }
    private boolean seen;
    private void draw(EchoModel.Bone b, Matrix4f m, PoseStack.Pose base, VertexConsumer c, int light, int over, boolean glow) {
        base.pose().mul(m, whole); m.normal(turn); base.normal().mul(turn, turn); float[] v = b.v(), nn = b.n(); boolean[] g = b.glows();
        boolean lift = b.name().equals("head"); if (lift) base.normal().transform(high.set(0, 0.4f, 0)); // faces catch a little more of the light from above
        float a = whole.m00(), d = whole.m10(), f = whole.m20(), i = whole.m30(), a2 = whole.m01(), d2 = whole.m11(), f2 = whole.m21(), i2 = whole.m31(), a3 = whole.m02(), d3 = whole.m12(), f3 = whole.m22(), i3 = whole.m32();
        for (int q = 0, k = 0; q < g.length; q++) {
            if (glow && !g[q]) { k += 20; continue; } turn.transform(n.set(nn[q * 3], nn[q * 3 + 1], nn[q * 3 + 2])).normalize();
            if (seen) { float x = v[k], y = v[k + 1], z = v[k + 2]; if (n.x * (a * x + d * y + f * z + i) + n.y * (a2 * x + d2 * y + f2 * z + i2) + n.z * (a3 * x + d3 * y + f3 * z + i3) > 0.02f) { k += 20; continue; } }
            if (lift) n.add(high).normalize();
            for (int e = 0; e < 4; e++, k += 5) { float x = v[k], y = v[k + 1], z = v[k + 2]; c.addVertex(a * x + d * y + f * z + i, a2 * x + d2 * y + f2 * z + i2, a3 * x + d3 * y + f3 * z + i3, -1, v[k + 3], v[k + 4], over, light, n.x, n.y, n.z); }
        }
    }

    // ---------------------------------------------------------------- the pose

    private static boolean mineArm(String s, int hand) { return s.equals(hand < 0 ? "arm_right" : "arm_left"); }
    private float get(int part, int axis) { return add[part * 6 + axis]; }
    private void pose(EchoModel m, LivingEntity e, Performer p, float part) {
        java.util.Arrays.fill(add, 0); float t = p.moveTime(part); int len = p.moveTicks(); if (len > 0 && t < len && !EchoPoses.work(p.move())) EchoPoses.add(p.move(), t / len, add);
        float age = e.tickCount + part + e.getId() * 7, go = e.isPassenger() ? 0 : Math.min(1, e.walkAnimation.speed(part)), step = e.walkAnimation.position(part) * 0.6662f; boolean swim = e.isInWater() && !e.onGround(), sit = e.isPassenger();
        float look = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(part, e.yHeadRotO, e.yHeadRot) - Mth.rotLerp(part, e.yBodyRotO, e.yBodyRot)), -70, 70), nod = Mth.lerp(part, e.xRotO, e.getXRot()), breath = Mth.sin(age * 0.09f), h = m.hand;
        // how the air passes: forward speed and rise lift what hangs, a turn of the body throws it aside
        float rise = (float) Mth.clamp(e.getY() - e.yo, -0.6, 0.6), wind = go * 26 + Math.max(0, -rise) * 70, aside = Mth.clamp(Mth.wrapDegrees(e.yBodyRot - e.yBodyRotO) * 1.6f, -30, 30);
        float whirl = get(9, 1) * -h, up = Mth.clamp(p.raised(part), 0, 1); up = up * up * (3 - 2 * up); String job = p.work(); float wk = EchoPoses.work(job) ? Mth.clamp(p.working(part), 0, 1) : 0; wk = wk * wk * (3 - 2 * wk);
        // all hands on a rope pull together; a gun is served when it is told, not in a round
        if (wk > 0) { int round = EchoPoses.period(job); EchoPoses.work(job, job.equals("fire") ? len > 0 && p.move().equals(job) ? Mth.clamp(t / len, 0, 0.999f) : 0 : ((e.level().getGameTime() + (job.equals("haul") ? 0 : e.getId() * 7)) % round + part) / round % 1, wk, add); } boolean free = !job.equals("lookout"); if (p.civil()) { EchoPoses.work(e.isSleeping() ? "sleep" : "stand", 0, 1 - wk, add); wk = 1; free = true; } // on the lookout the weapon stays in its hand
        for (int i = 0; i < m.bones.length; i++) {
            if (wk > 0.5f && m.bones[i].stow() != null && (free || !m.bones[i].name().equals(m.hand < 0 ? "weapon" : "offhand")) && m.index.containsKey("body")) { at[m.index.get("body")].mul(m.bones[i].stow(), at[i]); continue; }
            EchoModel.Bone b = m.bones[i]; float[] q = b.pose(); float x = 0, y = 0, z = 0, ou = 0, of = 0, keep = 1; String s = b.name(); int side = s.endsWith("_right") ? -1 : 1; boolean mine = side == h, posed = wk > 0 && b.kind() == EchoModel.Kind.BODY && !s.equals("hips") && (free || !mine || !s.contains("arm"));
            switch (s) {
                case "body" -> { x = get(4, 0) + go * 5; y = get(4, 1) * -h; z = get(4, 2); ou = breath * 0.12f; if (swim) x += 24; }
                case "head" -> { x = get(5, 0) + nod - go * 3; y = get(5, 1) * -h - look; if (swim) x -= 20; }
                case "arm_right", "arm_left" -> { int k = mine ? 0 : 2; x = get(k, 0) + Mth.cos(step + (side < 0 ? 0 : Mth.PI)) * go * (mine && !p.civil() ? 12 : 26); y = get(k, 1) * side * -1; z = get(k, 2) * side + breath * 1.2f * side; ou = get(k, 3); of = get(k, 4); }
                case "forearm_right", "forearm_left" -> { int k = mine ? 1 : 3; x = get(k, 0) - go * 8; y = get(k, 1) * side * -1; z = get(k, 2) * side; }
                case "leg_right", "leg_left" -> { float c = Mth.cos(step + (side < 0 ? Mth.PI : 0)); keep = 1 - Math.min(1, go * 1.6f); x = get(6, 0) + (mine ? get(8, 0) : 0) + c * go * 46; if (swim) { keep = 0; x = 20 + Mth.sin(age * 0.5f + side) * 18; } if (sit) { keep = 0; x = -82; y = side * 9; } }
                case "shin_right", "shin_left" -> { float c = Mth.sin(step + (side < 0 ? Mth.PI : 0)); keep = 1 - Math.min(1, go * 1.6f); x = get(7, 0) + (8 + Math.max(0, -c) * 46) * go; if (swim) { keep = 0; x = 14; } if (sit) { keep = 0; x = 80; } }
                default -> {
                    if (b.kind() == EchoModel.Kind.SWING) { boolean front = s.startsWith("hair_front") || s.startsWith("hair_right") || s.startsWith("hair_left"), hair = s.startsWith("hair") || s.startsWith("plume") || s.startsWith("braid"); float f = front ? 0.25f : hair ? 0.7f : 1.1f; x = Math.max(-2, wind * f + Mth.sin(age * 0.11f + i * 1.7f) * (1.6f + go * 4)); z = aside * f + Mth.sin(age * 0.07f + i) * 1.3f; }
                    else if (b.kind() == EchoModel.Kind.COMPANY) { ou = Mth.sin(age * 0.12f + i * 2.1f) * 1.4f; of = Mth.sin(age * 0.05f + i) * 1.2f; z = Mth.sin(age * 0.12f + i * 2.1f + 1) * 7; }
                    else if (b.kind() == EchoModel.Kind.FLOATING) { ou = Mth.sin(age * 0.14f + i * 1.3f) * 0.7f; y = age * 1.5f % 360; }
                }
            }
            Matrix4f w = at[i]; if (b.parent() >= 0) w.set(at[b.parent()]); else { w.identity(); w.translate(0, get(9, 3) / 16, get(9, 4) / 16); if (whirl != 0) w.rotateY(whirl * Mth.DEG_TO_RAD); }
            if (sit && b.parent() < 0) w.translate(0, -0.55f, 0);
            float[] o = b.ease(); float stay = posed ? 1 - wk : 1; w.translate(b.px() + Mth.lerp(up, o[3], q[3]) * stay / 16, b.py() + (Mth.lerp(up, o[4], q[4]) * stay + ou) / 16, b.pz() + (Mth.lerp(up, o[5], q[5]) * stay + of) / 16);
            if (x != 0 || y != 0 || z != 0) w.rotateZ(z * Mth.DEG_TO_RAD).rotateY(y * Mth.DEG_TO_RAD).rotateX(x * Mth.DEG_TO_RAD);
            if (get(0, 5) > 0 && m.tip != null && mineArm(s, m.hand)) {
                // where straight ahead lies, seen from the body as it is turned right now, and a little down when the head looks down
                Matrix4f body = at[b.parent()]; ahead.set(body.m02(), body.m12() - Mth.sin(nod * Mth.DEG_TO_RAD), body.m22()).normalize(); aim.rotationTo(m.tip, ahead); w.rotate(still.identity().slerp(aim, get(0, 5)));
            }
            if (o == q || up >= 1) stand.set(b.drawn()); else if (up <= 0) stand.set(b.rest()); else b.rest().slerp(b.drawn(), up, stand);
            keep *= stay; if (keep < 1) still.identity().slerp(stand, keep, stand); w.rotate(stand).translate(-b.px(), -b.py(), -b.pz());
        }
    }
}
