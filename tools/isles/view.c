// Player's-eye view of an island: perspective, real block shapes, Minecraft-like sky and block light. Built by view.py.
#include <math.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
typedef uint8_t u8; typedef uint16_t u16;
typedef struct { float rgb[3]; u8 kind, tex, n, glow; u8 b[8][6]; } T; // kind 0 air 1 solid 2 fluid 3 glass 4 plant (cross) 5 leaves; b = boxes in 1/16
static int nx, ny, nz; static const u16 *V; static const T *types; static u8 *sky, *blk;
static inline long ix(int x, int y, int z) { return ((long) z * nx + x) * ny + y; }
static inline int in(int x, int y, int z) { return x >= 0 && z >= 0 && y >= 0 && x < nx && y < ny && z < nz; }
static inline float hf(int x, int y, int z, uint32_t s) { uint32_t a = x * 374761393u + y * 668265263u + z * 2246822519u + s * 3266489917u; a = (a ^ (a >> 13)) * 1274126177u; a ^= a >> 16; a *= 2654435761u; a ^= a >> 15; return a / 4294967296.f; }
static float vn(float x, float y, uint32_t s) { int i = floorf(x), j = floorf(y); float a = x - i, b = y - j; a = a * a * (3 - 2 * a); b = b * b * (3 - 2 * b); return (hf(i, j, 0, s) * (1 - a) + hf(i + 1, j, 0, s) * a) * (1 - b) + (hf(i, j + 1, 0, s) * (1 - a) + hf(i + 1, j + 1, 0, s) * a) * b; }
static int full(const T *t) { return t->kind == 1 && t->n == 1 && t->b[0][0] == 0 && t->b[0][1] == 0 && t->b[0][2] == 0 && t->b[0][3] == 16 && t->b[0][4] == 16 && t->b[0][5] == 16; }
static int cost(u16 m) { const T *t = types + m; if (t->kind == 0 || t->kind == 3 || t->kind == 4) return 1; if (t->kind == 2 || t->kind == 5) return 2; return full(t) ? 99 : 1; }
static void spread(u8 *l, int *q, long n, long cap) { // wave by wave, brightest first is not needed: cells are revisited when they get brighter
    long a = 0; int st[6] = {1, -1, ny, -ny, nx * ny, -nx * ny}; while (a != n) { int i = q[a++]; if (a == cap) a = 0; int y = i % ny, x = i / ny % nx, z = i / ny / nx, L = l[i];
        for (int k = 0; k < 6; k++) { if ((k == 0 && y == ny - 1) || (k == 1 && !y) || (k == 2 && x == nx - 1) || (k == 3 && !x) || (k == 4 && z == nz - 1) || (k == 5 && !z)) continue; int j = i + st[k], v = L - cost(V[j]); if (v > l[j]) { l[j] = v; q[n++] = j; if (n == cap) n = 0; } } } }
void prepare(int a, int b, int c, const u16 *v, const T *t) {
    nx = a; ny = b; nz = c; V = v; types = t; long N = (long) nx * ny * nz; free(sky); free(blk); sky = calloc(N, 1); blk = calloc(N, 1); long cap = N + 1; int *q = malloc(cap * 4); long n = 0;
    for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++) { int L = 15; for (int y = ny - 1; y >= 0 && L > 0; y--) { int k = cost(V[ix(x, y, z)]); if (k == 99) break; if (k == 2) L--; sky[ix(x, y, z)] = L; q[n++] = ix(x, y, z); } } spread(sky, q, n, cap);
    n = 0; for (long i = 0; i < N; i++) if (types[V[i]].glow) { blk[i] = types[V[i]].glow; q[n++] = i; } spread(blk, q, n, cap); free(q);
}
static void light(float x, float y, float z, float *s, float *b) { // mean over the open cells around a point: smooth light and soft corners in one
    x -= .5f; y -= .5f; z -= .5f; int i = floorf(x), j = floorf(y), k = floorf(z); float u = x - i, v = y - j, w = z - k, S = 0, B = 0, W = 0, A = 0;
    for (int c = 0; c < 8; c++) { int X = i + (c & 1), Y = j + (c >> 1 & 1), Z = k + (c >> 2); float g = (c & 1 ? u : 1 - u) * (c >> 1 & 1 ? v : 1 - v) * (c >> 2 ? w : 1 - w) + 1e-4f; W += g; if (Y >= ny || X < 0 || Z < 0 || X >= nx || Z >= nz) { S += 15 * g; A += g; continue; } if (Y < 0) continue; long q = ix(X, Y, Z); if (cost(V[q]) == 99 && !types[V[q]].glow) continue; S += sky[q] * g; B += blk[q] * g; A += g; }
    if (A < 1e-3f) { *s = *b = 0; return; } float ao = .55f + .45f * A / W; *s = S / A * ao; *b = B / A * ao;
}
/** The game's own brightness for a light level 0..1, brightness slider in the middle. */
static float lamp(float l) { float b = l / (4 - 3 * l), g = 1 - b; return .5f * b + .5f * (1 - g * g * g * g); }
typedef struct { float t; int ax, sgn; float u, v; int tex; } H;
static int hit(const T *t, const float *o, const float *d, H *h) { // ray against the boxes of one block, o relative to its corner
    int got = 0; for (int i = 0; i < t->n; i++) { float a = -1e9, b = 1e9; int ax = 0; const u8 *q = t->b[i]; for (int k = 0; k < 3; k++) { float p0 = (q[k] / 16.f - o[k]) / d[k], p1 = (q[k + 3] / 16.f - o[k]) / d[k]; if (p0 > p1) { float w = p0; p0 = p1; p1 = w; } if (p0 > a) { a = p0; ax = k; } if (p1 < b) b = p1; }
        if (a <= b && b > 1e-4f && a > -1e-4f && (!got || a < h->t)) { got = 1; h->t = a; h->ax = ax; h->sgn = d[ax] > 0 ? -1 : 1; float x = o[0] + d[0] * a, y = o[1] + d[1] * a, z = o[2] + d[2] * a; h->u = ax == 0 ? z : x; h->v = ax == 1 ? z : y; } } return got;
}
static int cross(const T *t, const float *o, const float *d, H *h, int seed) { // two crossed sheets with blades
    int got = 0; for (int s = 0; s < 2; s++) { float nX = s ? 1 : 1, nZ = s ? -1 : 1, c = s ? 0 : 1, dn = d[0] * nX + d[2] * nZ; if (fabsf(dn) < 1e-5f) continue; float a = (c - o[0] * nX - o[2] * nZ) / dn; if (a < 1e-4f) continue; float x = o[0] + d[0] * a, y = o[1] + d[1] * a, z = o[2] + d[2] * a; if (x < 0 || x > 1 || z < 0 || z > 1 || y < 0 || y > 1) continue; int px = x * 16, py = y * 16; float top = .35f + .6f * hf(px / 2, seed, s, 3); if (y > top || hf(px, py / 5, seed, 8) < .42f) continue; if (!got || a < h->t) { got = 1; h->t = a; h->ax = 1; h->sgn = 1; h->u = x; h->v = y; } } return got;
}
static float texel(const T *t, float u, float v, int ax, int x, int y, int z, float *mix) { // brightness of a 16 x 16 pattern
    int a = (int) (u * 16) & 15, b = (int) (v * 16) & 15; float n = hf(a, b, ax, 77 + t->tex), m = 1; *mix = 0; switch (t->tex) {
        case 1: m = .90f + .16f * n + (b % 4 == 0 ? -.16f : 0) + ((a == (b / 4 % 2 ? 3 : 11)) ? -.10f : 0); break;                       // planks
        case 2: { int r = b / 4; m = b % 4 == 0 || (a + (r % 2 ? 4 : 0)) % 8 == 0 ? .72f : .95f + .12f * n; break; }                       // bricks
        case 3: if (ax == 1) { int r = abs(2 * a - 15) > abs(2 * b - 15) ? abs(2 * a - 15) : abs(2 * b - 15); m = r > 12 ? .62f : 1.35f + (r / 3 % 2 ? -.2f : 0); } else m = .78f + .35f * hf(a, 0, 1, 5) * (.8f + .4f * n); break; // log
        case 4: m = .92f + .10f * n + .10f * (vn((a + b) / 7.f, (a - b) / 16.f, 4) - .5f); if ((a + 2 * b) % 13 == 0 && n > .4f) m += .10f; break;          // ice
        case 5: m = .9f + .14f * n; if (ax != 1) *mix = b < 12 - (int) (3 * hf(a, 0, 0, 6)) ? 1 : 0; break;                               // grass: dirt on the side
        case 6: m = n < .24f ? .45f : .72f + .5f * hf(a / 2, b / 2, ax, 9); break;                                                       // leaves
        case 7: m = .94f + .09f * n; break;                                                                                              // sand, snow, wool
        case 8: m = a == 0 || b == 0 || a == 15 || b == 15 ? 1.25f : 1; break;                                                           // glass
        case 9: { float c = 9; for (int i = 0; i < 9; i++) { float p = hf(i % 3, i / 3, 0, 21) * 5 + i % 3 * 5.3f, q = hf(i % 3, i / 3, 1, 21) * 5 + i / 3 * 5.3f, D = (a - p) * (a - p) + (b - q) * (b - q); if (D < c) { c = D; } } m = c > 7 ? .68f : .92f + .16f * n; break; } // cobble, gravel
        case 10: m = .9f + .12f * n; if (hf(a / 2, b / 2, ax, 31) > .72f) *mix = 1; break;                                                // ore: spots
        case 11: m = .93f + .12f * vn(a / 6.f, b / 1.6f, 12) ; break;                                                                    // bedded stone
        default: m = .87f + .16f * n + .10f * (vn(a / 4.f, b / 3.f, 13) - .5f); }
    return m;
}
static float shade(float px, float py, float pz, const float *s) { // sunlight that gets through, leaves let a little pass
    int x = floorf(px), y = floorf(py), z = floorf(pz), sx = s[0] > 0 ? 1 : -1, sz = s[2] > 0 ? 1 : -1; float t = 0, tx = ((sx > 0 ? x + 1 : x) - px) / s[0], ty = (y + 1 - py) / s[1], tz = ((sz > 0 ? z + 1 : z) - pz) / s[2], dx = fabsf(1 / s[0]), dy = 1 / s[1], dz = fabsf(1 / s[2]), L = 1;
    for (int i = 0; i < 500; i++) { if (!in(x, y, z)) return L; const T *q = types + V[ix(x, y, z)]; if (q->kind == 1) { if (full(q) && i) return 0; H h; float o[3] = {px - x, py - y, pz - z}; if (hit(q, o, s, &h) && h.t > 1e-3f) return 0; } else if (q->kind == 5 && i) { L *= .35f; if (L < .06f) return 0; } else if (q->kind == 3) L *= .85f; if (tx < ty && tx < tz) { x += sx; tx += dx; } else if (ty < tz) { y++; ty += dy; } else { z += sz; tz += dz; } } return L;
}
static void heaven(const float *d, const float *sun, const float *zen, const float *hor, const float *sc, float *c) { float h = d[1] < 0 ? 0 : d[1], k = powf(1 - h, 5), g = d[0] * sun[0] + d[1] * sun[1] + d[2] * sun[2]; g = g > 0 ? powf(g, 90) * .5f + powf(g, 8) * .10f : 0; float cl = 0; if (d[1] > .02f) { float u = d[0] / d[1] * 2.2f, v = d[2] / d[1] * 2.2f; cl = vn(u, v, 3) * .5f + vn(u * 2.1f, v * 2.1f, 4) * .3f + vn(u * 4.3f, v * 4.3f, 5) * .2f; cl = (cl - .52f) * 4; cl = cl < 0 ? 0 : cl > 1 ? 1 : cl; cl *= .55f * (d[1] < .2f ? d[1] * 5 : 1); } for (int i = 0; i < 3; i++) { c[i] = zen[i] * (1 - k) + hor[i] * k; c[i] = c[i] * (1 - cl) + (hor[i] * .5f + sc[i] * .55f) * cl + sc[i] * g; } }
typedef struct { float eye[3], r[3], u[3], f[3], tan, sun[3], sc[3], amb[3], zen[3], hor[3], deep[3], shal[3], haze; int sea; } C;
static void trace(const C *q, float *o, float *d, float *out, int depth) {
    float tr[3] = {1, 1, 1}, col[3] = {0, 0, 0}, t = 0, far = 1400; for (int k = 0; k < 3; k++) if (fabsf(d[k]) < 1e-6f) d[k] = 1e-6f; int x = floorf(o[0]), y = floorf(o[1]), z = floorf(o[2]), s[3]; float tm[3], dt[3], wet = -1; int c[3] = {x, y, z}; for (int k = 0; k < 3; k++) { s[k] = d[k] > 0 ? 1 : -1; dt[k] = fabsf(1 / d[k]); tm[k] = ((d[k] > 0 ? c[k] + 1 : c[k]) - o[k]) / d[k]; }
    int dims[3] = {nx, ny, nz}, was = in(x, y, z) ? V[ix(x, y, z)] : 0, inwater = types[was].kind == 2 || (!in(x, y, z) && y < q->sea); if (inwater) wet = 0; int ended = 0; float T_ = 0, surf = 0;
    for (int i = 0; i < 4000; i++) {
        int inside = in(c[0], c[1], c[2]); int seaHere = !inside && c[1] < q->sea && !(c[1] >= ny); const T *p = inside ? types + V[ix(c[0], c[1], c[2])] : 0; int water = seaHere || (p && p->kind == 2);
        if (water && wet < 0) { // enter water through its surface: a little sky in it
            float hx = o[0] + d[0] * t, hz = o[2] + d[2] * t, R[3]; float a = (vn(hx * .9f, hz * 1.4f, 5) - .5f) * .16f + (vn(hx * .23f, hz * .31f, 6) - .5f) * .12f; float cs = -d[1]; int top = i && d[1] < 0; float fr = top ? .04f + .86f * powf(1 - (cs > 1 ? 1 : cs), 5) : .02f; R[0] = d[0] + a; R[1] = fabsf(d[1]) + .02f; R[2] = d[2] + a * .7f; float L = sqrtf(R[0] * R[0] + R[1] * R[1] + R[2] * R[2]); for (int k = 0; k < 3; k++) R[k] /= L; float g[3]; float S, B; light(hx, o[1] + d[1] * t + .3f, hz, &S, &B); float lit = powf(S / 15, 1.6f);
            if (depth < 1 && top && cs < .75f) { float p2[3] = {hx, o[1] + d[1] * t + .01f, hz}; trace(q, p2, R, g, depth + 1); lit = 1; } else heaven(R, q->sun, q->zen, q->hor, q->sc, g); for (int k = 0; k < 3; k++) { col[k] += tr[k] * g[k] * fr * (lit * .95f + .05f); tr[k] *= 1 - fr; } wet = t; surf = lit; }
        if (wet >= 0 && (!water || !inside)) { float D = t - wet; if (!inside) D = 60; float ab[3] = {.16f, .055f, .045f}; float S = surf > .02f ? surf : .02f; for (int k = 0; k < 3; k++) { float e = expf(-D * ab[k]); col[k] += tr[k] * (1 - e) * (q->shal[k] * expf(-D * .06f) + q->deep[k] * (1 - expf(-D * .06f))) * S; tr[k] *= e; } wet = -1; if (!inside) { T_ = t; ended = 2; break; } }
        if (p && p->kind && p->kind != 2) { float r[3]; H h; for (int k = 0; k < 3; k++) r[k] = o[k] - c[k]; int got = p->kind == 4 ? cross(p, r, d, &h, c[0] * 31 + c[2]) : hit(p, r, d, &h);
            if (got && h.t >= t - 1e-3f) { if (wet >= 0) { float D = h.t - wet, ab[3] = {.16f, .055f, .045f}, S = surf > .02f ? surf : .02f; for (int k = 0; k < 3; k++) { float e = expf(-D * ab[k]); col[k] += tr[k] * (1 - e) * (q->shal[k] * expf(-D * .06f) + q->deep[k] * (1 - expf(-D * .06f))) * S; tr[k] *= e; } wet = h.t; }
                float mx, m = texel(p, h.u, h.v, h.ax, c[0], c[1], c[2], &mx); float P[3] = {p->rgb[0], p->rgb[1], p->rgb[2]}; if (p->tex == 5 && mx > 0) { int o = p->b[7][0] > 0; P[0] = o ? p->b[7][0] / 255.f : .53f; P[1] = o ? p->b[7][1] / 255.f : .38f; P[2] = o ? p->b[7][2] / 255.f : .26f; } if (p->tex == 10 && mx > 0) { P[0] = p->b[7][0] / 255.f; P[1] = p->b[7][1] / 255.f; P[2] = p->b[7][2] / 255.f; } if (p->tex == 6 && 0) P[0] = 0;
                float N[3] = {0, 0, 0}; N[h.ax] = h.sgn; float pt[3]; for (int k = 0; k < 3; k++) pt[k] = o[k] + d[k] * h.t; float S, B; light(pt[0] + N[0] * .5f, pt[1] + N[1] * .5f, pt[2] + N[2] * .5f, &S, &B); float nl = N[0] * q->sun[0] + N[1] * q->sun[1] + N[2] * q->sun[2], sh = 0; if (p->kind == 4) nl = .7f; if (nl > 0) sh = shade(pt[0] + N[0] * .01f, pt[1] + N[1] * .01f, pt[2] + N[2] * .01f, q->sun);
                float side = h.ax == 1 ? (h.sgn > 0 ? 1 : .5f) : h.ax == 0 ? .66f : .82f, sl = lamp(S / 15), bl = lamp(B / 15); float L[3]; for (int k = 0; k < 3; k++) { L[k] = q->amb[k] * sl * side + q->sc[k] * nl * sh + bl * side * (k == 0 ? 1 : k == 1 ? (bl * .6f + .4f) * .6f + .4f : bl * bl * .6f + .4f) * (k == 2 ? 1.25f : 1) + .03f * side; }
                if (p->glow > 9 && p->kind == 1) L[0] = L[1] = L[2] = 1.15f; if (p->kind == 3) { float a = p->tex == 8 && m > 1.1f ? .75f : .45f; for (int k = 0; k < 3; k++) { col[k] += tr[k] * a * .5f * P[k] * L[k]; tr[k] *= (1 - a) * .35f + (1 - a) * .65f * P[k] * 1.1f + a * .25f * P[k]; } }
                else { for (int k = 0; k < 3; k++) col[k] += tr[k] * P[k] * m * L[k]; T_ = h.t; ended = 1; break; } } }
        int k = tm[0] < tm[1] && tm[0] < tm[2] ? 0 : tm[1] < tm[2] ? 1 : 2; t = tm[k]; tm[k] += dt[k]; c[k] += s[k]; if (t > far) break; if (c[1] < -60 || (c[1] > ny + 2 && d[1] > 0)) break;
        if (!in(c[0], c[1], c[2]) && c[1] >= q->sea) { int out_ = 1; for (int a = 0; a < 3; a++) if ((c[a] < 0 && s[a] > 0) || (c[a] >= dims[a] && s[a] < 0) || (a == 1 && d[1] < 0)) out_ = 0; if (out_) break; } }
    float g[3]; heaven(d, q->sun, q->zen, q->hor, q->sc, g); if (!ended) { for (int k = 0; k < 3; k++) col[k] += tr[k] * g[k]; } else { float fg = 1 - expf(-T_ / q->haze); float hd[3] = {d[0], .02f, d[2]}; heaven(hd, q->sun, q->zen, q->hor, q->sc, g); for (int k = 0; k < 3; k++) col[k] = col[k] * (1 - fg) + q->hor[k] * fg; } for (int k = 0; k < 3; k++) out[k] = col[k];
}
void picture(const C *q, u8 *out, int W, int Hh, float expo) {
#pragma omp parallel for schedule(dynamic, 4)
    for (int j = 0; j < Hh; j++) for (int i = 0; i < W; i++) { float a = (2 * (i + .5f) / W - 1) * q->tan, b = (1 - 2 * (j + .5f) / Hh) * q->tan * Hh / W, d[3], o[3], c[3], L = 0; for (int k = 0; k < 3; k++) { d[k] = q->f[k] + q->r[k] * a + q->u[k] * b; o[k] = q->eye[k]; L += d[k] * d[k]; } L = sqrtf(L); for (int k = 0; k < 3; k++) d[k] /= L; trace(q, o, d, c, 0); for (int k = 0; k < 3; k++) { float w = c[k] * expo; w = w / (1 + .22f * w) * 1.12f; w = w < 0 ? 0 : w > 1 ? 1 : w; out[3 * ((long) j * W + i) + k] = (u8) (powf(w, .80f) * 255); } }
}
/** Solid blocks not joined face to face with the bottom layer. mark gets 1 for them. */
long floating(int a, int b, int c, const u16 *v, const T *t, const u8 *skip, u8 *mark) {
    long N = (long) a * b * c, n = 0, h = 0, k = 0; int *q = malloc(N * 4); int st[6] = {1, -1, b, -b, a * b, -a * b}; for (long i = 0; i < N; i++) mark[i] = t[v[i]].kind == 1 || t[v[i]].kind == 3 || t[v[i]].kind == 5 ? !skip[i] : 0; for (long i = 0; i < N; i += b) if (mark[i]) { mark[i] = 0; q[n++] = i; }
    while (h < n) { long i = q[h++]; int y = i % b, x = i / b % a, z = i / b / a; for (int e = 0; e < 6; e++) { if ((e == 0 && y == b - 1) || (e == 1 && !y) || (e == 2 && x == a - 1) || (e == 3 && !x) || (e == 4 && z == c - 1) || (e == 5 && !z)) continue; long j = i + st[e]; if (mark[j]) { mark[j] = 0; q[n++] = j; } } } for (long i = 0; i < N; i++) k += mark[i]; free(q); return k;
}
