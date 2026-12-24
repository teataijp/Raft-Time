package com.raftime.endlessocean.test;

import com.raftime.endlessocean.client.*;
import com.raftime.endlessocean.ship.Ships;
import net.minecraft.client.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.io.File;

/** Used only by the automated client run: logs where this player stands on the deck and saves screenshots. */
public final class ClientTest {
    private ClientTest() {}
    private static int t, shots, c, hook, wheel, leaps, dead;
    private static void shot(Minecraft mc, String what, int n) { Screenshot.grab(new File("."), String.format("%s_%s_%03d.png", mc.getUser().getName(), what, n), mc.getMainRenderTarget(), x -> {}); }
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        // press Respawn two seconds after dying, like a player would
        if (mc.player.isDeadOrDying()) { if (++dead == 40) { mc.player.respawn(); System.out.println("[CLIENTTEST] pressed Respawn"); } return; }
        dead = 0;
        if (mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.WinScreen)) mc.setScreen(null);
        t++; mc.options.pauseOnLostFocus = false;
        // hop for two seconds out of every twelve to test take-off from a moving deck
        mc.options.keyJump.setDown(t / 20 % 12 >= 8 && t / 20 % 12 < 10 && !mc.player.isSpectator());
        if (mc.player.getMainHandItem().is(com.raftime.endlessocean.Reg.PADDLE.get()) && c < 420) {
            c++; mc.options.keyJump.setDown(false); mc.player.setXRot(c < 60 || c >= 260 && c < 340 ? 0 : 15);
            mc.options.setCameraType(c < 100 || c >= 200 && c < 300 ? CameraType.FIRST_PERSON : c < 150 || c >= 300 && c < 360 ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK);
            mc.options.keyUse.setDown(c >= 180 && c < 410);
            if (c == 80 || c == 140 || c == 175 || c >= 230 && c < 300 && c % 11 == 0 || c == 340 || c == 350 || c == 400) Screenshot.grab(new File("."), String.format("%s_paddle_%03d.png", mc.getUser().getName(), c), mc.getMainRenderTarget(), x -> {});
            if (c == 419) mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if (com.raftime.endlessocean.entity.HookEntity.castBy(mc.player) != null && hook < 300) {
            hook++; mc.options.keyJump.setDown(false); mc.player.setXRot(12);
            mc.options.setCameraType(hook < 50 || hook >= 170 ? CameraType.FIRST_PERSON : hook < 110 ? CameraType.THIRD_PERSON_BACK : CameraType.THIRD_PERSON_FRONT);
            mc.options.keyUse.setDown(hook >= 180);
            if (hook % 20 == 15 || hook > 180 && hook % 4 == 0) shot(mc, "hook", hook);
        } else if (CrewPoses.wheel(mc.player) != null && wheel < 300) {
            wheel++; mc.options.keyUse.setDown(false); mc.options.keyJump.setDown(false); mc.player.setXRot(wheel < 90 ? 15 : wheel < 160 ? 35 : 10);
            mc.options.setCameraType(wheel < 160 ? CameraType.FIRST_PERSON : wheel < 230 ? CameraType.THIRD_PERSON_BACK : CameraType.THIRD_PERSON_FRONT);
            if (wheel % 20 == 15) shot(mc, "wheel", wheel);
            if (wheel == 299) mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if (mc.player.isSpectator()) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (mc.player.isSpectator() && t % 60 == 0 && shots < 200) shot(mc, "view", shots);
        if (mc.player.isSpectator()) for (var x : mc.level.entitiesForRendering()) if (x.getY() > 58 && net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath().equals("the_leviathan")) {
            Vec3 to = x.getBoundingBox().getCenter().subtract(mc.player.getEyePosition());
            mc.player.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z))); mc.player.setXRot((float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()))); mc.player.yRotO = mc.player.getYRot(); mc.player.xRotO = mc.player.getXRot();
            if (t % 3 == 0 && leaps < 160) { System.out.println("[CLIENTTEST] leap " + leaps + " at " + x.position() + " box " + x.getBbWidth() + "x" + x.getBbHeight() + " from " + to.length()); shot(mc, "leap", leaps++); }
        }
        ClientState.Seen own = ClientState.mine(); var s = own == null ? null : own.sub();
        if (t % 20 == 0) { Vec3 p = s == null ? null : Ships.toLocal(s.logicalPose(), mc.player.position()).subtract(Vec3.atLowerCornerOf(own.is.core())); System.out.println("[CLIENTTEST] t=" + t / 20 + " fps=" + mc.getFps() + " ship=" + (s != null) + " local=" + p + " world=" + mc.player.position() + " speed=" + (own == null ? 0 : own.speed) + " ground=" + mc.player.onGround() + " screen=" + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName())); }
        if (t % 20 == 0) System.out.println("[CLIENTTEST] sound " + com.raftime.endlessocean.client.sound.Soundscape.report());
        if (t % Integer.getInteger("endlessocean.shotEvery", 160) == 0) Screenshot.grab(new File("."), String.format("%s_%03d.png", mc.getUser().getName(), shots++), mc.getMainRenderTarget(), c -> {});
    }
}
