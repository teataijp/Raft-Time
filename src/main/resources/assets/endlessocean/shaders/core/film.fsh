#version 150
// brightness and two colours, BT.709 in the range of video: 16 is black, 235 white
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform float Film;
uniform float Opaque;
uniform float Grain;
in vec2 uv;
out vec4 fragColor;
float noise(vec2 p) { return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715)))); }
void main() {
    if (Film < 0.5) { fragColor = vec4(0.0, 0.0, 0.0, Opaque); return; }
    float y = (texture(Sampler0, uv).r * 255.0 - 16.0) / 219.0;
    float b = (texture(Sampler1, uv).r * 255.0 - 128.0) / 224.0;
    float r = (texture(Sampler2, uv).r * 255.0 - 128.0) / 224.0;
    vec3 c = vec3(y + 1.5748 * r, y - 0.187324 * b - 0.468124 * r, y + 1.8556 * b);
    // less than one step of brightness, which hides the edges of flat blocks in dark glows; pure black stays pure
    if (y > 0.004) c += (noise(gl_FragCoord.xy + 5.588238 * mod(Grain, 64.0)) - 0.5) * 1.6 / 255.0;
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
