#version 330
#extension GL_ARB_separate_shader_objects : require

// Vanilla's core/block, for leaves that move.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>
#include <soft_leaves:foliage_vertex.glsl>

uniform sampler2D Sampler2;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;

void main() {
    vec4 color;
    vec3 pos = moved(Position + ModelOffset, color);
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    // The light is the low byte of each: another mod may keep something in the high one.
    vertexColor = color * sample_lightmap(Sampler2, UV2 & 255);
    texCoord0 = UV0;
}
