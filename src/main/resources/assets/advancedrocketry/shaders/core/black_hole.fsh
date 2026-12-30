#version 150
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
in vec2 uv;
in vec4 tint;
out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, uv) * tint * ColorModulator;
    if (color.a <= 0.01) discard;
    fragColor = color;
}
