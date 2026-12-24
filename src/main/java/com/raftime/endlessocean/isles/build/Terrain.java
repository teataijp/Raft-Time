package com.raftime.endlessocean.isles.build;

import java.util.Arrays;

/** Rain, rivers and roads over a height field: large_native.c in Java, in the same single precision so results agree. */
public final class Terrain {
    private Terrain() {}
    private static final int[] DX = {1, -1, 0, 0, 1, 1, -1, -1}, DZ = {0, 0, 1, -1, 1, -1, 1, -1};
    static float[] f(double[] a) { float[] o = new float[a.length]; for (int i = 0; i < o.length; i++) o[i] = (float) a[i]; return o; }
    static double[] d(float[] a) { double[] o = new double[a.length]; for (int i = 0; i < o.length; i++) o[i] = a[i]; return o; }

    private static final class Heap {
        float[] k; int[] v; int n; Heap(int c) { k = new float[c]; v = new int[c]; }
        void push(float a, int b) { if (n == k.length) { k = Arrays.copyOf(k, n * 2); v = Arrays.copyOf(v, n * 2); } int i = n++; while (i > 0 && k[(i - 1) / 2] > a) { k[i] = k[(i - 1) / 2]; v[i] = v[(i - 1) / 2]; i = (i - 1) / 2; } k[i] = a; v[i] = b; }
        float key; int pop() { key = k[0]; int r = v[0]; float a = k[--n]; int b = v[n], i = 0; for (; ; ) { int c = 2 * i + 1; if (c >= n) break; if (c + 1 < n && k[c + 1] < k[c]) c++; if (k[c] >= a) break; k[i] = k[c]; v[i] = v[c]; i = c; } if (n > 0) { k[i] = a; v[i] = b; } return r; }
    }
    /** Where water runs: filled height, the cell each cell drains to, and how many cells drain through it. */
    public record Flow(float[] fill, int[] to, float[] area) {}
    private static int drain(int nx, int nz, float[] h, float[] f, int[] rc, int[] ord) {
        int n = nx * nz, no = 0; boolean[] seen = new boolean[n]; Heap q = new Heap(n + 9);
        for (int i = 0; i < n; i++) { int x = i % nx, z = i / nx; f[i] = h[i]; rc[i] = i; if (h[i] <= 0 || x == 0 || z == 0 || x == nx - 1 || z == nz - 1) { seen[i] = true; q.push(h[i], i); } }
        while (q.n > 0) {
            int i = q.pop(), x = i % nx, z = i / nx; boolean base = rc[i] == i && (h[i] <= 0 || x == 0 || z == 0 || x == nx - 1 || z == nz - 1);
            if (!base) { ord[no++] = i; float best = -1; for (int d = 0; d < 8; d++) { int j = i + DX[d] + DZ[d] * nx; if (!seen[j]) continue; float s = (f[i] - f[j]) / (d < 4 ? 1f : 1.4142f); if (s > best) { best = s; rc[i] = j; } } }
            for (int d = 0; d < 8; d++) { int a = x + DX[d], b = z + DZ[d]; if (a < 0 || b < 0 || a >= nx || b >= nz) continue; int j = b * nx + a; if (seen[j]) continue; seen[j] = true; f[j] = h[j] > f[i] + 1e-3f ? h[j] : f[i] + 1e-3f; rc[j] = i; q.push(f[j], j); }
        }
        return no;
    }
    public static Flow flow(int nx, int nz, float[] h) { int n = nx * nz; Flow r = new Flow(new float[n], new int[n], new float[n]); int[] ord = new int[n]; int no = drain(nx, nz, h, r.fill, r.to, ord); Arrays.fill(r.area, 1); for (int k = no - 1; k >= 0; k--) if (r.to[ord[k]] != ord[k]) r.area[r.to[ord[k]]] += r.area[ord[k]]; return r; }
    /** Uplift against stream power; talus is the steepest slope kept. h is changed. */
    public static void erode(int nx, int nz, float dx, float[] h, float[] up, float[] K, float[] talus, int iters, float dt, float fill) {
        int n = nx * nz; float[] f = new float[n], A = new float[n]; int[] rc = new int[n], ord = new int[n];
        for (int t = 0; t < iters; t++) {
            int no = drain(nx, nz, h, f, rc, ord); Arrays.fill(A, dx * dx); for (int k = no - 1; k >= 0; k--) A[rc[ord[k]]] += A[ord[k]];
            for (int k = 0; k < no; k++) { int i = ord[k], j = rc[i]; float L = (i % nx != j % nx && i / nx != j / nx ? 1.4142f : 1) * dx, hj = h[j] > 0 ? h[j] : 0, hi = h[i] + (f[i] - h[i]) * fill + up[i] * dt, c = K[i] * (float) Math.sqrt(A[i]) * dt / L; if (hi > hj) hi = (hi + c * hj) / (1 + c); if (hi > hj + talus[i] * L) hi = hj + talus[i] * L; h[i] = hi < .3f ? .3f : hi; }
        }
    }
    /** Least effort walk from cell a to cell b; returned from a to b. */
    public static int[] walk(int nx, int nz, float[] h, float[] extra, float k, int a, int b) {
        int n = nx * nz; float[] c = new float[n]; int[] p = new int[n]; Arrays.fill(c, 1e30f); c[a] = 0; p[a] = a; Heap q = new Heap(n); q.push(0, a);
        while (q.n > 0) { int i = q.pop(); if (q.key > c[i]) continue; if (i == b) break; int x = i % nx, z = i / nx; for (int d = 0; d < 8; d++) { int u = x + DX[d], v = z + DZ[d]; if (u < 0 || v < 0 || u >= nx || v >= nz) continue; int j = v * nx + u; float L = d < 4 ? 1 : 1.4142f, s = Math.abs(h[j] - h[i]) / L * k, g = c[i] + L * (1 + s * s + extra[j]); if (g < c[j]) { c[j] = g; p[j] = i; q.push(g, j); } } }
        int len = 1; for (int i = b; i != a; i = p[i]) len++; int[] o = new int[len]; for (int i = b, e = len - 1; e >= 0; e--, i = p[i]) o[e] = i; return o;
    }
}
