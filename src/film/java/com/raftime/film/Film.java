package com.raftime.film;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

/** The film crew: a second mod that only exists in the recording run. Nothing of it is in the released jar. */
@Mod("eofilm")
public final class Film {
    public Film(IEventBus bus) {
        if (System.getProperty("endlessocean.film") == null || FMLEnvironment.dist.isDedicatedServer()) return;
        bus.addListener(Hat::layers); if (System.getProperty("endlessocean.film").equals("clip2")) NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre e) -> e.setCanceled(true)); /* the captain's hat stood in the picture */ NeoForge.EVENT_BUS.addListener(Reel::before); NeoForge.EVENT_BUS.addListener(Reel::after); NeoForge.EVENT_BUS.addListener(Village::after); NeoForge.EVENT_BUS.addListener(Village::gui); NeoForge.EVENT_BUS.addListener(Village::box); NeoForge.EVENT_BUS.addListener(Reel::fov);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, Reel::serverTick); NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, Reel::serverDone); NeoForge.EVENT_BUS.addListener(Stage::tick);
    }
}
