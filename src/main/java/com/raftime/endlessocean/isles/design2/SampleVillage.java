package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;

/** One village of each setting on a piece of ground that suits it, for pictures and tests. Not an island for players. */
public final class SampleVillage implements Blueprint {
    private final Setting k; private final House.Wear wear; public Settlement made;
    public SampleVillage(Setting k, House.Wear wear) { this.k = k; this.wear = wear; }
    @Override public Volume build(long seed) { Volume I = new Volume(150, 110, seed, 22); I.pal = k.key(); ground(I, 0, 0, 75, k, seed); I.flood(); made = village(I, 0, 0, k, seed, wear, ""); I.yaw = 28; I.pitch = 38; I.zoom = 1.25; I.atY = 6; I.temp = 0; I.humid = 0; return I; }

    /** A bay that opens to the south, with ground behind it as the setting wants it. (x0, z0) = centre, R = half its width. */
    static void ground(Volume I, double x0, double z0, double R, Setting k, long seed) {
        double[] h = I.field((X, Z, c) -> { double x = X - x0, z = Z - z0; if (Math.abs(x) > R || Math.abs(z) > R) return -99; double e = hypot(x * .96, z) + 7 * fbm(X / 22, Z / 22, seed + 5, 3), shore = R * .80 - e, bay = hypot(x, z - R * .72) - R * .36 + 4 * fbm(X / 13, Z / 13, seed + 6, 2), d = Math.min(shore, bay); if (d < 0) return Math.max(-I.sea + 3, d * .55 - .6);
            double back = clip((R * .2 - z) / R, 0, 1.2), n = fbm(X / 26, Z / 26, seed + 7, 3), f = fbm(X / 8, Z / 8, seed + 8, 2); return switch (k) {
                case MANGROVE -> -1.2 + 3.4 * sm(-.12, .30, n) + .5 * f + 1.2 * back - 1.5 * sm(.15, .5, -n); case TROPICAL -> Math.min(1.2 + d * .13, 4) + 3 * back * back * 4 * sm(4, 24, d) + .5 * f; case TEMPERATE -> Math.min(1 + d * .2, 5) + 9 * back * sm(6, 30, d) + 1.2 * n; case GLACIAL -> Math.min(1 + d * .3, 6) + 12 * back * sm(8, 30, d) + 1.5 * n;
                case VOLCANIC -> Math.min(1 + d * .35, 7) + Math.floor((8 * back * sm(6, 30, d) + 2) / 3) * 3 + .8 * f; case DESERT -> Math.min(1 + d * .16, 4) + Math.floor(9 * back * sm(6, 34, d) / 3) * 3 + .4 * f; case HIGHLAND -> Math.min(1 + d * .3, 6) + 22 * back * sm(6, 34, d) + 2 * n; case CRYSTAL -> Math.min(1 + d * .22, 5) + 11 * back * sm(6, 32, d) + 1.6 * n; }; });
        Mat top = switch (k) { case MANGROVE -> Mat.MUD; case TROPICAL -> Mat.GRASS_LUSH; case GLACIAL -> Mat.SNOW; case VOLCANIC -> Mat.TUFF; case DESERT -> Mat.SAND; case HIGHLAND -> Mat.GRASS_COLD; case CRYSTAL -> Mat.MOSS; default -> Mat.GRASS; }, rock = switch (k) { case VOLCANIC -> Mat.BASALT; case DESERT -> Mat.SANDSTONE; case HIGHLAND -> Mat.ANDESITE; case CRYSTAL -> Mat.CALCITE; case GLACIAL -> Mat.DEEPSLATE; default -> Mat.STONE; }, shore = k == Setting.MANGROVE ? Mat.MUD : k == Setting.VOLCANIC || k == Setting.GLACIAL ? Mat.GRAVEL : Mat.SAND;
        for (int c = 0; c < I.n2; c++) if (h[c] > -90) { int t = clip((int) Math.rint(h[c] + I.sea), 1, I.ny - 2); for (int y = 1; y < t; y++) I.set(c, y, y >= t - 1 && t > I.sea + 2 ? top : y >= t - 3 ? t <= I.sea + 2 ? shore : top == Mat.SAND ? Mat.SANDSTONE : top == Mat.TUFF ? Mat.TUFF : Mat.DIRT : rock); }
    }
    static Settlement village(Volume I, double x0, double z0, Setting k, long seed, House.Wear wear, String name) {
        Settlement v = new Settlement(I, k, seed).wear(wear); if (k == Setting.MANGROVE) v.deck(3); if (k == Setting.GLACIAL) v.turf(Mat.SNOW); double zq = z0 + 4; if (k == Setting.MANGROVE) { zq = z0 + 58; while (zq > z0 + 14 && v.w.ground(I.cell(x0, zq)) < -1) zq--; } else while (zq < z0 + 60 && v.w.ground(I.cell(x0, zq)) > 1) zq++; v.quay(x0, zq - 3, 0, 1, 11);
        Rng r = new Rng(seed + 99); double bend = r.uniform(-8, 8), top = z0 - r.uniform(26, 34); double[][] main = {{x0, zq - 3}, {x0 + bend * .5, z0 + 6}, {x0 - bend, z0 - 12}, {x0 + bend * .4, top}}; v.lane(main, 3.4); v.lane(new double[][]{{x0 + bend * .4, z0 + 3}, {x0 + 18, z0 + 2 + r.uniform(-4, 4)}, {x0 + 41, z0 - 4}}, 3); v.lane(new double[][]{{x0 - bend * .5, z0 - 6}, {x0 - 19, z0 - 6 + r.uniform(-4, 4)}, {x0 - 40, z0 + 1}}, 3); v.lane(new double[][]{{x0 + bend * .1, z0 - 24}, {x0 + 16, z0 - 27}, {x0 + 32, z0 - 22}}, 2.6);
        double lx = x0 + 13, lz = zq - 2; for (int i = 0; i < 40 && (!v.free(lx, lz) || v.w.ground(I.cell(lx, lz)) < 1); i++) { lz -= 1; } v.reserve(lx, lz, 4); v.settle(6, 4, 2, 2, 1); v.landmark(lx, lz, 2); v.finish(name + k.key()); return v;
    }
}
