package com.raftime.endlessocean.session;

import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.raftime.endlessocean.boss.Encounter;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.ship.*;
import net.minecraft.commands.*;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /ship is for everyone and speaks about ships. /raft is for operators and moves the sea. */
public final class RaftCommand {
    private RaftCommand() {}
    private static int ok(CommandContext<CommandSourceStack> c, String s) { c.getSource().sendSuccess(() -> Component.literal(s), false); return 1; }
    private static int no(CommandContext<CommandSourceStack> c, String s) { c.getSource().sendFailure(Component.literal(s)); return 0; }
    private interface OnShip { int go(CommandContext<CommandSourceStack> c, ServerLevel l, Vessel v) throws CommandSyntaxException; }
    private interface AtSea { int go(CommandContext<CommandSourceStack> c, ServerLevel l, SeaData d) throws CommandSyntaxException; }
    /** The ship the caller stands on, or the nearest one. */
    private static com.mojang.brigadier.Command<CommandSourceStack> ship(OnShip r) {
        return c -> {
            ServerLevel l = c.getSource().getLevel(); Vessel v = c.getSource().getEntity() == null ? null : Fleet.under(c.getSource().getEntity());
            if (v == null) v = Fleet.of(l).near(l, c.getSource().getPosition(), 200).stream().findFirst().orElse(null);
            return v == null ? no(c, "There is no ship within 200 blocks.") : r.go(c, l, v);
        };
    }
    private static com.mojang.brigadier.Command<CommandSourceStack> sea(AtSea r) { return c -> { ServerLevel l = c.getSource().getServer().overworld(); return Ocean.of(l).active ? r.go(c, l, SeaData.get(l.getServer())) : no(c, "This world has no ocean of islands."); }; }
    private static LiteralArgumentBuilder<CommandSourceStack> op(String n) { return Commands.literal(n).requires(s -> s.hasPermission(2)); }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("ship")
            .then(Commands.literal("info").executes(ship((c, l, v) -> ok(c, describe(l, v)))))
            .then(Commands.literal("list").executes(c -> { ServerLevel l = c.getSource().getLevel(); boolean all = c.getSource().hasPermission(2); StringBuilder b = new StringBuilder(); for (Vessel v : all ? Fleet.of(l).all() : Fleet.of(l).ownedBy(c.getSource().getPlayerOrException().getUUID())) b.append(b.isEmpty() ? "" : "\n").append(line(l, v)); return ok(c, b.isEmpty() ? "No ships." : b.toString()); }))
            .then(Commands.literal("name").then(Commands.argument("name", StringArgumentType.greedyString()).executes(ship((c, l, v) -> !Diplomacy.maySteer(v, c.getSource().getPlayerOrException()) ? no(c, "This is not your ship.") : Fleet.rename(l, v, StringArgumentType.getString(c, "name")) ? ok(c, "She is now called " + v.name + ".") : no(c, "This ship cannot be named.")))))
            .then(op("store").executes(ship((c, l, v) -> bench(c, v, false))))
            .then(op("summon").then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> { String n = StringArgumentType.getString(c, "name"); for (Vessel v : Port.ships(c.getSource().getPlayerOrException())) if (n.equalsIgnoreCase(Fleet.title(v).getString())) return bench(c, v, true); return no(c, "You have no ship of that name."); })))
            .then(op("launch").executes(c -> { ServerPlayer p = c.getSource().getPlayerOrException(); BlockPos b = Shipyard.berth(p.serverLevel(), p.position()); return b != null && Shipyard.launch(p.serverLevel(), b, p.getDirection(), p) != null ? ok(c, "Launched.") : no(c, "No clear water close by."); }))
            .then(op("hole").executes(ship((c, l, v) -> { BlockPos b = c.getSource().getPlayerOrException().getOnPos(); return Fleet.at(l, b) == v && !b.equals(v.core) && l.destroyBlock(b, false) ? ok(c, "Knocked out the block below you.") : no(c, "Stand on a block of the ship."); })))
            .then(op("fit").executes(ship((c, l, v) -> { ServerPlayer p = c.getSource().getPlayerOrException(); return Fittings.fit(l, v, p.getMainHandItem()) ? ok(c, "Fitted.") : no(c, "Hold a Netherite Reinforced Hull; the ship must not have one yet."); })))
            .then(op("strip").executes(ship((c, l, v) -> { var s = Fittings.strip(l, v); if (s.isEmpty()) return no(c, "Nothing is fitted."); ServerPlayer p = c.getSource().getPlayerOrException(); if (!p.getInventory().add(s)) p.drop(s, false); return ok(c, "Taken off."); })))
            .then(op("papers").then(Commands.argument("kind", StringArgumentType.word()).suggests((c, b) -> { for (Upgrades.Kind k : Upgrades.Kind.values()) b.suggest(k.id); return b.buildFuture(); }).then(Commands.argument("count", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0)).executes(ship((c, l, v) -> {
                for (Upgrades.Kind k : Upgrades.Kind.values()) if (k.id.equals(StringArgumentType.getString(c, "kind"))) { int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "count"); Upgrades.set(l, v, k, n); return ok(c, String.format(java.util.Locale.ROOT, "%d papers: +%.2f%%.", n, 100 * Upgrades.bonus(k, n))); } return no(c, "There are speed, cannon_damage, hull and crew."); })))))
            .then(op("flood").then(Commands.argument("share", DoubleArgumentType.doubleArg(0, 1)).executes(ship((c, l, v) -> { v.water = v.hold() * DoubleArgumentType.getDouble(c, "share"); return ok(c, String.format("%.0f of %.0f blocks of water aboard.", v.water, v.hold())); }))))
            .then(op("sink").executes(ship((c, l, v) -> { var s = v.sub(l); if (s == null) return no(c, "Not loaded."); Flooding.founder(l, v, s); return ok(c, "She is going down."); })))
            .then(op("repair").executes(ship((c, l, v) -> { int n = v.damage.size(); for (long k : v.damage.keySet().toLongArray()) ShipDurability.repair(l, BlockPos.of(k), 1e9f); v.water = v.lost = 0; return ok(c, "Repaired " + n + " blocks and pumped the hold dry. Missing blocks have to be placed by hand: " + v.holes.size() + " holes."); })))
            .then(op("give").then(Commands.argument("player", EntityArgument.player()).executes(ship((c, l, v) -> { ServerPlayer p = EntityArgument.getPlayer(c, "player"); if (v.kind != Vessel.Kind.CREWED) return no(c, "Nobody can own this one."); v.owner = p.getUUID(); v.ownerName = p.getGameProfile().getName(); return ok(c, "She now belongs to " + v.ownerName + "."); }))))
            .then(op("board").executes(ship((c, l, v) -> ShipSpots.toShip(c.getSource().getPlayerOrException(), l, v, false) ? ok(c, "Aboard.") : no(c, "She is not afloat.")))));
        e.getDispatcher().register(op("raft")
            .then(Commands.literal("storm").executes(sea((c, l, d) -> { if (d.bossStorm) return no(c, "The Leviathan already owns the weather."); Weather.begin(d, l.random); return ok(c, "A natural storm is building."); })))
            .then(Commands.literal("calm").executes(sea((c, l, d) -> { if (d.bossStorm) return no(c, "The boss storm ends with the boss."); Weather.end(d, l.random); return ok(c, "The storm is passing."); })))
            .then(Commands.literal("wave").executes(sea((c, l, d) -> wave(c, l, d, 16))).then(Commands.argument("height", DoubleArgumentType.doubleArg(2, 25)).executes(sea((c, l, d) -> wave(c, l, d, DoubleArgumentType.getDouble(c, "height"))))))
            .then(Commands.literal("lightning").executes(ship((c, l, v) -> StormDanger.aim(l, SeaData.get(l.getServer()), v) ? ok(c, "Lightning is gathering over the ship.") : no(c, "Lightning is already gathering."))))
            .then(Commands.literal("gust").executes(sea((c, l, d) -> { StormDanger.gust(l, d, 1); return ok(c, "A gust is coming."); })))
            .then(Commands.literal("boss").executes(sea((c, l, d) -> c.getSource().getPlayer() != null && com.raftime.endlessocean.boss.Temple.wake(l, d, c.getSource().getPlayer()) ? ok(c, "It wakes.") : no(c, "Only the guardian of the End temple can be woken, by somebody in the sea around it, and only once it sleeps.")))
                .then(Commands.literal("end").executes(sea((c, l, d) -> Encounter.dismiss(l, d) ? ok(c, "It is gone.") : no(c, "It is not here.")))))
            .then(Commands.literal("crate").executes(sea((c, l, d) -> { Vec3 p = c.getSource().getPosition(); return Salvage.crate(l, p.add(Vec3.directionFromRotation(0, c.getSource().getRotation().y).scale(14))) != null ? ok(c, "A crate drifts ahead of you.") : no(c, "There is no open sea 14 blocks ahead of you."); })))
            .then(Commands.literal("intro").executes(c -> intro(c, c.getSource().getPlayerOrException())).then(Commands.argument("player", EntityArgument.player()).executes(c -> intro(c, EntityArgument.getPlayer(c, "player")))))
            .then(Commands.literal("debug").executes(sea(RaftCommand::debug))));
    }

    private static int intro(CommandContext<CommandSourceStack> c, ServerPlayer p) { if (!Intro.allowed()) return no(c, "The film is switched off for this run."); Intro.show(p); return ok(c, "The opening film plays for " + p.getScoreboardName() + "."); }

    /** Gives an order at the nearest Port Bench within reach. */
    private static int bench(CommandContext<CommandSourceStack> c, Vessel v, boolean summon) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException(); BlockPos at = BlockPos.findClosestMatch(p.blockPosition(), 6, 4, q -> p.serverLevel().getBlockState(q).is(com.raftime.endlessocean.Reg.PORT_BENCH.get())).orElse(null); if (at == null) return no(c, "Stand by a Port Bench.");
        Component no = Port.order(p, at, v.id, summon); if (no != null) { c.getSource().sendFailure(no); return 0; } return ok(c, "Under way.");
    }

    private static String line(ServerLevel l, Vessel v) { return String.format("%s (%s%s) at %.0f, %.0f%s", Fleet.title(v).getString(), v.kind.name().toLowerCase(java.util.Locale.ROOT), v.ownerName.isEmpty() ? "" : ", " + v.ownerName, v.at.x, v.at.z, v.sinking ? ", sinking" : v.loaded(l) ? "" : ", far away"); }
    private static String describe(ServerLevel l, Vessel v) {
        var s = v.sub(l); if (s == null) return line(l, v);
        return line(l, v) + String.format("\n%d blocks, weight %.0f, sails %.1f, speed %.1f of %.1f, lean %.0f degrees", Ships.profile(s).blocks, v.mass(), v.sailPower(), v.speed(), Motion.cruise(Math.max(4, v.size() + v.water / Motion.BLOCK), v.sailPower()), Math.toDegrees(v.motion.tilt))
            + String.format("\nwater %.0f of %.0f blocks, %d holes, %d damaged blocks, anchor %s, pull %.0f", v.water, v.hold(), v.holes.size(), v.damage.size(), v.holding ? "holding" : v.anchorDown ? "falling" : "up", v.motion.tension);
    }

    private static int wave(CommandContext<CommandSourceStack> c, ServerLevel l, SeaData d, double h) {
        if (!Weather.naturalStorm(d) || d.bossStorm) return no(c, "Rogue waves only occur during natural storms. Use /raft storm first.");
        WaveState s = Ocean.of(l).state.copy();
        Weather.rogue(l, d, s, h); Ocean.of(l).state = s;
        return ok(c, "Rogue wave of " + h + " blocks approaching.");
    }

    private static int debug(CommandContext<CommandSourceStack> c, ServerLevel l, SeaData d) {
        WaveState s = Ocean.of(l).state; Vec3 w = Weather.wind(l);
        return ok(c, String.format("sea waves %.2f storm %.2f current (%.2f, %.2f) wind (%.2f, %.2f) next storm in %d s", s.waveHeight, s.storm, s.currentX, s.currentZ, w.x, w.z, d.stormStart >= 0 ? 0 : (d.nextStorm - d.activeTicks) / 20)
            + String.format("\n%d ships, %d loaded, Leviathan %s", Fleet.of(l).all().size(), Fleet.of(l).loaded(l).size(), d.phase) + String.format("\nserver tick %.2f ms, of it ships %.2f ms", l.getServer().getAverageTickTimeNanos() / 1e6, Fleet.cost));
    }
}
