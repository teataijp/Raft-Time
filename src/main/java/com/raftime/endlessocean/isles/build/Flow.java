package com.raftime.endlessocean.isles.build;

import java.util.Arrays;

/**
 * Lets an island's water and lava run until they rest, by the game's own rules, before the island is ever placed. What stands in the world afterwards is
 * already settled, so a block update beside a stream changes nothing. Works on the instruction codes of Baked, one byte per block.
 */
final class Flow {
    /** Running fluid of the sea's kind: STREAM + level, level 1..7 thinning out, 8 falling. Lava on a water world: LAVA + level. */
    static final int STREAM = 5, LAVA = 240;
    private final byte[] code; private final int nx, ny, n2, source, other, flow, drop, reach, sea; private int[] q = new int[1 << 12]; private int a, b; private final boolean endless;
    /** Blocks that running fluid added to the drawing. */
    int added;

    private Flow(byte[] code, int nx, int ny, int sea, int source, int other, int flow, int drop, int reach, boolean endless) { this.code = code; this.nx = nx; this.ny = ny; this.sea = sea; n2 = code.length / ny; this.source = source; this.other = other; this.flow = flow; this.drop = drop; this.reach = reach; this.endless = endless; }

    /** surface: material a low bank is made of, per column. Returns how many running blocks there are beyond the drawing. */
    static int settle(byte[] code, int nx, int ny, int sea, Mat fluid, Mat[] surface) {
        boolean hot = fluid == Mat.LAVA; Flow w = new Flow(code, nx, ny, sea, Baked.FLUID, Baked.BUILT + fluid.ordinal(), STREAM, 1, 4, !hot); w.run(surface); if (hot) return w.added;
        int lava = Baked.BUILT + Mat.LAVA.ordinal(); w.touch(lava); Flow l = new Flow(code, nx, ny, sea, lava, lava, LAVA, 2, 2, false); l.run(surface); w.touch(-1); l.pour(); w.touch(-1); return w.added + l.added;
    }

    private int at(int i) { return code[i] & 255; }
    private boolean still(int i) { int k = at(i); return k == source || k == other; }
    private boolean runs(int i) { int k = at(i); return k > flow && k <= flow + 8; }
    private boolean mine(int i) { return still(i) || runs(i); }
    private static boolean gap(int k) { return k == Baked.AIR || k == Baked.DRY; } // not into built rooms: whoever builds water beside dry air there minds it himself (see leaks)
    private boolean open(int i) { return gap(at(i)); }
    private int side(int i, int d) { int c = i / ny, x = c % nx; return d == 0 ? x == nx - 1 ? -1 : i + ny : d == 1 ? x == 0 ? -1 : i - ny : d == 2 ? c + nx >= n2 ? -1 : i + nx * ny : c < nx ? -1 : i - nx * ny; }
    private int amount(int i) { return still(i) ? 8 : runs(i) ? at(i) == flow + 8 ? 8 : 8 - (at(i) - flow) : 0; }
    private void push(int i) { if (b == q.length) { if (a > q.length / 2) { System.arraycopy(q, a, q, 0, b - a); b -= a; a = 0; } else q = Arrays.copyOf(q, b * 2); } q[b++] = i; }

    private void run(Mat[] surface) {
        // hanging sheets of the drawing are not springs: they are taken away and fall again by themselves
        int hung = 0; boolean[] was = null; for (int i = 0; i < code.length; i++) { int y = i % ny; if (y < sea && flow == STREAM || y == 0 || y == ny - 1 || !still(i) || !mine(i - 1)) continue; boolean o = false; for (int d = 0; d < 4; d++) { int j = side(i, d); if (j >= 0 && open(j)) o = true; } if (o) { if (was == null) was = new boolean[code.length]; was[i] = true; hung++; } }
        if (was != null) for (int i = 0; i < code.length; i++) if (was[i]) code[i] = Baked.AIR;
        // a dry cave that breaks into the sea at a few blocks is walled up there; through a wide opening the sea comes in
        int doors = 0; if (flow == STREAM) for (int i = 0; i < code.length; i++) if (at(i) == Baked.DRY && i % ny < sea && drinks(i)) doors++; Mat wall = other == Baked.BUILT + Mat.LAVA.ordinal() ? Mat.BLACKSTONE : Mat.STONE;
        if (doors > 0 && doors <= 48) for (int i = 0; i < code.length; i++) if (at(i) == Baked.DRY && i % ny < sea && drinks(i)) code[i] = (byte) (Baked.BUILT + wall.ordinal());
        // where still water would run out over firm ground it gets a bank one block high
        for (int i = 0; i < code.length; i++) { int y = i % ny; if (y == 0 || !still(i)) continue; for (int d = 0; d < 4; d++) { int j = side(i, d); if (j < 0 || !open(j) || was != null && was[j]) continue; int u = at(j - 1); if (y < sea && flow == STREAM) { code[j] = (byte) source; push(j); } else if (!gap(u) && !mine(j - 1) && u != Baked.FLUID) { Mat m = surface[j / ny]; code[j] = (byte) (Baked.BUILT + m.ordinal()); } } }
        pour(); int n = 0; for (int i = 0; i < code.length; i++) if (runs(i)) n++; added = Math.max(0, n - hung);
    }
    /** Everything that could move. */
    private void wake() { for (int i = 0; i < code.length; i++) if (runs(i)) push(i); else if (still(i)) { boolean o = i % ny > 0 && open(i - 1); for (int d = 0; d < 4 && !o; d++) { int j = side(i, d); o = j >= 0 && open(j); } if (o) push(i); } }
    private void pour() {
        wake(); long left = 40_000_000; for (int turn = 0; turn < 8; turn++) { // a filled hole can send water another way, so everything that runs is asked again until nothing moves
            boolean moved = turn == 0; while (a < b && left-- > 0) { int i = q[a++]; if (runs(i)) { int n = next(i); if (n != at(i)) { code[i] = (byte) n; around(i); moved = true; } } if (mine(i) && spread(i)) moved = true; } if (!moved) break;
            wake();
        }
    }
    /** Still fluid beside or above. */
    private boolean drinks(int i) { if (i % ny + 1 < ny && still(i + 1)) return true; for (int d = 0; d < 4; d++) { int j = side(i, d); if (j >= 0 && still(j)) return true; } return false; }
    private void around(int i) { for (int d = 0; d < 4; d++) { int j = side(i, d); if (j >= 0 && mine(j)) push(j); } if (i % ny > 0 && mine(i - 1)) push(i - 1); }
    /** What the game would put here: getNewLiquid. */
    private int next(int i) {
        int most = 0, springs = 0; for (int d = 0; d < 4; d++) { int j = side(i, d); if (j < 0) continue; if (still(j)) springs++; most = Math.max(most, amount(j)); }
        int y = i % ny; if (endless && springs >= 2 && y > 0) { int u = at(i - 1); if (still(i - 1) || !gap(u) && !runs(i - 1)) return source; } if (y + 1 < ny && mine(i + 1)) return flow + 8; int k = most - drop; return k <= 0 ? 0 : flow + 8 - k;
    }
    private boolean put(int i, int k) { if (k == 0 || !open(i)) return false; code[i] = (byte) k; push(i); around(i); return true; }
    private boolean hole(int i) { return i % ny == 0 || mine(i - 1) || open(i - 1); }
    private boolean spread(int i) {
        boolean m = false; if (i % ny == 0) return false; if (open(i - 1)) { m = put(i - 1, next(i - 1) == source ? source : flow + 8); int s = 0; for (int d = 0; d < 4; d++) { int j = side(i, d); if (j >= 0 && still(j)) s++; } if (s < 3) return m; } else if (!still(i) && hole(i)) return false;
        int k = amount(i) - drop; if (at(i) == flow + 8) k = 7; if (k <= 0) return m; int best = 1000; int[] far = new int[4];
        for (int d = 0; d < 4; d++) { int j = side(i, d); far[d] = 9999; if (j < 0 || still(j) || !open(j) && !runs(j)) continue; far[d] = hole(j) ? 0 : slope(j, 1, d ^ 1); best = Math.min(best, far[d]); }
        for (int d = 0; d < 4; d++) if (far[d] == best) { int j = side(i, d); m |= put(j, next(j)); }
        return m;
    }
    private int slope(int i, int depth, int from) { int best = 1000; for (int d = 0; d < 4; d++) { if (d == from) continue; int j = side(i, d); if (j < 0 || still(j) || !open(j) && !runs(j)) continue; if (hole(j)) return depth; if (depth < reach) best = Math.min(best, slope(j, depth + 1, d ^ 1)); } return best; }

    /** Lava beside water would turn to stone at the first touch: it already has. lava below 0 checks running lava too. */
    private void touch(int lava) {
        for (int i = 0; i < code.length; i++) { int k = at(i); if (k != Baked.BUILT + Mat.LAVA.ordinal() && !(lava < 0 && k >= LAVA && k <= LAVA + 8)) continue; boolean wet = i % ny < ny - 1 && mine(i + 1) || i % ny > 0 && mine(i - 1); for (int d = 0; d < 4; d++) { int j = side(i, d); wet |= j >= 0 && mine(j); } if (wet) code[i] = (byte) (Baked.BUILT + Mat.MAGMA.ordinal()); }
    }
    /** Built rooms with still fluid beside or above their air: they flood at the first block update. */
    static int leaks(byte[] code, int nx, int ny, int sea, Mat fluid) { Flow w = new Flow(code, nx, ny, sea, Baked.FLUID, Baked.BUILT + fluid.ordinal(), STREAM, 1, 4, true); int n = 0; for (int i = 0; i < code.length; i++) if (w.at(i) == Baked.ROOM && w.drinks(i)) n++; return n; }
    /** Blocks that would still change if the game looked at them. For tests. */
    static int restless(Baked b, Mat fluid) {
        byte[] c = new byte[b.nx * b.nz * b.ny]; for (int i = 0; i < b.nx * b.nz; i++) { int e = i * b.ny; b.runs(i, (f, t, k) -> Arrays.fill(c, e + f, e + t + 1, (byte) k)); } byte[] was = c.clone(); boolean hot = fluid == Mat.LAVA; int lava = Baked.BUILT + Mat.LAVA.ordinal(), n = 0;
        for (Flow w : hot ? new Flow[]{new Flow(c, b.nx, b.ny, b.sea, 1, Baked.BUILT + fluid.ordinal(), STREAM, 1, 4, false)} : new Flow[]{new Flow(c, b.nx, b.ny, b.sea, 1, Baked.BUILT + fluid.ordinal(), STREAM, 1, 4, true), new Flow(c, b.nx, b.ny, b.sea, lava, lava, LAVA, 2, 2, false)}) { for (int i = 0; i < c.length; i++) if (w.mine(i)) { if (w.runs(i) && w.next(i) != w.at(i)) n++; w.push(i); } while (w.a < w.b) { int i = w.q[w.a++]; if (w.mine(i)) w.spread(i); } }
        for (int i = 0; i < c.length; i++) if (c[i] != was[i]) n++; return n;
    }
}
