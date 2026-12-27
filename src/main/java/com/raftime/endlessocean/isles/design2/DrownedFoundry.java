package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/**
 * 103 Drowned Foundry. A ship nobody finished lies on keel blocks in a flooded yard; behind it a forge with three arches leans on a cliff black with soot.
 * Local axes: u right, v from the yard (-50) through the arches (0) to the cliff (24 and more), y from the floor of the forge. The lava waits behind a gate up on the ledge at the back.
 */
public final class DrownedFoundry implements Blueprint {
    private static final String PLAN = "37.224372 35.7376 32.2436 22.27 x2.475564"; private static final int FLOOR = 6, LEDGE = 12, BACK = 24;
    @Override public Volume build(long seed) { return new Work(seed); }

    private static final class Work extends TrialKit {
        final Sketch S; final Frame F; final double[] focus, land; final double[][] way; final int side, lie, broken, stacks; final double us, prog; final boolean turned; double[] fall; double[][] canal; double[] wreck; final double[] soot = new double[n2];
        Work(long seed) {
            super(262, 112, seed, 30); pal = "ash waste"; temp = .4; humid = -.4; relief = .5;
            int turn = (int) (hash(seed, 3, 103) * 4); S = new Sketch(PLAN, 212, seed, .07, hash(seed, 7, 41) < .5, turn * PI / 2); focus = S.spot("73"); land = S.spot("36");
            double ax = focus[0] - land[0], az = focus[1] - land[1]; int q = Math.abs(az) >= Math.abs(ax) ? az > 0 ? 0 : 2 : ax > 0 ? 3 : 1; F = new Frame(focus[0], focus[1], FLOOR, q);
            double[] plan = S.field(this); int right = 0, left = 0; for (int v = -80; v < -34; v += 2) for (int u = 4; u < 34; u += 2) { if (plan[cell(F.X(u, v), F.Z(u, v))] > 0) right++; if (plan[cell(F.X(-u, v), F.Z(-u, v))] > 0) left++; } side = right < left ? 1 : -1; // the ship lies where the sea is near
            lie = (int) (hash(seed, 8, 103) * 3); broken = (int) (hash(seed, 9, 103) * 3); stacks = 2 + (int) (hash(seed, 11, 103) * 2); us = side * 17; prog = .3 + .55 * hash(seed, 12, 103); turned = hash(seed, 13, 103) < .5;
            double[] in = F.P(-side * 6, -44); double wx = in[0] - land[0], wz = in[1] - land[1], bow = (hash(seed, 10, 103) - .5) * .4; way = new double[][]{land, {land[0] + wx * .5 - wz * bow, land[1] + wz * .5 + wx * bow}, in, F.P(-side * 3, -1)};
            ground(); yard(); hall(); furnace(); stair(); chimneys(); ship(); wreck(); approach(); done();
        }

        // ------------------------------------------------------------ the island
        void ground() {
            double[] p = S.field(this), n = noise(15, seed + 1, 3), g = noise(50, seed + 2, 2), safe = free(way, 8); edit(safe, (a, x, z, c) -> { double u = Math.abs(F.U(x, z)), v = F.V(x, z); return Math.min(a, v > -56 && v < 44 ? sm(34, 44, u) : 1); }); fall = weather(p, safe, 1.0, 8 + r.integers(0, 6)); Line l = seg(way);
            // the slip runs out to the nearest open water
            double bx = F.X(us, -40), bz = F.Z(us, -40), best = 1e9, ba = 0; for (int i = 0; i < 24; i++) { double a = F.a - PI / 2 + (i % 2 == 0 ? 1 : -1) * (i / 2) * .13; double[] o = {F.X(us, -40) + 0, 0}; double dx = Math.cos(a), dz = Math.sin(a); int k = 6; while (k < 110 && inside(bx + dx * k, bz + dz * k) && p[cell(bx + dx * k, bz + dz * k)] > -.6) k++; double hit = 0; for (int e = 14; e < k; e += 3) { Near nw = new Near(); Grid.seg(bx + dx * e, bz + dz * e, way, nw); if (nw.d < 13) hit = 400; } if (k + hit + i * .8 < best) { best = k + hit + i * .8; ba = a; } }
            double L = Math.min(best, 110); double[] mid = {bx + Math.cos(ba) * L * .5 + r.uniform(-4, 4), bz + Math.sin(ba) * L * .5 + r.uniform(-4, 4)}; canal = new double[][]{{F.X(us, -30), F.Z(us, -30)}, {bx, bz}, mid, {bx + Math.cos(ba) * (L + 14), bz + Math.sin(ba) * (L + 14)}}; Line cut = seg(canal);
            double[] h = field((x, z, c) -> { double e = p[c]; if (e < 0) return Math.max(e * 6.5 - 1 + 1.5 * n[c], 3 - sea); if (e < .8) return .5 + (3 + 2 * g[c]) * e; double raw = 3.5 + (e - .8) * 4.3 + 3 * n[c] + 9 * g[c], st = lie == 0 ? 8 : 5.5, t = raw / st, f = Math.floor(t); double k = sm(-.3, .5, n[c]); return Math.max(1.5, raw * (1 - k) + k * st * (f + sm(.3, .75, t - f)) + 1); });
            // the cliff: a wall of columns behind and beside the forge, highest over the back, lower on one flank
            edit(h, (a, x, z, c) -> { double u = F.U(x, z), v = F.V(x, z), w = Math.abs(u); if (v < -2 || v > 78 || w > 66) return a; double top = FLOOR + 33 + (lie == 1 ? 7 : 0) * Math.signum(u * side) * sm(0, 24, w) + 4 * g[c], arm = u * side > 0 ? 20 : 27, back = Math.max(0, v - 40) * (lie == 2 ? 1.5 : 1.05), flank = Math.max(0, w - 26) * (lie == 0 ? 1.1 : .75), front = Math.max(0, arm - 4 - v + 6 * n[c]) * (1.6 - sm(24, 40, w) * .5);
                double k = 5 * Math.floor((top - back - flank - front + 4 * n[c]) / 5) + 5 * sm(.2, .8, ((top - back - flank - front + 4 * n[c]) / 5) % 1) + 1.5 * n[c]; return Math.max(a, Math.min(k, 2.4 * (Math.min(nx / 2. - Math.abs(x), nz / 2. - Math.abs(z)) - 9) - 6 + 4 * n[c])); }); // it comes down to the sea before the edge of the drawing
            double[] ok = field((x, z, c) -> { double u = Math.abs(F.U(x, z)), v = F.V(x, z); return sm(24, 32, l.d()[c]) * (v > -56 && v < 42 ? sm(34, 46, u) : 1); }); double[] bare = scars(h, ok, r.uniform(0, 2 * PI), 3);
            // floor of the forge, the working ledge behind it, the yard in front
            edit(h, (a, x, z, c) -> { double u = F.U(x, z), v = F.V(x, z), w = Math.abs(u); if (v >= -1 && v <= BACK && w <= 21) return FLOOR; if (v > BACK && v < 30 && w < 27) return FLOOR + LEDGE; double su = -side * u; if (su > 21 && su < 27 && v > -1 && v <= BACK) return FLOOR + clip(Math.floor(v / 2), 0, LEDGE); if (v < -1 && v > -50) { double d = w - 31 - 3 * n[c]; if (d < 0) return FLOOR; return d < 14 ? Math.max(Math.min(a, FLOOR + d * 1.6), d < 9 ? FLOOR * (1 - sm(1, 9, d)) : -99) : a; } return a; });
            edit(h, (a, x, z, c) -> { if (F.V(x, z) > -47) return a; double t = clip(l.t()[c] * 1.25, 0, 1), d = l.d()[c], want = 2.4 + (FLOOR - 2.4) * clip((t - .2) / .7, 0, 1) - Math.max(0, d - 4.5) * .8 + .4 * n[c]; if (d < 24) a = Math.min(a, want + 1.5 + Math.max(0, d - 7) * .8); return d < 13 && want > a ? want : a; });
            Line view = seg(new double[][]{{land[0] * 1.6 - F.X(0, -30) * .6, land[1] * 1.6 - F.Z(0, -30) * .6}, F.P(0, -30)}); edit(h, (a, x, z, c) -> { if (F.V(x, z) > -46) return a; double lid = 4 + 1.2 * n[c] + (FLOOR - 4) * sm(.5, .95, view.t()[c]) + Math.max(0, view.d()[c] - 19 - 5 * g[c]) * .8; return Math.min(a, lid); });
            // the basin and its way to the sea
            edit(h, (a, x, z, c) -> { double u = F.U(x, z), v = F.V(x, z), d = Math.max(Math.abs(u - us) - 11, Math.max(-48 - v, v + 9)); if (d <= 0) return -4; double e = cut.d()[c] - 6 - 1.5 * n[c]; if (v < -44 && e < 9) return Math.min(a, Math.max(-5, -4 + Math.max(0, e) * 1.6)); return a; });
            ground(h); for (int i = 0; i < 9; i++) { double in = r.uniform(-9, 5), al = r.uniform(-fall[4], fall[4]), px = fall[0] + fall[2] * in - fall[3] * al, pz = fall[1] + fall[3] * in + fall[2] * al, R = r.uniform(1.6, 4); if (at(px, pz) < 1) ball(px, Math.max(at(px, pz), 2 - sea) + R * .4, pz, R, STONE, R * r.uniform(.8, 1.5)); }
            loose(kinds(1), false, 0, false); int[] f = floor(); double[] sl = slope(real(f)); N3 b = noise3(9, 20, 9, 2, 8);
            for (int c = 0; c < n2; c++) { double u = F.U(X[c], Z[c]), v = F.V(X[c], Z[c]); soot[c] = sm(66, 34, hypot(u, (v - 22) * 1.15)) + .35 * n[c]; }
            paint((c, Y, m) -> { if (m != STONE.id) return null; int y = Y - sea; double q = b.at(c, Y); if (Y == f[c]) { if (y < 1.5 + n[c]) return q > .15 ? GRAVEL : q < -.2 ? BLACKSTONE : BASALT; double v = F.V(X[c], Z[c]); if (sl[c] < 1.4) return soot[c] > .55 ? q > 0 ? BLACKSTONE : BASALT : bare[c] > .5 ? TUFF : g[c] + .5 * n[c] > .3 ? GRAVEL : n[c] < -.4 ? DEEPSLATE : q > .1 ? TUFF : BASALT; } if (soot[c] > .5) return q > .1 ? BLACKSTONE : q < -.35 ? DEEPSLATE : BASALT; return Math.floorMod((int) (y + 3 * g[c] + 2 * q), 9) < 2 ? TUFF : soot[c] + .4 * q > .25 ? BASALT : q > .2 ? DEEPSLATE : ANDESITE; }); flood();
        }

        // ------------------------------------------------------------ masonry
        void b(double u, double y, double v, String s, Mat m) { F.block(u, y, v, "minecraft:" + s, m); }
        void step(double u, double y, double v, String kind, double du, double dv, boolean top) { b(u, y, v, kind + "_stairs[facing=" + F.dir(du, dv) + ",half=" + (top ? "top" : "bottom") + "]", BRICK_BLACK); }
        /** Sooty wall: dark brick, worn more the lower it is. */
        void wall(double u, double y, double v) { double k = hash(Math.round(u * 31 + y * 7), Math.round(v * 13 + y), seed) * .3 + .55 + .9 * fbm((u + v) / 6., y / 5., seed + 53, 2); b(u, y, v, k < .62 ? "deepslate_bricks" : k < .7 ? "cracked_deepslate_bricks" : k < 1.05 ? "polished_blackstone_bricks" : "cracked_polished_blackstone_bricks", k < .7 ? BRICK_DEEP : BRICK_BLACK); }
        void trim(double u, double y, double v) { b(u, y, v, "polished_blackstone", BRICK_BLACK); }
        String along(boolean u) { return (Math.abs(F.c) == 1) == u ? "x" : "z"; }

        void yard() {
            // quay walls round the basin, stairs down to the water at the near end
            for (int k = -12; k <= 12; k++) for (int v = -49; v <= -8; v++) { boolean rim = Math.abs(k) == 12 || v == -8; if (!rim || v < -45 && at(F.X(us + k, v), F.Z(us + k, v)) < 3) continue; for (int y = -11; y <= -1; y++) if (y == -1) b(us + k, y, v, "polished_blackstone", BRICK_BLACK); else wall(us + k, y, v); if (v % 6 == 0 && Math.abs(k) == 12) { b(us + k, 0, v, "polished_blackstone_wall[up=true]", BRICK_BLACK); } }
            for (int i = 0; i <= 5; i++) for (int v = -14; v <= -12; v++) { double u = us - side * (11 - i); for (int y = -10; y <= -2 - i; y++) wall(u, y, v); step(u, -1 - i, v, "polished_blackstone_brick", -side, 0, false); for (int y = -i; y < 3; y++) F.put(u, y, v, AIR); }
            for (int u = -30; u <= 30; u++) for (int v = -48; v <= -2; v++) { if (at(F.X(u, v), F.Z(u, v)) != FLOOR || Math.abs(u - us) <= 12) continue; double k = hash(u, v, seed), e = Math.abs(u + side * 5) + 3 * fbm(u / 6., v / 6., seed + 17, 2); if (e < 6.5 && k < .85) b(u, -1, v, k < .4 ? "polished_blackstone_bricks" : k < .6 ? "deepslate_tiles" : k < .75 ? "cobbled_deepslate" : "cracked_polished_blackstone_bricks", BRICK_BLACK); }
            // iron plates, chain and timber laid out for the ship
            double t = -side * 16; for (int i = 0; i < 3; i++) for (int v = -30 + i * 7; v < -25 + i * 7; v++) for (int y = 0; y < 3 - i; y++) b(t + y % 2, y, v, y == 1 ? "spruce_log[axis=" + along(false) + "]" : "dark_oak_log[axis=" + along(false) + "]", LOG_DARK);
            for (int i = 0; i < 3; i++) { b(t - side * 3, i, -13, i == 2 ? "waxed_exposed_cut_copper" : "iron_block", IRON); b(t - side * 4, 0, -13 - i, "waxed_cut_copper", COPPER); } b(t, 0, -9, "anvil[facing=north]", IRON);
            // a hoist over the hull: two pairs of legs and a hook
            for (int s = -1; s <= 1; s += 2) for (int e = -1; e <= 1; e += 2) F.tube(.8, LOG_DARK, new double[]{us + s * 13, -2, -20 + e * 4}, new double[]{us + s * 9, 19, -20 + e * .4}); for (int k = -11; k <= 11; k++) for (int e = 0; e < 2; e++) b(us + k, 19 + e, -20, e == 1 ? "waxed_weathered_cut_copper" : "dark_oak_log[axis=" + along(true) + "]", LOG_DARK);
            for (int y = 13; y <= 18; y++) b(us + 3, y, -20, "chain[axis=y,waterlogged=false]", IRON); for (int k = 2; k <= 4; k++) b(us + k, 12, -20, "waxed_cut_copper", COPPER); b(us - 8, 18, -20, "lantern[hanging=true]", LANTERN); b(us + 8, 18, -20, "lantern[hanging=true]", LANTERN);
        }

        static final int EAVE = 14, HW = 20;
        static double arch(double k, double w, double spring) { return spring + Math.sqrt(Math.max(0, w * w - k * k)); }
        boolean holed(int u, int v) { double cx = side * 11, cz = 7, d = hypot((u - cx) / 1.3, v - cz) + 2.5 * fbm(u / 4., v / 4., seed + 91, 2); return d < 6 + 3 * hash(seed, 14, 103); }
        void hall() {
            F.air(-HW - 1, 0, -1, HW + 1, 34, BACK);
            for (int u = -HW - 1; u <= HW + 1; u++) for (int v = -2; v <= BACK; v++) for (int y = -4; y <= -1; y++) { double k = hash(u * 3 + y, v, seed); if (y < -1) F.put(u, y, v, BLACKSTONE); else b(u, y, v, Math.floorMod(u, 5) == 0 || Math.floorMod(v, 6) == 2 ? "polished_blackstone" : k < .75 ? "deepslate_tiles" : "cracked_deepslate_tiles", BRICK_DEEP); }
            // roof line: two slopes, its middle raised
            for (int u = -HW - 1; u <= HW + 1; u++) { double a = Math.abs(u), top = EAVE + Math.floor((HW + 1 - a) * .5);
                for (int v = 0; v <= BACK; v++) { boolean front = v <= 1, back = v == BACK, sidew = a >= HW, rib = v == 8 || v == 16;
                    if (front) { double c = a <= 6 ? a : Math.abs(a - 13.5), w = a <= 6 ? 5 : 4.5, open = arch(c, w, 6); for (int y = 0; y < top; y++) if (!(c < w && y < open)) { if (c < w + 1.2 && y < arch(c, w + 1.4, 6) && y >= 0) trim(u, y, v); else wall(u, y, v); } }
                    else if (back) for (int y = 0; y < top; y++) wall(u, y, v);
                    else if (sidew) for (int y = 0; y < EAVE; y++) wall(u, y, v);
                    if (v <= 1 || back || !holed(u, v)) { b(u, top, v, (u + v * 3) % 7 == 0 ? "cracked_deepslate_tiles" : "deepslate_tiles", BRICK_DEEP); if (a < 2) b(u, top + 1, v, "waxed_weathered_cut_copper", VERDIGRIS); }
                    if (rib && (a < 9 || !holed(u, v))) { b(u, EAVE - 1, v, "waxed_weathered_copper", VERDIGRIS); for (int y = EAVE; y < top; y++) if (Math.floorMod(u, 4) == 0) b(u, y, v, "waxed_weathered_copper", VERDIGRIS); } } }
            // pillars that carry the ribs, a niche behind each hammer to stand in
            for (int s = -1; s <= 1; s += 2) for (int v : new int[]{8, 16}) { for (int y = 0; y < EAVE; y++) if (v == 16 || y > 4) trim(s * 19, y, v); b(s * 18, EAVE - 2, v, "polished_blackstone", BRICK_BLACK); b(s * 18, EAVE - 1, v, "polished_blackstone", BRICK_BLACK); b(s * 17, EAVE - 1, v, "polished_blackstone", BRICK_BLACK); b(s * 17, EAVE - 2, v, "lantern[hanging=true]", LANTERN); }
            for (int s = -1; s <= 1; s += 2) for (int v = 4; v <= 12; v++) { boolean in = v >= 6 && v <= 10; for (int k = 20; k <= 23; k++) for (int y = -1; y <= 5; y++) if (in && k < 23 && y >= 0 && y < 4) F.put(s * k, y, v, AIR); else if (y == -1) b(s * k, y, v, "yellow_terracotta", TERRACOTTA_YELLOW); else wall(s * k, y, v); if (v == 5 || v == 11) { for (int y = 0; y < 5; y++) trim(s * 19, y, v); b(s * 18, 3, v, "lantern[hanging=false]", LANTERN); trim(s * 18, 2, v); for (int y = 0; y < 2; y++) b(s * 18, y, v, "polished_blackstone_wall[up=true]", BRICK_BLACK); } }
            // roof that came down lies under its hole
            for (int i = 0; i < 26; i++) { int u = rint(side * 13 + r.uniform(-6, 6)), v = rint(r.uniform(2, 6)), y = F.at(u, v); if (Math.abs(u - side * 10) < 4 && v > 3 || y != 0 || Math.abs(u) > 18 || Math.abs(u) < 7) continue; b(u, 0, v, r.random() < .5 ? "deepslate_tile_slab[type=bottom,waterlogged=false]" : "cobbled_deepslate", BRICK_DEEP); }
            for (int s = -1; s <= 1; s += 2) hammer(s);
            // the great anvil on its step
            for (int u = -5; u <= 5; u++) for (int v = 6; v <= 12; v++) { boolean edge = Math.abs(u) == 5 || v == 6 || v == 12; if (Math.abs(u) == 5 && (v == 6 || v == 12)) continue; if (edge) step(u, 0, v, "polished_blackstone_brick", Math.abs(u) == 5 ? -Math.signum(u) : 0, Math.abs(u) == 5 ? 0 : v == 6 ? 1 : -1, false); else b(u, 0, v, (u + v) % 2 == 0 ? "polished_blackstone" : "deepslate_tiles", BRICK_BLACK); }
            for (int u = -2; u <= 2; u++) for (int v = 8; v <= 10; v++) { b(u, 1, v, "polished_blackstone_bricks", BRICK_BLACK); if (Math.abs(u) < 2) for (int y = 2; y <= 3; y++) b(u, y, v, "waxed_exposed_cut_copper", COPPER); } for (int u = -4; u <= 3; u++) for (int v = 8; v <= 10; v++) for (int y = 4; y <= 5; y++) if (y == 5 || u > -4) b(u, y, v, "iron_block", IRON); b(-5, 5, 9, "iron_block", IRON); b(4, 4, 9, "iron_block", IRON);
            for (int u = -1; u <= 1; u++) b(u, 1, 7, u == 0 ? "air" : "chiseled_polished_blackstone", u == 0 ? AIR : BRICK_BLACK); F.hook("reward", 0, 1, 7, 0); F.hook("reward2", -3, 1, 8, 0); b(2, 6, 9, "waxed_copper_block", COPPER); b(1, 6, 9, "waxed_copper_block", COPPER); b(2, 7, 9, "waxed_cut_copper_slab[type=bottom,waterlogged=false]", COPPER);
            // a round window over the middle arch, orange from the fire behind it
            for (int u = -4; u <= 4; u++) for (int y = 13; y <= 21; y++) { double d = hypot(u, y - 17); if (d < 4.6) for (int v = 0; v <= 1; v++) b(u, y, v, d > 3.4 ? "waxed_cut_copper" : u == 0 || y == 17 ? "waxed_weathered_copper" : "orange_stained_glass", d > 3.4 ? COPPER : u == 0 || y == 17 ? VERDIGRIS : SHROOMLIGHT); } for (int k = -2; k <= 2; k += 4) for (int y = 15; y <= 19; y += 4) b(k, y, 1, "shroomlight", SHROOMLIGHT);
            F.sign(-side * 7, 0, 3, 0, -1, "foundry.trial");
        }
        /** A trip hammer: two posts, an axle in bearing blocks, a beam that carries the head. The head itself belongs to the trial. */
        void hammer(int s) {
            int u = s * 11, v = 8; for (int a = -2; a <= 2; a++) for (int c = -2; c <= 2; c++) b(u + a, -1, v + c, Math.max(Math.abs(a), Math.abs(c)) == 2 ? "yellow_terracotta" : "polished_blackstone_bricks", Math.max(Math.abs(a), Math.abs(c)) == 2 ? TERRACOTTA_YELLOW : BRICK_BLACK);
            for (int e = -1; e <= 1; e += 2) { for (int y = 0; y <= 9; y++) for (int k = 0; k < (y < 2 ? 2 : 1); k++) b(u + e * (3 + 0), y, v + 3 + k, y == 8 ? "waxed_cut_copper" : "polished_blackstone_bricks", BRICK_BLACK); b(u + e * 3, 8, v + 4, "waxed_cut_copper", COPPER); b(u + e * 3, 8, v + 2, "waxed_cut_copper", COPPER); }
            for (int a = -4; a <= 4; a++) b(u + a, 9, v + 3, "polished_basalt[axis=" + along(true) + "]", BASALT); for (int c = -1; c <= 7; c++) for (int a = 0; a < 1; a++) { b(u, 10, v + c, "waxed_oxidized_cut_copper", VERDIGRIS); } for (int a = -1; a <= 1; a++) b(u + a, 9, v + 7, "polished_blackstone_bricks", BRICK_BLACK); b(u, 8, v + 7, "iron_block", IRON); b(u, 9, v, "waxed_oxidized_copper", VERDIGRIS); for (int y = 7; y <= 8; y++) b(u, y, v, "waxed_oxidized_copper", VERDIGRIS);
            for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) for (int y = 1; y <= 6; y++) if (y > 3) b(u + a, y, v + c, "iron_block", IRON); else F.put(u + a, y, v + c, AIR); for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) b(u + a, 0, v + c, "polished_blackstone", BRICK_BLACK); F.bulb("hammer" + (s < 0 ? 0 : 1), u, 0, v);
            for (int k = 0; k < 2; k++) { b(u + (k * 2 - 1) * 1, 0, v + 6, "blast_furnace[facing=" + F.dir(0, -1) + ",lit=true]", MAGMA); b(u + (k * 2 - 1) * 1, 1, v + 6, "polished_blackstone_bricks", BRICK_BLACK); } b(u, 0, v + 6, "polished_blackstone_bricks", BRICK_BLACK); b(u, 1, v + 6, "polished_blackstone_bricks", BRICK_BLACK);
        }
        /** Lava behind a gate on the ledge, a spout through the back wall, the crucible, a covered channel under the floor. */
        void furnace() {
            F.air(-1, LEDGE, 25, 1, LEDGE + 8, 29); int y0 = LEDGE - 1;
            for (int u = -7; u <= 7; u++) for (int v = 30; v <= 40; v++) for (int y = y0 - 2; y <= y0 + 9; y++) { double d = Math.max(hypot(u / 5.5, (v - 35) / 4.5), 0), top = y0 + 6.5 * Math.sqrt(Math.max(0, 1 - d * d)); if (v == 30 && !(Math.abs(u) <= 1 && y >= y0 && y <= y0 + 3)) { if (Math.abs(u) <= 3 && y <= y0 + 5) trim(u, y, v); else if (Math.abs(u) <= 7) F.put(u, y, v, BLACKSTONE); continue; } if (v == 30) continue; if (d < 1 && y == y0) F.put(u, y, v, LAVA); else if (d < 1 && y > y0 && y < top || v == 31 && Math.abs(u) <= 1 && y > y0 && y < y0 + 4) F.put(u, y, v, AIR); else F.put(u, y, v, y < y0 ? BLACKSTONE : BASALT); }
            for (int u = -1; u <= 1; u++) for (int y = y0 + 1; y <= y0 + 3; y++) b(u, y, 30, y == y0 + 2 ? "waxed_weathered_copper" : "iron_block", IRON); for (int u = -1; u <= 1; u++) if (u != 0) trim(u, y0, 30); b(0, y0, 30, "iron_block", IRON); F.span("gate", -1, y0 + 1, 30, 1, y0 + 3, 30);
            trim(-1, y0, 31); trim(1, y0, 31); for (int k : new int[]{-1, 1}) { trim(k, y0 - 1, 31); } F.put(0, y0, 31, LAVA); trim(0, y0 - 1, 31);
            // the gate is only as wide as the channel at its foot: keep the two corner stones out of the span
            for (int v = 22; v <= 29; v++) for (int u = -1; u <= 1; u++) { b(u, y0 - 1, v, "polished_blackstone_bricks", BRICK_BLACK); if (u == 0) F.put(u, y0, v, AIR); else { trim(u, y0, v); if (v > BACK && v < 30) b(u, y0 + 1, v, "polished_blackstone_wall[up=true]", BRICK_BLACK); } if (v <= BACK) for (int y = y0 + 1; y <= y0 + 2; y++) F.put(u, y, v, AIR); if (v == BACK) trim(u, y0 + 3, v); }
            b(0, y0 - 1, 21, "air", AIR); F.put(0, y0, 21, AIR); for (int u = -1; u <= 1; u++) for (int v = 22; v <= 23; v++) b(u, y0 - 2, v, v == 23 ? "polished_blackstone_bricks" : "polished_blackstone_slab[type=top,waterlogged=false]", BRICK_BLACK);
            F.span("race", 0, y0, 30, 0, y0, 21); F.hook("spout", 0, 3, 21, 0);
            for (int u = -6; u <= 6; u++) for (int v = 14; v <= 23; v++) { double d = hypot(u, v - 19); if (d > 5.4) continue; for (int y = -1; y <= 3; y++) if (d < 3.8) { if (y == -1) trim(u, y, v); else if (y == 0 || y == 1) b(u, y, v, "polished_blackstone_bricks", BRICK_BLACK); else F.put(u, y, v, AIR); } else if (d < 4.9 || y < 2) b(u, y, v, y == 3 ? "waxed_cut_copper" : y == 1 ? "waxed_weathered_cut_copper" : "polished_blackstone_bricks", y == 3 ? COPPER : BRICK_BLACK); }
            F.hook("crucible", 0, 2, 19, 3.8);
            // under the floor from the crucible to the quench pit in the yard, covered with grates one can walk on
            for (int v = -7; v <= 13; v++) for (int u = -1; u <= 1; u++) { b(u, -3, v, "polished_blackstone_bricks", BRICK_BLACK); if (u != 0 || v == 13 || v == -7) b(u, -2, v, "polished_blackstone_bricks", BRICK_BLACK); else F.put(u, -2, v, AIR); if (u == 0 && v < 13 && v > -7) b(u, -1, v, "waxed_weathered_copper_grate[waterlogged=false]", VERDIGRIS); else if (v < 6) trim(u, -1, v); } F.span("runnel", 0, -2, -6, 0, -2, 12);
        }
        /** Steps up beside the forge to the ledge, and the sluice wheel next to the channel. */
        void stair() {
            int s = -side; for (int v = -1; v <= BACK; v++) { int k = (int) clip(Math.floor(v / 2.) + (v < 0 ? 1 : 0), 0, LEDGE); for (int u = 22; u <= 25; u++) { for (int y = k; y < k + 9; y++) F.put(s * u, y, v, AIR); for (int y = Math.max(-2, k - 4); y < k; y++) wall(s * u, y, v); if (v >= 0 && v % 2 == 0 && k > 0) step(s * u, k - 1, v, "polished_blackstone_brick", 0, 1, false); } }
            for (int v = 8; v <= 20; v += 6) { int k = v / 2; b(s * 26, k + 2, v, "polished_blackstone", BRICK_BLACK); b(s * 25, k + 2, v, "polished_blackstone", BRICK_BLACK); b(s * 25, k + 3, v, "lantern[hanging=false]", LANTERN); }
            for (int u = -26; u <= 26; u++) for (int v = 25; v <= 29; v++) { if (Math.abs(u) <= 1) continue; F.air(u, LEDGE, v, u, LEDGE + 6, v); for (int y = LEDGE - 3; y < LEDGE; y++) if (y == LEDGE - 1) b(u, y, v, hash(u, v, seed) < .8 ? "polished_blackstone_bricks" : "cracked_polished_blackstone_bricks", BRICK_BLACK); else F.put(u, y, v, BLACKSTONE); }
            b(s * 3, LEDGE, 28, "polished_blackstone", BRICK_BLACK); F.bulb("sluice", s * 3, LEDGE + 1, 28); b(s * 3, LEDGE + 2, 28, "waxed_cut_copper_slab[type=bottom,waterlogged=false]", COPPER); b(s * 4, LEDGE, 29, "polished_blackstone", BRICK_BLACK); b(s * 4, LEDGE + 1, 29, "lantern[hanging=false]", LANTERN); b(s * 12, LEDGE, 29, "polished_blackstone", BRICK_BLACK); b(s * 12, LEDGE + 1, 29, "lantern[hanging=false]", LANTERN); F.sign(s * 6, LEDGE, 28, 0, -1, "foundry.sluice");
        }
        void chimneys() {
            for (int i = 0; i < stacks; i++) { double u = stacks == 2 ? (i * 2 - 1) * 14 : (i - 1) * 15 + (i == 1 ? side * 4 : 0), v = 37 + (i == 1 && stacks == 3 ? 9 : 2 * hash(i, 5, seed)), R = 4.2 + hash(i, 6, seed), top = 50 + 11 * hash(i, 7, seed); boolean cut = i == broken; if (cut) top = 34; double T = top, base = 8;
                F.sdf((x, y, z) -> { double t = (y - base) / 50, rr = R * (1.25 - .5 * clip(t, 0, 1)); double rag = cut ? 2 * Math.sin((x - u) * .7 + 1) + 1.5 * Math.cos((z - v) * .9) : 0; double d = hypot(x - u, z - v); return y > T + rag ? 9 : y > T - (cut ? 3 : 14) && d < rr - 2.2 ? 9 : d - rr; }, BRICK_BLACK, u - 8, u + 8, base, T + 7, v - 8, v + 8);
                for (int k = 0; k < 4; k++) { double y = 26 + k * 7; if (y > T - 3) break; double rr = R * (1.25 - .5 * clip((y - base) / 50, 0, 1)); F.ring(u, y, y, v, rr + .7, k % 2 == 0 ? VERDIGRIS : COPPER, 1.8); } if (!cut) { F.ring(u, T - 1, T, v, R * .8 + 1.2, BRICK_DEEP, 2.2); F.cyl(u, T - 13, T - 13, v, R * .6, MAGMA); F.cyl(u, T - 5, T - 5, v, R * .8, BRICK_DEEP); b(rint(u), T - 4 < 0 ? 0 : rint(T - 5) + 1, rint(v), "campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]", MAGMA); } else { double du = u > 0 ? 1 : -1; for (int k = 0; k < 7; k++) F.ball(u + du * (8 + k * 2.4) + r.uniform(-1, 1), F.at(u + du * (8 + k * 2.4), v + 3) + .6, v + 3 + r.uniform(-1, 1), 2.2 - k * .12, k % 3 == 1 ? BRICK_DEEP : BRICK_BLACK); } }
        }

        // ------------------------------------------------------------ the ship
        void ship() {
            double v0 = -46, L = 36, B = 7.2, D = 10, y0 = -4; Mat[] mt = {LOG_DARK, PLANKS_DARK, COPPER, LOG_DARK, PLANKS, LOG_DARK};
            for (int k = 0; k < 6; k++) { double v = v0 + 3 + k * 6; for (int a = -4; a <= 4; a++) for (int e = 0; e < 2; e++) for (int y = -11; y <= y0 - 1; y++) if (Math.abs(a) <= 4 - Math.max(0, y + 7)) b(us + a, y, v + e, y == y0 - 1 ? "dark_oak_log[axis=" + along(true) + "]" : "polished_blackstone_bricks", y == y0 - 1 ? LOG_DARK : BRICK_BLACK); for (int s = -1; s <= 1; s += 2) F.tube(.7, LOG_DARK, new double[]{us + s * 9, -9, v}, new double[]{us + s * 5.4, 1.5, v}); }
            for (int mode = 0; mode < 6; mode++) { int md = mode; F.sdf((a, y, z) -> { double t = (z - v0) / L; if (turned) t = 1 - t; y -= y0; double w0 = B * clip(1 - Math.pow(Math.abs((t - .42) / .6), 2.5), 0, 1), sheer = D + 5 * (t - .45) * (t - .45) * 4, yy = clip(y / D, 0, 1.3), w = w0 * Math.pow(yy, .42) * (.85 + .15 * yy), x = Math.abs(a - us), sh = Math.max(Math.abs(x - w + .5) - .9, Math.max(Math.abs(t - .5) - .5, -y));
                return switch (md) { case 0 -> Math.max(Math.max(sh - .35, mod(z, 4) - .95), y - sheer - 1.6 * Math.sin(t * 23 + Math.signum(a - us) * 2)); case 1 -> Math.max(sh, y - ((a - us) * side < 0 ? .75 : 1) * sheer * clip(prog * 2.2 - t * 1.05 + .14 * Math.sin(t * 29), .12, 1)); case 2 -> Math.max(sh, y - .33 * D * clip(prog * 2.4 - t * 1.1, .0, 1) - .7 * Math.sin(t * 38));
                    case 3 -> Math.max(Math.max(x - 1.1, Math.abs(y) - 1.1), Math.abs(t - .5) - .52); case 4 -> Math.max(Math.max(x - w + .4, Math.abs(y - .62 * D) - .55), Math.max(t - prog - .18, .1 - t)); default -> Math.max(Math.max(x - 1.1, Math.abs(Math.abs(t - .5) - .51) * L - 1.2), Math.max(-y, y - sheer - 3)); }; }, mt[md], us - B - 2, us + B + 2, y0 - 2, 14, v0 - 3, v0 + L + 3); }
            // a plank from the quay to the deck
            int pv = turned ? -20 : -36, dy = rint(y0 + .62 * D); for (int k = 0; k <= 9; k++) for (int e = 0; e < 2; e++) { double u = us - side * (12 - k); int y = rint((dy) * k / 7.); if (k > 7) y = dy; for (int q = y + 1; q < y + 4; q++) F.put(u, q, pv + e, AIR); b(u, y, pv + e, "dark_oak_planks", PLANKS_DARK); if (k > 0 && k < 8 && rint(dy * (k - 1) / 7.) < y) b(u, y - 1, pv + e, "dark_oak_planks", PLANKS_DARK); } F.label(us, -28, "The ship on its blocks", 12);
        }
        /** An older hull, buried to the deck in ash, still tight: its hold keeps what the yard owed. */
        void wreck() {
            double best = 1e9; Near nw = new Near(); double wx = 0, wz = 0; for (int i = 0; i < 400; i++) { double t = r.uniform(.15, .95), e = r.uniform(12, 24) * (r.random() < .5 ? 1 : -1); double[] a = way[t < .5 ? 0 : 1], c = way[t < .5 ? 1 : 2]; double w = t % .5 * 2, dx = c[0] - a[0], dz = c[1] - a[1], l = hypot(dx, dz), x = a[0] + dx * w - dz / l * e, z = a[1] + dz * w + dx / l * e; Grid.seg(x, z, way, nw); double k = Math.max(0, 12 - nw.d) * 9; Grid.seg(x, z, canal, nw); k += Math.max(0, 19 - nw.d) * 9; int lo = 99, hi = -99; for (int p = -8; p <= 8; p += 4) for (int q = -8; q <= 8; q += 4) { int y = at(x + p, z + q); lo = Math.min(lo, y); hi = Math.max(hi, y); } k += (hi - lo) * 2 + Math.max(0, 2 - lo) * 12; if (F.V(x, z) > -62 && Math.abs(F.U(x, z)) < 46) k += 60; if (k < best) { best = k; wx = x; wz = z; } }
            wx = Math.floor(wx) + .5; wz = Math.floor(wz) + .5; Near qn = new Near(); Grid.seg(wx, wz, way, qn); double px = way[0][0], pz = way[0][1], bd = 1e9; for (int i = 0; i < 2; i++) for (double t = 0; t < 1; t += .05) { double x = way[i][0] + (way[i + 1][0] - way[i][0]) * t, z = way[i][1] + (way[i + 1][1] - way[i][1]) * t; if (hypot(x - wx, z - wz) < bd) { bd = hypot(x - wx, z - wz); px = x; pz = z; } }
            int q = Math.abs(px - wx) > Math.abs(pz - wz) ? px > wx ? 3 : 1 : pz > wz ? 0 : 2, g = Math.max(2, at(wx, wz)); Frame G = new Frame(wx, wz, g, q); wreck = new double[]{wx, wz}; // v points to the way
            G.sdf((u, y, v) -> { double t = u / 11.5, w = 5.2 * clip(1 - Math.pow(Math.abs(t), 2.4), 0, 1) * (.7 + .3 * clip((y + 5) / 6, 0, 1)); return Math.max(Math.max(Math.abs(v) - w, Math.abs(t) - 1), Math.max(-6 - y, y - 1.2 - 2.2 * t * t)); }, PLANKS_DARK, -13, 13, -7, 5, -7, 7);
            G.sdf((u, y, v) -> { double t = u / 9.5, w = 3.6 * clip(1 - Math.pow(Math.abs(t), 2.4), 0, 1); return Math.max(Math.max(Math.abs(v) - w, Math.abs(t) - 1), Math.max(-4.4 - y, y + .6)); }, null, -13, 13, -7, 5, -7, 7);
            for (int i = 0; i <= 5; i++) for (int e = 0; e < 2; e++) { for (int y = -i; y < 4 - i + 1; y++) G.put(5 - i - 1 + 0, y, e, AIR); G.block(5 - i - 1, -1 - i + 0, e, "minecraft:dark_oak_stairs[facing=" + G.dir(1, 0) + ",half=bottom]", PLANKS_DARK); if (-2 - i > -5) G.block(5 - i - 1, -2 - i, e, "minecraft:dark_oak_planks", PLANKS_DARK); }
            for (int e = 0; e < 2; e++) for (int k = 0; k < 2; k++) for (int y = 0; y < 4; y++) G.put(5 + k, y, e, AIR); for (int u : new int[]{-7, 7}) for (int y = 1; y <= 7; y++) if (u > 0 ? y < 4 : true) G.block(u, y, 0, "minecraft:dark_oak_log[axis=y]", LOG_DARK);
            G.put(-5, -4, 0, CHEST); G.chest(-5, -4, 0, "secret"); secret(G.X(-5, 0), G.y - 4, G.Z(-5, 0)); G.block(-4, -1, 2, "minecraft:lantern[hanging=true]", LANTERN); G.block(-4, 0, 2, "minecraft:dark_oak_planks", PLANKS_DARK); G.block(-3, -4, -2, "minecraft:barrel[facing=up,open=false]", PLANKS); G.reach("buried hold", -4, -4, 0, 2.5, 0); G.sign(6, 2, 3, 0, 1, "foundry.secret"); wreckFrame = G;
        }
        Frame wreckFrame;

        // ------------------------------------------------------------ the way there
        void approach() {
            int[] f = floor(); Near n = new Near(); built(() -> { for (int c = 0; c < n2; c++) { double v = F.V(X[c], Z[c]); if (f[c] < sea || f[c] >= sea + FLOOR + 2 || v > -46) continue; Grid.seg(X[c], Z[c], way, n); double k = hash(c, 2, seed), e = n.d + .9 * fbm(X[c] / 4, Z[c] / 4, seed + 77, 2); if (e < 2.1) block(c, f[c], k < .8 ? "minecraft:polished_blackstone_bricks" : "minecraft:cracked_polished_blackstone_bricks", BRICK_BLACK); } });
            for (int i = 0; i < 10; i++) { double t = (i / 2 + .5) / 5; int e = i % 2 * 2 - 1; double[] a = t < .5 ? way[0] : way[1], c = t < .5 ? way[1] : way[2]; double w = (t % .5) * 2, dx = c[0] - a[0], dz = c[1] - a[1], q = hypot(dx, dz), x = a[0] + dx * w - dz / q * 3.7 * e, z = a[1] + dz * w + dx / q * 3.7 * e; int y = at(x, z); if (y < 1 || y > FLOOR + 3 || hash(i, 4, seed) < .25) continue; built(() -> { block(x, y, z, "minecraft:polished_blackstone_brick_wall[up=true]", BRICK_BLACK); block(x, y + 1, z, "minecraft:polished_blackstone_brick_wall[up=true]", BRICK_BLACK); block(x, y + 2, z, "minecraft:lantern[hanging=false]", LANTERN); }); }
            loose(kinds(1, 3, 4), false, 0, false); begin(land[0], land[1], 7); double[] m = moor(land, F.x, F.z); double tx = way[1][0] - way[0][0], tz = way[1][1] - way[0][1], tl = hypot(tx, tz); sign(land[0] + tx / tl * 4 - tz / tl * 2.4, land[1] + tz / tl * 4 + tx / tl * 2.4, F, "foundry.landing");
            woods(() -> { forest("dead", .0018, Opt.o().where((x, z, c) -> { Grid.seg(x, z, way, n); double away = n.d; Grid.seg(x, z, new double[][]{{m[2] + m[0] * 36, m[3] + m[1] * 36}, F.P(0, -10)}, n); return away > 12 && n.d > 18 && !hull(c) && hypot(x - wreck[0], z - wreck[1]) > 16 ? 1 : 0; }).lo(3)); });
            label(m[2] + m[0] * 34, m[3] + m[1] * 34, "eye: deck", 3); label(F.X(0, -8), F.Z(0, -8), "aim: deck", 24); double[] a = F.P(-side * 9, -50), b = F.P(side * 3, 0); label(a[0], a[1], "eye: yard", FLOOR + 2); label(b[0], b[1], "aim: yard", FLOOR + 14); a = F.P(-side * 4, 1); b = F.P(side * 6, 12); label(a[0], a[1], "eye: forge", FLOOR); label(b[0], b[1], "aim: forge", FLOOR + 4); a = F.P(-side * 14, 27); b = F.P(0, 29); label(a[0], a[1], "eye: sluice", FLOOR + LEDGE); label(b[0], b[1], "aim: sluice", FLOOR + LEDGE + 1); a = wreckFrame.P(4, 14); label(a[0], a[1], "eye: wreck", Math.max(wreckFrame.y + 3, at(a[0], a[1]) + 2)); label(wreck[0], wreck[1], "aim: wreck", wreckFrame.y);
        }
        boolean hull(int c) { double u = F.U(X[c], Z[c]), v = F.V(X[c], Z[c]); return Math.abs(u) < 36 && v > -56 && v < 50; }
        void done() {
            F.reach("sluice", -side * 3, LEDGE, 27, 1.8, 0); F.reach("left hammer", -11, 0, 5, 1.6, 0); F.reach("right hammer", 11, 0, 5, 1.6, 0); for (int s = -1; s <= 1; s += 2) F.reach("niche", s * 21, 0, 8, 1.2, 0); F.reach("anvil", 0, 0, 5, 1.6, 0); F.reach("ship", us, rint(-4 + 6.2) + 1, turned ? -20 : -36, 2.5, 0);
            F.protect(-27, -5, -10, 27, 34, 42); look(Math.atan2(land[1] - focus[1], land[0] - focus[0]), 22, 14); pitch = 26; zoom = 1.3; finish();
        }
    }
}
