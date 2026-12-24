package com.raftime.endlessocean;

import com.raftime.endlessocean.crew.*;
import com.raftime.endlessocean.net.Net;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.test.ShipTest;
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
        Fleet.init(); Ghosts.init();
        bus.addListener(Net::register); bus.addListener(CrewNet::register);
        mod.registerConfig(ModConfig.Type.COMMON, EOConfig.COMMON);
        mod.registerConfig(ModConfig.Type.CLIENT, EOConfig.CLIENT);
        mod.registerConfig(ModConfig.Type.COMMON, CrewConfig.SPEC, "endlessocean-crews.toml");
        NeoForge.EVENT_BUS.register(Voyage.class);
        NeoForge.EVENT_BUS.register(Crews.class);
        NeoForge.EVENT_BUS.register(RaftCommand.class);
        NeoForge.EVENT_BUS.addListener(ShipPhysics::onPhysics); NeoForge.EVENT_BUS.addListener(ShipPhysics::afterPhysics);
        if (Boolean.getBoolean("endlessocean.isletest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.IsleTest.class);
        if (Boolean.getBoolean("endlessocean.shiptest")) NeoForge.EVENT_BUS.register(ShipTest.class);
        if (Boolean.getBoolean("endlessocean.crewtest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.CrewTest.class);
    }
}
