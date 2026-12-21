shader_type spatial;

uniform float S = 220.0;
uniform float HW = 6.5;
uniform float night : hint_range(0.0, 1.0) = 0.0;

varying vec3 wpos;
varying vec3 wnorm;

float wig_x(float z) { return 22.0 * sin(z * 0.0061 + 1.3) + 9.0 * sin(z * 0.0163); }
float wig_z(float x) { return 22.0 * sin(x * 0.0057 + 0.4) + 9.0 * sin(x * 0.017 + 2.0); }

float hash21(vec2 p) {
	p = fract(p * vec2(123.34, 456.21));
	p += dot(p, p + 45.32);
	return fract(p.x * p.y);
}

float vnoise(vec2 p) {
	vec2 i = floor(p);
	vec2 f = fract(p);
	f = f * f * (3.0 - 2.0 * f);
	float a = hash21(i);
	float b = hash21(i + vec2(1.0, 0.0));
	float c = hash21(i + vec2(0.0, 1.0));
	float d = hash21(i + vec2(1.0, 1.0));
	return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

void vertex() {
	wpos = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	wnorm = normalize(mat3(MODEL_MATRIX) * NORMAL);
}

void fragment() {
	float hs = S * 0.5;
	float dx = abs(mod(wpos.x - wig_x(wpos.z) + hs, S) - hs);
	float dz = abs(mod(wpos.z - wig_z(wpos.x) + hs, S) - hs);
	float d = min(dx, dz);
	float along = (dx < dz) ? wpos.z : wpos.x;

	float n1 = vnoise(wpos.xz * 0.35);
	float n2 = vnoise(wpos.xz * 0.06);
	float n3 = hash21(floor(wpos.xz * 6.0));
	float slope = 1.0 - wnorm.y;

	vec3 grass_a = vec3(0.10, 0.27, 0.07);
	vec3 grass_b = vec3(0.19, 0.34, 0.10);
	vec3 col = mix(grass_a, grass_b, n2) * (0.85 + 0.3 * n1);
	vec3 dirt = vec3(0.30, 0.22, 0.14) * (0.8 + 0.4 * n1);
	vec3 rock = vec3(0.32, 0.30, 0.28) * (0.75 + 0.3 * n3 + 0.25 * n2);
	col = mix(col, rock, smoothstep(0.22, 0.42, slope));
	float snow = smoothstep(52.0, 74.0, wpos.y) * (1.0 - smoothstep(0.35, 0.6, slope));
	col = mix(col, vec3(0.9, 0.92, 0.96), snow);

	float shoulder = smoothstep(HW + 5.5, HW + 0.5, d);
	col = mix(col, dirt, shoulder * (0.5 + 0.5 * n1));

	float road = 1.0 - smoothstep(HW - 0.15, HW + 0.15, d);
	vec3 asph = vec3(0.075) + vec3(0.03 * n1 + 0.02 * n3);

	bool junction = (dx < HW + 1.5) && (dz < HW + 1.5);
	float line = 0.0;
	if (!junction) {
		float dash = step(0.5, fract(along / 9.0));
		line += dash * (1.0 - smoothstep(0.12, 0.2, d));
		line += 1.0 - smoothstep(0.08, 0.16, abs(d - (HW - 0.7)));
	}
	line = clamp(line, 0.0, 1.0);
	vec3 paint = vec3(0.85, 0.82, 0.7);
	asph = mix(asph, paint, line);
	col = mix(col, asph, road);

	ALBEDO = col;
	ROUGHNESS = mix(0.92, 0.55 - 0.2 * night, road);
	SPECULAR = mix(0.2, 0.6, road);
	EMISSION = paint * line * road * 0.05 * night;
}
