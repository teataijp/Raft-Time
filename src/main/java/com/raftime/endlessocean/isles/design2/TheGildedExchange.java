package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design2.MidKit.*;

/**
 * The Gilded Exchange. A round harbour town about a hall of columns with a golden dome that is seen from far out at sea. Eight stalls stand in a ring round it, workshops and homes along the
 * spokes; two moles hold a harbour deep and wide enough for the largest ships. Under the hall lie the strong rooms, and a mint with its coin press has a small golden roof of its own.
 */
public final class TheGildedExchange implements Blueprint {
    private record P(String n, com.raftime.endlessocean.isles.design2.Setting k, Mat g, Mat shore, Mat rock, String[] t, String[] stalls, double temp, double humid) {}
    private static final P[] PAL = {new P("green harbour", com.raftime.endlessocean.isles.design2.Setting.TEMPERATE, GRASS, SAND, STONE, new String[]{"oak", "birch", "bush"}, new String[]{"fish", "provisions"}, .1, .1),
        new P("sandstone harbour", com.raftime.endlessocean.isles.design2.Setting.DESERT, SAND, SAND, SANDSTONE, new String[]{"acacia", "bush", "bush"}, new String[]{"arcade", "glass"}, .78, -.5), new P("blossom harbour", com.raftime.endlessocean.isles.design2.Setting.TEMPERATE, GRASS_CHERRY, SAND, STONE, new String[]{"cherry", "cherry", "birch"}, new String[]{"provisions", "fish"}, 0, -.1)};
    /** Who lives here; the wares are in echo.trade, by title. The most important first, in case there is less room. */
    private static final String[] MASTERS = {"librarian|grand_librarian", "weaponsmith|master_swordsmith", "armorer|master_armourer", "toolsmith|master_toolmaker", "cartographer|far_trader", "weaponsmith|powder_master", "armorer|netherite_factor", "cleric|apothecary", "shepherd|sail_loft", "fisherman|hook_maker", "fletcher|master_bowyer", "librarian|book_captain", "cartographer|sea_scribe", "butcher|victualler"},
        COINS = {"librarian|coin_speed", "weaponsmith|coin_guns", "mason|coin_hull", "armorer|coin_crew"};
    /** Who of the sixty they are: everybody sells what their own story is about. */
    private static final Map<String, String> WHO = Map.ofEntries(Map.entry("grand_librarian", "harlan_deepwell"), Map.entry("master_swordsmith", "fennimore_reef"), Map.entry("master_armourer", "octavia_sterne"), Map.entry("master_toolmaker", "rusk_calder"), Map.entry("far_trader", "wilder_moss"), Map.entry("powder_master", "nim_saltwhistle"), Map.entry("netherite_factor", "tansy_rivet"),
        Map.entry("apothecary", "thea_brine"), Map.entry("sail_loft", "mab_thistledown"), Map.entry("hook_maker", "posy_grimm"), Map.entry("master_bowyer", "tam_fray"), Map.entry("book_captain", "maelis_quill"), Map.entry("sea_scribe", "jory_flint"), Map.entry("victualler", "tobin_reyl"),
        Map.entry("coin_speed", "kellan_wray"), Map.entry("coin_guns", "lucerne_hale"), Map.entry("coin_hull", "briony_hask"), Map.entry("coin_crew", "garrick_bolt"));
    private static final int PL = 7; // level of the town

    @Override public Volume build(long seed) {
        final int n = 304; MidKit I = new MidKit(n, 92, seed, 24); Rng r = I.r; P p = PAL[mod((int) seed - 1, 3)]; I.pal = p.n; I.temp = p.temp; I.humid = p.humid; final int S = I.sea, ny = I.ny;
        int hub = I.cell(0, -16); double ox = I.X[hub], oz = I.Z[hub]; double[] O = {ox, oz}; double[] ro = I.field((x, z, c) -> hypot(x - ox, z - oz)), th = I.field((x, z, c) -> Math.atan2(z - oz, x - ox)); double lean = r.uniform(-.5, .5), hz = oz + 82, hr = r.uniform(43, 47), mole = r.uniform(43, 47);
        // ---- the ground: a level town, hills behind it, a round harbour in front between two moles
        double[] land = I.field((x, z, c) -> { double v = 88 + 15 * I.ang(th[c], 1.7, 3, 3) + 8 * I.ang(th[c], 5, 4, 2) + 12 * Math.max(0, -Math.sin(th[c])) - ro[c], hb = hypot(x * .95, z - hz) - hr - 3 * fbm(x / 13, z / 13, seed + 5, 2); return z > hz - 6 ? Math.min(v, Math.abs(x) - mole - 1 + 2 * fbm(z / 9, 2, seed + 6, 1)) : Math.min(v, hb); });
        double[] out = I.sdist(I.mask((x, z, c) -> land[c] <= 0)); boolean[] pier = I.mask((x, z, c) -> Math.abs(Math.abs(x) - mole - 3 - 3 * Math.sin((z - hz) / 30)) < 3.6 && z > hz - 14 && z < hz + 38);
        double[] h = I.field((x, z, c) -> {
            if (out[c] > 0) { double v = I.sea(out[c], x, z); boolean basin = hypot(x, z - hz) < hr + 6 || Math.abs(x) < mole && z > hz - 10; return basin ? Math.min(v, Math.max(-14, -1.5 - out[c] * 1.6)) : v; } double in = -out[c], back = sm(56, 92, ro[c]) * sm(-.15, .75, -Math.sin(th[c] + lean * .4)), v = PL + .7 * fbm(x / 17, z / 17, seed + 7, 2) * sm(26, 40, ro[c]) + back * (17 + 9 * fbm(x / 21, z / 21, seed + 8, 3)) + 3 * back * (ridge(x / 24, z / 24, seed + 9, 3) - .5);
            return Math.min(v, 1.2 + in * (hypot(x, z - hz) < hr + 14 ? .72 : .5 + .3 * I.bays(x, z)) + 3 * Math.max(0, in - 12)); });
        I.ground(h, p.rock == SANDSTONE ? SANDSTONE : STONE); if (p.rock == STONE) I.strata(new Mat[]{STONE, STONE, ANDESITE, STONE, TUFF}, 3, 2);
        byte[] top = new byte[I.n2]; for (int c = 0; c < I.n2; c++) top[c] = p.g.id; I.skin(top, Opt.o().on(STONE, ANDESITE, TUFF, SANDSTONE).under(p.g == SAND ? SANDSTONE : DIRT).depth(3).beach(p.shore).bed(SAND).slope(2.1)); I.flood();
        // ---- moles of dressed stone with a light at each head
        I.built(() -> { for (int c = 0; c < I.n2; c++) if (pier[c]) for (int y = I.floor(c) + 1; y < S + 3; y++) I.set(c, y, y == S + 2 ? (I.X[c] + I.Z[c]) % 5 == 0 ? BRICK : ANDESITE : BRICK); });
        for (int s = -1; s <= 1; s += 2) { double hx = s * (mole + 3 + 3 * Math.sin(35 / 30.)); beacon(I, hx, hz + 34); }
        hall(I, hub); vault(I, hub, r); 
        // ---- the town
        com.raftime.endlessocean.isles.design2.Settlement v = new com.raftime.endlessocean.isles.design2.Settlement(I, p.k, seed).turf(p.g).people(MASTERS, COINS).persons(WHO); v.reserve(ox, oz, 17.4);
        int side = r.choice(-1, 1); double[] mint = {ox + side * 33.5, oz - 33.5}; v.reserve(mint[0], mint[1], 8.5); double[] zs = new double[3]; int[] qx = {-27, 27, 0}; for (int i = 0; i < 3; i++) { double z = oz + 24; while (z < hz && I.samp(out, qx[i], z) < -1) z++; zs[i] = z; }
        for (int i = 0; i < 3; i++) v.quay(qx[i], zs[i] - 4, 0, 1, i == 2 ? 24 : 30); // the middle pier last: it is the landing
        double[][] ring = new double[33][]; for (int i = 0; i <= 32; i++) ring[i] = off(O, Math.PI / 2 + TAU * i / 32, 20); v.lane(new double[][]{{0, zs[2] - 4}, {0, (zs[2] + oz + 20) / 2}, ring[0]}, 5); v.lane(ring, 4.6); double w1 = r.uniform(-5, 5), w2 = r.uniform(-5, 5);
        v.lane(new double[][]{{ox - 20, oz}, {ox - 38, oz + w1}, {ox - 62, oz + w1 * .5}}, 3.4); v.lane(new double[][]{{ox + 20, oz}, {ox + 38, oz + w2}, {ox + 62, oz + w2 * .5}}, 3.4); v.lane(new double[][]{{ox, oz - 20}, {ox + 3, oz - 36}, {ox, oz - 52}}, 3.4);
        double[][] arc = new double[17][]; for (int i = 0; i <= 16; i++) arc[i] = off(O, Math.PI + Math.PI * i / 16., 50 - 2 * Math.sin(Math.PI * i / 16.)); v.lane(arc, 3.2); for (int s = -1; s <= 1; s += 2) v.lane(new double[][]{{s * 27, zs[s < 0 ? 0 : 1] - 4}, {s * 27, oz + 26}, off(O, s < 0 ? Math.PI * .75 : Math.PI * .25, 20)}, 3.2);
        v.bell(ox + 12, oz + 12); double[][] at = {{-9, -23, 2}, {9, -23, 2}, {23, -9, 3}, {23, 9, 3}, {9, 23, 0}, {-9, 23, 0}, {-23, 9, 1}, {-23, -9, 1}}; for (int i = 0; i < 8; i++) v.place(p.stalls[(i + (i > 3 ? 1 : 0)) % 2], ox + at[i][0], oz + at[i][1], (int) at[i][2]);
        mint(I, v, mint, side, O); v.settle(9, 8, 0, 1, 1); I.sweep(200); v.finish("");
        return rest(I, r, p, O, hub, ro, land, out, h, mint, hz, hr, mole, v, zs, th);
    }

    /** Floor, steps, sixteen columns, a round inner wall with four gates, a drum of windows and the dome. */
    private static void hall(MidKit I, int hub) {
        final int S = I.sea, F = S + PL; double ox = I.X[hub], oz = I.Z[hub]; I.built(() -> {
            for (int x = -17; x <= 17; x++) for (int z = -17; z <= 17; z++) { int c = hub + z * I.nx + x; double l = hypot(x, z), t = Math.atan2(z, x); if (l > 16.6) continue; for (int y = F - 5; y < F; y++) if (!I.hard(c, y) || l < 16) I.lay(c, y, "stone_bricks", BRICK); for (int y = F; y < F + 44; y++) if (!I.free(c, y)) I.drop(c, y); int gate = Math.min(Math.abs(x), Math.abs(z));
                if (l > 15.4) { I.lay(c, F, "smooth_quartz_slab[type=bottom,waterlogged=false]", QUARTZ); continue; }
                I.lay(c, F, l > 14.4 ? "smooth_quartz" : Math.abs(l - 12.5) < .5 || Math.abs(l - 7) < .5 || l < 1.5 ? "yellow_terracotta" : ((int) Math.floor(l / 2) + (int) Math.floor(t / TAU * 16 + 16)) % 2 == 0 ? "polished_andesite" : "polished_diorite", ANDESITE);
                if (l > 9.6 && l < 11.2) for (int y = 1; y < 12; y++) { boolean door = gate <= 2 && y < (gate == 2 ? 6 : 7), win = Math.abs(gate - Math.max(Math.abs(x), Math.abs(z))) <= 2 && y > 2 && y < 8; if (door) continue; I.lay(c, F + y, y == 8 ? "yellow_terracotta" : win ? "yellow_stained_glass" : y == 1 ? "polished_andesite" : "smooth_quartz", win ? GLASS_BLUE : QUARTZ); }
                if (l > 9.6) { for (int y = 11; y < 14; y++) I.lay(c, F + y, y == 12 ? "yellow_terracotta" : "smooth_quartz", QUARTZ); if (l > 14.4) I.lay(c, F + 14, "smooth_quartz_slab[type=bottom,waterlogged=false]", QUARTZ); }
                if (l > 8.8 && l < 10.6) for (int y = 14; y < 19; y++) { boolean win = mod((int) Math.floor(t / TAU * 32 + 64), 2) == 0 && y > 14 && y < 18; I.lay(c, F + y, win ? "yellow_stained_glass" : y == 18 ? "yellow_concrete" : "smooth_quartz", win ? GLASS_BLUE : QUARTZ); }
                for (int y = 0; y < 14; y++) { double e = Math.sqrt(l * l + y * y * .92); if (e > 11.4 || e < 9.7) continue; int rib = mod((int) Math.floor(t / TAU * 24 + 48.5), 3); I.lay(c, F + 19 + y, rib == 0 && l > 3 ? "yellow_concrete" : "honeycomb_block", HONEYCOMB); } }
            for (int i = 0; i < 16; i++) { double t = TAU * (i + .5) / 16; int c = I.cell(ox + Math.cos(t) * 13.6, oz + Math.sin(t) * 13.6); for (int y = 1; y < 11; y++) I.lay(c, F + y, y == 1 || y == 10 ? "chiseled_quartz_block" : "quartz_pillar[axis=y]", QUARTZ); }
            int top = F + 30; while (top > F && I.free(hub, top)) top--; for (int y = 1; y <= 3; y++) I.lay(hub, top + y, y == 3 ? "gold_block" : "chiseled_quartz_block", y == 3 ? GOLD : QUARTZ); I.lay(hub, top + 4, "lightning_rod[facing=up,powered=false,waterlogged=false]", COPPER);
            // a great lamp on a chain, a counter in a half ring, books of account
            int under = top; while (!I.free(hub, under)) under--; int hang = F + 12; for (int y = under; y > hang; y--) I.lay(hub, y, "chain[axis=y,waterlogged=false]", IRON);
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) { int c = hub + z * I.nx + x; double l = hypot(x, z); boolean ring = l > 3.6 && l < 4.6, arm = (x == 0 || z == 0) && l < 4; if (!ring && !arm) continue; I.lay(c, hang, l < .5 ? "waxed_copper_block" : "waxed_cut_copper", COPPER); if (l > .5 && (ring ? (x + z & 1) == 0 : l == 2)) I.lay(c, hang - 1, "lantern[hanging=true,waterlogged=false]", LANTERN); }
            I.lay(hub, hang - 1, "lantern[hanging=true,waterlogged=false]", LANTERN); for (int k = 0; k < 4; k++) { int c = hub + (k < 2 ? 1 : I.nx) * (k % 2 == 0 ? 4 : -4); for (int y = hang + 1; y < F + 34 && !I.hard(c, y); y++) I.lay(c, y, "chain[axis=y,waterlogged=false]", IRON); } // one chain would not carry it
            String[] goods = {"barrel[facing=up,open=false]", "yellow_wool", "hay_block[axis=y]", "chiseled_bookshelf[facing=south]", "white_wool", "barrel[facing=up,open=false]", "blue_wool", "stripped_oak_log[axis=x]", "red_wool"};
            for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) { double l = hypot(x, z); int c = hub + z * I.nx + x; if (l < 8.2 || l > 9.6 || Math.min(Math.abs(x), Math.abs(z)) < 4 || !I.free(c, F + 1) || !I.hard(c, F)) continue; int k = mod(x * 7 + z * 3, 9), high = mod(x * 3 + z * 5, 4) == 0 ? 2 : 1; for (int y = 1; y <= high; y++) I.lay(c, F + y, goods[(k + y) % 9], PLANKS); if (mod(x + z, 5) == 0) I.lay(c, F + high + 1, "lantern[hanging=false,waterlogged=false]", LANTERN); }
            for (int x = -6; x <= 6; x++) for (int z = 0; z <= 6; z++) { double l = hypot(x, z); if (l < 4.6 || l > 5.6 || Math.abs(x) < 2) continue; I.lay(hub + z * I.nx + x, F + 1, (x + z & 1) == 0 ? "chiseled_bookshelf[facing=south]" : "stripped_oak_log[axis=y]", PLANKS); boolean lamp = Math.abs(x) == 3 || z == 0; I.lay(hub + z * I.nx + x, F + 2, lamp ? "lantern[hanging=false,waterlogged=false]" : "light_weighted_pressure_plate[power=0]", lamp ? LANTERN : TORCH); }
            String[] D = {"east", "west", "south", "north"}; int[] dx = {1, -1, 0, 0}, dz = {0, 0, 1, -1}; for (int d = 0; d < 4; d++) for (int e = -3; e <= 3; e += 6) { int c = hub; while (true) { c = hub + (dx[d] != 0 ? dx[d] * 13 + e * I.nx : dz[d] * 13 * I.nx + e); break; } int w = c; for (int k = 0; k < 6 && I.free(w, F + 5); k++) w -= dx[d] + dz[d] * I.nx; int b = w + dx[d] + dz[d] * I.nx; if (I.hard(w, F + 5) && I.hard(w, F + 4) && I.free(b, F + 5) && I.free(b, F + 4)) I.lay(b, F + 5, "yellow_wall_banner[facing=" + D[d] + "]", FLOWERS); } });
    }
    /** Strong rooms under the floor: a stair down from the hall, cells with bars, and behind the last shelf a room that is on no plan. */
    private static void vault(MidKit I, int hub, Rng r) {
        final int S = I.sea, F = S + PL, B = F - 6; I.built(() -> {
            for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) { int c = hub + z * I.nx + x, m = Math.max(Math.abs(x), Math.abs(z)); for (int y = B; y < F; y++) if (y == B) I.lay(c, y, (x + z & 1) == 0 ? "polished_deepslate" : "deepslate_tiles", BRICK_DEEP); else if (m == 9 || y == F - 1) I.lay(c, y, "deepslate_bricks", BRICK_DEEP); else I.drop(c, y); }
            for (int x = -9; x <= 9; x += 6) for (int z = -9; z <= 9; z += 6) if (Math.abs(x) < 9 && Math.abs(z) < 9) { int c = hub + z * I.nx + x; for (int y = B + 1; y < F - 1; y++) I.lay(c, y, "polished_deepslate", BRICK_DEEP); }
            // four cells behind grilles, each with an open door; coins lie in heaps: golden sand with thin gold on it, a little of it is real
            for (int s = -1; s <= 1; s += 2) for (int z = -8; z <= 8; z++) { int c = hub + z * I.nx + s * 5; boolean gap = mod(z, 6) == 3, post = mod(z, 6) == 0; for (int y = B + 1; y < F - 1; y++) if (post) I.lay(c, y, "polished_deepslate", BRICK_DEEP); else if (!gap || y > B + 2) I.lay(c, y, "iron_bars[north=true,south=true,east=false,west=false,waterlogged=false]", IRON); }
            for (int s = -1; s <= 1; s += 2) for (int x = 6; x <= 8; x++) for (int y = B + 1; y < F - 1; y++) I.lay(hub + s * x, y, "iron_bars[north=false,south=false,east=true,west=true,waterlogged=false]", IRON);
            int[][] heap = {{8, 1, 2}, {8, 2, 3}, {7, 2, 1}, {8, 3, 2}, {8, 4, 1}, {7, 5, 1}, {8, 6, 2}, {8, 7, 3}, {7, 7, 2}, {6, 8, 1}, {7, 8, 2}, {8, 8, 3}, {6, 1, 1}}; for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) { for (int[] q : heap) { int c = hub + s * q[0] + t * q[1] * I.nx, high = q[2] - (s * t > 0 && q[2] > 1 ? 1 : 0); boolean crate = q[1] == 1 && s > 0 || q[1] == 8 && t < 0;
                for (int y = 1; y <= high; y++) I.lay(c, B + y, crate ? "barrel[facing=up,open=false]" : q[1] == 3 && y == 1 && s == t ? "gold_block" : "yellow_concrete_powder", crate ? PLANKS : HONEYCOMB); if (!crate) I.lay(c, B + high + 1, "light_weighted_pressure_plate[power=0]", TORCH); }
                I.lay(hub + s * 7 + t * 4 * I.nx, F - 2, "lantern[hanging=true,waterlogged=false]", LANTERN); }
            for (int x = -3; x <= 3; x += 6) for (int z = -6; z <= 6; z += 6) if (I.free(hub + z * I.nx + x, F - 2)) I.lay(hub + z * I.nx + x, F - 2, "lantern[hanging=true,waterlogged=false]", LANTERN);
            I.lay(hub + 7 * I.nx, F - 2, "lantern[hanging=true,waterlogged=false]", LANTERN);
            // the stair: from the floor of the hall straight down toward the back
            for (int i = 0; i <= 6; i++) for (int x = -1; x <= 1; x++) { int c = hub - (2 + i) * I.nx + x, feet = F + 1 - i; for (int y = feet; y < F + 1; y++) if (I.hard(c, y)) I.drop(c, y); if (i > 0 && i < 6) for (int y = feet - 1; y > B; y--) I.lay(c, y, "smooth_quartz", QUARTZ); } I.drop(hub - 6 * I.nx, F - 2);
            for (int i = 1; i <= 5; i++) for (int x = -2; x <= 2; x += 4) I.lay(hub - (2 + i) * I.nx + x, F + 1, "polished_diorite", ANDESITE); for (int x = -2; x <= 2; x++) I.lay(hub - 9 * I.nx + x, F + 1, "polished_diorite", ANDESITE);
            // the room behind the shelf
            for (int x = -3; x <= 3; x++) for (int z = -15; z <= -10; z++) for (int y = B; y < F - 1; y++) { int c = hub + z * I.nx + x; boolean wall = Math.abs(x) == 3 || z == -15 || y == B || y == F - 2; if (wall) I.lay(c, y, "deepslate_tiles", BRICK_DEEP); else I.drop(c, y); }
            for (int z = -9; z >= -9; z--) for (int y = B + 1; y < B + 3; y++) I.drop(hub + z * I.nx - 2, y); for (int x = -4; x <= -1; x++) if (x != -2) I.lay(hub - 8 * I.nx + x, B + 1, "chiseled_bookshelf[facing=south]", PLANKS); });
        I.loot(I.X[hub] + 1, PL - 5, I.Z[hub] - 13, "secret"); I.loot(I.X[hub] + 6, PL - 5, I.Z[hub] + 5, "main"); I.loot(I.X[hub] - 6, PL - 5, I.Z[hub] - 5, "side");
    }
    /** The mint: a square house with a small golden roof; inside a press of iron with a stamp on a chain. */
    private static void mint(MidKit I, com.raftime.endlessocean.isles.design2.Settlement v, double[] m, int side, double[] O) {
        final int S = I.sea, hub = I.cell(m[0], m[1]), F = S + PL; int out = -side; I.built(() -> { for (int x = -6; x <= 6; x++) for (int z = -5; z <= 5; z++) { int c = hub + z * I.nx + x; for (int y = F - 4; y < F; y++) I.lay(c, y, y == F - 1 ? (x + z & 1) == 0 ? "polished_andesite" : "smooth_stone" : "stone_bricks", BRICK); for (int y = F; y < F + 16; y++) if (!I.free(c, y)) I.drop(c, y);
                boolean wall = Math.abs(x) == 6 || Math.abs(z) == 5, corner = Math.abs(x) == 6 && Math.abs(z) == 5, door = x * out == 6 && Math.abs(z) <= 1, win = !corner && (Math.abs(z) == 5 && mod(x, 4) == 2 || Math.abs(x) == 6 && Math.abs(z) == 3); if (wall) for (int y = 0; y < 6; y++) { if (door && y < 3) continue; I.lay(c, F + y, win && y > 0 && y < 4 ? "iron_bars[north=" + (Math.abs(x) == 6) + ",south=" + (Math.abs(x) == 6) + ",east=" + (Math.abs(z) == 5) + ",west=" + (Math.abs(z) == 5) + ",waterlogged=false]" : corner ? "quartz_pillar[axis=y]" : y == 5 ? "yellow_terracotta" : y == 0 ? "stone_bricks" : "smooth_quartz", win ? IRON : QUARTZ); }
                double e = Math.abs(z); int y = 6 + (int) Math.round(4.2 * Math.sqrt(Math.max(0, 1 - e * e / 30.))) - 1; for (int k = 6; k <= y; k++) if (k == y || Math.abs(x) == 6 || k > y - 2 && e > 3) I.lay(c, F + k, Math.abs(x) == 6 && k < y ? "smooth_quartz" : mod(x, 4) == 2 ? "yellow_concrete" : "honeycomb_block", Math.abs(x) == 6 && k < y ? QUARTZ : HONEYCOMB); }
            // the press: bed, two posts, crosshead, stamp
            int c = hub + side * 2; I.lay(c, F, "iron_block", IRON); I.lay(c, F + 1, "light_weighted_pressure_plate[power=0]", TORCH); for (int z = -1; z <= 1; z += 2) for (int y = 0; y < 4; y++) I.lay(c + z * I.nx, F + y, y == 0 ? "smooth_stone" : "stripped_dark_oak_log[axis=y]", LOG_DARK); for (int z = -1; z <= 1; z++) I.lay(c + z * I.nx, F + 4, "stripped_dark_oak_log[axis=z]", LOG_DARK); I.lay(c, F + 3, "waxed_copper_block", COPPER);
            int f = hub + side * 5; I.lay(f, F, "blast_furnace[facing=" + (out > 0 ? "east" : "west") + ",lit=false]", ANDESITE); I.lay(f + I.nx, F, "smithing_table", IRON); I.lay(f - I.nx, F, "water_cauldron[level=3]", IRON); I.lay(f + 3 * I.nx, F, "barrel[facing=up,open=false]", PLANKS); I.lay(f - 3 * I.nx, F, "waxed_cut_copper", COPPER); int y = F + 9; while (I.free(hub, y)) y--; while (I.hard(hub, y)) y--; I.lay(hub, y, "lantern[hanging=true,waterlogged=false]", LANTERN); });
        double dx = m[0] + out * 8; v.lane(new double[][]{off(O, Math.atan2(m[1] - O[1], m[0] - O[0]) + side * -.0, 20), {dx, m[1] + 7}, {dx, m[1]}, {dx - out * .5, m[1] - 1}}, 3);
    }
    /** A stone tower on the head of a mole with a light behind yellow glass. */
    private static void beacon(MidKit I, double x, double z) {
        int S = I.sea, hub = I.cell(x, z); I.built(() -> { for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) { int c = hub + b * I.nx + a, m = Math.max(Math.abs(a), Math.abs(b)); if (Math.abs(a) + Math.abs(b) == 4) continue; for (int y = I.floor(c) + 1; y < S + 3; y++) I.lay(c, y, "stone_bricks", BRICK); for (int y = S + 3; y < S + 9; y++) if (m < 2 || y == S + 3 || y == S + 8) I.lay(c, y, y == S + 8 ? "yellow_terracotta" : "smooth_quartz", QUARTZ); if (m < 2) { boolean mid = a == 0 && b == 0; I.lay(c, S + 9, mid ? "shroomlight" : Math.abs(a) + Math.abs(b) == 2 ? "quartz_pillar[axis=y]" : "yellow_stained_glass", mid ? SHROOMLIGHT : QUARTZ); I.lay(c, S + 10, mid ? "waxed_cut_copper" : "waxed_cut_copper_slab[type=bottom,waterlogged=false]", COPPER); } } });
    }

    private Volume rest(MidKit I, Rng r, P p, double[] O, int hub, double[] ro, double[] land, double[] out, double[] h, double[] mint, double hz, double hr, double mole, com.raftime.endlessocean.isles.design2.Settlement v, double[] zs, double[] th) {
        final int S = I.sea; final long seed = I.seed;
        I.plant(p.t, .03, Trees.of((x, z, c) -> v.free(c) && ro[c] > 58 && out[c] < -5 && h[c] > PL - 2 ? sm(-.3, .3, fbm(x / 20, z / 20, seed + 32, 2)) : 0).gap(5, 3)); I.plant("bush", .015, Trees.of((x, z, c) -> v.free(c) && ro[c] > 56 ? 1 : 0).gap(3, 3)); I.coral(.03, (x, z, c) -> hypot(x, z - hz) > hr + 12 ? 1 : 0);
        double[] a = null; for (Anchor q : I.anchors) if (q.kind().equals(Anchor.LANDING)) a = new double[]{q.x(), q.z()}; if (a == null) a = new double[]{0, zs[2] + 22}; I.arrive(a, 4); I.cache("side", off(O, -Math.PI / 2 + .4, 84), 40, BRICK_MOSSY, GRAVEL);
        I.route("into the exchange", O[0], PL + 1, O[1] + 3, 2.5); I.route("down to the strong rooms", O[0] + 6, PL - 5, O[1] + 3, 2.5); I.route("to the mint", mint[0], PL, mint[1], 3); I.secret(O[0], PL - 5, O[1] - 12); I.route("room behind the shelf", O[0], PL - 5, O[1] - 12, 2); for (int s = -1; s <= 1; s += 2) I.mustSail("ship berth", s * 13.5, zs[2] + 16, 7);
        I.keep(O, 18, PL - 8, PL + 46); I.keep(mint, 9, PL - 5, PL + 14); double[] mo = {0, hz + 24}; I.plots(1);
        I.raft(13.5, zs[2] + 20); I.cam(Math.PI / 2 - .5, 0, 27, "day", 1.2, 14); I.label(a, "Landing: the middle pier"); I.label(O[0], O[1], "The Exchange", PL + 34); I.label(mint[0], mint[1], "The mint", PL + 10); I.label(O[0], O[1] - 12, "Secret: the room on no plan", PL - 5);
        I.shot("harbour", new double[]{8, hz + 34}, 9, O, PL + 18); I.shot("hall", new double[]{O[0] + 5, O[1] + 34}, PL + 4, O, PL + 15); I.shot("inside the hall", new double[]{O[0] + 1, O[1] + 9}, PL + 4, new double[]{O[0] - 2, O[1] - 5}, PL + 5); I.shot("strong rooms", new double[]{O[0] + 6, O[1] + 1.5}, PL - 3, new double[]{O[0] + 8.5, O[1] + 7}, PL - 5); I.shot("the ring", off(O, -.4, 21), PL + 3, off(O, -1.7, 24), PL + 2); I.shot("mint", new double[]{mint[0] - Math.signum(mint[0]) * 17, mint[1] + 11}, PL + 5, mint, PL + 4); I.shot("in the mint", new double[]{mint[0] - Math.signum(mint[0]) * 5, mint[1] + 2.5}, PL + 1, new double[]{mint[0] + Math.signum(mint[0]) * 3, mint[1]}, PL + 2); return I;
    }
}
