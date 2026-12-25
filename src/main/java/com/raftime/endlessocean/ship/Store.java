package com.raftime.endlessocean.ship;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/**
 * Ships that have been put away, one file each under endlessocean/port in the world folder. The file is the whole truth: as
 * long as it exists under its final name the ship is stored, whatever else a world that went down in the middle still says.
 * It appears and goes in one step, by renaming and deleting. The head holds the record, the body the blocks.
 */
final class Store {
    private Store() {}
    /** A stored ship without her blocks. */
    static final class Entry {
        final Vessel ship; final ResourceKey<Level> home; final int hands;
        /** Where she was put away: people who left the game aboard come back there. */
        final ResourceKey<Level> shoreIn; final Vec3 shore;
        /** Places where a world saved at the wrong moment may still have a copy of her, as x, z, radius. */
        final List<double[]> traces; final Map<Integer, ResourceKey<Level>> tracesIn = new HashMap<>();
        Entry(Vessel ship, ResourceKey<Level> home, int hands, ResourceKey<Level> shoreIn, Vec3 shore, List<double[]> traces) { this.ship = ship; this.home = home; this.hands = hands; this.shoreIn = shoreIn; this.shore = shore; this.traces = traces; }
        void trace(ResourceKey<Level> in, Vec3 at, double r) { tracesIn.put(traces.size(), in); traces.add(new double[]{at.x, at.z, r}); }
    }

    static Path folder(MinecraftServer s) { return s.getWorldPath(LevelResource.ROOT).resolve("endlessocean").resolve("port"); }
    private static Path file(MinecraftServer s, UUID id) { return folder(s).resolve(id + ".ship"); }
    private static Path draft(MinecraftServer s, UUID id) { return folder(s).resolve(id + ".part"); }

    private static ResourceKey<Level> level(String s) { return ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(s)); }
    private static CompoundTag head(Entry e, HolderLookup.Provider r) {
        CompoundTag t = new CompoundTag(); t.putInt("version", 1); t.put("vessel", e.ship.save(r)); t.putString("home", e.home.location().toString()); t.putInt("hands", e.hands); t.putString("shoreIn", e.shoreIn.location().toString()); t.putDouble("shoreX", e.shore.x); t.putDouble("shoreY", e.shore.y); t.putDouble("shoreZ", e.shore.z);
        ListTag a = new ListTag(); for (int i = 0; i < e.traces.size(); i++) { double[] q = e.traces.get(i); CompoundTag c = new CompoundTag(); c.putDouble("x", q[0]); c.putDouble("z", q[1]); c.putDouble("r", q[2]); c.putString("in", e.tracesIn.getOrDefault(i, e.home).location().toString()); a.add(c); } t.put("traces", a); return t;
    }
    private static Entry entry(CompoundTag t, HolderLookup.Provider r) {
        if (t.getInt("version") != 1) throw new IllegalArgumentException("unknown version " + t.getInt("version"));
        Entry e = new Entry(Vessel.load(t.getCompound("vessel"), r), level(t.getString("home")), t.getInt("hands"), level(t.getString("shoreIn")), new Vec3(t.getDouble("shoreX"), t.getDouble("shoreY"), t.getDouble("shoreZ")), new ArrayList<>());
        for (Tag x : t.getList("traces", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) x; e.trace(level(c.getString("in")), new Vec3(c.getDouble("x"), 0, c.getDouble("z")), c.getDouble("r")); } return e;
    }

    /** Writes a ship beside its place and reads it back. Nothing counts until commit. */
    static void prepare(MinecraftServer s, Entry e, CompoundTag body) throws IOException {
        Path d = folder(s), f = draft(s, e.ship.id); Files.createDirectories(d); if (Files.getFileStore(d).getUsableSpace() < 64L << 20) throw new IOException("less than 64 MB free");
        try (FileOutputStream out = new FileOutputStream(f.toFile()); GZIPOutputStream z = new GZIPOutputStream(new BufferedOutputStream(out)); DataOutputStream q = new DataOutputStream(z)) { NbtIo.write(head(e, s.registryAccess()), q); NbtIo.write(body, q); q.flush(); z.finish(); out.getFD().sync(); }
        catch (IOException x) { discard(s, e.ship.id); throw x; }
        CompoundTag back = body(f); if (!back.equals(body)) { discard(s, e.ship.id); throw new IOException("the file does not read back as it was written"); }
    }
    static void commit(MinecraftServer s, UUID id) throws IOException { Files.move(draft(s, id), file(s, id), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
    static void discard(MinecraftServer s, UUID id) { try { Files.deleteIfExists(draft(s, id)); } catch (IOException x) { Port.LOG.warn("[Port] could not delete a draft", x); } }
    /** She is at sea again. */
    static void release(MinecraftServer s, UUID id) throws IOException { Files.delete(file(s, id)); }

    private static CompoundTag body(Path f) throws IOException { try (DataInputStream in = open(f)) { NbtIo.read(in, NbtAccounter.unlimitedHeap()); return NbtIo.read(in, NbtAccounter.unlimitedHeap()); } }
    private static DataInputStream open(Path f) throws IOException { return new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(f)))); }
    static CompoundTag blocks(MinecraftServer s, UUID id) throws IOException { return body(file(s, id)); }

    static Map<UUID, Entry> all(MinecraftServer s) {
        Map<UUID, Entry> out = new LinkedHashMap<>(); Path d = folder(s); if (!Files.isDirectory(d)) return out;
        try (DirectoryStream<Path> all = Files.newDirectoryStream(d)) {
            for (Path f : all) {
                String n = f.getFileName().toString(); if (n.endsWith(".part")) { Files.deleteIfExists(f); continue; } if (!n.endsWith(".ship")) continue;
                try (DataInputStream in = open(f)) { Entry e = entry(NbtIo.read(in, NbtAccounter.unlimitedHeap()), s.registryAccess()); out.put(e.ship.id, e); }
                catch (Exception x) { Port.LOG.error("[Port] {} cannot be read. It is left where it is", f, x); }
            }
        } catch (IOException x) { Port.LOG.error("[Port] the stored ships cannot be listed", x); }
        return out;
    }
}
