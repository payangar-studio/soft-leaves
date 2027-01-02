#version 330
#extension GL_ARB_separate_shader_objects : require

// Vanilla's core/block, with the texture sampled as core/terrain does: the leaves must look as in the mesh.
// Around the eyes and before the body, whole pixels of the texture vanish, in an order that looks random.

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:texture_sampling.glsl>
#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 4) in vec3 fromEyes;
layout(location = 5) flat in vec2 fading;
layout(location = 6) flat in vec4 sight;
layout(location = 7) flat in float fromWithin;

layout(location = 0) out vec4 fragColor;

// What is left of the leaves between the camera and the body: fewer and fewer towards the line of sight.
float leftBeforeBody() {
    if (sight.w <= 0.0) {
        return 1.0;
    }
    float far = length(sight.xyz);
    vec3 ahead = sight.xyz / far;
    float along = dot(fromEyes, ahead);
    float off = length(fromEyes - ahead * along) / (0.8 + 1.8 * clamp(along / far, 0.0, 1.0));
    float left = max(smoothstep(0.1, 1.0, off), smoothstep(far - 0.05, far + 0.5, along));
    return mix(1.0, left, sight.w);
}

float leftAroundEyes() {
    return fading.y > 0.0 ? smoothstep(fading.x, fading.y, length(fromEyes)) : 1.0;
}

// The outer faces seen from within appear as they come closer: the distances of OuterFaces.
float leftFromWithin() {
    return fromWithin < 0.0 ? 1.0 : fromWithin * (1.0 - smoothstep(3.0, 4.5, length(fromEyes)));
}

void main() {
    vec2 pixel = floor(texCoord0 * vec2(textureSize(Sampler0, 0)));
    float order = fract(sin(dot(pixel, vec2(12.9898, 78.233))) * 43758.5453);
    if (order >= leftAroundEyes() * leftBeforeBody() * leftFromWithin()) {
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
