package com.raftime.film;

/** A camera path: keys of time and values, joined by a natural cubic spline, so that speed and pull change without a jolt. */
final class Path3 {
    private final double[] t; private final double[][] y, m;
    /** Each key: time, then the values. */
    Path3(double[]... keys) {
        int n = keys.length, k = keys[0].length - 1; t = new double[n]; y = new double[k][n]; m = new double[k][n];
        for (int i = 0; i < n; i++) { t[i] = keys[i][0]; for (int j = 0; j < k; j++) y[j][i] = keys[i][j + 1]; }
        for (int j = 0; j < k; j++) { // second derivatives, zero at both ends
            double[] c = new double[n], d = new double[n]; for (int i = 1; i < n - 1; i++) { double a = t[i] - t[i - 1], b = t[i + 1] - t[i], r = 6 * ((y[j][i + 1] - y[j][i]) / b - (y[j][i] - y[j][i - 1]) / a), p = 2 * (a + b) - a * c[i - 1]; c[i] = b / p; d[i] = (r - a * d[i - 1]) / p; }
            for (int i = n - 2; i > 0; i--) m[j][i] = d[i] - c[i] * m[j][i + 1];
        }
    }
    double[] at(double x) {
        int n = t.length, i = 0; while (i < n - 2 && x > t[i + 1]) i++; double h = t[i + 1] - t[i], b = (x - t[i]) / h, a = 1 - b; double[] r = new double[y.length];
        for (int j = 0; j < r.length; j++) {
            if (x < t[0] || x > t[n - 1]) { int e = x < t[0] ? 0 : n - 1; double s = (y[j][i + 1] - y[j][i]) / h + (e == 0 ? -h * (2 * m[j][0] + m[j][1]) : h * (m[j][n - 2] + 2 * m[j][n - 1])) / 6; r[j] = y[j][e] + s * (x - t[e]); continue; } // straight on beyond the ends
            r[j] = a * y[j][i] + b * y[j][i + 1] + ((a * a * a - a) * m[j][i] + (b * b * b - b) * m[j][i + 1]) * h * h / 6;
        }
        return r;
    }
}
