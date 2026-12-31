#version 330
#extension GL_ARB_separate_shader_objects : require

// Vanilla's core/block, with the displacement of the springs.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV2;

uniform sampler2D Sampler2;

// The springs of FoliageField, relative to the camera: their number on the first line, then a line each.
uniform sampler2D Springs;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;

const float LIMIT = 0.5;

// The formula of FoliageField.displacement.
vec3 displacement(vec3 pos) {
    vec3 sum = vec3(0.0);
    int count = int(texelFetch(Springs, ivec2(0, 0), 0).x);
    for (int i = 1; i <= count; i++) {
        vec4 atHeight = texelFetch(Springs, ivec2(0, i), 0);
        vec4 leanOpen = texelFetch(Springs, ivec2(1, i), 0);
        float radius = texelFetch(Springs, ivec2(2, i), 0).x;
        vec3 push = pos - atHeight.xyz;
        push.y -= clamp(push.y, 0.0, atHeight.w);
        float squared = dot(push, push);
        float reach = radius * radius;
        if (squared < reach) {
            float weight = 1.0 - squared / reach;
            sum += weight * weight * (push * leanOpen.w / (sqrt(squared) + 0.15) + leanOpen.xyz);
        }
    }
    return sum * LIMIT / (LIMIT + length(sum));
}

void main() {
    vec3 pos = Position + ModelOffset;
    // A block that must coincide with the one of the mesh comes with a transparent colour.
    if (Color.a > 0.5) {
        pos += displacement(pos);
    }
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    vertexColor = vec4(Color.rgb, 1.0) * sample_lightmap(Sampler2, UV2);
    texCoord0 = UV0;
}
