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
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.*;
import org.joml.Matrix4f;

public final class BlockRenderers {
    private BlockRenderers() {}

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

    public static class Sail implements BlockEntityRenderer<SailBlockEntity> {
        public Sail(BlockEntityRendererProvider.Context c) {}
        @Override public AABB getRenderBoundingBox(SailBlockEntity be) { return new AABB(be.getBlockPos()).inflate(4, 0, 4).expandTowards(0, 6, 0); }
        @Override public int getViewDistance() { return 192; }
        @Override public void render(SailBlockEntity be, float pt, PoseStack ps, MultiBufferSource b, int light, int ov) {
            float open = Mth.lerp(pt, be.shownOld, Math.max(0, be.shown)); open = open * open * (3 - 2 * open);
            light = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above(3));
            ps.pushPose(); Parts.face(ps, be.getBlockState().getValue(SailBlock.FACING)); ps.translate(0.5, 0, 0.5);
            VertexConsumer v = b.getBuffer(RenderType.entityCutoutNoCull(Parts.tex("sail"))); Matrix4f m = ps.last().pose();
            float time = (be.getLevel().getGameTime() % 24000 + pt) / 20f, top = 4.72f, drop = 0.28f + 3.45f * open, half = 2.35f; int nx = 10, ny = 8;
            float wind = 0.35f + 0.55f * open + (float) Ocean.get(true).state.storm * 0.35f;
            for (int x = 0; x < nx; x++) for (int y = 0; y < ny; y++) for (int k = 0; k < 4; k++) {
                float u = (x + (k == 1 || k == 2 ? 1 : 0)) / (float) nx, w = (y + (k >= 2 ? 1 : 0)) / (float) ny;
                float belly = (float) (Math.sin(u * Math.PI) * Math.sin(Math.min(1, w * 1.08) * Math.PI)) * wind * open + Mth.sin(time * 4 + u * 5 + w * 7) * 0.035f * open + (1 - open) * 0.16f * Mth.sin(w * Mth.PI);
                v.addVertex(m, (u * 2 - 1) * half * (0.88f + 0.12f * w), top - drop * w, 0.24f + belly).setColor(-1).setUv(u, w * (0.15f + 0.85f * open)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps.last(), 0, 0.3f, 1);
            }
            ps.popPose();
        }
    }

    public static class Wheel implements BlockEntityRenderer<PartBlockEntity> {
        public Wheel(BlockEntityRendererProvider.Context c) {}
        @Override public void render(PartBlockEntity be, float pt, PoseStack ps, MultiBufferSource b, int light, int ov) {
            ps.pushPose(); Parts.face(ps, be.getBlockState().getValue(ShipWheelBlock.FACING));
            ps.translate(0.5, 1.06, 0.2); ps.mulPose(Axis.ZP.rotationDegrees(CrewPoses.wheelTurn(pt))); ps.translate(-0.5, -0.5, -0.5);
            Parts.draw("wheel_rim", ps, b, light, ov); ps.popPose();
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player == null || mc.getCameraEntity() != mc.player || !mc.options.getCameraType().isFirstPerson() || !be.getBlockPos().equals(CrewPoses.wheel(mc.player)) || mc.player.isInvisible() || !CrewPoses.inReach(mc.player, be.getBlockPos()) || !CrewPoses.looksAtWheel(mc.player, be.getBlockPos())) return;
            ps.pushPose(); Parts.face(ps, be.getBlockState().getValue(ShipWheelBlock.FACING)); ps.translate(0.5, 0, 0.5 - CrewPoses.STAND);
            float turn = CrewPoses.wheelTurn(pt);
            for (int s = -1; s <= 1; s += 2) Parts.arm(mc.player, s, CrewPoses.grip(s, turn, pt), ps, b, light);
            ps.popPose();
        }
        @Override public AABB getRenderBoundingBox(PartBlockEntity be) { return new AABB(be.getBlockPos()).inflate(1); }
    }

    public static class Rudder implements BlockEntityRenderer<RudderBlockEntity> {
        public Rudder(BlockEntityRendererProvider.Context c) {}
        @Override public void render(RudderBlockEntity be, float pt, PoseStack ps, MultiBufferSource b, int light, int ov) {
            ps.pushPose(); Parts.face(ps, be.getBlockState().getValue(RudderBlock.FACING));
            // the hinge is at the hull side, z = 14/16
            ps.translate(0.5, 0, 0.875); ps.mulPose(Axis.YP.rotationDegrees(-Mth.lerp(pt, ClientState.rudderOld, ClientState.rudder) * EOConfig.RUDDER_MAX.get().floatValue())); ps.translate(-0.5, 0, -0.875);
            Parts.draw("rudder_blade", ps, b, light, ov); ps.popPose();
        }
        @Override public AABB getRenderBoundingBox(RudderBlockEntity be) { return new AABB(be.getBlockPos()).inflate(1.5); }
    }

    public static class Winch implements BlockEntityRenderer<AnchorWinchBlockEntity> {
        public Winch(BlockEntityRendererProvider.Context c) {}
        @Override public AABB getRenderBoundingBox(AnchorWinchBlockEntity be) { return new AABB(be.getBlockPos()).inflate(3, 48, 3); }
        @Override public void render(AnchorWinchBlockEntity be, float pt, PoseStack ps, MultiBufferSource b, int light, int ov) {
            float a = Mth.lerp(pt, ClientState.anchorOld, ClientState.anchor);
            var level = be.getLevel(); Vec3 w = Ships.worldCenter(level, be.getBlockPos());
            // visible chain length follows the real seabed, while deployment time never does
            double depth = 2; BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            if (a > 0.01) for (int y = Math.min(63, Mth.floor(w.y)); y > w.y - 46; y--) { p.set(Mth.floor(w.x), y, Mth.floor(w.z)); if (!level.getBlockState(p).isAir() && !level.getBlockState(p).getFluidState().is(FluidTags.WATER)) break; depth = w.y - y; }
            ps.pushPose(); Parts.face(ps, be.getBlockState().getValue(AnchorWinchBlock.FACING));
            ps.pushPose(); ps.translate(0.5, 0.5, 0.45); ps.mulPose(Axis.XP.rotationDegrees(a * (float) depth * 160)); ps.translate(-0.5, -0.5, -0.45); Parts.draw("anchor_drum", ps, b, light, ov); ps.popPose();
            double drop = a * (depth + 0.3);
            Parts.rope(ps, b, new Vec3(0.5, 0.8, 0.5), new Vec3(0.5, 0.85, 1.22), 0, 0.16f, light, Parts.tex("chain")); Parts.rope(ps, b, new Vec3(0.5, 0.85, 1.22), new Vec3(0.5, 0.35 - drop, 1.22), 0, 0.16f, light, Parts.tex("chain"));
            ps.translate(0, -0.65 - drop, 0.72); Parts.draw("anchor_iron", ps, b, light, ov); ps.popPose();
        }
    }

    public static class Weapon implements BlockEntityRenderer<WeaponBlockEntity> {
        public Weapon(BlockEntityRendererProvider.Context c) {}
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
