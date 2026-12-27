package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.design2.Joinery.*;

/** Hanging bridges that show how they hold: masonry footings in the rock, a timber frame at each end, main cables with back stays to buried anchors, upright ties, and a deck that sags. */
final class Spans {
    private Spans() {}
    /** wood: of deck and frame ("spruce"); beam: stripped log of the frame; rope: fence that draws the cables; stone: footing. */
    record Style(String wood, String beam, String rope, String stone) {}
    static final Style SPRUCE = new Style("spruce", "stripped_spruce_log", "dark_oak_fence", "stone_bricks"), MANGROVE = new Style("mangrove", "stripped_mangrove_log", "mangrove_fence", "mangrove_wood"), CHERRY = new Style("spruce", "stripped_cherry_log", "dark_oak_fence", "polished_andesite");

    /**
     * Bridge between two banks (x, y, z), y = height of the feet. sag in blocks at the middle, below the line between the ends. Returns the points one walks along.
     * The deck is three blocks wide between rails; frames stand two blocks behind the lip and stays run eight blocks back.
     */
    static List<double[]> hang(LargeKit I, double[] a, double[] b, double sag, Style m) {
        double L = hypot(b[0] - a[0], b[2] - a[2]), ux = (b[0] - a[0]) / L, uz = (b[2] - a[2]) / L; boolean alongX = Math.abs(ux) >= Math.abs(uz); int n = (int) Math.ceil(L * 2); List<double[]> P = new ArrayList<>();
        // columns are counted along the longer axis, so deck, rails and cables stay unbroken lines at any angle
        double run = alongX ? b[0] - a[0] : b[2] - a[2]; int N = (int) Math.abs(Math.rint(run)), dir = run > 0 ? 1 : -1; double x0 = mid(a[0]), z0 = mid(a[2]), off = 0; int[] lane = new int[N + 1]; double[] deck = new double[N + 1], cable = new double[N + 1];
        double slip = alongX ? b[2] - a[2] : b[0] - a[0]; final double mast = 7; sag = Math.max(.5, Math.min(sag, (.46 * N - Math.abs(b[1] - a[1])) / 4)); // half a block a step at most, so that nobody has to jump under the chains
        for (int i = 0; i <= N; i++) { double t = i / (double) N, dip = 4 * t * (1 - t); lane[i] = (int) Math.rint(slip * t); deck[i] = Math.rint(2 * (a[1] + (b[1] - a[1]) * t - sag * dip)) / 2; double line = a[1] + (b[1] - a[1]) * t - sag * dip; cable[i] = line + 2.1 + (mast - 2.1) * Math.pow(Math.abs(2 * t - 1), 2.1); }
        for (int i = 0; i <= N; i++) {
            double x = alongX ? x0 + dir * i : x0 + lane[i], z = alongX ? z0 + lane[i] : z0 + dir * i; double y = deck[i]; int fl = (int) Math.floor(y), prev = i == 0 ? lane[0] : lane[i - 1]; boolean half = y - fl > .25;
            for (int w = -2 + Math.min(0, prev - lane[i]); w <= 2 + Math.max(0, prev - lane[i]); w++) {
                boolean edge = Math.abs(w) >= 2 && (w >= 2 ? w == 2 + Math.max(0, prev - lane[i]) || w == 2 : w == -2 + Math.min(0, prev - lane[i]) || w == -2); double px = alongX ? x : x + w, pz = alongX ? z + w : z; for (int q = 0; q < 4; q++) clear(I, px, fl + q, pz);
                // deck boards: slabs whose top is the height one walks at; beams under the edges carry them from tie to tie
                String s = i % 11 == 7 && w == 1 ? "stripped_" + m.wood + "_log[axis=" + (alongX ? "z" : "x") + "]" : null; if (half) set(I, px, fl, pz, m.wood + "_slab[type=bottom]"); else set(I, px, fl - 1, pz, s != null ? s : m.wood + "_slab[type=top]"); if (edge) { set(I, px, fl - 1, pz, m.wood + (half ? "_planks" : "_slab[type=double]").replace("_slab[type=double]", "_planks")); int foot = half ? fl : fl; if (half) set(I, px, fl, pz, m.wood + "_slab[type=bottom]"); int rl = foot + (half ? 1 : 0), pr = i == 0 ? rl : (int) Math.floor(deck[i - 1]) + (deck[i - 1] % 1 > .25 ? 1 : 0); for (int k = rl; k <= Math.max(rl, pr); k++) set(I, px, k, pz, m.rope); }
            }
            // cables above both rails, drawn without a gap, and a tie down to the rail on every third column
            for (int g = -2; g <= 2; g += 4) { double px = alongX ? x : x + g, pz = alongX ? z + g : z; int top = (int) Math.rint(cable[i]), was = i == 0 ? top : (int) Math.rint(cable[i - 1]), low = Math.min(top, was), high = Math.max(top, was), rail = fl + (half ? 1 : 0); for (int e = Math.min(prev, lane[i]); e <= Math.max(prev, lane[i]); e++) for (int q = Math.max(low, rail); q <= high; q++) set(I, alongX ? px : px + e - lane[i], q, alongX ? pz + e - lane[i] : pz, m.rope); if (i % 3 == 0 && i > 2 && i < N - 2) for (int q = rail + 1; q < low; q++) set(I, px, q, pz, "chain[axis=y]"); }
            P.add(v(x, y, z)); if (I.keep == null) I.keep = new boolean[I.n2]; for (int w = -4; w <= 4; w++) I.keep[I.cell(alongX ? x : x + w, alongX ? z + w : z)] = true;
        }
        frame(I, P.get(0), P.get(1), alongX, -dir, m, mast); frame(I, P.get(N), P.get(N - 1), alongX, dir, m, mast); return P;
    }
    private static double[] v(double... a) { return a; }
    static void clear(LargeKit I, double x, double y, double z) { if (!inside(I, x, y, z)) return; int i = index(I, x, y, z), k = Mat.kind(I.v[i]); if (k == 1 || k == 3 || k == 4) { I.v[i] = 0; I.blocks.remove(i); } }
    /** End frame: footings four deep, posts, tie beam with brackets, lamps under it, back stays to stone anchors. out = +1 or -1: direction along the axis away from the span. */
    private static void frame(LargeKit I, double[] p, double[] q, boolean alongX, int out, Style m, double mast) {
        int y = (int) Math.floor(p[1]); String ax = alongX ? "z" : "x"; int top = y + (int) mast;
        // the landing behind the lip: a stone apron the deck runs onto, let into the ground
        for (int e = 0; e <= 4; e++) for (int w = -3; w <= 3; w++) { double px = alongX ? p[0] + out * e : p[0] + w, pz = alongX ? p[2] + w : p[2] + out * e; if (e > 0) { for (int k = 0; k < 4; k++) if (Math.abs(w) < 3) clear(I, px, y + k, pz); set(I, px, y - 1, pz, Math.abs(w) == 3 ? m.stone : (e + w & 1) == 0 || m.stone.contains("mangrove") ? m.stone : "polished_andesite"); } for (int k = 2; k < 7; k++) if (!solid(I, px, y - k, pz) && k < 7 - Math.max(0, 3 - e)) set(I, px, y - k, pz, m.stone); }
        for (int g = -1; g < 2; g += 2) {
            double px = alongX ? p[0] + out : p[0] + 2 * g, pz = alongX ? p[2] + 2 * g : p[2] + out; for (int k = 1; k < 6; k++) set(I, px, y - k, pz, m.stone); for (int k = 0; k < 2; k++) set(I, px, y + k, pz, m.stone); for (int k = y + 2; k <= top; k++) set(I, px, k, pz, m.beam + "[axis=y]"); set(I, px, top + 1, pz, m.wood + "_slab[type=bottom]");
            // collar of trapdoors where timber meets stone
            for (int d = 0; d < 4; d++) { double cx = px + DX[d], cz = pz + DZ[d]; if (!solid(I, cx, y + 2, cz) && Mat.kind(mat(I, cx, y + 2, cz)) == 0 && !(alongX ? d == (g > 0 ? 3 : 1) : d == (g > 0 ? 2 : 0))) set(I, cx, y + 2, cz, m.wood + "_trapdoor[facing=" + FACE[d] + ",half=bottom,open=true]"); }
            // cable over the post, stay down to its anchor
            double sx = alongX ? p[0] : px, sz = alongX ? pz : p[2]; for (int k = (int) Math.rint(p[1] + mast); k <= top; k++) set(I, sx, k, sz, m.rope);
            int hold = -1; for (int e = 9; e > 3; e--) if (I.at(alongX ? p[0] + out * e : px, alongX ? pz : p[2] + out * e) > y - 4) { hold = e; break; } int last = top; for (int e = 2; e <= hold; e++) { int k = (int) Math.rint(top - (e - 1) * (mast + .5) / (hold - 2.)); double bx = alongX ? p[0] + out * e : px, bz = alongX ? pz : p[2] + out * e; boolean end = e >= hold - 1 || solid(I, bx, k, bz) && k <= y; for (int h = Math.min(k, last); h <= Math.max(k, last); h++) if (!end) set(I, bx, h, bz, m.rope); last = k; if (end) { int gr = I.at(bx, bz); for (int h = Math.min(gr, y) - 3; h <= Math.max(k, gr); h++) set(I, bx, h, bz, m.stone); set(I, bx, Math.max(k, gr) + 1, bz, m.stone.contains("mangrove") ? "stripped_mangrove_wood" : "chiseled_stone_bricks"); break; } }
        }
        for (int w = -3; w <= 3; w++) { double px = alongX ? p[0] + out : p[0] + w, pz = alongX ? p[2] + w : p[2] + out; if (Math.abs(w) != 2) set(I, px, top - 1, pz, m.beam + "[axis=" + ax + "]"); if (Math.abs(w) == 1) set(I, px, top - 2, pz, m.wood + "_stairs[facing=" + (alongX ? w > 0 ? "south" : "north" : w > 0 ? "east" : "west") + ",half=top]"); if (w == 0) { set(I, px, top - 2, pz, "chain[axis=y]"); set(I, px, top - 3, pz, "lantern[hanging=true]"); } }
    }
}
