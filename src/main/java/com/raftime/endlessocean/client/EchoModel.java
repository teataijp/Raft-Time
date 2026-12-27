package com.raftime.endlessocean.client;

import com.google.gson.*;
import com.raftime.endlessocean.EndlessOcean;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** The figure of one of our Echoes: bones that carry free, tapered quads. Made by tools/echoes/pack.py; here in blocks, y up, looking to +z. */
final class EchoModel {
    enum Kind { BODY, SWING, HELD, RIGID, FLOATING, COMPANY }
    /** v: four corners of x y z u v for each quad; n: its normal; glows: whether anything of it shines; drawn, rest: the turn in the fighting stance and at rest; ease: where it is moved at rest; stow: where it hangs on the body while both hands work, null for what is not held. */
    record Bone(String name, int parent, float px, float py, float pz, Kind kind, float[] pose, org.joml.Quaternionf drawn, org.joml.Quaternionf rest, float[] ease, org.joml.Matrix4f stow, float[] v, float[] n, boolean[] glows, boolean shines) {}
    final Bone[] bones; final ResourceLocation skin, glow; final Map<String, Integer> index = new HashMap<>(); /** The hand that holds the weapon: -1 right, 1 left. */ final int hand; /** Where the weapon points in the frame of the body as drawn, from the grip to its far end; null without one. */ final org.joml.Vector3f tip;
    private static final Map<String, EchoModel> ALL = new HashMap<>(); private static final Set<String> BAD = new HashSet<>();

    static void forget() { ALL.clear(); BAD.clear(); }
    /** Null when there is no such figure. */
    static EchoModel of(ResourceManager r, String id) {
        EchoModel m = ALL.get(id); if (m != null || BAD.contains(id)) return m; Optional<Resource> f = r.getResource(at("echo_models/" + id + ".bin"));
        if (f.isPresent()) try (DataInputStream in = new DataInputStream(new BufferedInputStream(f.get().open()))) { ALL.put(id, m = new EchoModel(id, in)); return m; } catch (IOException | RuntimeException e) { com.mojang.logging.LogUtils.getLogger().warn("The figure of {} cannot be read", id, e); }
        BAD.add(id); return null;
    }
    private static ResourceLocation at(String p) { return ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, p); }

    private EchoModel(String id, DataInputStream in) throws IOException {
        skin = at("textures/entity/echo/" + id + ".png"); glow = at("textures/entity/echo/" + id + "_glow.png"); byte[] h = in.readNBytes(in.readInt()); JsonObject o = JsonParser.parseString(new String(h, StandardCharsets.UTF_8)).getAsJsonObject();
        float w = o.getAsJsonArray("size").get(0).getAsFloat() * 64, d = o.getAsJsonArray("size").get(1).getAsFloat() * 64; JsonArray a = o.getAsJsonArray("bones"); bones = new Bone[a.size()];
        for (int i = 0; i < bones.length; i++) {
            JsonObject b = a.get(i).getAsJsonObject(); JsonArray p = b.getAsJsonArray("pivot"), s = b.getAsJsonArray("pose"); int q = b.get("quads").getAsInt(); float[] pose = new float[6], v = new float[q * 20], n = new float[q * 3]; boolean[] g = new boolean[q]; boolean any = false; for (int k = 0; k < 6; k++) pose[k] = s.get(k).getAsFloat(); float[] ease = pose; if (b.has("rest")) { ease = new float[6]; for (int k = 0; k < 6; k++) ease[k] = b.getAsJsonArray("rest").get(k).getAsFloat(); }
            for (int k = 0; k < q; k++) {
                int c = k * 20; for (int e = 0; e < 4; e++) { for (int x = 0; x < 3; x++) v[c + e * 5 + x] = in.readShort() / 4096f; v[c + e * 5 + 3] = in.readShort() / w; v[c + e * 5 + 4] = in.readShort() / d; } g[k] = in.readByte() != 0; any |= g[k];
                // across both diagonals, so that a quad with a point instead of an edge has a normal too
                float ax = v[c + 10] - v[c], ay = v[c + 11] - v[c + 1], az = v[c + 12] - v[c + 2], bx = v[c + 15] - v[c + 5], by = v[c + 16] - v[c + 6], bz = v[c + 17] - v[c + 7], nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz); if (l > 1e-9f) { n[k * 3] = nx / l; n[k * 3 + 1] = ny / l; n[k * 3 + 2] = nz / l; } else n[k * 3 + 1] = 1;
            }
            String name = b.get("name").getAsString(); bones[i] = new Bone(name, b.get("parent").getAsInt(), p.get(0).getAsFloat() / 16, p.get(1).getAsFloat() / 16, p.get(2).getAsFloat() / 16, Kind.valueOf(b.get("kind").getAsString().toUpperCase(Locale.ROOT)), pose, turn(pose), ease == pose ? turn(pose) : turn(ease), ease, stow(b), v, n, g, any); index.put(name, i);
        }
        hand = !index.containsKey("weapon") && index.containsKey("offhand") ? 1 : -1; tip = point(index.get(hand < 0 ? "weapon" : "offhand"));
    }
    private static org.joml.Matrix4f stow(JsonObject b) { if (!b.has("stow")) return null; float[] s = new float[12]; for (int i = 0; i < 12; i++) s[i] = b.getAsJsonArray("stow").get(i).getAsFloat(); return new org.joml.Matrix4f(s[0], s[4], s[8], 0, s[1], s[5], s[9], 0, s[2], s[6], s[10], 0, s[3] / 16, s[7] / 16, s[11] / 16, 1); }
    private static org.joml.Quaternionf turn(float[] p) { float r = (float) Math.PI / 180; return new org.joml.Quaternionf().rotateZ(p[2] * r).rotateY(p[1] * r).rotateX(p[0] * r); }
    private org.joml.Vector3f point(Integer held) {
        if (held == null) return null; org.joml.Matrix4f m = new org.joml.Matrix4f(); Bone w = bones[held]; List<Bone> up = new ArrayList<>(); for (int i = held; i >= 0 && !bones[i].name.equals("body"); i = bones[i].parent) up.add(0, bones[i]);
        for (Bone b : up) { float r = (float) Math.PI / 180; m.translate(b.px + b.pose[3] / 16, b.py + b.pose[4] / 16, b.pz + b.pose[5] / 16).rotateZ(b.pose[2] * r).rotateY(b.pose[1] * r).rotateX(b.pose[0] * r).translate(-b.px, -b.py, -b.pz); }
        org.joml.Vector3f grip = m.transformPosition(new org.joml.Vector3f(w.px, w.py, w.pz)), best = null, q = new org.joml.Vector3f(); for (int i = 0; i < w.v.length; i += 5) { m.transformPosition(q.set(w.v[i], w.v[i + 1], w.v[i + 2])).sub(grip); if (best == null || q.lengthSquared() > best.lengthSquared()) best = new org.joml.Vector3f(q); } return best == null || best.lengthSquared() < 0.02f ? null : best.normalize();
    }
}
