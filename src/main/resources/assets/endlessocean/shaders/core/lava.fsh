#version 150
in vec3 vPos; in vec2 vTile;
uniform sampler2D Atlas, Hull0, Hull1, Hull2, Hull3;
uniform mat4 ShipInv0, ShipInv1, ShipInv2, ShipInv3;
uniform vec4 HullMap0, HullMap1, HullMap2, HullMap3, Sprite, FogColor;
uniform float FogStart, FogEnd;
out vec4 fragColor;

// the same test as in ocean.fsh
bool inside(vec4 map, mat4 inv, sampler2D hull) {
    if (map.z <= 0.0) return false;
    vec3 l = (inv * vec4(vPos, 1.0)).xyz;
    vec2 c = (floor(l.xz) - map.xy + 0.5) / map.zw;
    if (c.x <= 0.0 || c.y <= 0.0 || c.x >= 1.0 || c.y >= 1.0) return false;
    vec4 t = texture(hull, c) * 255.0;
    float y = l.y + 64.0;
    return t.r > 0.5 && y > t.r - 1.0 && (y < t.g - 0.02 || y < t.b - 1.0);
}
void main() {
    if (inside(HullMap0, ShipInv0, Hull0) || inside(HullMap1, ShipInv1, Hull1) || inside(HullMap2, ShipInv2, Hull2) || inside(HullMap3, ShipInv3, Hull3)) discard;
    // one picture of the atlas per block; the gradients of the unbroken position keep its edges free of seams
    vec2 size = Sprite.zw - Sprite.xy, f = clamp(fract(vTile), 0.002, 0.998);
    vec4 c = textureGrad(Atlas, Sprite.xy + f * size, dFdx(vTile) * size, dFdy(vTile) * size);
    fragColor = vec4(mix(c.rgb, FogColor.rgb, smoothstep(FogStart, FogEnd, length(vPos)) * FogColor.a), 1.0);
}
