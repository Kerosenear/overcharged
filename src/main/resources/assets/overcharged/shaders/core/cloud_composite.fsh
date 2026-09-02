#version 150
uniform sampler2D CloudSampler;
uniform sampler2D CloudDepthSampler;
uniform float DepthRange;
uniform vec2 SceneProjection;
in vec2 texCoord;
out vec4 fragColor;
void main() {
    vec4 cloud = texture(CloudSampler, texCoord);
    if (cloud.a < 0.004) discard;
    float eyeDepth = max(texture(CloudDepthSampler, texCoord).r * DepthRange, 0.05);
    float sceneDepth = 0.5 * (-SceneProjection.x + SceneProjection.y / eyeDepth) + 0.5;
    // Cloud/cloud visibility is already resolved. Anything past terrain's far plane remains behind terrain.
    gl_FragDepth = clamp(sceneDepth, 0.0, 0.99999994);
    fragColor = cloud;
}
