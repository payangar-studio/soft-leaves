#version 330 compatibility

uniform sampler2D gtexture;
uniform sampler2D shadowtex0;

in vec2 uv;
in vec2 light;
in vec4 color;
in vec3 normal;
in vec3 inShadow;
flat in float named;
flat in float astray;

const int shadowMapResolution = 2048;
const float shadowDistance = 32.0;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;

void main() {
    vec4 texel = texture(gtexture, uv);
    if (texel.a < 0.5) {
        discard;
    }
    float lit = texture(shadowtex0, inShadow.xy).r < inShadow.z - 0.002 ? 0.35 : 1.0;
    vec3 shaded = texel.rgb * color.rgb * color.a * lit * light.y * (0.7 + 0.3 * dot(normal, normalize(vec3(0.3, 0.9, 0.2))));
    // The block the pack has a name for turns redder, one whose middle is not where it says turns bluer.
    outColor = vec4(shaded + vec3(0.15 * named, 0.0, astray > 0.1 ? 0.3 : 0.0), 1.0);
}
