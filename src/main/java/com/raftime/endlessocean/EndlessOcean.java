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
        Reg.init(bus); com.raftime.endlessocean.echo.EchoReg.init(bus); NeoForge.EVENT_BUS.register(com.raftime.endlessocean.echo.EchoReg.class);
        if (Boolean.getBoolean("endlessocean.peopletest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.PeopleTest.class);
        if (Boolean.getBoolean("endlessocean.echotest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.EchoTest.class);
        Fleet.init(); Raiders.init(); com.raftime.endlessocean.isles.settle.Residents.register(bus); NeoForge.EVENT_BUS.register(com.raftime.endlessocean.isles.settle.Residents.class); NeoForge.EVENT_BUS.register(com.raftime.endlessocean.isles.settle.Market.class);
        bus.addListener(Net::register); bus.addListener(com.raftime.endlessocean.net.IntroNet::register); NeoForge.EVENT_BUS.register(Intro.class); bus.addListener(CrewNet::register); bus.addListener(com.raftime.endlessocean.skill.SkillNet::register); ShipMenu.TYPES.register(bus); com.raftime.endlessocean.loot.CoinLoot.TYPES.register(bus); Berths.init(); bus.addListener(com.raftime.endlessocean.net.PortNet::register); com.raftime.endlessocean.boss.TempleStorm.register(bus); com.raftime.endlessocean.boss.Temple.init();
        com.raftime.endlessocean.nether.NetherSea.init(); NeoForge.EVENT_BUS.register(com.raftime.endlessocean.nether.NetherSea.class);
        if (System.getProperty("endlessocean.configtest") != null) { com.raftime.endlessocean.test.ConfigTest.before(); NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.ConfigTest.class); }
        bus.addListener(ConfigUpkeep::loaded); mod.registerConfig(ModConfig.Type.COMMON, EOConfig.COMMON);
        mod.registerConfig(ModConfig.Type.CLIENT, EOConfig.CLIENT);
        mod.registerConfig(ModConfig.Type.COMMON, CrewConfig.SPEC, "endlessocean-crews.toml");
        NeoForge.EVENT_BUS.register(Voyage.class); Graves.init(); NeoForge.EVENT_BUS.register(Graves.class); NeoForge.EVENT_BUS.register(Serpents.class);
        NeoForge.EVENT_BUS.register(Crews.class); NeoForge.EVENT_BUS.register(Berths.class); NeoForge.EVENT_BUS.register(com.raftime.endlessocean.skill.Skills.class); NeoForge.EVENT_BUS.register(com.raftime.endlessocean.skill.Events.class);
        NeoForge.EVENT_BUS.register(RaftCommand.class);
        NeoForge.EVENT_BUS.register(com.raftime.endlessocean.isles.IsleEvents.class); NeoForge.EVENT_BUS.register(com.raftime.endlessocean.isles.IsleCommand.class); NeoForge.EVENT_BUS.register(com.raftime.endlessocean.isles.Lamplighter.class); NeoForge.EVENT_BUS.register(com.raftime.endlessocean.isles.effects.IsleEffects.class); NeoForge.EVENT_BUS.register(com.raftime.endlessocean.temple.Temples.class);
        if (Boolean.getBoolean("endlessocean.templetest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.TempleTest.class);
        NeoForge.EVENT_BUS.addListener(ShipPhysics::onPhysics); NeoForge.EVENT_BUS.addListener(ShipPhysics::afterPhysics);
        if (Boolean.getBoolean("endlessocean.nethertest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.NetherTest.class);
        if (Boolean.getBoolean("endlessocean.leviathantest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.LeviathanTest.class);
        if (Boolean.getBoolean("endlessocean.settletest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.SettlementTest.class);
        if (Boolean.getBoolean("endlessocean.effecttest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.EffectTest.class);
        if (Boolean.getBoolean("endlessocean.isletest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.IsleTest.class);
        if (Boolean.getBoolean("endlessocean.oldworldtest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.OldWorldTest.class);
        if (Boolean.getBoolean("endlessocean.placetest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.PlaceTest.class);
        if (Boolean.getBoolean("endlessocean.maptest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.MapTest.class);
        if (Boolean.getBoolean("endlessocean.oddities")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.OddityTest.class);
        if (Boolean.getBoolean("endlessocean.packreport")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.PackReport.class);
        if (Boolean.getBoolean("endlessocean.trialtest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.TrialTest.class);
        if (Boolean.getBoolean("endlessocean.loottest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.LootTest.class);
        if (Boolean.getBoolean("endlessocean.respawntest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.RespawnTest.class);
        if (System.getProperty("endlessocean.gravetest") != null) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.GraveTest.class);
        if (Boolean.getBoolean("endlessocean.porttest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.PortTest.class);
        if (Boolean.getBoolean("endlessocean.shiptest")) NeoForge.EVENT_BUS.register(ShipTest.class);
        if (Boolean.getBoolean("endlessocean.grappletest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.GrappleTest.class);
        if (Boolean.getBoolean("endlessocean.salvagetest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.SalvageTest.class);
        if (Boolean.getBoolean("endlessocean.upgradetest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.UpgradeTest.class);
        if (Boolean.getBoolean("endlessocean.lamptest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.LampTest.class);
        if (Boolean.getBoolean("endlessocean.decktest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.DeckTest.class);
        if (Boolean.getBoolean("endlessocean.sailtest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.SailTest.class);
        if (Boolean.getBoolean("endlessocean.enemytest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.EnemyTest.class);
        if (Boolean.getBoolean("endlessocean.costtest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.CostTest.class);
        if (System.getProperty("endlessocean.scenes") != null) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.ClientDemo.class);
        if (Boolean.getBoolean("endlessocean.raidertest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.RaiderTest.class);
        if (Boolean.getBoolean("endlessocean.wheeltest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.WheelTest.class);
        if (Boolean.getBoolean("endlessocean.skilltest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.skill.SkillTest.class);
        if (Boolean.getBoolean("endlessocean.exchangetest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.ExchangeTest.class);
        if (Boolean.getBoolean("endlessocean.markettest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.MarketTest.class);
        if (Boolean.getBoolean("endlessocean.serpenttest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.SerpentTest.class);
        if (Boolean.getBoolean("endlessocean.crewtest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.CrewTest.class);
        if (Boolean.getBoolean("endlessocean.groundtest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.GroundTest.class);
        if (Boolean.getBoolean("endlessocean.leaftest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.LeafTest.class);
        if (Boolean.getBoolean("endlessocean.grovetest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.GroveTest.class);
        if (Boolean.getBoolean("endlessocean.introtest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.IntroTest.class);
        if (Boolean.getBoolean("endlessocean.newseatest")) NeoForge.EVENT_BUS.register(com.raftime.endlessocean.test.NewSeaTest.class);
    }
}
