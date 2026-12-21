shader_type spatial;

uniform float night : hint_range(0.0, 1.0) = 0.0;

varying vec3 wpos;
varying vec3 wn;
varying vec4 icol;

float hash21(vec2 p) {
	p = fract(p * vec2(123.34, 456.21));
	p += dot(p, p + 45.32);
	return fract(p.x * p.y);
}

void vertex() {
	wpos = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	wn = normalize(MODEL_NORMAL_MATRIX * NORMAL);
	icol = COLOR;
}

void fragment() {
	vec3 base = icol.rgb;
	float roof = step(0.7, wn.y);
	float use_x = step(0.5, abs(wn.x));
	float u = mix(wpos.x, wpos.z, use_x);
	vec2 cell = vec2(floor(u / 3.4), floor(wpos.y / 3.6));
	vec2 f = vec2(fract(u / 3.4), fract(wpos.y / 3.6));
	float win = step(0.18, f.x) * step(f.x, 0.82) * step(0.22, f.y) * step(f.y, 0.78);
	win *= (1.0 - roof);
	float seed = hash21(cell + vec2(icol.r * 91.0, icol.g * 57.0 + use_x * 13.0));
	float lit = step(0.45, seed);
	vec3 glass = vec3(0.05, 0.09, 0.13);
	ALBEDO = mix(base, glass, win);
	ROUGHNESS = mix(0.85, 0.12, win);
	METALLIC = win * 0.6;
	vec3 warm = mix(vec3(1.0, 0.78, 0.45), vec3(0.6, 0.8, 1.0), step(0.85, seed));
	EMISSION = warm * win * lit * night * 1.8;
}
