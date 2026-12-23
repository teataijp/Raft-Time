package com.raftime.endlessocean.session;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Everything about the run that must survive a restart and is not already stored in blocks or entities. */
public class AdventureData extends SavedData {
    public static final String ID = "endlessocean_adventure";

    public enum Phase { NONE, EMERGING, COMBAT, DYING, GATE, COMPLETE }

    public boolean started, stopped;
    public double spawnX, spawnZ;
    public UUID shipId;
    public BlockPos corePos = BlockPos.ZERO;
    public String shipName = "";
    public Vec3 shipAt = Vec3.ZERO;
    public final Set<UUID> participants = new HashSet<>();
    /** Counts only ticks with someone online. Every schedule uses this clock, never wall time. */
    public long activeTicks;

    // navigation
    public double speed, yawRate, rudder, heave;
    public boolean anchorDown;
    public float anchorProgress;
    public double anchorX, anchorZ, anchorYaw;

    // weather
    public long nextStorm = -1, stormStart = -1;
    public int stormPeak, stormTag;
    public double stormHeight = 4;
    public boolean stormRogue, bossStorm, stormCalled;
    public long rogueAt = -1;
    public double calmForce = 0;

    // structure
    public final Long2FloatOpenHashMap damage = new Long2FloatOpenHashMap();
    public final Map<UUID, Vec3> lastLocal = new HashMap<>();
    public final Set<String> claimedRolls = new HashSet<>();
    public final Set<UUID> derelicts = new HashSet<>();

    // finale
    public Phase phase = Phase.NONE;
    public UUID encounterId, bossId;
    public long phaseStart;
    public Vec3 portalPos = Vec3.ZERO, exitPos = Vec3.ZERO;
    public BlockPos ringCenter = BlockPos.ZERO;
    public boolean victorySaved, creditsShown;
    public Vec3 gatePos = Vec3.ZERO;
    public float gateYaw, gateWidth = 80, gateHeight = 60;
    public double bossHealth = -1;

    public static AdventureData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(AdventureData::new, AdventureData::load, null), ID);
    }

    /** A running, playable session: started and not paused by an operator. */
    public boolean running() { return started && !stopped; }

    private static void putVec(CompoundTag t, String k, Vec3 v) { t.putDouble(k + "X", v.x); t.putDouble(k + "Y", v.y); t.putDouble(k + "Z", v.z); }
    private static Vec3 getVec(CompoundTag t, String k) { return new Vec3(t.getDouble(k + "X"), t.getDouble(k + "Y"), t.getDouble(k + "Z")); }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
        t.putBoolean("started", started); t.putBoolean("stopped", stopped);
        t.putDouble("spawnX", spawnX); t.putDouble("spawnZ", spawnZ);
        if (shipId != null) t.putUUID("ship", shipId);
        t.putLong("core", corePos.asLong()); t.putString("name", shipName); t.putLong("active", activeTicks);
        t.putDouble("speed", speed); t.putDouble("yawRate", yawRate); t.putDouble("rudder", rudder);
        t.putBoolean("anchorDown", anchorDown); t.putFloat("anchorProgress", anchorProgress);
        t.putDouble("anchorX", anchorX); t.putDouble("anchorZ", anchorZ); t.putDouble("anchorYaw", anchorYaw);
        t.putLong("nextStorm", nextStorm); t.putLong("stormStart", stormStart); t.putInt("stormPeak", stormPeak);
        t.putDouble("stormHeight", stormHeight); t.putBoolean("stormRogue", stormRogue); t.putBoolean("bossStorm", bossStorm); t.putBoolean("stormCalled", stormCalled); t.putLong("rogueAt", rogueAt);
        ListTag people = new ListTag();
        for (UUID u : participants) people.add(NbtUtils.createUUID(u));
        t.put("participants", people);
        ListTag der = new ListTag();
        for (UUID u : derelicts) der.add(NbtUtils.createUUID(u));
        t.put("derelicts", der);
        ListTag local = new ListTag();
        lastLocal.forEach((u, v) -> { CompoundTag c = new CompoundTag(); c.putUUID("id", u); putVec(c, "p", v); local.add(c); });
        t.put("lastLocal", local);
        ListTag rolls = new ListTag();
        for (String s : claimedRolls) rolls.add(StringTag.valueOf(s));
        t.put("rolls", rolls);
        long[] dk = damage.keySet().toLongArray();
        int[] dv = new int[dk.length];
        for (int i = 0; i < dk.length; i++) dv[i] = Float.floatToIntBits(damage.get(dk[i]));
        t.putLongArray("damagePos", dk); t.putIntArray("damageVal", dv);
        t.putString("phase", phase.name()); t.putLong("phaseStart", phaseStart);
        if (encounterId != null) t.putUUID("encounter", encounterId);
        if (bossId != null) t.putUUID("boss", bossId);
        t.putDouble("bossHealth", bossHealth);
        putVec(t, "portal", portalPos); putVec(t, "exit", exitPos); t.putLong("ring", ringCenter.asLong());
        t.putBoolean("victory", victorySaved); t.putBoolean("credits", creditsShown);
        putVec(t, "gate", gatePos); putVec(t, "shipAt", shipAt); t.putFloat("gateYaw", gateYaw); t.putFloat("gateW", gateWidth); t.putFloat("gateH", gateHeight);
        return t;
    }

    public static AdventureData load(CompoundTag t, HolderLookup.Provider p) {
        AdventureData d = new AdventureData();
        d.started = t.getBoolean("started"); d.stopped = t.getBoolean("stopped");
        d.spawnX = t.getDouble("spawnX"); d.spawnZ = t.getDouble("spawnZ");
        if (t.hasUUID("ship")) d.shipId = t.getUUID("ship");
        d.corePos = BlockPos.of(t.getLong("core")); d.shipName = t.getString("name"); d.activeTicks = t.getLong("active");
        d.speed = t.getDouble("speed"); d.yawRate = t.getDouble("yawRate"); d.rudder = t.getDouble("rudder");
        d.anchorDown = t.getBoolean("anchorDown"); d.anchorProgress = t.getFloat("anchorProgress");
        d.anchorX = t.getDouble("anchorX"); d.anchorZ = t.getDouble("anchorZ"); d.anchorYaw = t.getDouble("anchorYaw");
        d.nextStorm = t.getLong("nextStorm"); d.stormStart = t.getLong("stormStart"); d.stormPeak = t.getInt("stormPeak");
        d.stormHeight = t.getDouble("stormHeight"); d.stormRogue = t.getBoolean("stormRogue"); d.bossStorm = t.getBoolean("bossStorm"); d.stormCalled = t.getBoolean("stormCalled"); d.rogueAt = t.getLong("rogueAt");
        for (Tag x : t.getList("participants", Tag.TAG_INT_ARRAY)) d.participants.add(NbtUtils.loadUUID(x));
        for (Tag x : t.getList("derelicts", Tag.TAG_INT_ARRAY)) d.derelicts.add(NbtUtils.loadUUID(x));
        for (Tag x : t.getList("lastLocal", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) x; d.lastLocal.put(c.getUUID("id"), getVec(c, "p")); }
        for (Tag x : t.getList("rolls", Tag.TAG_STRING)) d.claimedRolls.add(x.getAsString());
        long[] dk = t.getLongArray("damagePos"); int[] dv = t.getIntArray("damageVal");
        for (int i = 0; i < Math.min(dk.length, dv.length); i++) d.damage.put(dk[i], Float.intBitsToFloat(dv[i]));
        try { d.phase = Phase.valueOf(t.getString("phase")); } catch (IllegalArgumentException e) { d.phase = Phase.NONE; }
        d.phaseStart = t.getLong("phaseStart");
        if (t.hasUUID("encounter")) d.encounterId = t.getUUID("encounter");
        if (t.hasUUID("boss")) d.bossId = t.getUUID("boss");
        d.bossHealth = t.getDouble("bossHealth");
        d.portalPos = getVec(t, "portal"); d.exitPos = getVec(t, "exit"); d.ringCenter = BlockPos.of(t.getLong("ring"));
        d.victorySaved = t.getBoolean("victory"); d.creditsShown = t.getBoolean("credits");
        d.gatePos = getVec(t, "gate"); d.shipAt = getVec(t, "shipAt"); d.gateYaw = t.getFloat("gateYaw"); d.gateWidth = t.getFloat("gateW"); d.gateHeight = t.getFloat("gateH");
        return d;
    }
}
