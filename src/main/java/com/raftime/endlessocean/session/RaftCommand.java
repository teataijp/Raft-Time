package com.raftime.endlessocean.session;

import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.context.CommandContext;
import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.boss.Encounter;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.world.*;
import net.minecraft.commands.*;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class RaftCommand {
    private RaftCommand() {}
    private static int ok(CommandContext<CommandSourceStack> c, String s) { c.getSource().sendSuccess(() -> Component.literal(s), true); return 1; }
    private static int no(CommandContext<CommandSourceStack> c, String s) { c.getSource().sendFailure(Component.literal(s)); return 0; }
    private static AdventureData data(CommandContext<CommandSourceStack> c) { return AdventureData.get(c.getSource().getServer()); }
    private interface Run { int go(CommandContext<CommandSourceStack> c, ServerLevel l, AdventureData d) throws com.mojang.brigadier.exceptions.CommandSyntaxException; }
    /** Every testing command except start needs a started run. */
    private static com.mojang.brigadier.Command<CommandSourceStack> live(Run r) { return c -> data(c).started ? r.go(c, c.getSource().getServer().overworld(), data(c)) : no(c, "No run is active. Use /raft start first."); }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("raft").requires(s -> s.hasPermission(2))
            .then(Commands.literal("start").executes(c -> { Component err = Adventure.start(c.getSource().getServer()); if (err != null) { c.getSource().sendFailure(err); return 0; } return ok(c, "The voyage begins."); }))
            .then(Commands.literal("stop").executes(live((c, l, d) -> { d.stopped = true; d.setDirty(); return ok(c, "Run paused. Everything is kept; /raft resume continues it."); })))
            .then(Commands.literal("resume").executes(live((c, l, d) -> { d.stopped = false; d.setDirty(); return ok(c, "Run resumed."); })))
            .then(Commands.literal("return").executes(live((c, l, d) -> ShipSpots.toShip(c.getSource().getPlayerOrException(), false) ? ok(c, "Back aboard.") : no(c, "The ship is not loaded.")))
                .then(Commands.argument("players", EntityArgument.players()).executes(live((c, l, d) -> { int n = 0; for (ServerPlayer p : EntityArgument.getPlayers(c, "players")) if (ShipSpots.toShip(p, false)) n++; return ok(c, n + " returned aboard."); }))))
            .then(Commands.literal("storm").executes(live((c, l, d) -> { if (d.bossStorm) return no(c, "The Leviathan already owns the weather."); Weather.begin(d, l.random); return ok(c, "A natural storm is building."); })))
            .then(Commands.literal("calm").executes(live((c, l, d) -> { if (d.bossStorm) return no(c, "The boss storm ends with the boss."); Weather.end(d, l.random); return ok(c, "The storm is passing."); })))
            .then(Commands.literal("wave").executes(live((c, l, d) -> wave(c, l, d, 16))).then(Commands.argument("height", DoubleArgumentType.doubleArg(2, 25)).executes(live((c, l, d) -> wave(c, l, d, DoubleArgumentType.getDouble(c, "height"))))))
            .then(Commands.literal("lightning").executes(live((c, l, d) -> StormDanger.aim(l, d) ? ok(c, "Lightning is gathering over the ship.") : no(c, "The ship is not loaded, or lightning is already gathering."))))
            .then(Commands.literal("gust").executes(live((c, l, d) -> { StormDanger.gust(l, d, 1); return ok(c, "A gust is coming."); })))
            .then(Commands.literal("repair").executes(live((c, l, d) -> { int n = d.damage.size(); for (long k : d.damage.keySet().toLongArray()) ShipDurability.repair(l, BlockPos.of(k), 1e9f); return ok(c, "Repaired " + n + " damaged blocks."); })))
            .then(Commands.literal("spawnwreck").executes(live((c, l, d) -> { Vec3 p = c.getSource().getPosition(); String k = WreckBuilder.placeNow(l, BlockPos.containing(p.x, 0, p.z).relative(net.minecraft.core.Direction.fromYRot(c.getSource().getRotation().y), 24)); return ok(c, "Placed a sunken " + k + " ahead."); })))
            .then(Commands.literal("spawnship").executes(live((c, l, d) -> { Vec3 p = c.getSource().getPosition(); var s = Derelicts.spawn(l, d, p.add(Vec3.directionFromRotation(0, c.getSource().getRotation().y).scale(28)), l.random); return s != null ? ok(c, "A derelict drifts ahead.") : no(c, "No room for a derelict there."); })))
            .then(Commands.literal("boss").executes(live((c, l, d) -> { Vec3 p = c.getSource().getPosition(); return Encounter.begin(l, d, p, BlockPos.ZERO) ? ok(c, "It wakes.") : no(c, "An encounter already ran, or there is no safe deep water nearby."); })))
            .then(Commands.literal("victory").executes(live((c, l, d) -> Encounter.forceVictory(l, d) ? ok(c, "Victory saved. The gate is forming.") : no(c, "Victory was already recorded."))))
            .then(Commands.literal("debug").executes(live(RaftCommand::debug))));
    }

    private static int wave(CommandContext<CommandSourceStack> c, ServerLevel l, AdventureData d, double h) {
        if (!Weather.naturalStorm(d) || d.bossStorm) return no(c, "Rogue waves only occur during natural storms. Use /raft storm first.");
        WaveState s = Ocean.of(l).state.copy();
        Weather.rogue(l, d, s, h); Ocean.of(l).state = s;
        return ok(c, "Rogue wave of " + h + " blocks approaching.");
    }

    private static int debug(CommandContext<CommandSourceStack> c, ServerLevel l, AdventureData d) {
        var ship = Ships.byId(l, d.shipId); WaveState s = Ocean.of(l).state;
        Vec3 w = ship == null ? null : Ships.worldCenter(l, d.corePos);
        String out = "ship " + (ship == null ? "not loaded" : String.format("(%.1f, %.1f, %.1f) blocks %d speed %.2f rudder %.2f anchor %.2f", w.x, w.y, w.z, Ships.profile(ship).blocks, d.speed, d.rudder, d.anchorProgress))
            + String.format("\nsea waves %.2f storm %.2f current (%.2f, %.2f) next storm in %d s", s.waveHeight, s.storm, s.currentX, s.currentZ, d.stormStart >= 0 ? 0 : (d.nextStorm - d.activeTicks) / 20)
            + String.format("\nrun active %d s, distance %.0f, phase %s, derelicts %d, damaged blocks %d", d.activeTicks / 20, w == null ? 0 : Math.hypot(w.x - d.spawnX, w.z - d.spawnZ), d.phase, d.derelicts.size(), d.damage.size())
            + String.format("\nserver tick %.2f ms", l.getServer().getAverageTickTimeNanos() / 1e6);
        c.getSource().sendSuccess(() -> Component.literal(out), false);
        return 1;
    }
}
