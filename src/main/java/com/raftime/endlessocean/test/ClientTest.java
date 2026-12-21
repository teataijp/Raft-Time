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
    private static int t, shots;
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.WinScreen)) mc.setScreen(null);
        t++; mc.options.pauseOnLostFocus = false;
        // hop for two seconds out of every twelve to test take-off from a moving deck
        mc.options.keyJump.setDown(t / 20 % 12 >= 8 && t / 20 % 12 < 10 && !mc.player.isSpectator());
        var s = ClientState.clientShip();
        if (t % 20 == 0) { Vec3 p = s == null ? null : Ships.toLocal(s.logicalPose(), mc.player.position()).subtract(Vec3.atLowerCornerOf(ClientState.core)); System.out.println("[CLIENTTEST] t=" + t / 20 + " fps=" + mc.getFps() + " ship=" + (s != null) + " local=" + p + " world=" + mc.player.position() + " speed=" + ClientState.speed + " ground=" + mc.player.onGround() + " screen=" + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName())); }
        if (t % Integer.getInteger("endlessocean.shotEvery", 160) == 0) Screenshot.grab(new File("."), String.format("%s_%03d.png", mc.getUser().getName(), shots++), mc.getMainRenderTarget(), c -> {});
    }
}
