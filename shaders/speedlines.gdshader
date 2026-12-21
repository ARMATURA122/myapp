shader_type canvas_item;

uniform float intensity : hint_range(0.0, 1.0) = 0.0;
uniform float time_s = 0.0;

float hash(vec2 p) {
	return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

void fragment() {
	vec2 uv = UV - vec2(0.5);
	float a = atan(uv.y, uv.x);
	float r = length(uv);
	float n = hash(vec2(floor(a * 42.0), floor(time_s * 18.0)));
	float streak = smoothstep(0.78, 1.0, n) * smoothstep(0.28, 0.8, r);
	float vig = smoothstep(0.35, 0.85, r) * 0.55;
	COLOR = vec4(0.85, 0.95, 1.0, (streak * 0.45 + vig) * intensity);
}
