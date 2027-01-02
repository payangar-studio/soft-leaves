#version 330
#extension GL_ARB_separate_shader_objects : require

// core/foliage for ImmersiveVFX: the light is left to the fragments, with what its functions need.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>
#include <soft_leaves:foliage_vertex.glsl>
#include <immersivevfx:vfx_shadow_sky.glsl>
#include <immersivevfx:vfx_held_light.glsl>

uniform sampler2D Sampler2;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;
layout(location = 8) out vec3 atRest;
// Where the vertex is in the whole face, from 0 to 1: see ImmersiveVfxFaces.
layout(location = 9) out vec2 inFace;
// Of the blocks and of the sky, from 0 to 1, then the colours they give in the sun and in the shade.
layout(location = 10) out vec2 light;
layout(location = 11) out vec4 inSun;
layout(location = 12) out vec4 inShade;

void main() {
    atRest = Position + ModelOffset;
    vec3 pos = moved(atRest, vertexColor);
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    texCoord0 = UV0;
    inFace = vec2(UV2 >> 8 & 255) / 254.0;
    ivec2 levels = vfx_held_uv(UV2 & 255, pos);
    light = clamp(vec2(levels) / 240.0, 0.0, 1.0);
    inSun = sample_lightmap(Sampler2, levels);
    inShade = sample_lightmap(Sampler2, vfx_shadow_sky(levels));
}
