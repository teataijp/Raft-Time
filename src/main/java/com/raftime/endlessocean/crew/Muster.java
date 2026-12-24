package com.raftime.endlessocean.crew;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** Who has signed on where. An Echo that was sent away or fell takes its old place again when it is summoned aboard. */
final class Muster extends SavedData {
    private final Map<UUID, LinkedHashSet<String>> rolls = new HashMap<>();
    static Muster of(ServerLevel l) { return l.getDataStorage().computeIfAbsent(new Factory<>(Muster::new, Muster::load, null), "endlessocean_crews"); }
    boolean has(UUID ship, String key) { Set<String> s = rolls.get(ship); return s != null && s.contains(key); }
    void add(UUID ship, String key) { rolls.values().forEach(s -> s.remove(key)); rolls.computeIfAbsent(ship, k -> new LinkedHashSet<>()).add(key); setDirty(); }
    void remove(UUID ship, String key) { Set<String> s = rolls.get(ship); if (s != null && s.remove(key)) { if (s.isEmpty()) rolls.remove(ship); setDirty(); } }
    /** Forgets ships that are gone, and those who never came back once their places are needed. */
    void keep(java.util.function.Predicate<UUID> ships) { if (rolls.keySet().removeIf(ships.negate())) setDirty(); }
    void trim(UUID ship, Set<String> here, int most) { Set<String> s = rolls.get(ship); if (s == null) return; for (var i = s.iterator(); i.hasNext() && s.size() > most; ) if (!here.contains(i.next())) { i.remove(); setDirty(); } }

    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
        ListTag a = new ListTag(); rolls.forEach((u, s) -> { CompoundTag c = new CompoundTag(); c.putUUID("ship", u); ListTag n = new ListTag(); for (String k : s) n.add(StringTag.valueOf(k)); c.put("crew", n); a.add(c); }); t.put("rolls", a); return t;
    }
    private static Muster load(CompoundTag t, HolderLookup.Provider p) {
        Muster m = new Muster(); for (Tag x : t.getList("rolls", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) x; LinkedHashSet<String> s = new LinkedHashSet<>(); for (Tag k : c.getList("crew", Tag.TAG_STRING)) s.add(k.getAsString()); m.rolls.put(c.getUUID("ship"), s); } return m;
    }
}
