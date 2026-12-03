#version 120
uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;
uniform mat4 InverseWorldViewProjection;
uniform vec3 CameraRelativeWorldPosition;
uniform vec3 StartHalfSize;
uniform vec3 StopHalfSize;
uniform int ShowStop;
varying vec2 texCoord;

vec3 unproject(float depth) {
    vec4 p = InverseWorldViewProjection * vec4(texCoord * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}
float grid(vec3 p, vec3 halfSize) {
    vec3 face = abs(p) / halfSize;
    vec2 uv, size;
    if (face.x >= face.y && face.x >= face.z) { uv = p.yz; size = halfSize.yz; }
    else if (face.y >= face.z) { uv = p.xz; size = halfSize.xz; }
    else { uv = p.xy; size = halfSize.xy; }
    float spacing = max(1.0, exp2(floor(log2(max(max(halfSize.x, halfSize.y), halfSize.z) / 16.0))));
    vec2 width = max(fwidth(uv), vec2(0.015));
    vec2 line = 1.0 - smoothstep(width * 0.55, width * 1.5, abs(fract(uv / spacing + 0.5) - 0.5) * spacing);
    vec2 edge = 1.0 - smoothstep(width * 0.7, width * 2.0, max(size - abs(uv), vec2(0.0)));
    return max(max(line.x, line.y) * 0.55, max(edge.x, edge.y));
}
vec3 shell(vec3 color, vec3 rd, float sceneDistance, vec3 halfSize, vec3 tint) {
    vec3 direction = rd;
    if (abs(direction.x) < 0.000001) direction.x = 0.000001;
    if (abs(direction.y) < 0.000001) direction.y = 0.000001;
    if (abs(direction.z) < 0.000001) direction.z = 0.000001;
    vec3 a = (CameraRelativeWorldPosition - halfSize) / direction;
    vec3 b = (CameraRelativeWorldPosition + halfSize) / direction;
    vec3 near = min(a, b), far = max(a, b);
    float entry = max(max(near.x, near.y), near.z);
    float exit = min(min(far.x, far.y), far.z);
    if (exit <= max(entry, 0.0)) return color;
    if (exit > 0.0 && exit < sceneDistance)
        color = mix(color, tint, grid(rd * exit - CameraRelativeWorldPosition, halfSize) * 0.38);
    if (entry > 0.0 && entry < sceneDistance)
        color = mix(color, tint, grid(rd * entry - CameraRelativeWorldPosition, halfSize) * 0.72);
    return color;
}
void main() {
    vec4 scene = texture2D(DiffuseSampler, texCoord);
    vec3 rd = normalize(unproject(1.0));
    float distance = length(unproject(texture2D(DepthSampler, texCoord).r));
    vec3 color = scene.rgb;
    if (ShowStop != 0) color = shell(color, rd, distance, max(StopHalfSize, vec3(0.001)), vec3(1.0, 0.65, 0.15));
    color = shell(color, rd, distance, max(StartHalfSize, vec3(0.001)), vec3(0.15, 0.9, 1.0));
    gl_FragColor = vec4(color, scene.a);
}
