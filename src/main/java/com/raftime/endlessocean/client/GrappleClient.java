package com.raftime.endlessocean.client;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.grapple.*;
import com.raftime.endlessocean.item.HookItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.*;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;

/** The keys of the grapple: use to wind in, sneak to let out rope, jump to let go. All three are the game's own, so they follow the player's bindings. */
@EventBusSubscriber(modid = EndlessOcean.ID, value = Dist.CLIENT)
public final class GrappleClient {
    private GrappleClient() {}
    private static int hint;

    // after everybody who takes keys away, such as the wheel
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void keys(MovementInputUpdateEvent e) {
        if (!(e.getEntity() instanceof LocalPlayer p)) return; Rider r = Grapple.mine;
        if (r == null || r.p != p) Grapple.mine = r = new Rider(p, (h, length, over) -> PacketDistributor.sendToServer(new Grapple.Rope(h.getId(), (float) length, over)));
        Input i = e.getInput(); double f = (i.up ? 1 : 0) - (i.down ? 1 : 0), l = (i.left ? 1 : 0) - (i.right ? 1 : 0), m = f != 0 && l != 0 ? Math.sqrt(0.5) : 1, y = Math.toRadians(p.getYRot()), s = Math.sin(y), c = Math.cos(y);
        r.leanX = (-s * f + c * l) * m; r.leanZ = (c * f + s * l) * m; r.jump = i.jumping; r.out = i.shiftKeyDown; r.reel = p.isUsingItem() && p.getUseItem().getItem() instanceof HookItem;
    }

    /** Said once, on the first bite ever, and kept up long enough to read. */
    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Rider r = Grapple.mine; Minecraft mc = Minecraft.getInstance(); if (r == null || mc.player != r.p || mc.isPaused()) return;
        if (r.bites > 0 && hint == 0 && EOConfig.HOOK_HINT.get()) { hint = 1; EOConfig.HOOK_HINT.set(false); EOConfig.HOOK_HINT.save(); }
        if (hint > 0 && hint < 130 && hint++ % 40 == 1) r.p.displayClientMessage(Component.translatable("endlessocean.hook.hint", mc.options.keyUse.getTranslatedKeyMessage(), mc.options.keyShift.getTranslatedKeyMessage(), mc.options.keyJump.getTranslatedKeyMessage()), true);
    }
    @SubscribeEvent public static void out(ClientPlayerNetworkEvent.LoggingOut e) { Grapple.mine = null; hint = 0; }
}
