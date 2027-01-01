#version 330 compatibility

// Shows all that a leaf out of the mesh could lose: its block and its middle, its normal, its occlusion, its shadow.

in vec4 mc_Entity;
in vec4 at_midBlock;

uniform mat4 gbufferModelViewInverse;
uniform mat4 shadowModelView;
uniform mat4 shadowProjection;
uniform vec3 cameraPosition;

out vec2 uv;
out vec2 light;
out vec4 color;
out vec3 normal;
out vec3 inShadow;
flat out float named;
flat out float astray;

void main() {
    vec4 view = gl_ModelViewMatrix * gl_Vertex;
    gl_Position = gl_ProjectionMatrix * view;
    normal = mat3(gbufferModelViewInverse) * normalize(gl_NormalMatrix * gl_Normal);
    vec3 world = (gbufferModelViewInverse * view).xyz + normal * 0.1;
    inShadow = (shadowProjection * (shadowModelView * vec4(world, 1.0))).xyz * 0.5 + 0.5;
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    light = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    color = gl_Color;
    named = abs(mc_Entity.x - 7.0) < 0.5 ? 1.0 : 0.0;
    vec4 middle = gl_ModelViewMatrix * vec4(gl_Vertex.xyz + at_midBlock.xyz / 64.0, 1.0);
    astray = distance(fract((gbufferModelViewInverse * middle).xyz + cameraPosition), vec3(0.5));
    // Or it is the middle of another block.
    astray = max(astray, length(at_midBlock.xyz / 64.0) - 1.0);
    // Leaves give no light.
    astray = max(astray, abs(at_midBlock.w));
}
