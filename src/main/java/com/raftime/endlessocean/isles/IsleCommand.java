package com.raftime.endlessocean.isles;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.*;

/** /isles find NAME: where the nearest island of a design lies, for operators. Asks the chart only and draws nothing. */
public final class IsleCommand {
    private IsleCommand() {}
    private static String bare(Layout l) { return l.key().substring(l.key().indexOf('/') + 1); }
    /** The nearest island with this design within 24,000 blocks, or null. */
    public static Isle nearest(ServerLevel l, BlockPos from, String name) {
        for (int far : new int[]{6000, 24000}) { Isle i = Isles.near(l, from, far).stream().filter(q -> name.equalsIgnoreCase(bare(q.plan()))).min(Comparator.comparingDouble(q -> Math.hypot(q.x - from.getX(), q.z - from.getZ()))).orElse(null); if (i != null) return i; } return null;
    }
    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("isles").requires(s -> s.hasPermission(2)).then(Commands.literal("find").then(Commands.argument("name", StringArgumentType.word())
            .suggests((c, b) -> { String s = b.getRemainingLowerCase(); Layouts.game().keys().stream().map(k -> k.substring(k.indexOf('/') + 1)).distinct().filter(k -> k.contains(s)).sorted().forEach(b::suggest); return b.buildFuture(); })
            .executes(c -> { String n = StringArgumentType.getString(c, "name"); Isle i = nearest(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()), n); if (i == null) { c.getSource().sendFailure(Component.literal("No island of that name within 24,000 blocks.")); return 0; }
                c.getSource().sendSuccess(() -> Component.literal(i.plan().title() + " lies at " + i.x + " " + i.z), false); return 1; }))));
    }
}
