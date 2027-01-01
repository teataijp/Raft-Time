package com.raftime.endlessocean.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.client.sound.*;
import com.raftime.endlessocean.item.PaddleItem;
import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.client.*;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.*;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.event.sound.*;
import net.neoforged.neoforge.client.extensions.common.*;
import net.neoforged.neoforge.client.gui.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.*;

@Mod(value = EndlessOcean.ID, dist = Dist.CLIENT)
public final class ClientEvents {
    public static final KeyMapping RETURN = new KeyMapping("key.endlessocean.return", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.endlessocean");
    private static double worldFov = 70, handFov = 70;

    public ClientEvents(IEventBus bus, ModContainer mod) {
        mod.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        bus.addListener((RegisterKeyMappingsEvent e) -> e.register(RETURN));
        bus.addListener(com.raftime.endlessocean.client.intro.Opening::shaders); NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, com.raftime.endlessocean.client.intro.Opening::opening); NeoForge.EVENT_BUS.addListener(com.raftime.endlessocean.client.intro.Opening::tick); NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, com.raftime.endlessocean.client.intro.Opening::key); NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, com.raftime.endlessocean.client.intro.Opening::layer); NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, com.raftime.endlessocean.client.intro.Opening::drawn); NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, com.raftime.endlessocean.client.intro.Opening::letter); NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, com.raftime.endlessocean.client.intro.Opening::button); NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, com.raftime.endlessocean.client.intro.Opening::wheel); NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> com.raftime.endlessocean.client.intro.Opening.drop());
        bus.addListener((ModelEvent.RegisterAdditional e) -> { for (String s : Parts.ALL) e.register(Parts.id(s)); });
        bus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) r -> EchoModel.forget()));
        bus.addListener(ClientEvents::setup); bus.addListener(ClientEvents::renderers); bus.addListener((EntityRenderersEvent.AddLayers e) -> EchoRenderer.people = new EchoRenderer(e.getContext())); bus.addListener(ClientEvents::extensions);
        NeoForge.EVENT_BUS.addListener(SeaChunks::loaded); NeoForge.EVENT_BUS.addListener(SeaChunks::unloaded); NeoForge.EVENT_BUS.addListener(SeaRenderer::frame); NeoForge.EVENT_BUS.addListener(HoldRenderer::render); NeoForge.EVENT_BUS.addListener(SkillRenderer::render); com.raftime.endlessocean.skill.SkillNet.client = SkillRenderer::receive; NeoForge.EVENT_BUS.addListener(EntityRenderers2.Crate::shine); NeoForge.EVENT_BUS.addListener(StormSky::render); NeoForge.EVENT_BUS.addListener(StormSky::dazzle); NeoForge.EVENT_BUS.addListener(PlateRenderer::render); NeoForge.EVENT_BUS.addListener(PortClient::render);
        NeoForge.EVENT_BUS.addListener(Muffle::started); bus.addListener((SoundEngineLoadEvent e) -> Muffle.engineLoaded());
        NeoForge.EVENT_BUS.addListener(ClientEvents::wash); NeoForge.EVENT_BUS.addListener(ClientEvents::tick); NeoForge.EVENT_BUS.addListener(ClientEvents::move); NeoForge.EVENT_BUS.addListener(ClientEvents::click); NeoForge.EVENT_BUS.addListener(ClientEvents::camera);
        NeoForge.EVENT_BUS.addListener(ClientEvents::hands); NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ClientEvents::fov); NeoForge.EVENT_BUS.addListener(ClientEvents::sound); NeoForge.EVENT_BUS.addListener(com.raftime.endlessocean.client.music.Music::select); NeoForge.EVENT_BUS.addListener(ClientEvents::sky); NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ClientEvents::gloom);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?> e) -> Persona.draw(e)); NeoForge.EVENT_BUS.addListener(QuestLine::frame); NeoForge.EVENT_BUS.addListener(QuestLine::words); com.raftime.endlessocean.echo.People.client = Persona::seen; NeoForge.EVENT_BUS.addListener(HelmCamera::before); NeoForge.EVENT_BUS.addListener(HelmCamera::frame); NeoForge.EVENT_BUS.addListener(HelmCamera::scroll); NeoForge.EVENT_BUS.addListener(HelmCamera::eyes); NeoForge.EVENT_BUS.addListener(HelmCamera::layers); NeoForge.EVENT_BUS.addListener(HelmCamera::outline); NeoForge.EVENT_BUS.addListener(HelmCamera::widen); bus.addListener(HelmHud::register);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> { ClientState.reset(); SkillRenderer.clear(); Persona.clear(); PortClient.clear(); HelmCamera.reset(); CrewPoses.forget(); Soundscape.reset(); com.raftime.endlessocean.client.music.Music.reset(Minecraft.getInstance()); com.raftime.endlessocean.entity.HookEntity.clearCast(); });
        if (System.getProperty("endlessocean.clienttest") != null) { com.raftime.endlessocean.client.intro.Opening.watcher = com.raftime.endlessocean.test.IntroLook::frame; NeoForge.EVENT_BUS.addListener(com.raftime.endlessocean.test.ClientTest::tick); NeoForge.EVENT_BUS.addListener(com.raftime.endlessocean.test.ClientTest::seen); NeoForge.EVENT_BUS.addListener(com.raftime.endlessocean.test.ClientTest::before); NeoForge.EVENT_BUS.addListener(com.raftime.endlessocean.test.ClientTest::after); NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, com.raftime.endlessocean.test.ClientTest::chat); }; NeoForge.EVENT_BUS.addListener(com.raftime.endlessocean.test.ClientTest::look);
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(Reg.CORE_BE.get(), BlockRenderers.Core::new); e.registerBlockEntityRenderer(Reg.SAIL_BE.get(), BlockRenderers.Sail::new); e.registerBlockEntityRenderer(Reg.WHEEL_BE.get(), BlockRenderers.Wheel::new);
        e.registerBlockEntityRenderer(Reg.RUDDER_BE.get(), BlockRenderers.Rudder::new); e.registerBlockEntityRenderer(Reg.WINCH_BE.get(), BlockRenderers.Winch::new); e.registerBlockEntityRenderer(Reg.WEAPON_BE.get(), BlockRenderers.Weapon::new);
        e.registerEntityRenderer(Reg.CRATE.get(), EntityRenderers2.Crate::new); e.registerEntityRenderer(Reg.OLD_CONTAINER.get(), net.minecraft.client.renderer.entity.NoopRenderer::new); e.registerEntityRenderer(Reg.OLD_DEBRIS.get(), net.minecraft.client.renderer.entity.NoopRenderer::new); e.registerBlockEntityRenderer(Reg.NET_BE.get(), BlockRenderers.Net::new); e.registerEntityRenderer(Reg.HOOK.get(), EntityRenderers2.Hook::new);
        if (com.raftime.endlessocean.echo.Join.ready()) e.registerEntityRenderer(com.raftime.endlessocean.echo.EchoReg.ECHO.get(), EchoRenderer::new); else e.registerEntityRenderer(com.raftime.endlessocean.echo.EchoReg.ECHO.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        e.registerEntityRenderer(Reg.PROJECTILE.get(), EntityRenderers2.Shot::new); e.registerEntityRenderer(Reg.RIFT.get(), EntityRenderers2.Rift::new);
    }

    private static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            net.minecraft.client.renderer.item.ItemProperties.register(Reg.PADDLE.get(), ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "paddling"), (s, l, p, i) -> p != null && p.isUsingItem() && p.getUseItem() == s ? 1 : 0);
            // with the hook out, only the end of its rope is left in the hand
            for (Item h : new Item[]{Reg.WOODEN_HOOK.get(), Reg.IRON_HOOK.get(), Reg.DIAMOND_HOOK.get()}) net.minecraft.client.renderer.item.ItemProperties.register(h, ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "cast"), (s, l, p, i) -> p != null && (p.getMainHandItem() == s || p.getOffhandItem() == s) && com.raftime.endlessocean.entity.HookEntity.castBy(p) != null ? 1 : 0);
        });
    }

    private static Vec3 momentum = Vec3.ZERO;
    /** Water running over the deck drags on the player and builds up speed; it never throws them. */
    private static void wash(net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre e) {
        if (!(e.getEntity() instanceof LocalPlayer p)) return;
        Vec3 w = DeckWash.flow(p.level(), p);
        momentum = DeckWash.carry(momentum, w);
        DeckWash.localPull = momentum.horizontalDistance() > 0.06;
        if (momentum == Vec3.ZERO || p.isPassenger() || p.getAbilities().flying || p.isSpectator()) return;
        if (p.horizontalCollision) momentum = momentum.scale(0.6);
        // walking friction takes 45% of a player's speed each tick on the ground and 9% in the air; this replaces just that
        p.setDeltaMovement(p.getDeltaMovement().add(momentum.scale(p.onGround() ? 0.454 : 0.09)));
    }

    private static void extensions(RegisterClientExtensionsEvent e) {
        e.registerItem(new IClientItemExtensions() {
            @Override public HumanoidModel.ArmPose getArmPose(LivingEntity l, InteractionHand h, ItemStack s) { return l.isUsingItem() && l.getUsedItemHand() == h ? HumanoidModel.ArmPose.CROSSBOW_CHARGE : HumanoidModel.ArmPose.ITEM; }
            @Override public boolean applyForgeHandTransform(PoseStack ps, LocalPlayer p, HumanoidArm arm, ItemStack s, float pt, float equip, float swing) {
                if (!p.isUsingItem() || p.getUseItem() != s) return false;
                float t = p.getTicksUsingItem() + pt; int k = arm == HumanoidArm.RIGHT ? 1 : -1;
                // dip the blade close in, push it outward through the water, lift and bring it back
                float ahead = CrewPoses.ahead(t), depth = CrewPoses.depth(t);
                ps.translate(k * 0.56, -0.16 - 0.14 * depth, -1.0 - 0.16 * ahead); ps.mulPose(Axis.ZP.rotationDegrees(k * 10)); ps.mulPose(Axis.XP.rotationDegrees(22 + 22 * ahead)); return true;
            }
        }, Reg.PADDLE.get());
        e.registerItem(new IClientItemExtensions() {
            @Override public boolean applyForgeHandTransform(PoseStack ps, LocalPlayer p, HumanoidArm arm, ItemStack s, float pt, float equip, float swing) {
                if (!p.isUsingItem() || p.getUseItem() != s) return false;
                float t = ((p.getTicksUsingItem() + pt + 4) % 10) / 10, k = t < 0.6f ? t / 0.6f : 1 - (t - 0.6f) / 0.4f; int d = arm == HumanoidArm.RIGHT ? 1 : -1;
                ps.translate(d * 0.5, -0.45 + 0.28 * k, -0.72); ps.mulPose(Axis.XP.rotationDegrees(-70 + 68 * k)); return true;
            }
        }, Reg.HAMMER.get());
    }

    /** First person hands: none over the wheel (they are drawn on it), and a bare fist on the rope while the hook is out. */
    private static void hands(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance(); LocalPlayer p = mc.player;
        if (p == null) return;
        if (CrewPoses.handsAt(p) != null || HelmCamera.active()) { e.setCanceled(true); return; }
        if (!(e.getItemStack().getItem() instanceof com.raftime.endlessocean.item.HookItem) || com.raftime.endlessocean.entity.HookEntity.castBy(p) == null) return;
        e.setCanceled(true);
        if (p.isInvisible()) return;
        HumanoidArm arm = e.getHand() == InteractionHand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
        float c = CrewPoses.reelCycle(p, e.getPartialTick()); PoseStack ps = e.getPoseStack();
        ps.pushPose(); ps.translate(0, 0.045 * Mth.sin(c), 0.05 * Mth.cos(c));
        ((com.raftime.endlessocean.mixin.HandAccess) mc.gameRenderer.itemInHandRenderer).eo$arm(ps, e.getMultiBufferSource(), e.getPackedLight(), 0, 0, arm);
        ps.popPose();
    }

    private static void fov(ViewportEvent.ComputeFov e) { if (e.usedConfiguredFov()) worldFov = e.getFOV(); else handFov = e.getFOV(); }
    /** Hands are drawn with their own field of view. This carries a spot on screen beside them over to the near plane, which knows only the option. */
    static float handScale(double option) { return (float) (half(worldFov) / half(option) * half(70) / half(handFov)); }
    private static double half(double fov) { return Math.tan(Math.toRadians(Mth.clamp(fov, 1, 170) / 2)); }

    // ------------------------------------------------------------ input

    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        while (RETURN.consumeClick()) if (mc.player != null) PacketDistributor.sendToServer(new Net.AcceptReturn());
        Soundscape.tick(mc); com.raftime.endlessocean.client.music.Music.tick(mc); StormSky.tick(mc); SeaChunks.tick(mc);
        if (mc.level == null) return;
        aboard(mc); ClientState.tick(); wake(mc);
    }

    private static UUID deck; private static Vec3 spot;
    /** The game does not move a player whose chunk has not arrived yet. The ship does move on, so it takes them along until they can walk again. */
    private static void aboard(Minecraft mc) {
        LocalPlayer p = mc.player; if (p == null || p.isSpectator() || p.isPassenger() || p.getAbilities().flying) { deck = null; return; }
        if (mc.level.hasChunk(p.getBlockX() >> 4, p.getBlockZ() >> 4)) { SubLevel s = p.isInWater() ? null : Ships.under(p); deck = s == null ? null : s.getUniqueId(); if (s != null) spot = Ships.toLocal(s.logicalPose(), p.position()); return; }
        if (deck == null || !(Ships.byId(mc.level, deck) instanceof SubLevel s)) return;
        Vec3 w = Ships.toWorld(s.logicalPose(), spot); p.setPos(w.x, w.y, w.z); p.setDeltaMovement(Vec3.ZERO); p.fallDistance = 0;
    }

    private static void move(MovementInputUpdateEvent e) {
        if (ClientState.station == null) return;
        var i = e.getInput(); i.forwardImpulse = 0; i.leftImpulse = 0; i.up = i.down = i.left = i.right = i.jumping = i.shiftKeyDown = false;
    }
    private static void click(InputEvent.InteractionKeyMappingTriggered e) {
        if (ClientState.station == null) return;
        if (e.isAttack()) ClientState.fire = true;
        e.setSwingHand(false); e.setCanceled(true);
    }

    // ------------------------------------------------------------ view

    private static void camera(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance(); double k = EOConfig.CAMERA_ROCK.get();
        if (k <= 0 || mc.player == null || !(Ships.under(mc.player) instanceof ClientSubLevel s)) return;
        Vec3 up = Ships.dirToWorld(s.renderPose((float) e.getPartialTick()), new Vec3(0, 1, 0));
        double y = Math.toRadians(e.getYaw()); Vec3 f = new Vec3(-Math.sin(y), 0, Math.cos(y)), r = new Vec3(-Math.cos(y), 0, -Math.sin(y));
        e.setRoll(e.getRoll() + (float) (Math.toDegrees(Math.asin(Mth.clamp(up.dot(r), -1, 1))) * k));
        e.setPitch(e.getPitch() + (float) (Math.toDegrees(Math.asin(Mth.clamp(up.dot(f), -1, 1))) * k));
    }
    /** The haze draws in while the guardian of the End temple comes up. */
    private static void gloom(ViewportEvent.RenderFog e) { float g = com.raftime.endlessocean.boss.TempleStorm.gloom(); if (g <= 0 || e.getCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) return; e.setNearPlaneDistance(e.getNearPlaneDistance() * (1 - .8f * g)); e.setFarPlaneDistance(e.getFarPlaneDistance() * (1 - .35f * g)); e.setCanceled(true); }
    /** The storm darkens the horizon as it builds. */
    private static void sky(ViewportEvent.ComputeFogColor e) {
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null || !Ocean.client().appliesTo(mc.level)) return;
        float s = Math.max((float) Ocean.client().state.storm * 0.3f, com.raftime.endlessocean.boss.TempleStorm.gloom() * 0.72f); e.setRed(e.getRed() * (1 - s)); e.setGreen(e.getGreen() * (1 - s)); e.setBlue(e.getBlue() * (1 - s * 0.85f));
        StormSky.fog(e);
    }

    private static void wake(Minecraft mc) {
        if (mc.isPaused() || mc.player == null) return; RandomSource r = mc.level.random;
        for (ClientState.Seen q : ClientState.FLEET.values()) {
            ClientSubLevel s = q.speed < 1 ? null : q.sub(); if (s == null || s.logicalPose().position().distanceSquared(mc.player.getX(), mc.player.getY(), mc.player.getZ()) > 90 * 90) continue;
            HullProfile h = Ships.profile(s); if (h.sizeX == 0) continue;
            boolean hot = Ocean.hot(mc.level); if (hot && r.nextInt(8) != 0) continue; // a few sparks will do
            for (int i = 0; i < (hot ? 1 : Math.min(6, 1 + q.speed)); i++) {
                Vec3 w = Ships.toWorld(s.logicalPose(), new Vec3(h.minX + r.nextInt(h.sizeX) + 0.5, h.minY + 1.4, h.minZ + r.nextInt(h.sizeZ) + 0.5));
                mc.level.addParticle(Ocean.spray(mc.level), w.x + r.nextGaussian(), Ocean.client().surfaceNear(mc.level, w.x, w.y, w.z) + 0.1, w.z + r.nextGaussian(), 0, 0.1, 0);
            }
        }
    }

    // ------------------------------------------------------------ sound

    private static final Set<String> VANILLA_RAIN = Set.of("weather.rain", "weather.rain.above"), VANILLA_BOLT = Set.of("entity.lightning_bolt.thunder", "entity.lightning_bolt.impact");
    private static void sound(PlaySoundEvent e) {
        SoundInstance s = e.getSound(); if (com.raftime.endlessocean.client.music.Music.ours(s)) return; if (s != null && com.raftime.endlessocean.client.music.Music.silences(s)) { e.setSound(null); return; }
        // Sable wraps a sound that starts at a block of a ship, so that it travels along
        if (!((s instanceof dev.ryanhcode.sable.sound.MovingSoundInstanceDelegate d ? d.instance : s) instanceof AbstractSoundInstance a) || a instanceof Soundscape.Loop) return;
        ResourceLocation l = a.getLocation(); String p = l.getPath();
        if (l.getNamespace().equals("minecraft")) {
            // this sea has its own rain, thunder and underwater bed
            var level = Minecraft.getInstance().level; if (level == null || !Ocean.client().appliesTo(level)) return;
            if (VANILLA_RAIN.contains(p) || p.equals("ambient.underwater.loop")) e.setSound(null);
            else if (VANILLA_BOLT.contains(p)) { e.setSound(null); if (p.endsWith("thunder")) StormSky.vanillaThunder(s.getX(), s.getY(), s.getZ()); }
            return;
        }
        if (l.getNamespace().equals(EndlessOcean.ID)) a.volume *= (float) Soundscape.slider(p); else if (l.getNamespace().equals("cataclysm") && p.contains("leviathan") && Soundscape.guardian(s.getX(), s.getY(), s.getZ())) a.volume *= EOConfig.V_BOSS.get().floatValue();
        Muffle.prepare(s);
    }
}
