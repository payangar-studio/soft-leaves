#ifndef SOFT_LEAVES_FOLIAGE_FRAGMENT_GLSL
#define SOFT_LEAVES_FOLIAGE_FRAGMENT_GLSL

// What is left of the leaves around the eyes and before the body.

layout(location = 4) in vec3 fromEyes;
layout(location = 5) flat in vec2 fading;
layout(location = 6) flat in vec4 sight;
layout(location = 7) flat in float fromWithin;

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

// Whole pixels of the texture vanish, in an order that looks random.
bool isGone(vec2 pixel) {
    float order = fract(sin(dot(pixel, vec2(12.9898, 78.233))) * 43758.5453);
    return order >= leftAroundEyes() * leftBeforeBody() * leftFromWithin();
}

#endif
