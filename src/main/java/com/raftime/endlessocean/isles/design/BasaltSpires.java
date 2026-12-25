package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import java.util.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;
import static com.raftime.endlessocean.isles.design.NetherKit.*;

/** Basalt Spires: banks of organ-pipe columns around one enormous radiating fan, with an ember chamber behind its front row. Port of nether.py basalt_spires. */
public final class BasaltSpires implements Blueprint {
    private record P(String n, Mat a, Mat b, Mat c, Mat cap) { Mat bridge() { return cap == MAGMA ? TUFF : a == DEEPSLATE ? SOUL_SAND : cap == CRIMSON ? NETHERRACK : TUFF; } }
    private static final P[] PAL = {new P("Grey basalt", BASALT, DEEPSLATE, TUFF, null), new P("Black glass", BLACKSTONE, BASALT, OBSIDIAN, MAGMA), new P("Crimson-capped", BASALT, BLACKSTONE, DEEPSLATE, CRIMSON), new P("Soul ash", DEEPSLATE, BASALT, MUD, SOUL_SAND)};
    private record Bank(double u, double w, double R, double H) {}

    @Override public Volume build(long seed) {
        final int n = 200; NetherKit I = new NetherKit(n, 125, seed, 16); Rng r = I.r; P A = PAL[mod((int) seed - 1, 4)]; I.pal = A.n;
        NetherKit.Cells V = I.vor(4.6, 0); double c = Math.cos(I.face), s = Math.sin(I.face); double[] rd = V.rd(), cu = I.field((x, z, i) -> V.x()[i] * c + V.z()[i] * s), cw = I.field((x, z, i) -> -V.x()[i] * s + V.z()[i] * c), wob = I.field((x, z, i) -> fbm(V.x()[i] / 20, V.z()[i] / 20, seed + 1, 3));
        double bend = r.uniform(.004, .008) * r.choice(-1, 1); int nb = r.integers(5, 8); double[] ws = linspace(-70, 70, nb), j0 = r.uniform(-5, 5, nb), aw = new double[nb]; for (int i = 0; i < nb; i++) { ws[i] += j0[i]; aw[i] = Math.abs(ws[i]); } int main = argmin(aw);
        double[] h = I.field((x, z, i) -> Math.max(-14, Math.rint(3.5 + 3 * wob[i] - 26 * sm(.72, 1.12, hypot((cu[i] + 4) / 50, cw[i] / 80) + .28 * wob[i]) + 2.4 * (rd[i] - .5)))); List<Bank> banks = new ArrayList<>();
        for (int i = 0; i < nb; i++) {
            if (i == main) continue; double w0 = ws[i], u0 = bend * w0 * w0 - 16 + r.uniform(-9, 9), R = r.uniform(13, 19), H = r.uniform(26, 62) * (Math.abs(i - main) == 1 ? 1.15 : .8), sq = r.uniform(.85, 1.15); banks.add(new Bank(u0, w0, R, H));
            I.edit(h, (v, x, z, k) -> { double q = hypot(cu[k] - u0, (cw[k] - w0) * sq) / R; if (q >= 1.12) return v; double pr = q < .42 ? 1 : clip(1 - Math.pow((q - .42) / .72, .8), 0, 1); return Math.max(v, Math.rint(pr * H + (q < 1.05 ? (rd[k] - .5) * H * .30 : 0))); });
        }
        // low organ floor in front: the building shelf
        double fu = r.uniform(16, 24), fw = r.uniform(-22, 22); I.edit(h, (v, x, z, k) -> hypot(cu[k] - fu, cw[k] - fw) < 21 ? 7 + (rd[k] > .82 ? 1 : 0) : v);
        I.ground(h, BASALT); Mat[] pick = {A.a, A.b, A.c}; I.paint((k, y, m) -> { if (m != BASALT.id) return null; double q = rd[k] * 7 % 1; return pick[q < .55 ? 0 : q < .82 ? 1 : 2]; });
        // the fan: columns splayed from a focus below the lava, curling slightly
        final int foc = -16, nl = 5; double fu0 = -14 + r.uniform(-5, 5), w0 = ws[main], La = r.uniform(78, 92), sp = r.uniform(.78, .95); int nc = (int) (sp * 2 * La / 5.6); double tl = r.choice(-1, 1) * r.uniform(.12, .3); double[] lin = linspace(-1.5, 1.5, nc + 1), dep = {.80, .93, 1, .86, .55}, lens = r.uniform(.84, 1.04, (nc + 1) * nl);
        for (int k = 0; k <= nc; k++) for (int l = 0; l < nl; l++) lens[k * nl + l] *= La * (.62 + .38 * Math.cos(lin[k] + tl)) * dep[l]; double curl = r.uniform(-.22, .22); double[] mt = r.random((nc + 1) * nl), o = I.xz(fu0, w0); double x0 = o[0], z0 = o[1]; double[] cut = {0, .62, .86, 1.1};
        for (int q = 0; q < 3; q++) { double lo = cut[q], hi = cut[q + 1];
            I.sdf((X, Y, Z) -> {
                double u = (X - x0) * c + (Z - z0) * s; if (Math.abs(u) >= 11.5) return 1; double w = -(X - x0) * s + (Z - z0) * c, y = Y - foc, R = hypot(w, y); if (R > La * 1.05) return 1; double g = (Math.atan2(w, y) - tl + curl * (R / La) * (R / La) + sp) / (2 * sp) * nc, k = Math.rint(g); if (k < 0 || k > nc) return 1;
                double lf = clip(Math.rint((u + 9) / 4.4), 0, nl - 1), a = Math.abs(g - k) * 2, b = Math.abs((u + 9) / 4.4 - lf) * 2; int e = (int) k * nl + (int) lf; return R < lens[e] && mt[e] >= lo && mt[e] < hi && Math.max(a, b) + .5 * Math.min(a, b) < 1.32 - (R > La * .35 ? .22 : 0) ? -1 : 1; }, pick[q], x0 - n, x0 + n, -16, La, z0 - n, z0 + n); }
        I.flood(); I.clean(); int[] f0 = I.floor(); int S = I.sea; if (A.cap != null) I.top((x, z, k) -> f0[k] - S + 1 > 9 && rd[k] > (A.cap == MAGMA ? .88 : .35), A.cap);
        // cooled-rock bridges, from bank to bank through the fan
        // They swing out in front of it, so they are seen from the landing.
        List<Bank> p = new ArrayList<>(banks); p.sort(Comparator.comparingDouble(Bank::w)); double[] rad = {3.4, 3.4, 2.1, 2.1, 2.1, 2.1, 2.1, 2.1, 2.1, 2.1, 3.4, 3.4}, t = linspace(0, 1, 12); List<double[][]> spans = new ArrayList<>();
        for (int i = 0; i + 1 < p.size(); i++) {
            Bank a = p.get(i), b = p.get(i + 1); double y = Math.min(a.H, b.H) * r.uniform(.5, .72), rise = r.uniform(3, 8), out = (a.w - w0) * (b.w - w0) < 0 ? Math.max(0, fu0 + 17 - (a.u + b.u) / 2) : 0; double[][] pt = new double[12][]; for (int k = 0; k < 12; k++) pt[k] = NetherKit.xyz(I.xz(a.u + (b.u - a.u) * t[k] + out * 4 * t[k] * (1 - t[k]), a.w + (b.w - a.w) * t[k]), y + rise * 4 * t[k] * (1 - t[k]));
            for (double e = -1.4; e < 2; e += 2.8) { double[][] q = new double[12][]; for (int k = 0; k < 12; k++) q[k] = new double[]{pt[k][0] + c * e, pt[k][1], pt[k][2] + s * e}; I.tube(q, rad, A.bridge()); } spans.add(pt);
            for (int k : new int[]{4, 6, 7}) if (r.random() < .6) I.tube(new double[][]{{pt[k][0], pt[k][1] - 1, pt[k][2]}, {pt[k][0], pt[k][1] - r.uniform(5, 11), pt[k][2]}}, new double[]{1.5, .5}, A.bridge());
        }
        // heart of the fan: ember chamber, hidden behind the front row
        double[] he = I.xz(fu0 + 3, w0), ex = I.xz(fu0 + 22, w0 + 4), hq = I.xz(fu0, w0 - 3); double hx = he[0], hz = he[1]; I.ball(hx, 7, hz, 6, null, 5); I.sdf((X, Y, Z) -> hypot(X - hx, Z - hz) - 5.4 + (Y > 2 ? 9 : 0), MAGMA, hx - 6, hx + 6, 0, 2, hz - 6, hz + 6); I.tube(new double[][]{{hx, 5, hz}, {ex[0], 6, ex[1]}}, 2.1, null);
        I.chestOn(hq[0], 4, hq[1], "secret"); I.secret(hx, 2, hz);
        int[] f = I.floor(); for (int k = 0; k < I.n2; k++) if (V.e()[k] < .9 && f[k] >= S && f[k] - S + 1 < 7 && fbm(I.X[k] / 12, I.Z[k] / 12, seed + 31, 2) > .35) I.set(k, f[k], MAGMA);
        Bank b = banks.get(0); for (Bank q : banks) if (q.H > b.H) b = q; double[] g = I.xz(b.u + b.R * .62, b.w); I.waterfall(g[0], g[1], b.H * .6, c, s, 3, null, 0);
        double[] l = I.xz(fu + 30, fw), fl = I.xz(fu, fw); I.pier(I.xz(fu + 15, fw), I.face, 22);
        I.label(l, "Landing", 2); I.label(fl, "Organ floor (building shelf)"); I.label(x0, z0, "The Fan", 70); I.label(hx, hz, "Secret: ember heart", 5); Bank y = p.get(p.size() - 2), z = p.get(p.size() - 1); I.label(I.xz((y.u + z.u) / 2, (y.w + z.w) / 2), "Cooled-rock bridge"); I.label(g, "Lava spill", 20);
        I.ramp(new double[][]{I.xz(fu + 23, fw), I.xz(fu + 11, fw)}, 2, 8, 4, A.bridge(), A.b, 3);
        // the climb: a ledge winding up the bank nearest the floor to its bridge, over it, and into a niche at the far end
        int near = 0; for (int i = 1; i < spans.size(); i++) if (Math.abs(p.get(i).w + p.get(i + 1).w - 2 * fw) < Math.abs(p.get(near).w + p.get(near + 1).w - 2 * fw)) near = i; double[][] sp0 = spans.get(near); boolean flip = hypot(p.get(near).u - fu, p.get(near).w - fw) > hypot(p.get(near + 1).u - fu, p.get(near + 1).w - fw); Bank st = p.get(near + (flip ? 1 : 0)); double[][] br = new double[12][]; for (int i = 0; i < 12; i++) { double[] q = sp0[flip ? 11 - i : i]; br[i] = new double[]{q[0], q[2], q[1] + 2.2}; }
        double[] ctr = I.xz(st.u, st.w), f3 = I.xz(fu, fw); double yb = br[3][2], g0 = Math.atan2(f3[1] - ctr[1], f3[0] - ctr[0]), g1 = Math.atan2(br[3][1] - ctr[1], br[3][0] - ctr[0]), dg = mod(g1 - g0, TAU); if (dg < Math.PI) dg -= TAU; List<double[]> way = new ArrayList<>(); way.add(new double[]{f3[0], f3[1], 8});
        for (int i = 0; i <= 40; i++) { double e = i / 40., yy = 8 + (yb - 8) * e, R = st.R * (.42 + .72 * Math.pow(clip(1 - yy / st.H, 0, 1), 1.25)) * (1 - .12 * sm(.8, 1, e)); way.add(new double[]{ctr[0] + Math.cos(g0 + dg * e) * R, ctr[1] + Math.sin(g0 + dg * e) * R, yy}); } for (int i = 3; i < 12; i++) way.add(br[i]);
        I.trail(way.toArray(double[][]::new), 3.4, A.bridge(), A.b, 2); double[] end = br[11]; I.sdf((X, Y, Z) -> Math.max(hypot(X - end[0], Z - end[1]) - 4, Math.abs(Y - end[2] - 2) - 2), null, end[0] - 5, end[0] + 5, end[2], end[2] + 5, end[1] - 5, end[1] + 5); int ey = (int) Math.rint(end[2]); I.chest(end[0], ey, end[1], "main"); I.put(end[0] + 2, ey, end[1], LANTERN);
        I.landing(l[0], l[1], 9); I.site(f3[0], f3[1], 18); I.climate(DELTA); I.mustWalk("landing to the organ floor", l[0], l[1], f3[0], f3[1], 6); I.mustWalk("floor to the bridge chest", f3[0], f3[1], end[0], ey, end[1], 3); I.mustWalk("floor to the ember heart", f3[0], f3[1], hx, 2, hz, 4); I.mustSail("open lava to the quay", l[0], l[1], 12); I.finish();
        return I;
    }
}
