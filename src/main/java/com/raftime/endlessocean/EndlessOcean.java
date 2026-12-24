package com.raftime.endlessocean;

import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.ShipPhysics;
import com.raftime.endlessocean.test.SelfTest;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(EndlessOcean.ID)
public final class EndlessOcean {
    public static final String ID = "endlessocean";
    public EndlessOcean(IEventBus bus, ModContainer mod) {
        Reg.init(bus);
        Adventure.init();
        bus.addListener(Net::register);
        mod.registerConfig(ModConfig.Type.COMMON, EOConfig.COMMON);
        mod.registerConfig(ModConfig.Type.CLIENT, EOConfig.CLIENT);
        NeoForge.EVENT_BUS.register(Adventure.class);
        NeoForge.EVENT_BUS.register(RaftCommand.class);
        NeoForge.EVENT_BUS.addListener(ShipPhysics::onPhysics);
        if (Boolean.getBoolean("endlessocean.audiodemo")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.AudioDemo.class);
        if (Boolean.getBoolean("endlessocean.demo")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.Demo.class);
        if (Boolean.getBoolean("endlessocean.isletest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.IsleTest.class);
        if (Boolean.getBoolean("endlessocean.packreport")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.PackReport.class);
        if (Boolean.getBoolean("endlessocean.selftest")) NeoForge.EVENT_BUS.register(SelfTest.class);
    }
}
