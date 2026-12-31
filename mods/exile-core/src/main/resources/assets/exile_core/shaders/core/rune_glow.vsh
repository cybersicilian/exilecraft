#version 150
in vec3 Position;
in vec4 Color;
in vec2 UV0;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec2 uv;
out float energy;
out float distanceToEye;
void main() {
    vec4 eye = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * eye;
    distanceToEye = length(eye.xyz);
    uv = UV0;
    energy = Color.a;
}
