#version 330
#extension GL_ARB_separate_shader_objects : require

// Vanilla's core/block, with the texture sampled as core/terrain does: the leaves must look as in the mesh.

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:texture_sampling.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <soft_leaves:foliage_fragment.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
    if (isGone(floor(texCoord0 * vec2(textureSize(Sampler0, 0))))) {
        discard;
    }
    vec2 texel = 1.0 / vec2(textureSize(Sampler0, 0));
    vec4 color = UseRgss == 1 ? sampleRGSS(Sampler0, texCoord0, texel) : sampleNearest(Sampler0, texCoord0, texel);
    color *= vertexColor * ColorModulator;
    #ifdef ALPHA_CUTOUT
    if (color.a < ALPHA_CUTOUT) {
        discard;
    }
    #endif
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
