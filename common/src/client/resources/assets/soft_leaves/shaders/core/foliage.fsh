#version 330

// Vanilla's core/block, with the texture sampled as core/terrain does: the leaves must look as in the mesh.
// Around the eyes and before the body, whole pixels of the texture vanish, in an order that looks random.

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
in vec3 fromEyes;
flat in vec2 fading;
flat in vec4 sight;
flat in float fromWithin;

out vec4 fragColor;

// As in core/terrain, which does not share them.
vec4 sampleNearest(sampler2D source, vec2 uv, vec2 pixelSize, vec2 du, vec2 dv, vec2 texelScreenSize) {
    // Convert our UV back up to texel coordinates and find out how far over we are from the center of each pixel
    vec2 uvTexelCoords = uv / pixelSize;
    vec2 texelCenter = round(uvTexelCoords) - 0.5f;
    vec2 texelOffset = uvTexelCoords - texelCenter;

    // Move our offset closer to the texel center based on texel size on screen
    texelOffset = (texelOffset - 0.5f) * pixelSize / texelScreenSize + 0.5f;
    texelOffset = clamp(texelOffset, 0.0f, 1.0f);

    uv = (texelCenter + texelOffset) * pixelSize;
    return textureGrad(source, uv, du, dv);
}

vec4 sampleNearest(sampler2D source, vec2 uv, vec2 pixelSize) {
    vec2 du = dFdx(uv);
    vec2 dv = dFdy(uv);
    vec2 texelScreenSize = sqrt(du * du + dv * dv);
    return sampleNearest(source, uv, pixelSize, du, dv, texelScreenSize);
}

// Rotated Grid Super-Sampling
vec4 sampleRGSS(sampler2D source, vec2 uv, vec2 pixelSize) {
    vec2 du = dFdx(uv);
    vec2 dv = dFdy(uv);

    vec2 texelScreenSize = sqrt(du * du + dv * dv);
    float maxTexelSize = max(texelScreenSize.x, texelScreenSize.y);

    float minPixelSize = min(pixelSize.x, pixelSize.y);

    float transitionStart = minPixelSize * 1.0;
    float transitionEnd = minPixelSize * 2.0;
    float blendFactor = smoothstep(transitionStart, transitionEnd, maxTexelSize);

    float duLength = length(du);
    float dvLength = length(dv);
    float minDerivative = min(duLength, dvLength);
    float maxDerivative = max(duLength, dvLength);

    float effectiveDerivative = sqrt(minDerivative * maxDerivative);

    float mipLevelExact = max(0.0, log2(effectiveDerivative / minPixelSize));

    float mipLevelLow = floor(mipLevelExact);
    float mipLevelHigh = mipLevelLow + 1.0;
    float mipBlend = fract(mipLevelExact);

    const vec2 offsets[4] = vec2[](
    vec2(0.125, 0.375),
    vec2(-0.125, -0.375),
    vec2(0.375, -0.125),
    vec2(-0.375, 0.125)
    );

    vec4 rgssColorLow = vec4(0.0);
    vec4 rgssColorHigh = vec4(0.0);
    for (int i = 0; i < 4; ++i) {
        vec2 sampleUV = uv + offsets[i] * pixelSize;
        rgssColorLow += textureLod(source, sampleUV, mipLevelLow);
        rgssColorHigh += textureLod(source, sampleUV, mipLevelHigh);
    }
    rgssColorLow *= 0.25;
    rgssColorHigh *= 0.25;

    vec4 rgssColor = mix(rgssColorLow, rgssColorHigh, mipBlend);

    vec4 nearestColor = sampleNearest(source, uv, pixelSize, du, dv, texelScreenSize);

    return mix(nearestColor, rgssColor, blendFactor);
}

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
