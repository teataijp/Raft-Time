#version 150
in vec3 vPos; in vec3 vView; in vec3 vNormal; in float vHeight; in float vDamp; in vec2 vLocal;
uniform sampler2D SceneColor, SceneDepth, Hull0, Hull1, Hull2, Hull3;
uniform mat4 ModelViewMat, ProjMat, ShipInv0, ShipInv1, ShipInv2, ShipInv3;
uniform vec2 ScreenSize, OriginMod, Options;
uniform vec4 HullMap0, HullMap1, HullMap2, HullMap3, Wake0, Wake1, Wake2, Wake3, SunDir, FogColor;
uniform float WakeSpeed0, WakeSpeed1, WakeSpeed2, WakeSpeed3, Storm, Seconds, FogStart, FogEnd;
uniform vec3 Sky, Horizon;
out vec4 fragColor;

float hash(vec2 p) { p = fract(p * vec2(0.34, 0.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float noise(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y); }
float fbm(vec2 p) { return noise(p) * 0.55 + noise(p * 2.1 + 7.3) * 0.3 + noise(p * 4.3 + 2.9) * 0.15; }
float depthAt(vec2 uv) { float z = texture(SceneDepth, uv).r * 2.0 - 1.0; return ProjMat[3][2] / (z + ProjMat[2][2]); }
vec3 skyAt(vec3 d) { float k = pow(clamp(1.0 - d.y, 0.0, 1.0), 3.0); return mix(Sky, Horizon, k); }

// keep the sea out of a hull: compare this point with the spill level of the ship column it falls in
bool inside(vec4 map, mat4 inv, sampler2D hull) {
    if (map.z <= 0.0) return false;
    vec3 l = (inv * vec4(vPos, 1.0)).xyz;
    vec2 c = (floor(l.xz) - map.xy + 0.5) / map.zw;
    if (c.x <= 0.0 || c.y <= 0.0 || c.x >= 1.0 || c.y >= 1.0) return false;
    vec4 t = texture(hull, c) * 255.0;
    float y = l.y + 64.0;
    return t.r > 0.5 && y > t.r - 1.0 && (y < t.g - 0.02 || y < t.b - 1.0);
}
float trail(vec4 at, float speed, float f2) {
    if (speed <= 0.5) return 0.0;
    vec2 q = vLocal - at.xy; float back = -dot(q, at.zw), across = abs(dot(q, vec2(-at.w, at.z)));
    float width = 1.4 + back * 0.22, life = 6.0 + speed * 4.5;
    if (back <= 0.0 || back >= life) return 0.0;
    float arm = smoothstep(1.3, 0.0, abs(across - width)), core = smoothstep(width, 0.0, across) * 0.5;
    return (arm + core) * (1.0 - back / life) * smoothstep(0.3, 0.62, f2) * clamp(speed / 2.4, 0.0, 1.0);
}

void main() {
    if (inside(HullMap0, ShipInv0, Hull0) || inside(HullMap1, ShipInv1, Hull1) || inside(HullMap2, ShipInv2, Hull2) || inside(HullMap3, ShipInv3, Hull3)) discard;
    vec2 w = vLocal + OriginMod;
    float dist = length(vPos);
    float ripple = 1.0 / (1.0 + dist * 0.03);
    vec2 a = w * 0.9 + vec2(Seconds * 0.55, Seconds * 0.32), b = w * 1.7 - vec2(Seconds * 0.42, -Seconds * 0.6);
    float e = 0.12;
    vec2 dn = vec2(noise(a + vec2(e, 0)) - noise(a - vec2(e, 0)) + noise(b + vec2(e, 0)) - noise(b - vec2(e, 0)),
                   noise(a + vec2(0, e)) - noise(a - vec2(0, e)) + noise(b + vec2(0, e)) - noise(b - vec2(0, e))) * (0.55 + Storm * 0.6) * ripple;
    vec3 n = normalize(vNormal + vec3(-dn.x, 0.0, -dn.y));
    vec3 view = normalize(vPos);
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    float own = -vView.z;
    float day = SunDir.w;

    if (!gl_FrontFacing) {
        // seen from below: a bright, wobbling window to the sky
        vec2 off = n.xz * 0.05;
        vec3 above = texture(SceneColor, clamp(uv + off, 0.002, 0.998)).rgb;
        float window = smoothstep(0.55, 0.8, view.y);
        vec3 col = mix(vec3(0.03, 0.18, 0.26) * (0.25 + day), above + 0.08 * day, 0.25 + 0.65 * window);
        fragColor = vec4(mix(col, FogColor.rgb, smoothstep(FogStart, FogEnd, dist)), 1.0);
        return;
    }
    float raw = depthAt(uv), thick = max(raw - own, 0.0);
    vec2 ruv = clamp(uv + n.xz * 0.035 * clamp(thick * 0.4, 0.0, 1.0) / (1.0 + own * 0.04), 0.001, 0.999);
    float rd = depthAt(ruv);
    if (rd < own) { ruv = uv; rd = raw; }
    thick = max(rd - own, 0.0);
    vec3 floorCol = texture(SceneColor, ruv).rgb;
    vec3 deep = mix(vec3(0.015, 0.15, 0.24), vec3(0.05, 0.14, 0.18), Storm) * (0.16 + 0.95 * day);
    vec3 shallow = vec3(0.08, 0.42, 0.45) * (0.15 + 0.85 * day);
    vec3 absorb = exp(-thick * vec3(0.15, 0.063, 0.048) * (1.0 + Storm * 0.8));
    vec3 body = floorCol * absorb + mix(shallow, deep, clamp(thick / 18.0, 0.0, 1.0)) * (1.0 - absorb);
    body += vec3(0.02, 0.16, 0.14) * day * clamp(vHeight * 0.35, 0.0, 1.0) * pow(1.0 - abs(view.y), 2.0);

    vec3 r = reflect(view, n); r.y = abs(r.y);
    vec3 refl = skyAt(r) * mix(1.0, 0.55, Storm);
    if (Options.x > 0.5 && own < 260.0) {
        // short screen-space march so ships and islands mirror in the water; it thins out with distance instead of ending in a line
        vec3 dir = mat3(ModelViewMat) * r, pos = vView; float stepLen = 0.6 + own * 0.03;
        for (int i = 0; i < 16; i++) {
            pos += dir * stepLen; stepLen *= 1.25;
            vec4 c = ProjMat * vec4(pos, 1.0); if (c.w <= 0.0) break;
            vec2 s = c.xy / c.w * 0.5 + 0.5; if (s.x < 0.0 || s.y < 0.0 || s.x > 1.0 || s.y > 1.0) break;
            float sd = depthAt(s), diff = -pos.z - sd;
            if (diff > 0.0 && diff < stepLen * 1.6 && sd < 400.0) { vec2 edge = smoothstep(0.0, 0.12, s) * smoothstep(0.0, 0.12, 1.0 - s); refl = mix(refl, texture(SceneColor, s).rgb, edge.x * edge.y * 0.85 * (1.0 - smoothstep(120.0, 260.0, own))); break; }
        }
    }
    float fres = 0.02 + 0.98 * pow(1.0 - max(dot(-view, n), 0.0), 5.0);
    vec3 col = mix(body, refl, clamp(fres, 0.0, 0.92));
    float sun = pow(max(dot(r, normalize(SunDir.xyz)), 0.0), 320.0) * (1.0 - Storm);
    col += vec3(1.0, 0.92, 0.72) * sun * 1.0 * day;

    float f1 = fbm(w * 0.55 + vec2(Seconds * 0.12, 0.0)), f2 = fbm(w * 1.9 - vec2(0.0, Seconds * 0.2));
    float crest = smoothstep(0.35, 1.0, vHeight * (0.22 + 0.25 * (1.0 - Storm)) + (1.0 - vNormal.y) * 2.2) * smoothstep(0.42 - 0.12 * Storm, 0.7 - 0.1 * Storm, f1);
    float touch = (1.0 - smoothstep(0.0, 0.75, thick)) * smoothstep(0.25, 0.6, f2);
    float wake = trail(Wake0, WakeSpeed0, f2) + trail(Wake1, WakeSpeed1, f2) + trail(Wake2, WakeSpeed2, f2) + trail(Wake3, WakeSpeed3, f2);
    float foam = clamp(crest * (0.5 + 0.6 * Storm) + touch * 0.8 + wake, 0.0, 1.0);
    col = mix(col, vec3(0.93, 0.97, 1.0) * (0.18 + 0.82 * day), foam * 0.88);

    float fog = smoothstep(FogStart, FogEnd, dist);
    fragColor = vec4(mix(col, FogColor.rgb, fog), 1.0);
}
