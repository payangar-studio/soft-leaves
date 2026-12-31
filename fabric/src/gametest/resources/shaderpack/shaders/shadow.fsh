#version 330 compatibility

uniform sampler2D gtexture;

in vec2 uv;

layout(location = 0) out vec4 outColor;

void main() {
    if (texture(gtexture, uv).a < 0.5) {
        discard;
    }
    outColor = vec4(1.0);
}
