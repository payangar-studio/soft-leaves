#version 330

// Vanilla's core/block, with the displacement of the springs, and what leaves look like from inside.

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:sample_lightmap.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;

// Relative to the camera. The first line holds, then each spring of FoliageField has a line:
// 0: the number of springs, how much the leaves around the eyes light up, and 1 in third person
// 1: the middle of the body to keep in sight in third person
// 2: the distances from the eyes where the faces of the blocks are gone, and whole
uniform sampler2D Springs;

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out vec3 fromEyes;
// The distances from the eyes the leaves appear between, 0 for none.
flat out vec2 fading;
// The body to keep in sight, and how far this foliage opens before it.
flat out vec4 sight;
// How much shows of an outer face seen from within, below 0 for the other faces.
flat out float fromWithin;

// What the alpha of a vertex stands for: see LeavesQuads.
const int STILL = 0;
const int CLOSED = 1;
const float OPENINGS = 100.0;
const int FROM_WITHIN = 102;

const float LIMIT = 0.5;

const float GLOW = 2.0;
const float LIGHTENED = 0.6;

// A float, put back together from the four bytes of a texel.
float fetchFloat(int column, int line) {
    ivec4 bytes = ivec4(round(texelFetch(Springs, ivec2(column, line), 0) * 255.0));
    return intBitsToFloat(bytes.x | bytes.y << 8 | bytes.z << 16 | bytes.w << 24);
}

// Four floats of a line.
vec4 fetchSprings(int column, int line) {
    int first = column * 4;
    return vec4(
            fetchFloat(first, line),
            fetchFloat(first + 1, line),
            fetchFloat(first + 2, line),
            fetchFloat(first + 3, line));
}

// The formula of FoliageField.displacement.
vec3 displacement(vec3 pos) {
    vec3 sum = vec3(0.0);
    int count = int(fetchSprings(0, 0).x);
    for (int i = 1; i <= count; i++) {
        vec4 atHeight = fetchSprings(0, i);
        vec4 leanOpen = fetchSprings(1, i);
        float radius = fetchSprings(2, i).x;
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

// Lights the dark leaves up, never above LIGHTENED, nor the bright ones: from outside, they must not change.
// Keeps the shading: the darkest leaves stay the darkest.
float lightened(float brightness) {
    float more = brightness * (1.0 + GLOW * (1.0 - brightness));
    return max(brightness, more / sqrt(1.0 + more * more / (LIGHTENED * LIGHTENED)));
}

void main() {
    vec3 pos = Position + ModelOffset;
    int kind = int(Color.a * 255.0 + 0.5);
    vec4 color = vec4(Color.rgb, 1.0);
    fading = vec2(0.0);
    sight = vec4(0.0);
    fromWithin = -1.0;
    // A still block must coincide with the one of the mesh.
    if (kind != STILL) {
        vec4 view = fetchSprings(0, 0);
        // Nothing changes but the foliage that opens, around the eyes or before the body.
        float opening = float(kind - CLOSED) / OPENINGS;
        fading = fetchSprings(2, 0).xy;
        if (kind >= FROM_WITHIN) {
            opening = float(kind - FROM_WITHIN) / OPENINGS;
            fromWithin = opening;
        } else {
            fading *= opening;
            sight = vec4(fetchSprings(1, 0).xyz, opening * view.z);
        }
        pos += displacement(pos);
        float brightest = max(max(max(color.r, color.g), color.b), 0.001);
        color.rgb *= mix(1.0, lightened(brightest) / brightest, view.y * opening * (1.0 - smoothstep(0.5, 2.0, length(pos))));
    }
    fromEyes = pos;
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    // The light is the low byte of each: another mod may keep something in the high one.
    vertexColor = color * sample_lightmap(Sampler2, UV2 & 255);
    texCoord0 = UV0;
}
