#version 150
// The same wave sum as WaveModel.java. Phases arrive wrapped at the mesh origin so floats stay exact at any distance.
in vec3 Position;
uniform mat4 ModelViewMat, ProjMat;
uniform vec3 Origin;
uniform vec4 Wave0, Wave1, Wave2, Wave3, Wave4, Wave5, Rogue;
uniform float RogueSide, Boost;
uniform vec3 ShoreMap;
uniform sampler2D Shore;
out vec3 vPos; out vec3 vView; out vec3 vNormal; out float vHeight; out float vDamp; out vec2 vLocal;

void wave(vec4 w, vec2 p, float fade, inout float h, inout vec2 g) {
    float a = w.x * p.x + w.y * p.y + w.w;
    h += w.z * fade * sin(a);
    g += w.xy * w.z * fade * cos(a);
}
void main() {
    vec2 p = Position.xz;
    float far = length(p);
    float h = 0.0; vec2 g = vec2(0.0);
    float f = 1.0 - smoothstep(120.0, 420.0, far);
    wave(Wave0, p, 1.0, h, g); wave(Wave1, p, 1.0, h, g); wave(Wave2, p, 1.0, h, g);
    wave(Wave3, p, f, h, g); wave(Wave4, p, f * f, h, g); wave(Wave5, p, f * f * f, h, g);
    if (Rogue.w > 0.0) {
        float d = (Rogue.x + dot(p, Rogue.yz)) / 11.0;
        float s = (RogueSide + dot(p, vec2(-Rogue.z, Rogue.y))) / 130.0;
        float side = exp(-s * s), a = exp(-d * d), b = 0.22 * exp(-(d - 1.9) * (d - 1.9));
        h += Rogue.w * side * (a - b);
        g += Rogue.yz * Rogue.w * side * (-2.0 * d * a + 2.0 * (d - 1.9) * b) / 11.0;
    }
    vec2 uv = (p - ShoreMap.xy) * ShoreMap.z;
    // red: how freely the swell runs; green: a storm that stands in one place and raises it
    vec2 sh = (uv.x > 0.0 && uv.y > 0.0 && uv.x < 1.0 && uv.y < 1.0) ? texture(Shore, uv).rg : vec2(1.0, 0.0);
    float damp = sh.r * (1.0 + sh.g * (Boost - 1.0));
    vDamp = damp; vHeight = h * damp; vNormal = normalize(vec3(-g.x * damp, 1.0, -g.y * damp)); vLocal = p;
    vec3 pos = Origin + vec3(p.x, h * damp, p.y);
    vPos = pos;
    vec4 v = ModelViewMat * vec4(pos, 1.0);
    vView = v.xyz;
    gl_Position = ProjMat * v;
}
