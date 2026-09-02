#version 150
uniform vec3 CloudColor;
uniform vec3 SkyColor;
uniform vec2 CloudFade;
uniform vec4 FogColor;
uniform vec4 LodRanges;
uniform float DepthRange;
uniform float MeshBlend;
uniform int MeshRole;
in vec4 vertexColor;
in vec3 cloudPosition;
in float eyeDepth;
flat in int cloudLod;
flat in float referenceHeight;
out vec4 fragColor;

// Fixed 8x8 screen-door pattern. No frame index/random jitter, complementary for both LODs.
float threshold(ivec2 pixel) {
    int x = pixel.x & 7, y = pixel.y & 7;
    int value = 0;
    for (int bit = 0; bit < 3; bit++) {
        int xb = (x >> bit) & 1, yb = (y >> bit) & 1;
        value = value * 4 + ((xb ^ yb) * 2 + yb);
    }
    return (float(value) + 0.5) / 64.0;
}
void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float meshThreshold = threshold(pixel.yx + ivec2(3, 5));
    if ((MeshRole == 1 && meshThreshold >= MeshBlend) || (MeshRole == 0 && meshThreshold < MeshBlend)) discard;
    float distanceToCamera = length(cloudPosition.xz);
    float lodDistance = distanceToCamera;
    // Both geometries select LOD at the same reference-plane intersection, even if their tops differ.
    if (abs(referenceHeight) > 96.0 && cloudPosition.y * referenceHeight > 0.0) {
        // Bound the correction so steep views cannot select a LOD outside its padded geometry.
        lodDistance *= clamp(abs(referenceHeight / cloudPosition.y), 0.95, 1.05);
    }
    float nearBlend = smoothstep(LodRanges.x, LodRanges.y, lodDistance);
    float farBlend = smoothstep(LodRanges.z, LodRanges.w, lodDistance);
    float dither = threshold(pixel);
    int selected = lodDistance < LodRanges.z ? (dither < nearBlend ? 1 : 0) : (dither < farBlend ? 2 : 1);
    if (cloudLod != selected) discard;
    float fade = smoothstep(CloudFade.x, CloudFade.y, distanceToCamera);
    float alpha = vertexColor.a * (1.0 - fade);
    if (alpha < 0.004) discard;
    float horizon = 1.0 - smoothstep(0.04, 0.35, abs(cloudPosition.y) / max(length(cloudPosition), 1.0));
    vec3 atmosphere = mix(SkyColor, FogColor.rgb, horizon);
    float haze = 1.0 - exp(-distanceToCamera * distanceToCamera / (1700.0 * 1700.0));
    fragColor = vec4(mix(vertexColor.rgb * CloudColor, atmosphere, haze), alpha);
    // Linear depth retains sub-block precision even kilometres away and at minimum terrain distance.
    gl_FragDepth = clamp(eyeDepth / DepthRange, 0.0, 1.0);
}
