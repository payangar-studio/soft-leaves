#version 330
#extension GL_ARB_separate_shader_objects : require

// The shadow cast by moving leaves with ImmersiveVFX, as it draws the one of the terrain: with the holes of the
// texture from up close, however far the sun is. The next leaves receive it, and must not change.

#include <soft_leaves:foliage_fragment.glsl>

uniform sampler2D Sampler0;

layout(location = 3) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 pixel = ivec2(texCoord0 * vec2(textureSize(Sampler0, 0)));
    if (isGone(vec2(pixel))) {
        discard;
    }
    #ifdef ALPHA_CUTOUT
    if (texelFetch(Sampler0, pixel, 0).a < ALPHA_CUTOUT) {
        discard;
    }
    #endif
    fragColor = vec4(1.0);
}
