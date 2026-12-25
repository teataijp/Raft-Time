#version 150
in vec3 Position;
uniform mat4 ModelViewMat, ProjMat;
uniform vec3 Origin;
out vec3 vPos; out vec2 vTile;
void main() { vPos = Origin + Position; vTile = Position.xz; gl_Position = ProjMat * ModelViewMat * vec4(vPos, 1.0); }
