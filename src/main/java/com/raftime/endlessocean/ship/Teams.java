package com.raftime.endlessocean.ship;

import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.*;

/** Who sails together: members of one FTB team when that mod is present, otherwise only the player themselves. Reached by reflection, so nothing here needs the mod. */
public final class Teams {
    private Teams() {}
    private static boolean tried; private static Method api, manager, teamOf, members;

    private static boolean ready() {
        if (tried) return members != null; tried = true;
        if (!ModList.get().isLoaded("ftbteams")) return false;
        try {
            Class<?> a = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI"), in = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API"), m = Class.forName("dev.ftb.mods.ftbteams.api.TeamManager"), t = Class.forName("dev.ftb.mods.ftbteams.api.Team");
            api = a.getMethod("api"); manager = in.getMethod("getManager"); teamOf = m.getMethod("getTeamForPlayerID", UUID.class); members = t.getMethod("getMembers"); return true;
        } catch (ReflectiveOperationException | LinkageError e) { com.raftime.endlessocean.isles.Isles.LOG.warn("[Ships] FTB Teams is present but could not be read; ships belong to single players", e); members = null; return false; }
    }

    /** The player and everybody in their team. */
    public static Set<UUID> mates(UUID player) {
        if (player == null) return Set.of();
        if (ready()) try { if (teamOf.invoke(manager.invoke(api.invoke(null)), player) instanceof Optional<?> o && o.isPresent()) { Set<UUID> out = new HashSet<>(); out.add(player); for (Object u : (Collection<?>) members.invoke(o.get())) if (u instanceof UUID id) out.add(id); return out; } }
        catch (ReflectiveOperationException | RuntimeException e) { return Set.of(player); }
        return Set.of(player);
    }
    public static boolean allied(UUID a, UUID b) { return a != null && b != null && (a.equals(b) || ready() && mates(a).contains(b)); }
}
