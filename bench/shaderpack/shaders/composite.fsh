#version 120
const int shadowMapResolution = 2048;
const float shadowDistance = 48.0;
uniform sampler2D colortex0;
uniform sampler2D depthtex0;
uniform sampler2D shadowtex0;
uniform mat4 gbufferProjectionInverse;
uniform mat4 gbufferModelViewInverse;
uniform mat4 shadowModelView;
uniform mat4 shadowProjection;
varying vec2 uv;
void main() {
    vec3 color = texture2D(colortex0, uv).rgb;
    float depth = texture2D(depthtex0, uv).r;
    if (depth < 1.0) {
        vec4 view = gbufferProjectionInverse * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
        vec4 place = shadowProjection * (shadowModelView * (gbufferModelViewInverse * vec4(view.xyz / view.w, 1.0)));
        vec3 at = place.xyz / place.w * 0.5 + 0.5;
        if (at.x > 0.0 && at.x < 1.0 && at.y > 0.0 && at.y < 1.0 && texture2D(shadowtex0, at.xy).r < at.z - 0.002) {
            color *= 0.3;
        }
    }
    /* DRAWBUFFERS:0 */
    gl_FragData[0] = vec4(color, 1.0);
}
