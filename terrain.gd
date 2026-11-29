extends RefCounted

const Tex = preload("res://tex.gd")

const TERRAIN_SHADER := """shader_type spatial;
uniform sampler2D grass_a : source_color, repeat_enable, filter_linear_mipmap;
uniform sampler2D grass_n : hint_normal, repeat_enable, filter_linear_mipmap;
uniform sampler2D rock_a : source_color, repeat_enable, filter_linear_mipmap;
uniform sampler2D rock_n : hint_normal, repeat_enable, filter_linear_mipmap;
uniform sampler2D dirt_a : source_color, repeat_enable, filter_linear_mipmap;
varying vec3 wpos;
varying vec3 wnrm;
varying vec2 mask;
void vertex() {
	wpos = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	wnrm = normalize((MODEL_MATRIX * vec4(NORMAL, 0.0)).xyz);
	mask = COLOR.rg;
}
void fragment() {
	vec2 uv1 = wpos.xz * 0.17;
	vec2 uv2 = wpos.xz * 0.023;
	vec3 g = texture(grass_a, uv1).rgb * texture(grass_a, uv2).rgb * 2.4;
	vec3 d = texture(dirt_a, uv1 * 0.8).rgb;
	vec3 bl = pow(abs(wnrm), vec3(4.0));
	bl /= (bl.x + bl.y + bl.z);
	vec3 r = texture(rock_a, wpos.zy * 0.12).rgb * bl.x + texture(rock_a, wpos.xz * 0.12).rgb * bl.y + texture(rock_a, wpos.xy * 0.12).rgb * bl.z;
	vec3 base = mix(g, d, mask.y);
	ALBEDO = mix(base, r, mask.x);
	vec3 gn = texture(grass_n, uv1).rgb * 2.0 - 1.0;
	vec3 rn = texture(rock_n, wpos.xz * 0.12).rgb * 2.0 - 1.0;
	vec3 nm = mix(gn, rn, mask.x);
	vec3 pert = normalize(wnrm + vec3(nm.x, 0.0, nm.y) * 0.8);
	NORMAL = normalize((VIEW_MATRIX * vec4(pert, 0.0)).xyz);
	ROUGHNESS = 0.92;
}
"""

const WATER_SHADER := """shader_type spatial;
uniform sampler2D wave : hint_normal, repeat_enable, filter_linear_mipmap;
void fragment() {
	vec2 uv = UV * 70.0;
	vec3 n1 = texture(wave, uv + vec2(TIME * 0.02, 0.0)).rgb;
	vec3 n2 = texture(wave, uv * 1.7 - vec2(0.0, TIME * 0.03)).rgb;
	NORMAL_MAP = mix(n1, n2, 0.5);
	ALBEDO = vec3(0.04, 0.16, 0.2);
	ALPHA = 0.82;
	ROUGHNESS = 0.05;
	METALLIC = 0.2;
	SPECULAR = 0.9;
}
"""

static func build(parent: Node3D) -> void:
	var step := 2.0
	var n := int(G.MAP * 2.0 / step) + 1
	var heights := PackedFloat32Array()
	heights.resize(n * n)
	for iz in n:
		for ix in n:
			heights[iz * n + ix] = G.height(-G.MAP + ix * step, -G.MAP + iz * step)
		if iz % 10 == 0:
			await parent.get_tree().process_frame
	var verts := PackedVector3Array()
	var norms := PackedVector3Array()
	var uvs := PackedVector2Array()
	var cols := PackedColorArray()
	for iz in n:
		for ix in n:
			var x := -G.MAP + ix * step
			var z := -G.MAP + iz * step
			var h: float = heights[iz * n + ix]
			verts.append(Vector3(x, h, z))
			var hl: float = heights[iz * n + maxi(ix - 1, 0)]
			var hr: float = heights[iz * n + mini(ix + 1, n - 1)]
			var hd: float = heights[maxi(iz - 1, 0) * n + ix]
			var hu: float = heights[mini(iz + 1, n - 1) * n + ix]
			var nrm := Vector3(hl - hr, 2.0 * step, hd - hu).normalized()
			norms.append(nrm)
			uvs.append(Vector2(x, z) * 0.1)
			var slope := 1.0 - nrm.y
			var rock := clampf((slope - 0.16) * 6.0, 0.0, 1.0)
			var dirt := clampf((1.4 - h) * 0.7, 0.0, 1.0)
			cols.append(Color(rock, dirt, 0, 1))
	var idx := PackedInt32Array()
	for iz in n - 1:
		for ix in n - 1:
			var a := iz * n + ix
			var b := a + 1
			var c := a + n
			var d := c + 1
			idx.append(a)
			idx.append(b)
			idx.append(c)
			idx.append(b)
			idx.append(d)
			idx.append(c)
	var arrays := []
	arrays.resize(Mesh.ARRAY_MAX)
	arrays[Mesh.ARRAY_VERTEX] = verts
	arrays[Mesh.ARRAY_NORMAL] = norms
	arrays[Mesh.ARRAY_TEX_UV] = uvs
	arrays[Mesh.ARRAY_COLOR] = cols
	arrays[Mesh.ARRAY_INDEX] = idx
	var mesh := ArrayMesh.new()
	mesh.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arrays)
	var sh := Shader.new()
	sh.code = TERRAIN_SHADER
	var mat := ShaderMaterial.new()
	mat.shader = sh
	mat.set_shader_parameter("grass_a", Tex.noise(Color(0.1, 0.2, 0.05), Color(0.32, 0.45, 0.14), 0.02))
	mat.set_shader_parameter("grass_n", Tex.normal_noise(0.05, 5.0))
	mat.set_shader_parameter("rock_a", Tex.noise(Color(0.22, 0.22, 0.23), Color(0.52, 0.5, 0.47), 0.03))
	mat.set_shader_parameter("rock_n", Tex.normal_noise(0.04, 8.0))
	mat.set_shader_parameter("dirt_a", Tex.noise(Color(0.2, 0.14, 0.09), Color(0.42, 0.33, 0.22), 0.04))
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	mi.material_override = mat
	parent.add_child(mi)

	var body := StaticBody3D.new()
	body.collision_layer = 1
	body.collision_mask = 0
	var cs := CollisionShape3D.new()
	var hs := HeightMapShape3D.new()
	hs.map_width = n
	hs.map_depth = n
	hs.map_data = heights
	cs.shape = hs
	body.add_child(cs)
	body.scale = Vector3(step, 1.0, step)
	parent.add_child(body)

	# вода
	var wsh := Shader.new()
	wsh.code = WATER_SHADER
	var wmat := ShaderMaterial.new()
	wmat.shader = wsh
	wmat.set_shader_parameter("wave", Tex.normal_noise(0.03, 6.0))
	var wm := MeshInstance3D.new()
	var pm := PlaneMesh.new()
	pm.size = Vector2(G.MAP * 2.4, G.MAP * 2.4)
	wm.mesh = pm
	wm.material_override = wmat
	wm.position = Vector3(0, 0.0, 0)
	parent.add_child(wm)

	# невидимые стены по краям карты
	var walls := StaticBody3D.new()
	walls.collision_layer = 1
	parent.add_child(walls)
	var e := G.MAP + 1.0
	for s in [-1.0, 1.0]:
		for ax in 2:
			var c := CollisionShape3D.new()
			var bs := BoxShape3D.new()
			bs.size = Vector3(2.0, 80.0, G.MAP * 2.0 + 4.0) if ax == 0 else Vector3(G.MAP * 2.0 + 4.0, 80.0, 2.0)
			c.shape = bs
			c.position = Vector3(s * e, 20, 0) if ax == 0 else Vector3(0, 20, s * e)
			walls.add_child(c)
