package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import com.raftime.endlessocean.isles.design.NetherKit;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * What the four End islands (113 to 116) share. Each is drawn with its approach from the south (+z) and the twelve frames round the middle of the grid, and turned as a whole at the very end:
 * blocks, exact states, routes and every anchor in the one step of turn(). The encounter reads the island through these anchors and nothing else:
 * hooks "turn" (r = quarter turns), "frame" (the middle cell, at the level of the frames), "gate", "quay", "mooring", "pass", "ring" (r = how far out the fight water begins),
 * and boxes, each two hooks for its corners: "door" (every block in it is door), "seal" (nobody changes a block there while the guardian lives), "hall" (nobody stays there).
 */
abstract class EndKit extends NetherKit {
    static final int SEA = 34;
    /** Glowing block, glass before it, and the material standing in for both in previews. */
    record Lamp(String name, String light, String glass, Mat mat) {}
    static final Lamp[] LAMPS = {new Lamp("green", "minecraft:verdant_froglight", "minecraft:green_stained_glass", PORTAL), new Lamp("violet", "minecraft:pearlescent_froglight", "minecraft:purple_stained_glass", AMETHYST), new Lamp("amber", "minecraft:ochre_froglight", "minecraft:orange_stained_glass", GLOWSTONE), new Lamp("pale", "minecraft:sea_lantern", "minecraft:cyan_stained_glass", SEA_LANTERN)};
    final Lamp lamp;
    /** One prefix for stairs, slabs and walls of the dark masonry. */
    static final String PB = "minecraft:polished_blackstone_brick", DB = "minecraft:deepslate_brick", EB = "minecraft:end_stone_brick", DP = "minecraft:dark_prismarine";

    EndKit(int n, int high, long seed) { super(n, SEA + high, seed, SEA, WATER, DEEPSLATE); light = "storm"; face = Math.PI / 2; axes(); lamp = LAMPS[r.integers(0, LAMPS.length)]; pal = lamp.name; }

    /** The same tools on another sea, for the Nether. */
    EndKit(int n, int ny, long seed, int sea, Mat fluid, Mat bed) { super(n, ny, seed, sea, fluid, bed); face = Math.PI / 2; axes(); lamp = LAMPS[r.integers(0, LAMPS.length)]; }

    private final Map<Integer, Byte> meant = new HashMap<>();
    @Override public void block(double x, double y, double z, String state, Mat m) { super.block(x, y, z, state, m); if (inside(x, z)) meant.put(cell(x, z) * ny + (int) (y + sea), m.id); }
    @Override public void block(int c, int y, String state, Mat m) { super.block(c, y, state, m); meant.put(c * ny + y, m.id); }
    /** Forgets exact states of blocks that something else was built over later. */
    void sweep() { blocks.keySet().removeIf(i -> { Byte m = meant.get(i); return m == null || m != v[i]; }); }

    // ---------------------------------------------------------------- anchors
    /** Chests stand in the middle of their cell, so that the mark still names it after a turn. */
    @Override public void chest(double x, int y, double z, String tier) { super.chest(Math.floor(x) + .5, y, Math.floor(z) + .5, tier); }
    /** A box of whole blocks, both corners included. */
    void zone(String kind, int x0, int y0, int z0, int x1, int y1, int z1) { hook(kind, x0 + .5, y0, z0 + .5, 0); hook(kind, x1 + .5, y1, z1 + .5, 1); }

    @Override public void turn(int k) {
        for (int q = 0; q < k; q++) {
            Map<Integer, String> old = new LinkedHashMap<>(blocks); blocks.clear(); for (var e : old.entrySet()) { int c = e.getKey() / ny, y = e.getKey() % ny, x = c % nx, z = c / nx; blocks.put(((nx - 1 - x) * nx + z) * ny + y, turned(e.getValue())); }
            super.turn(1);
        }
    }
    /** South becomes east, east north, north west, west south. */
    static String turned(String s) {
        int b = s.indexOf('['); if (b < 0) return s; StringBuilder o = new StringBuilder(s.substring(0, b + 1)); boolean first = true;
        for (String p : s.substring(b + 1, s.length() - 1).split(",")) { String[] kv = p.split("="); if (side(kv[0]) != null) kv[0] = side(kv[0]); if (kv[0].equals("facing") && side(kv[1]) != null) kv[1] = side(kv[1]); if (kv[0].equals("axis")) kv[1] = kv[1].equals("x") ? "z" : kv[1].equals("z") ? "x" : "y"; if (!first) o.append(','); o.append(kv[0]).append('=').append(kv[1]); first = false; }
        return o.append(']').toString();
    }
    private static String side(String s) { return switch (s) { case "south" -> "east"; case "east" -> "north"; case "north" -> "west"; case "west" -> "south"; default -> null; }; }

    // ---------------------------------------------------------------- the frames
    /** The twelve empty frames round the middle, all on the level y and looking inward; the nine cells inside are air over a lit floor, and nothing stands within the ring or 4 blocks above it. */
    void frames(int y) {
        built(() -> { box(-2.5, y, -2.5, 3.5, y + 5, 3.5, AIR); box(-2.5, y - 1, -2.5, 3.5, y - 1, 3.5, BRICK_BLACK); for (int a = -2; a < 3; a += 4) for (int b = -2; b < 3; b += 4) block(a + .5, y - 1, b + .5, "minecraft:sea_lantern", SEA_LANTERN); }); // pale frames on black, lit from the four empty corners
        for (int a = -1; a < 2; a++) { frame(a, y, -2, "south"); frame(a, y, 2, "north"); frame(-2, y, a, "east"); frame(2, y, a, "west"); for (int b = -1; b < 2; b++) block(a + .5, y - 1, b + .5, a == 0 && b == 0 ? lamp.light : "minecraft:crying_obsidian", a == 0 && b == 0 ? lamp.mat : OBSIDIAN); }
        hook("frame", .5, y, .5, 2);
    }
    private void frame(int x, int y, int z, String facing) { block(x + .5, y, z + .5, "minecraft:end_portal_frame[eye=false,facing=" + facing + "]", VERDIGRIS); }

    // ---------------------------------------------------------------- masonry
    /** One course of a stair climbing to the given side: a real stair block on solid masonry. */
    void step(double x, int y, double z, String up, String family, Mat m, int foot) { block(x, y, z, family + "_stairs[facing=" + up + ",half=bottom]", m); for (int d = 1; d <= foot; d++) { int c = cell(x, z), k = y - d + sea; if (k > 0 && Mat.kind(get(c, k)) != 1) { set(c, k, BRICK_DEEP); tag[c * ny + k] = BUILT; } } }
    /** A niche two high in a wall: the lamp one block behind coloured glass, solid stone behind and above it. (dx, dz) points out of the wall. */
    void niche(double x, int y, double z, int dx, int dz) {
        built(() -> { for (int a = -1; a < 2; a++) for (int k = -1; k < 3; k++) { double px = x + (dz != 0 ? a : 0), pz = z + (dx != 0 ? a : 0); for (int d = 1; d < 4; d++) if (get(cell(px - dx * d, pz - dz * d), y + k + sea) == 0) put(px - dx * d, y + k, pz - dz * d, BRICK_DEEP); if (a != 0 || k < 0 || k > 1) put(px, y + k, pz, k == 2 && a == 0 ? BRICK_END : BRICK_BLACK); } });
        for (int k = 0; k < 2; k++) { block(x, y + k, z, lamp.glass, GLASS_BLUE); block(x - dx, y + k, z - dz, lamp.light, lamp.mat); }
    }
    /** Hangs a lantern on a chain below a solid ceiling, or nothing at all if there is none within reach. */
    void pendant(double x, int y, double z, int most) { int c = cell(x, z), k = y + sea; int up = 1; while (up <= most && get(c, k + up) == 0) up++; if (up > most || Mat.kind(get(c, k + up)) != 1) return; for (int d = 1; d < up; d++) block(x, y + d, z, "minecraft:chain[axis=y]", IRON); block(x, y, z, "minecraft:soul_lantern[hanging=true]", SOUL_FIRE); }
    /** Which side of an open cell has a full wall for a lantern bracket and the like. */
    boolean solidAt(double x, int y, double z) { int k = Mat.kind(get(cell(x, z), y + sea)); return k == 1 || k == 3; }

    /** Fills from under a level down to the rock, so that nothing hangs in the air. */
    void foot(int c, int y, Mat m) { for (int k = y - 1 + sea; k > 0 && Mat.kind(get(c, k)) != 1; k--) set(c, k, m); }
    /** A straight flight along z. zLow, yLow = the floor before the first step, up = -1 climbs to the north (-z), 1 to the south; n steps of one block, 2 * half wide round x. Returns the z of the floor it ends on. */
    int flight(int x, int zLow, int yLow, int up, int n, int half, String family, Mat m, Mat under) {
        for (int k = 1; k <= n; k++) for (int a = -half; a < half; a++) { int z = zLow + up * k, y = yLow + k; block(x + a + .5, y, z + .5, family + "_stairs[facing=" + (up < 0 ? "north" : "south") + ",half=bottom]", m); int c = cell(x + a + .5, z + .5); foot(c, y, under); set(c, y - 1 + sea, under); for (int q = 1; q < 6; q++) if (y + q + sea < ny) set(c, y + q + sea, AIR); } return zLow + up * n;
    }
    /** A paved level. Clears high blocks above and stands on masonry down to the rock. */
    void pave(int x0, int z0, int x1, int z1, int y, Mat a, Mat b, Mat under, int high) { for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) { int c = cell(x + .5, z + .5); foot(c, y, under); set(c, y - 1 + sea, under); set(c, y + sea, (Math.floorDiv(x, 3) + Math.floorDiv(z, 3) & 1) == 0 ? a : b); for (int q = 1; q <= high && y + q + sea < ny; q++) set(c, y + q + sea, AIR); } }
    /** The door: a full box of masonry with pale bars and a seam of light, declared as such. along x if it closes a way that runs along z. */
    void door(int x0, int y0, int z0, int x1, int y1, int z1, Mat m, Mat bar) {
        box(x0, y0, z0, x1, y1, z1, m); boolean ew = x1 - x0 > z1 - z0; int mid = ew ? x0 + x1 + 1 >> 1 : z0 + z1 + 1 >> 1; for (int y = y0; y <= y1; y++) for (int a = ew ? x0 : z0; a <= (ew ? x1 : z1); a++) for (int b = ew ? z0 : x0; b <= (ew ? z1 : x1); b++) { double x = (ew ? a : b) + .5, z = (ew ? b : a) + .5; if ((y - y0) % 4 == 2) set(cell(x, z), y + sea, bar); else if (a == mid || a == mid - 1) block(x, y, z, lamp.light, lamp.mat); } zone("door", x0, y0, z0, x1, y1, z1);
    }
    static double oct(double x, double z) { double a = Math.abs(x), b = Math.abs(z); return Math.max(Math.max(a, b), (a + b) * .71); }
    /** The dais with the twelve frames: two steps up from the floor F on every side, frames at F + 3 on black, a pale rim, lamps in its corners. */
    void dais(int F, Mat body, Mat pale, String family, Mat edge) {
        for (int k = 0; k < 2; k++) for (int a = -6 + k; a <= 6 - k; a++) for (int b = -6 + k; b <= 6 - k; b++) { int m = Math.max(Math.abs(a), Math.abs(b)), y = F + 1 + k; if (m < 6 - k) { box(a, y, b, a, y, b, body); continue; } String up = Math.abs(a) == m && Math.abs(b) == m ? null : a == -m ? "east" : a == m ? "west" : b == -m ? "south" : "north"; if (up == null) box(a, y, b, a, y, b, edge); else step(a + .5, y, b + .5, up, family, edge, 0); }
        for (int a = -4; a < 5; a++) for (int b = -4; b < 5; b++) if (Math.max(Math.abs(a), Math.abs(b)) >= 3) set(cell(a + .5, b + .5), F + 2 + sea, Math.max(Math.abs(a), Math.abs(b)) == 4 ? pale : body); for (int a = -4; a < 5; a += 8) for (int b = -4; b < 5; b += 8) block(a + .5, F + 2, b + .5, lamp.light, lamp.mat);
    }
    /** A tall slot of light in a wall, glass flush with it, lamps behind, masonry behind those. (dx, dz) points out of the wall into the room. */
    void slot(double x, int y0, int y1, double z, int dx, int dz, Mat frame) { for (int y = y0; y <= y1; y++) { set(cell(x - 2 * dx, z - 2 * dz), y + sea, BRICK_DEEP); if (y == y0 || y == y1) { set(cell(x, z), y + sea, frame); set(cell(x - dx, z - dz), y + sea, frame); continue; } block(x, y, z, lamp.glass, GLASS_BLUE); block(x - dx, y, z - dz, y % 2 == 0 ? lamp.light : "minecraft:ochre_froglight", lamp.mat); } }
    /** Everything an End island must say about itself. ring = how far out the open fight water begins. */
    void end(int gateX, int gateY, int gateZ, double quayX, int quayY, double quayZ, double mooringZ, double ring) { hook("gate", gateX + .5, gateY, gateZ + .5, 5); hook("quay", quayX, quayY, quayZ, 8); hook("mooring", quayX, 0, mooringZ, 8); hook("pass", 0, 0, mooringZ + 14, 12); hook("ring", 0, 0, 0, ring); landing(quayX, quayZ, 10); mustSail("to the quay", quayX, mooringZ, 6); }

    // ---------------------------------------------------------------- ground
    /** Big plates of rock: middle and a random number of the one a point lies on. */
    static double[] plate(double x, double z, double size, long s) {
        double gx = Math.floor(x / size), gz = Math.floor(z / size), best = 1e9; double[] o = new double[3]; for (int i = -1; i < 2; i++) for (int k = -1; k < 2; k++) { long a = (long) gx + i, b = (long) gz + k; double px = (a + .18 + .64 * hash(a, b, s)) * size, pz = (b + .18 + .64 * hash(a, b, s + 50)) * size, d = hypot(x - px, z - pz); if (d < best) { best = d; o[0] = px; o[1] = pz; o[2] = hash(a, b, s + 99); } } return o;
    }
    /** Shapes a coast for shape(): p = plate (middle x, z, number), rel = relief of the plan at its middle. */
    interface Base { double at(double[] p, double rel); }
    double[] coast; Cells chip;
    /** Ground of big tilted plates with quiet tops and columnar edges, wet ledges at the foot and a sea floor 33 deep. */
    double[] shape(Sketch sk, double size, double dipX, double dipZ, double ledge, Base base) {
        double[] wx = noise(24, seed + 1, 3), wz = noise(24, seed + 2, 3); chip = vor(5, 0); coast = field((x, z, c) -> sk.at(x + 8 * wx[c], z + 8 * wz[c])); double out = nx / 2. - 3;
        return field((x, z, c) -> { double qx = chip.x()[c], qz = chip.z()[c]; int q = cell(qx, qz); double v = coast[q]; double[] P = plate(qx + 7 * wz[q], qz + 7 * wx[q], size, seed + 20); double y = v > 0 ? base.at(P, sk.at(P[0], P[1])) - (x - P[0]) * dipX - (z - P[1]) * dipZ : -2 - 31 * sm(0, -.55, v);
            if (v > 0 && v < .34 && fbm(qx / 38, qz / 38, seed + 31, 2) > ledge) y = Math.min(y, 2 + 1.6 * chip.rd()[c]); if (v > 0) y = Math.max(y, 1.4) + .7 * fbm(x / 15, z / 15, seed + 4, 2); return Math.max(-33, Math.min(y, -33 + 70 * sm(out, out - 16, hypot(x, z)))); });
    }
    /** Lays the ground and its beds: body rock with a pale and a middle bed that run tilted through every cliff, dark at the foot, chips along the edges only, gravel on the sea floor. */
    void beds(double[] h, double dipX, double dipZ, double off, Mat body, Mat pale, Mat mid, Mat dark, Test quiet) {
        double[] tone = noise(30, seed + 9, 3), gr = noise(9, seed + 12, 3); double[] sheer = field((x, z, c) -> h[c] - Math.min(samp(h, x + 4, z), Math.min(samp(h, x - 4, z), Math.min(samp(h, x, z + 4), samp(h, x, z - 4))))); ground(h, body); int[] top = floor();
        paint((c, y, m) -> { if (m != body.id) return null; double e = y - sea - off + X[c] * dipX + Z[c] * dipZ + 1.2 * tone[c]; boolean under = y < top[c]; return under && e > 0 && e < 1.7 ? pale : under && e >= 1.7 && e < 5 ? mid : y < sea - 1 || e < -14 ? dark : tone[c] > .3 ? mid : null; });
        for (int c = 0; c < n2; c++) { int y = top[c] - sea; if (y < -8 && gr[c] > -.1) for (int k = 0; k < 2; k++) set(c, Math.max(1, top[c] - k), GRAVEL); else if (y >= -3 && y <= 0 && chip.rd()[c] > .6) set(c, top[c], PRISMARINE_DARK); else if (y > 2 && sheer[c] > 7 && chip.rd()[c] > .55 && chip.e()[c] > 1 && (quiet == null || !quiet.at(X[c], Z[c], c))) set(c, top[c] + 1, chip.rd()[c] > .8 ? mid : body); }
    }
    /** Columns of dark rock five blocks wide that step up from the shore; h is the wanted ground, in blocks over the sea. */
    double[] columns(double[] h, Cells q, double rough) { return edit(h, (v, x, z, c) -> { if (v < -12) return v; double w = samp(h0(h), q.x()[c], q.z()[c]); w = w * .7 + .3 * 4 * Math.rint(w / 4); return Math.rint(w * .85 + v * .15 + (q.rd()[c] - .5) * rough * sm(-14, 4, v)); }); }
    private double[] copy; private double[] h0(double[] h) { if (copy == null) copy = h.clone(); return copy; }
    /** The sea takes every open place below its level that nobody built as a dry room. */
    void sea() { for (int c = 0; c < n2; c++) for (int y = 0; y < sea; y++) { int i = c * ny + y; if (v[i] == 0 && tag[i] != BUILT) v[i] = fluid.id; } }
    private boolean crag(int i) { int m = v[i] & 255, k = Mat.kind(m); return (k == 1 || k == 3) && tag[i] == AUTO && Mat.of(m).use != 'B' && m != LAVA.id; }
    /** Breaks off natural ledges that hang on too thin a neck, by the same measure as the audit: arm = blocks sideways to rock that stands on the sea floor. Whatever carries a building or stands in the sea is left alone. */
    void shed() {
        byte[] arm = new byte[v.length]; int[] q = new int[1 << 16], D = {nx * ny, -nx * ny, ny, -ny}; int a = 0, b = 0; for (int c = 0; c < n2; c++) for (int i = c * ny, e = i + ny; i < e && crag(i); i++) arm[i] = 1;
        for (int i = 0; i < arm.length; i++) if (arm[i] == 1) for (int d : D) { int j = i + d; if (j >= 0 && j < arm.length && arm[j] == 0 && crag(j)) { if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = i; break; } }
        int first = b; while (a < b) { int stop = b; for (; a < stop; a++) for (int d : D) { int i = q[a], j = i + d; if (j < 0 || j >= arm.length || arm[j] != 0 || !crag(j)) continue; arm[j] = (byte) Math.min(126, arm[i] + 1); if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = j; }
            for (int k = stop, e = b; k < e; k++) for (int d = -1; d < 2; d += 2) for (int j = q[k] + d; j % ny != 0 && j % ny != ny - 1 && arm[j] == 0 && crag(j); j += d) { arm[j] = arm[q[k]]; if (b == q.length) q = Arrays.copyOf(q, b * 2); q[b++] = j; } }
        // q now holds the overhangs ring by ring; from every ring outward: what hangs beyond, and by how much
        int[] seen = new int[arm.length], all = {ny, -ny, nx * ny, -nx * ny, 1, -1}, w = new int[2048]; int id = 0, from = 1, ring = 0;
        for (int f = first; f < b; f++) { int k = arm[q[f]], i0 = q[f]; if (k < 2 || k > 16) continue; if (k != ring) { ring = k; from = id + 1; } if (seen[i0] >= from) continue; id++; int e = 0, cut = 0; Set<Integer> cols = new HashSet<>(); boolean keep = false; w[e++] = i0; seen[i0] = id; for (int g = 0; g < e && !keep; g++) { int i = w[g]; if (arm[i] == k) { cut++; cols.add(i / ny); } else if (i % ny <= sea || v[i + 1] != 0 && tag[i + 1] == BUILT) keep = true; if (e > 1900) keep = true; for (int d : all) { int j = i + d; if (j < 0 || j >= arm.length || arm[j] < k || seen[j] == id) continue; if (seen[j] >= from) { keep = true; break; } /* the rest of a large one already met */ seen[j] = id; w[e++] = j; } }
            int beyond = e - cut; if (keep || beyond < 60 || cut == 0 || beyond / (double) cut <= 1.5 * (5 + 2.5 * cut / cols.size())) continue; for (int g = 0; g < e; g++) if (arm[w[g]] > k) { v[w[g]] = 0; blocks.remove(w[g]); arm[w[g]] = 0; } }
    }
    /** The same for crowns that stand on too thin a stem: from the top down to a height, whatever is above such a section goes. */
    void crowns(int from) {
        int[] up = new int[v.length], mass = new int[v.length], D = {1, -1, nx, -nx}; List<Integer> all = new ArrayList<>(); for (int y = ny - 2; y >= from + sea; y--) { List<Integer> l = new ArrayList<>(); for (int c = nx; c < n2 - nx; c++) { int i = c * ny + y; if (!crag(i)) continue; up[i] = i; mass[i] = 1; l.add(i); } for (int i : l) { join(up, mass, i, i + 1); for (int d : D) { int j = i + d * ny; if (up[j] != 0) join(up, mass, i, j); } } all.addAll(l);
            Map<Integer, Integer> cut = new HashMap<>(); for (int i : l) if (crag(i - 1)) cut.merge(root(up, i), 1, Integer::sum); Set<Integer> gone = new HashSet<>(); cut.forEach((q, n) -> { if (mass[q] >= 100 && mass[q] < 900 && mass[q] / (double) n > 1.5 * (14 + 5 * Math.sqrt(n))) gone.add(q); }); if (gone.isEmpty()) continue; for (int i : all) if (up[i] != 0 && gone.contains(root(up, i))) { v[i] = 0; blocks.remove(i); } for (int i : all) if (v[i] == 0) up[i] = 0; all.removeIf(i -> v[i] == 0); }
    }
    private static int root(int[] up, int i) { while (up[i] != i) i = up[i]; return i; }
    private static void join(int[] up, int[] mass, int i, int j) { if (up[j] == 0) return; int a = root(up, i), b = root(up, j); if (a == b) return; if (mass[a] < mass[b]) { int t = a; a = b; b = t; } up[b] = a; mass[a] += mass[b]; }
    void last(int k) { shed(); sweep(); hook("turn", 0, 0, 0, k); turn(k); }
}
