package com.raftime.endlessocean.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.combat.WeaponKind;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.*;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.world.phys.*;
import org.joml.Matrix4f;

public final class BlockRenderers {
    private BlockRenderers() {}

    /** The catch hangs in the mesh, up to four pieces of it, so that a glance over the rail tells whether there is any. */
    public static class Net implements BlockEntityRenderer<CollectionNetBlockEntity> {
        private final net.minecraft.client.renderer.entity.ItemRenderer items; public Net(BlockEntityRendererProvider.Context c) { items = c.getItemRenderer(); }
        @Override public void render(CollectionNetBlockEntity be, float pt, PoseStack ps, MultiBufferSource b, int light, int ov) {
            int n = 0; for (var s : be.items) {
                if (s.isEmpty() || n >= 4) continue; ps.pushPose(); Parts.face(ps, be.getBlockState().getValue(CollectionNetBlock.FACING)); ps.translate(n % 2 == 0 ? 0.27 : 0.73, n < 2 ? 0.28 : 0.7, 0.5 + (n % 2 == 0 ? 0.07 : -0.07));
                ps.mulPose(Axis.ZP.rotationDegrees(n * 67 + Mth.sin((be.getLevel().getGameTime() % 24000 + pt) * 0.08f + n * 2) * 7)); ps.scale(0.72f, 0.72f, 0.72f); items.renderStatic(s, net.minecraft.world.item.ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, ps, b, be.getLevel(), n); ps.popPose(); n++;
            }
        }
    }

    public static class Core implements BlockEntityRenderer<RaftCoreBlockEntity> {
        private final Font font; public Core(BlockEntityRendererProvider.Context c) { font = c.getFont(); }
        @Override public void render(RaftCoreBlockEntity be, float pt, PoseStack ps, MultiBufferSource b, int light, int ov) {
            if (be.name.isEmpty()) return;
            // the plaque stands just above the carved arrow, readable from both sides
            Direction f = be.getBlockState().getValue(RaftCoreBlock.FACING);
            for (int i = 0; i < 2; i++) {
                ps.pushPose(); ps.translate(0.5, 1.13, 0.5); ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot() + i * 180)); ps.translate(0, 0, 0.012);
                float s = Math.min(0.014f, 0.9f / Math.max(1, font.width(be.name))); ps.scale(s, -s, s);
                font.drawInBatch(be.name, -font.width(be.name) / 2f, -4, 0xFFF3DFA8, false, ps.last().pose(), b, Font.DisplayMode.POLYGON_OFFSET, 0xC0331E0E, light);
                ps.popPose();
            }
        }
    }

    /** Cloth and yards. Tall masts carry several sails one above the other, the lowest the widest, and set them one after another from the top. */
    public static class Sail implements BlockEntityRenderer<SailBlockEntity> {
        public Sail(BlockEntityRendererProvider.Context c) {}
        private static final String[] EMBLEM = {"sail", "sail_medium", "sail_large", "sail_grand"};
        /** Per sail: height of its yard, how far it drops, half its width at the head and at the foot. Above the small sail the lowest foot hangs 3, 4 and 5 blocks over the deck, so that people walk and look under it; the masts are as tall as ever. */
        private static final float[][][] RIG = {{{4.72f, 3.73f, 2.07f, 2.35f}}, {{8.7f, 2.55f, 2.4f, 3.0f}, {5.85f, 2.7f, 3.15f, 3.5f}}, {{13.7f, 2.65f, 2.8f, 3.7f}, {10.85f, 2.9f, 4.0f, 4.8f}, {7.75f, 3.55f, 5.0f, 5.6f}}, {{19.7f, 2.95f, 3.2f, 4.3f}, {16.55f, 3.5f, 4.7f, 5.8f}, {12.85f, 3.8f, 6.2f, 7.3f}, {8.85f, 3.7f, 7.6f, 8.4f}}};
        static float[][] rig(SailBlock.Size z) { return RIG[z.ordinal()]; }
        @Override public AABB getRenderBoundingBox(SailBlockEntity be) { SailBlock.Size z = be.size(); float[][] r = RIG[z.ordinal()]; float w = r[r.length - 1][3] + 1.5f; return new AABB(be.getBlockPos()).inflate(w, 0, w).expandTowards(0, z.height + 1, 0); }
        @Override public int getViewDistance() { return 256; }
        @Override public void render(SailBlockEntity be, float pt, PoseStack ps, MultiBufferSource b, int light, int ov) {
            SailBlock.Size z = be.size(); float set = Mth.lerp(pt, be.shownOld, Math.max(0, be.shown)); float[][] rig = RIG[z.ordinal()]; boolean small = z == SailBlock.Size.SMALL;
            light = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above(3));
            ps.pushPose(); Parts.face(ps, be.getBlockState().getValue(SailBlock.FACING)); ps.translate(0.5, 0, 0.5);
            float time = (be.getLevel().getGameTime() % 24000 + pt) / 20f, storm = (float) Ocean.client().state.storm, mast = small ? 0.24f : 0.16f + 0.0625f * (z.ordinal() + 3);
            for (int k = 0; k < rig.length; k++) {
                float[] q = rig[k]; float open = Mth.clamp(set * (1 + 0.35f * (rig.length - 1)) - 0.35f * k, 0, 1); open = open * open * (3 - 2 * open);
                if (!small) { ps.pushPose(); ps.translate(0, q[0], mast - 0.02); ps.scale(q[2] * 2 + 0.7f, 1, 1); ps.translate(-0.5, -0.5, -0.5); Parts.draw("sail_yard", ps, b, light, ov); ps.popPose(); }
                cloth(ps, b.getBuffer(RenderType.entityCutoutNoCull(Parts.tex(k < rig.length - 1 ? "sail_plain" : EMBLEM[z.ordinal()]))), light, q, open, mast, time + k * 0.7f, 0.35f + 0.55f * open + storm * 0.35f);
            }
            ps.popPose();
        }
        private static void cloth(PoseStack ps, VertexConsumer v, int light, float[] q, float open, float mast, float time, float wind) {
            Matrix4f m = ps.last().pose(); float top = q[0], drop = 0.28f + (q[1] - 0.28f) * open, big = q[3] / 2.35f; int nx = 10, ny = 8;
            for (int x = 0; x < nx; x++) for (int y = 0; y < ny; y++) for (int k = 0; k < 4; k++) {
                float u = (x + (k == 1 || k == 2 ? 1 : 0)) / (float) nx, w = (y + (k >= 2 ? 1 : 0)) / (float) ny;
                float belly = (float) (Math.sin(u * Math.PI) * Math.sin(Math.min(1, w * 1.08) * Math.PI)) * wind * open * Math.min(2.2f, big) + Mth.sin(time * 4 / Math.max(1, big * 0.7f) + u * 5 + w * 7) * 0.035f * big * open + (1 - open) * 0.16f * Mth.sin(w * Mth.PI);
                v.addVertex(m, (u * 2 - 1) * Mth.lerp(w, q[2], q[3]), top - drop * w, mast + belly).setColor(-1).setUv(u, w * (0.15f + 0.85f * open)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps.last(), 0, 0.3f, 1);
            }
        }
    }

    public static class Wheel implements BlockEntityRenderer<PartBlockEntity> {
        public Wheel(BlockEntityRendererProvider.Context c) {}
        /** From the bird's-eye view of a big ship these are far off, but still seen. */
        @Override public int getViewDistance() { return 192; }
        @Override public void render(PartBlockEntity be, float pt, PoseStack ps, MultiBufferSource b, int light, int ov) {
            ps.pushPose(); Parts.face(ps, be.getBlockState().getValue(ShipWheelBlock.FACING));
            ps.translate(0.5, 1.06, 0.2); ps.mulPose(Axis.ZP.rotationDegrees(CrewPoses.wheelTurn(be.getBlockPos(), pt))); ps.translate(-0.5, -0.5, -0.5);
            Parts.draw("wheel_rim", ps, b, light, ov); ps.popPose();
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player == null || mc.getCameraEntity() != mc.player || !HelmCamera.ownEyes(mc) || IrisBridge.shadow() || CrewPoses.grasp(mc.player) <= 0 || !be.getBlockPos().equals(CrewPoses.handsAt(mc.player)) || mc.player.isInvisible() || !CrewPoses.inReach(mc.player, be.getBlockPos()) || !CrewPoses.looksAtWheel(mc.player, be.getBlockPos())) return;
            ps.pushPose(); Parts.face(ps, be.getBlockState().getValue(ShipWheelBlock.FACING)); ps.translate(0.5, 0, 0.5 - CrewPoses.STAND);
            float turn = CrewPoses.wheelTurn(be.getBlockPos(), pt);
            for (int s = -1; s <= 1; s += 2) { double u = CrewPoses.grasp(mc.player, s); if (u > 0) Parts.arm(mc.player, s, CrewPoses.reach(s, u, CrewPoses.grip(s, turn, pt)), CrewPoses.fist(s, u, turn, pt), ps, b, light); }
            ps.popPose();
        }
        @Override public AABB getRenderBoundingBox(PartBlockEntity be) { return new AABB(be.getBlockPos()).inflate(1); }
    }

    public static class Rudder implements BlockEntityRenderer<RudderBlockEntity> {
        public Rudder(BlockEntityRendererProvider.Context c) {}
        @Override public int getViewDistance() { return 192; }
        @Override public void render(RudderBlockEntity be, float pt, PoseStack ps, MultiBufferSource b, int light, int ov) {
            ps.pushPose(); Parts.face(ps, be.getBlockState().getValue(RudderBlock.FACING));
            // the hinge is at the hull side, z = 14/16
            ps.translate(0.5, 0, 0.875); ps.mulPose(Axis.YP.rotationDegrees(-CrewPoses.wheelTurn(be.getBlockPos(), pt) / 230 * EOConfig.RUDDER_MAX.get().floatValue())); ps.translate(-0.5, 0, -0.875);
            Parts.draw("rudder_blade", ps, b, light, ov); ps.popPose();
        }
        @Override public AABB getRenderBoundingBox(RudderBlockEntity be) { return new AABB(be.getBlockPos()).inflate(1.5); }
    }

    public static class Winch implements BlockEntityRenderer<AnchorWinchBlockEntity> {
        public Winch(BlockEntityRendererProvider.Context c) {}
        @Override public int getViewDistance() { return 192; }
        @Override public AABB getRenderBoundingBox(AnchorWinchBlockEntity be) { return new AABB(be.getBlockPos()).inflate(24, 72, 24); }
        @Override public void render(AnchorWinchBlockEntity be, float pt, PoseStack ps, MultiBufferSource b, int light, int ov) {
            ClientState.Seen seen = ClientState.at(be.getBlockPos()); float a = seen == null ? 0 : Mth.lerp(pt, seen.anchorOld, seen.anchor);
            Level level = be.getLevel(); Direction f = be.getBlockState().getValue(AnchorWinchBlock.FACING); ps.pushPose(); Parts.face(ps, f);
            ps.pushPose(); ps.translate(0.5, 0.5, 0.45); ps.mulPose(Axis.XP.rotationDegrees(a * 900)); ps.translate(-0.5, -0.5, -0.45); Parts.draw("anchor_drum", ps, b, light, ov); ps.popPose();
            Vec3 lip = new Vec3(0.5, 0.85, 1.22); Parts.rope(ps, b, new Vec3(0.5, 0.8, 0.5), lip, 0, 0.16f, light, Parts.tex("chain"));
            ClientSubLevel s = seen == null || a < 0.01 ? null : seen.sub();
            if (s == null) { Parts.rope(ps, b, lip, new Vec3(0.5, 0.35, 1.22), 0, 0.16f, light, Parts.tex("chain")); ps.translate(0, -0.65, 0.72); Parts.draw("anchor_iron", ps, b, light, ov); ps.popPose(); return; }
            // the iron flies out to where the server says it lies, sinks to the real seabed there, and the chain follows it
            var pose = s.renderPose(pt); BlockPos p = be.getBlockPos(); Vec3 w = Ships.toWorld(pose, p.getCenter());
            double floor = Ocean.rest(level) - 2; BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(); int ix = Mth.floor(seen.is.ironX()), iz = Mth.floor(seen.is.ironZ());
            for (int y = Mth.floor(Math.min(w.y, Ocean.rest(level))); y > level.getMinBuildHeight() && y > w.y - 70 && !level.getBlockState(q.set(ix, y, iz)).blocksMotion(); y--) floor = y;
            boolean down = seen.is.down(); double out = down ? Math.min(1, a * 2.2) : a, sink = down ? Mth.clamp((a - 0.35) / 0.65, 0, 1) : a;
            Vec3 at = new Vec3(Mth.lerp(out, w.x, seen.is.ironX()), Mth.lerp(sink * sink, w.y + Math.sin(out * Math.PI) * (down ? 1.5 : 0), floor + 0.3), Mth.lerp(out, w.z, seen.is.ironZ()));
            Vec3 h = turnBack(Ships.toLocal(pose, at).subtract(p.getX(), p.getY(), p.getZ()), f);
            Parts.rope(ps, b, lip, h.add(0, 0.9, 0), seen.is.holding() ? 0.2 : h.distanceTo(lip) * 0.12, 0.16f, light, Parts.tex("chain"));
            ps.translate(h.x - 0.5, h.y, h.z - 0.5); Parts.draw("anchor_iron", ps, b, light, ov); ps.popPose();
        }
        /** Undoes what Parts.face does, for a point given in the block's own unturned space. */
        private static Vec3 turnBack(Vec3 v, Direction f) { double a = Math.toRadians(f.toYRot()), x = v.x - 0.5, z = v.z - 0.5; return new Vec3(x * Math.cos(a) + z * Math.sin(a) + 0.5, v.y, -x * Math.sin(a) + z * Math.cos(a) + 0.5); }
    }

    public static class Weapon implements BlockEntityRenderer<WeaponBlockEntity> {
        public Weapon(BlockEntityRendererProvider.Context c) {}
        @Override public int getViewDistance() { return 192; }
        @Override public AABB getRenderBoundingBox(WeaponBlockEntity be) { return new AABB(be.getBlockPos()).inflate(2); }
        @Override public void render(WeaponBlockEntity be, float pt, PoseStack ps, MultiBufferSource b, int light, int ov) {
            if (Float.isNaN(be.shownYaw)) { be.shownYaw = be.yaw; be.shownPitch = be.pitch; }
            float ease = 1 - (float) Math.exp(-0.6 * net.minecraft.client.Minecraft.getInstance().getTimer().getRealtimeDeltaTicks());
            be.shownYaw = Mth.rotLerp(ease, be.shownYaw, be.yaw); be.shownPitch = Mth.lerp(ease, be.shownPitch, be.pitch);
            float since = be.getLevel().getGameTime() - be.firedAt + pt, kick = since < 14 ? (float) (Math.exp(-since * 0.28) * Math.min(1, since)) : 0;
            WeaponKind k = be.kind();
            ps.pushPose(); ps.translate(0.5, 0.62, 0.5); ps.mulPose(Axis.YP.rotationDegrees(-be.shownYaw)); ps.mulPose(Axis.XP.rotationDegrees(be.shownPitch - (k == WeaponKind.CANNON ? kick * 7 : 0))); ps.translate(-0.5, -0.5, -0.5 - kick * (k == WeaponKind.CANNON ? 0.42 : 0.12));
            Parts.draw(k == WeaponKind.CANNON ? "cannon_barrel" : k == WeaponKind.HARPOON ? "harpoon_arm" : "ballista_bow", ps, b, light, ov);
            if (!be.loaded.isEmpty() && k != WeaponKind.CANNON) { ps.translate(0, 0.16, 0.1); Parts.draw(k == WeaponKind.HARPOON ? "harpoon_shaft" : "bolt_shaft", ps, b, light, ov); }
            ps.popPose();
        }
    }
}
