package com.raftime.endlessocean.ship;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.lang.reflect.Method;
import java.util.*;

/** Who sails together: members of one FTB team when that mod is present, otherwise members of one vanilla scoreboard team. FTB Teams is reached by reflection, so nothing here needs it. */
public final class Teams {
    private Teams() {}
    private static boolean tried; private static Method api, manager, teamOf, members;

    private static boolean ready() {
        if (tried) return members != null; tried = true;
        if (!ModList.get().isLoaded("ftbteams")) return false;
        try {
            Class<?> a = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI"), in = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API"), m = Class.forName("dev.ftb.mods.ftbteams.api.TeamManager"), t = Class.forName("dev.ftb.mods.ftbteams.api.Team");
            api = a.getMethod("api"); manager = in.getMethod("getManager"); teamOf = m.getMethod("getTeamForPlayerID", UUID.class); members = t.getMethod("getMembers"); return true;
        } catch (ReflectiveOperationException | LinkageError e) { com.raftime.endlessocean.isles.Isles.LOG.warn("[Ships] FTB Teams is present but could not be read; vanilla teams are used instead", e); members = null; return false; }
    }

    /** The player and everybody in their team. */
    public static Set<UUID> mates(UUID player) {
        if (player == null) return Set.of();
        if (ready()) try { if (teamOf.invoke(manager.invoke(api.invoke(null)), player) instanceof Optional<?> o && o.isPresent()) { Set<UUID> out = new HashSet<>(); out.add(player); for (Object u : (Collection<?>) members.invoke(o.get())) if (u instanceof UUID id) out.add(id); return out; } }
        catch (ReflectiveOperationException | RuntimeException e) { return Set.of(player); }
        if (ready()) return Set.of(player);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer(); PlayerTeam t = team(server, player); if (t == null) return Set.of(player);
        Set<UUID> out = new HashSet<>(); out.add(player);
        for (String n : t.getPlayers()) { ServerPlayer p = server.getPlayerList().getPlayerByName(n); if (p != null) out.add(p.getUUID()); else if (server.getProfileCache() != null) server.getProfileCache().get(n).ifPresent(g -> out.add(g.getId())); }
        return out;
    }
    public static boolean allied(UUID a, UUID b) {
        if (a == null || b == null) return false; if (a.equals(b)) return true;
        if (ready()) return mates(a).contains(b);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer(); PlayerTeam t = team(server, a); return t != null && t == team(server, b);
    }
    private static PlayerTeam team(MinecraftServer server, UUID id) {
        if (server == null) return null; ServerPlayer p = server.getPlayerList().getPlayer(id);
        String name = p != null ? p.getScoreboardName() : server.getProfileCache() == null ? null : server.getProfileCache().get(id).map(com.mojang.authlib.GameProfile::getName).orElse(null);
        return name == null ? null : server.getScoreboard().getPlayersTeam(name);
    }
}
