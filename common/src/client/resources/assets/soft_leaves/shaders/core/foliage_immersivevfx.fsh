#version 330
#extension GL_ARB_separate_shader_objects : require

// core/foliage for ImmersiveVFX: a leaf has the shadows, the lights and the sway of those of the terrain.
// Its light depends on where it is at rest: it does not change as the leaf bends. Its shadow falls where it is.

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:texture_sampling.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <soft_leaves:foliage_fragment.glsl>
#include <immersivevfx:vfx_shadow.glsl>
#ifdef VFX_LIGHT
#include <immersivevfx:vfx_colored_light.glsl>
#endif
#ifdef VFX_SWAY
#define VFX_GRASS_FRAGMENT
#include <immersivevfx:vfx_grass.glsl>
#endif

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 8) in vec3 atRest;
layout(location = 9) in vec2 inFace;
layout(location = 10) in vec2 light;
layout(location = 11) in vec4 inSun;
layout(location = 12) in vec4 inShade;

layout(location = 0) out vec4 fragColor;

// How ImmersiveVFX numbers the materials and what sways: a known block that is foliage, and leaves.
const uint FOLIAGE = 64u | 8u;
const uint LEAVES = 3u;

// Whether light goes through: not when the graphics options fill the holes of the leaves.
#ifdef ALPHA_CUTOUT
const bool THROUGH = true;
#else
const bool THROUGH = false;
#endif

// What the texture holds here, and where it holds it.
vec4 leaf(out vec2 uv) {
    vec2 texel = 1.0 / vec2(textureSize(Sampler0, 0));
    uv = texCoord0;
    #ifdef VFX_SWAY
    // The texture slides across the whole face, by the block it is in: in step with the leaves around.
    float sway = vfx_sway_kind(FOLIAGE, LEAVES);
    if (sway > 0.0) {
        vfx_sway_uv(texCoord0, int(sway), inFace, light.y, atRest, texel, uv);
        vec2 across = dFdx(texCoord0);
        vec2 down = dFdy(texCoord0);
        return sampleNearest(Sampler0, uv, texel, across, down, sqrt(across * across + down * down));
    }
    #endif
    return UseRgss == 1 ? sampleRGSS(Sampler0, uv, texel) : sampleNearest(Sampler0, uv, texel);
}

void main() {
    vec2 atlas = vec2(textureSize(Sampler0, 0));
    vfx_set_material(FOLIAGE);
    // First all that compares a pixel with the next ones, which may be discarded.
    vec2 uv;
    vec4 painted = leaf(uv);
    vec3 normal = vfx_face_normal(atRest);
    #ifdef VFX_LIGHT
    vec3 side = vfx_light_normal(atRest);
    #endif
    #ifdef VFX_SHADOWS
    float shade = vfx_shadow_amount(fromEyes, vfx_texel_snap(fromEyes, texCoord0, atlas), normal, THROUGH);
    #endif
    if (isGone(floor(uv * atlas))) {
        discard;
    }
    vec4 color = painted * vertexColor * ColorModulator;
    #ifdef ALPHA_CUTOUT
    if (color.a < ALPHA_CUTOUT) {
        discard;
    }
    #endif
    #ifdef VFX_SHADOWS
    vec3 unshaded = vertexColor.rgb * vfx_mesh_unshade(normal);
    vfx_block_glint(Sampler0, texCoord0, painted.rgb, unshaded, fromEyes, normal, shade, light.y);
    if (ShadowSun.w > 0.5) {
        // Its enhanced shadows light the world themselves, without the lightmap.
        vfx_water_shadow(fromEyes, THROUGH);
        color.rgb = vfx_enhanced_color(color.rgb, light, normal, shade, false);
    } else {
        color *= vfx_shadow_light(inSun, inShade, shade, 0.0, normal.y);
        color.rgb *= vfx_vanilla_unshade(normal, shade);
        color.rgb = vfx_glint_display(vfx_water_plain_grade(color.rgb, fromEyes, false));
    }
    #else
    color *= inSun;
    #endif
    #ifdef VFX_LIGHT
    color.rgb = vfx_colored_light(color.rgb, atRest, side);
    #endif
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
    #ifdef VFX_MARK
    // Its bloom and its outlines read there what a pixel belongs to.
    fragColor.a = vfx_emissive_alpha(texCoord0, painted.rgb);
    #endif
}
