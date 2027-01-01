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
// 0: the number of springs, how much the leaves around the eyes light up, how much of the heap shows,
//    and 1 in third person
// 1: the place of the eyes in the world, modulo 64 blocks
// 2: the middle of the body to keep in sight in third person
// 3: the distances from the eyes where the faces of the blocks are gone, and whole
uniform sampler2D Springs;

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out vec3 fromEyes;
// The distances from the eyes the leaves appear between, then those they vanish between, 0 for none.
flat out vec4 fading;
// The body to keep in sight, and how far this foliage opens before it.
flat out vec4 sight;
flat out float shown;

// What the alpha of a vertex stands for: see LeavesQuads.
const int STILL = 0;
const int HEAP = 1;
const int CLOSED = 150;
const float OPENINGS = 100.0;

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

// The faces around the eyes, crumpled: each corner has its own offset, shared by the faces it joins.
vec3 crumple(vec3 pos, float heap) {
    vec3 eyes = fetchSprings(1, 0).xyz;
    vec3 corner = mod(round((pos + eyes) * 2.0), 128.0);
    vec3 offset = fract(sin(vec3(
            dot(corner, vec3(12.9898, 78.233, 37.719)),
            dot(corner, vec3(39.346, 11.135, 83.155)),
            dot(corner, vec3(73.156, 52.235, 9.151)))) * 43758.5453) - 0.5;
    return offset * 0.45 * heap * (1.0 - smoothstep(1.2, 2.4, length(pos)));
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
    fading = vec4(0.0);
    sight = vec4(0.0);
    shown = 1.0;
    // A still block must coincide with the one of the mesh.
    if (kind != STILL) {
        vec4 view = fetchSprings(0, 0);
        if (kind == HEAP) {
            fading = vec4(0.5, 1.1, 1.6, 2.4);
            shown = view.z;
        } else {
            float opening = float(kind - CLOSED) / OPENINGS;
            // In third person, only the foliage that opens clears the camera.
            fading.xy = fetchSprings(3, 0).xy * (view.w > 0.0 ? opening : 1.0);
            sight = vec4(fetchSprings(2, 0).xyz, opening);
            pos += crumple(pos, view.z);
        }
        pos += displacement(pos);
        float brightest = max(max(max(color.r, color.g), color.b), 0.001);
        color.rgb *= mix(1.0, lightened(brightest) / brightest, view.y * (1.0 - smoothstep(0.8, 2.4, length(pos))));
    }
    fromEyes = pos;
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    vertexColor = color * sample_lightmap(Sampler2, UV2);
    texCoord0 = UV0;
}
