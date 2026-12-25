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
        for (Isle.Place p : a.start().places(Anchor.SPAWN)) { e.getSettings().setSpawn(p.pos(), view(a, p.pos())); l.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(2, l.getServer()); e.setCanceled(true); Isles.LOG.info("[Isles] spawn on the beach at {}", p.pos()); return; } // two blocks: ten would put people in the water
    }
    /** The way a new player looks first: out over the widest stretch of open water, not at the cliff behind the beach. */
    private static float view(Atlas a, BlockPos p) {
        float best = 0; double most = -1;
        for (int k = 0; k < 24; k++) {
            double yaw = Math.toRadians(k * 15), free = 0; for (int r = 2; r <= 60; r += 2) { double g = a.ground((int) (p.getX() - Math.sin(yaw) * r), (int) (p.getZ() + Math.cos(yaw) * r)); if (g > p.getY() + 1.5) break; free += g < a.sea.level() - 1 ? 2 : 1; }
            if (free > most) { most = free; best = k * 15; }
        }
        return best;
    }
    /** The game uses that angle for respawning only, so the first arrival is turned by hand. */
    @SubscribeEvent
    public static void arrive(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.connection == null || Isles.of(p.serverLevel()) == null || p.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        if (p.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.LEAVE_GAME)) == 0) p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.serverLevel().getSharedSpawnAngle(), 0);
    }
    @SubscribeEvent
    public static void ahead(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || l.getGameTime() % 100 != 0 || l.players().isEmpty()) return; Atlas a = Isles.of(l); if (a == null) return;
        for (ServerPlayer p : l.players()) { BlockPos b = p.blockPosition(); for (Isle i : a.near(b.getX(), b.getZ(), 1500)) i.prepare(); }
        a.book.survey(l, l.players().stream().map(ServerPlayer::blockPosition).toList());
    }
}
