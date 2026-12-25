package com.raftime.endlessocean.session;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Weather of the ocean and the state of a fight with the Leviathan: what must survive a restart and belongs to no ship. */
public class SeaData extends SavedData {
    public enum Phase { NONE, EMERGING, COMBAT, DYING }

    /** Counts only ticks with someone in the ocean. Every schedule uses this clock, never wall time. */
    public long activeTicks;
    // weather
    public long nextStorm = -1, stormStart = -1, rogueAt = -1; public int stormPeak; public double stormHeight = 4; public boolean bossStorm, stormCalled;
    // the Leviathan
    public Phase phase = Phase.NONE; public long phaseStart; public UUID bossId, arena; public Vec3 portalPos = Vec3.ZERO, exitPos = Vec3.ZERO; public double bossHealth = -1; public int beaten; /** The fight is the temple guardian's. */ public boolean temple;

    public static SeaData get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(SeaData::new, SeaData::load, null), "endlessocean_sea"); }

    private static void put(CompoundTag t, String k, Vec3 v) { t.putDouble(k + "X", v.x); t.putDouble(k + "Y", v.y); t.putDouble(k + "Z", v.z); }
    private static Vec3 get(CompoundTag t, String k) { return new Vec3(t.getDouble(k + "X"), t.getDouble(k + "Y"), t.getDouble(k + "Z")); }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
        t.putLong("active", activeTicks); t.putLong("nextStorm", nextStorm); t.putLong("stormStart", stormStart); t.putLong("rogueAt", rogueAt); t.putInt("stormPeak", stormPeak); t.putDouble("stormHeight", stormHeight); t.putBoolean("bossStorm", bossStorm); t.putBoolean("stormCalled", stormCalled);
        t.putString("phase", phase.name()); t.putLong("phaseStart", phaseStart); if (bossId != null) t.putUUID("boss", bossId); if (arena != null) t.putUUID("arena", arena); put(t, "portal", portalPos); put(t, "exit", exitPos); t.putDouble("bossHealth", bossHealth); t.putInt("beaten", beaten); t.putBoolean("temple", temple);
        return t;
    }
    public static SeaData load(CompoundTag t, HolderLookup.Provider p) {
        SeaData d = new SeaData();
        d.activeTicks = t.getLong("active"); d.nextStorm = t.getLong("nextStorm"); d.stormStart = t.getLong("stormStart"); d.rogueAt = t.getLong("rogueAt"); d.stormPeak = t.getInt("stormPeak"); d.stormHeight = t.getDouble("stormHeight"); d.bossStorm = t.getBoolean("bossStorm"); d.stormCalled = t.getBoolean("stormCalled");
        try { d.phase = Phase.valueOf(t.getString("phase")); } catch (IllegalArgumentException e) { d.phase = Phase.NONE; }
        d.phaseStart = t.getLong("phaseStart"); if (t.hasUUID("boss")) d.bossId = t.getUUID("boss"); if (t.hasUUID("arena")) d.arena = t.getUUID("arena"); d.portalPos = get(t, "portal"); d.exitPos = get(t, "exit"); d.bossHealth = t.getDouble("bossHealth"); d.beaten = t.getInt("beaten"); d.temple = t.getBoolean("temple");
        return d;
    }
}
