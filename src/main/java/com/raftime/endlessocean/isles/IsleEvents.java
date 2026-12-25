package com.raftime.endlessocean.isles;

import com.raftime.endlessocean.isles.build.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Spawn on the start island's beach, and islands drawn ahead of the ships that sail toward them. */
public final class IsleEvents {
    private IsleEvents() {}
    @SubscribeEvent
    public static void spawn(LevelEvent.CreateSpawnPosition e) {
        if (!(e.getLevel() instanceof ServerLevel l)) return; Atlas a = Isles.of(l); if (a == null || a.start() == null) return;
        for (Isle.Place p : a.start().places(Anchor.SPAWN)) { e.getSettings().setSpawn(p.pos(), 0); l.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(2, l.getServer()); e.setCanceled(true); Isles.LOG.info("[Isles] spawn on the beach at {}", p.pos()); return; } // two blocks: ten would put people in the water
    }
    @SubscribeEvent
    public static void ahead(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || l.getGameTime() % 100 != 0 || l.players().isEmpty()) return; Atlas a = Isles.of(l); if (a == null) return;
        for (ServerPlayer p : l.players()) { BlockPos b = p.blockPosition(); for (Isle i : a.near(b.getX(), b.getZ(), 1500)) i.prepare(); }
    }
}
