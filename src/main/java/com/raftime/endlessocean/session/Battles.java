package com.raftime.endlessocean.session;

import com.raftime.endlessocean.boss.Encounter;
import com.raftime.endlessocean.net.Net;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

/** Tells each player's game when the fight with the guardian of the End temple begins and ends for them, for the music. Pirates have CrewNet.Battle. */
public final class Battles {
    private Battles() {}
    private static final Set<UUID> FIGHTING = new HashSet<>(); private static int leapt = 99;
    public static void clear() { FIGHTING.clear(); leapt = 99; }
    /** The guardian breaks the surface; ticks: until it falls back. */
    public static void leviathanLeaps(ServerLevel l, int ticks) { leapt = 0; }
    public static void tick(MinecraftServer s) {
        FIGHTING.removeIf(u -> s.getPlayerList().getPlayer(u) == null); boolean leap = leapt < 10; if (leapt < 99) leapt++;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) { boolean on = Encounter.fighting(p); if (on == FIGHTING.contains(p.getUUID())) continue; if (on) FIGHTING.add(p.getUUID()); else FIGHTING.remove(p.getUUID()); PacketDistributor.sendToPlayer(p, new Net.Fight(on, on && leap)); }
    }
}
