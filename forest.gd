extends Node3D

const Tex = preload("res://tex.gd")
const MeshB = preload("res://meshes.gd")
const CHUNK := 40.0

const FOLIAGE_SHADER := """shader_type spatial;
render_mode cull_disabled;
uniform sampler2D tex : source_color, repeat_enable, filter_linear_mipmap;
uniform float sway = 0.1;
varying float hgt;
void vertex() {
	vec3 wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	float k = clamp(VERTEX.y / 10.0, 0.0, 1.0);
	VERTEX.x += sin(TIME * 1.3 + wp.x * 0.35 + wp.z * 0.2) * sway * k * k;
	VERTEX.z += cos(TIME * 1.1 + wp.z * 0.3) * sway * 0.6 * k * k;
	hgt = VERTEX.y;
}
void fragment() {
	vec3 t = texture(tex, UV).rgb;
	float shade = mix(0.55, 1.15, clamp(hgt / 10.0, 0.0, 1.0));
	ALBEDO = t * shade;
	ROUGHNESS = 0.9;
}
"""

const GRASS_SHADER := """shader_type spatial;
render_mode cull_disabled;
uniform sampler2D blade : source_color, filter_linear_mipmap, repeat_disable;
varying vec3 wpos;
void vertex() {
	wpos = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz;
	float k = 1.0 - UV.y;
	VERTEX.x += sin(TIME * 2.0 + wpos.x * 0.8 + wpos.z * 0.6) * 0.12 * k;
	VERTEX.z += cos(TIME * 1.7 + wpos.z * 0.7) * 0.08 * k;
	NORMAL = vec3(0.0, 1.0, 0.0);
}
void fragment() {
	vec4 c = texture(blade, UV);
	float v = fract(sin(dot(floor(wpos.xz * 0.5), vec2(12.9898, 78.233))) * 43758.5453);
	ALBEDO = c.rgb * (0.65 + 0.6 * v);
	ALPHA = c.a;
	ALPHA_SCISSOR_THRESHOLD = 0.5;
	ROUGHNESS = 1.0;
}
"""

var player = null
var active := true
var chunks := {}
var trees_hp := {}
var bodies := {}
var radius := 3
var grass_radius := 1
var density := 1.0
var tree_meshes: Array = []
var rock_meshes: Array = []
var grass_mesh: ArrayMesh
var grass_mat: ShaderMaterial
var rock_mat: StandardMaterial3D
var bark_mat: StandardMaterial3D
var stick_mesh: CylinderMesh
var stone_mesh: ArrayMesh
var log_m: ArrayMesh
var pick_mat: StandardMaterial3D
var tick := 0.0
var last_chunk := Vector2i(9999, 9999)

func setup() -> void:
	var q: int = int(G.settings["quality"])
	radius = [2, 3, 4][q]
	grass_radius = [0, 1, 2][q]
	density = [0.6, 1.0, 1.2][q]
	bark_mat = StandardMaterial3D.new()
	bark_mat.albedo_texture = Tex.bark()
	bark_mat.roughness = 0.95
	var fsh := Shader.new()
	fsh.code = FOLIAGE_SHADER
	var fmat := ShaderMaterial.new()
	fmat.shader = fsh
	fmat.set_shader_parameter("tex", Tex.needles())
	for v in 2:
		var m := MeshB.conifer(v)
		m.surface_set_material(0, bark_mat)
		m.surface_set_material(1, fmat)
		tree_meshes.append(m)
	rock_mat = StandardMaterial3D.new()
	rock_mat.albedo_texture = Tex.noise(Color(0.2, 0.2, 0.21), Color(0.5, 0.49, 0.46), 0.05)
	rock_mat.uv1_triplanar = true
	rock_mat.uv1_scale = Vector3.ONE * 0.5
	rock_mat.roughness = 0.95
	for i in 3:
		var rm := MeshB.rock(30 + i)
		rm.surface_set_material(0, rock_mat)
		rock_meshes.append(rm)
	grass_mesh = MeshB.grass_card()
	var gsh := Shader.new()
	gsh.code = GRASS_SHADER
	grass_mat = ShaderMaterial.new()
	grass_mat.shader = gsh
	grass_mat.set_shader_parameter("blade", Tex.blade())
	grass_mesh.surface_set_material(0, grass_mat)
	stick_mesh = CylinderMesh.new()
	stick_mesh.top_radius = 0.025
	stick_mesh.bottom_radius = 0.03
	stick_mesh.height = 0.7
	stone_mesh = MeshB.rock(77)
	log_m = MeshB.log_mesh(1.4, 0.16)
	pick_mat = StandardMaterial3D.new()
	pick_mat.albedo_color = Color(0.3, 0.22, 0.14)
	pick_mat.roughness = 0.9

func _key(cx: int, cz: int) -> String:
	return "%d,%d" % [cx, cz]

func _slope_ok(x: float, z: float, h: float, lim: float) -> bool:
	return absf(G.height(x + 1.0, z) - h) + absf(G.height(x, z + 1.0) - h) < lim

func _gen_chunk(cx: int, cz: int) -> void:
	var key := _key(cx, cz)
	if chunks.has(key):
		return
	var rng := RandomNumberGenerator.new()
	rng.seed = cx * 73856093 + cz * 19349663
	var nodes: Array = []
	var trees: Array = []
	var arr: Array = [[], []]
	var count := int(52 * density)
	for i in count:
		var x := cx * CHUNK + rng.randf() * CHUNK
		var z := cz * CHUNK + rng.randf() * CHUNK
		if absf(x) > G.MAP - 10.0 or absf(z) > G.MAP - 10.0:
			continue
		var h := G.height(x, z)
		if h < 0.9 or not _slope_ok(x, z, h, 1.7) or G.near_poi(x, z, 4.0):
			continue
		var s := rng.randf_range(0.8, 1.5)
		var v := rng.randi() % 2
		var b := Basis(Vector3.UP, rng.randf() * TAU) * Basis.from_scale(Vector3(s, s * rng.randf_range(0.9, 1.25), s))
		var xf := Transform3D(b, Vector3(x, h - 0.25, z))
		arr[v].append(xf)
		trees.append({"pos": xf.origin, "v": v, "i": arr[v].size() - 1, "s": s})
	var mms: Array = [null, null]
	var near := absi(cx - last_chunk.x) <= 1 and absi(cz - last_chunk.y) <= 1
	for v in 2:
		if arr[v].is_empty():
			continue
		var mm := MultiMesh.new()
		mm.transform_format = MultiMesh.TRANSFORM_3D
		mm.mesh = tree_meshes[v]
		mm.instance_count = arr[v].size()
		for k in arr[v].size():
			mm.set_instance_transform(k, arr[v][k])
		var mmi := MultiMeshInstance3D.new()
		mmi.multimesh = mm
		mmi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_ON if near else GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		add_child(mmi)
		nodes.append(mmi)
		mms[v] = mm
	# камни
	var rxf: Array = []
	for i in 3:
		var x := cx * CHUNK + rng.randf() * CHUNK
		var z := cz * CHUNK + rng.randf() * CHUNK
		var h := G.height(x, z)
		if h < 0.6 or G.near_poi(x, z, 3.0):
			continue
		var sc := rng.randf_range(0.8, 2.6)
		rxf.append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis.from_scale(Vector3(sc, sc, sc)), Vector3(x, h + sc * 0.2, z)))
	if not rxf.is_empty():
		var rm := MultiMesh.new()
		rm.transform_format = MultiMesh.TRANSFORM_3D
		rm.mesh = rock_meshes[(cx + cz) & 1 if (cx + cz) >= 0 else 0]
		rm.instance_count = rxf.size()
		for k in rxf.size():
			rm.set_instance_transform(k, rxf[k])
		var rmi := MultiMeshInstance3D.new()
		rmi.multimesh = rm
		add_child(rmi)
		nodes.append(rmi)
		for xf in rxf:
			var sb := StaticBody3D.new()
			sb.collision_layer = 1
			var sc2 := CollisionShape3D.new()
			var ss := SphereShape3D.new()
			ss.radius = xf.basis.get_scale().x * 0.8
			sc2.shape = ss
			sb.add_child(sc2)
			add_child(sb)
			sb.position = xf.origin
			nodes.append(sb)
	# трава
	var dist := maxi(absi(cx - last_chunk.x), absi(cz - last_chunk.y))
	if grass_radius > 0 and dist <= grass_radius:
		var gxf: Array = []
		for i in int(420 * density):
			var x := cx * CHUNK + rng.randf() * CHUNK
			var z := cz * CHUNK + rng.randf() * CHUNK
			var h := G.height(x, z)
			if h < 0.7 or G.near_poi(x, z, 2.0):
				continue
			var sc := rng.randf_range(0.7, 1.4)
			gxf.append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis.from_scale(Vector3(sc, sc, sc)), Vector3(x, h, z)))
		if not gxf.is_empty():
			var gm := MultiMesh.new()
			gm.transform_format = MultiMesh.TRANSFORM_3D
			gm.mesh = grass_mesh
			gm.instance_count = gxf.size()
			for k in gxf.size():
				gm.set_instance_transform(k, gxf[k])
			var gmi := MultiMeshInstance3D.new()
			gmi.multimesh = gm
			gmi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
			add_child(gmi)
			nodes.append(gmi)
	# предметы на земле
	if dist <= radius - 1:
		for i in 3:
			var x := cx * CHUNK + rng.randf() * CHUNK
			var z := cz * CHUNK + rng.randf() * CHUNK
			var h := G.height(x, z)
			if h < 0.8 or G.near_poi(x, z, 3.0):
				continue
			var kind := rng.randi() % 3
			nodes.append(_pickup(["stick", "stone", "stick"][kind], Vector3(x, h + 0.05, z)))
	chunks[key] = {"nodes": nodes, "trees": trees, "mms": mms, "cx": cx, "cz": cz}

func _pickup(item: String, pos: Vector3) -> StaticBody3D:
	var sb := StaticBody3D.new()
	sb.collision_layer = 32
	sb.collision_mask = 0
	var mi := MeshInstance3D.new()
	if item == "log":
		mi.mesh = log_m
		mi.material_override = bark_mat
		mi.rotation_degrees = Vector3(90, randf() * 180.0, 0)
	elif item == "stick":
		mi.mesh = stick_mesh
		mi.rotation_degrees = Vector3(90, randf() * 180.0, 0)
		mi.material_override = pick_mat
	else:
		mi.mesh = stone_mesh
		mi.scale = Vector3.ONE * 0.18
		mi.material_override = rock_mat
	sb.add_child(mi)
	var cs := CollisionShape3D.new()
	var ss := SphereShape3D.new()
	ss.radius = 0.4
	cs.shape = ss
	sb.add_child(cs)
	add_child(sb)
	sb.position = pos
	sb.set_meta("pickup", item)
	return sb

func _free_chunk(key: String) -> void:
	var c: Dictionary = chunks[key]
	for n in c["nodes"]:
		if is_instance_valid(n):
			n.queue_free()
	chunks.erase(key)

func preload_around(pos: Vector3) -> void:
	last_chunk = Vector2i(int(floor(pos.x / CHUNK)), int(floor(pos.z / CHUNK)))
	var list: Array = []
	for dx in range(-radius, radius + 1):
		for dz in range(-radius, radius + 1):
			list.append(Vector2i(last_chunk.x + dx, last_chunk.y + dz))
	var i := 0
	for c in list:
		_gen_chunk(c.x, c.y)
		i += 1
		if i % 3 == 0:
			await get_tree().process_frame

func _process(delta: float) -> void:
	if player == null or not active:
		return
	tick -= delta
	if tick > 0.0:
		return
	tick = 0.3
	var pp: Vector3 = player.global_position
	var cc := Vector2i(int(floor(pp.x / CHUNK)), int(floor(pp.z / CHUNK)))
	if cc != last_chunk:
		last_chunk = cc
	var need := {}
	for dx in range(-radius, radius + 1):
		for dz in range(-radius, radius + 1):
			need[_key(cc.x + dx, cc.y + dz)] = Vector2i(cc.x + dx, cc.y + dz)
	var built := 0
	for k in need.keys():
		if not chunks.has(k) and built < 1:
			_gen_chunk(need[k].x, need[k].y)
			built += 1
	for k in chunks.keys():
		if not need.has(k):
			_free_chunk(k)
	_update_bodies(pp)

func _update_bodies(pp: Vector3) -> void:
	for k in chunks.keys():
		var c: Dictionary = chunks[k]
		if absi(int(c["cx"]) - last_chunk.x) > 1 or absi(int(c["cz"]) - last_chunk.y) > 1:
			continue
		var trees: Array = c["trees"]
		for i in trees.size():
			var t: Dictionary = trees[i]
			if t.get("gone", false):
				continue
			var bk := "%s:%d" % [k, i]
			var d := Vector2(t["pos"].x - pp.x, t["pos"].z - pp.z).length()
			if d < 14.0 and not bodies.has(bk):
				var sb := StaticBody3D.new()
				sb.collision_layer = 1
				var cs := CollisionShape3D.new()
				var cap := CapsuleShape3D.new()
				cap.radius = 0.38 * float(t["s"])
				cap.height = 9.0
				cs.shape = cap
				cs.position = Vector3(0, 4.5, 0)
				sb.add_child(cs)
				add_child(sb)
				sb.position = t["pos"]
				sb.set_meta("tree", bk)
				bodies[bk] = sb
	for bk in bodies.keys():
		var b = bodies[bk]
		if not is_instance_valid(b):
			bodies.erase(bk)
		elif Vector2(b.position.x - pp.x, b.position.z - pp.z).length() > 18.0:
			b.queue_free()
			bodies.erase(bk)

# ------------------------------------------------------------ рубка деревьев
func chop(bk: String, from_pos: Vector3) -> bool:
	trees_hp[bk] = int(trees_hp.get(bk, 4)) - 1
	var b = bodies.get(bk)
	if int(trees_hp[bk]) > 0:
		if b != null:
			G.spark(b.global_position + Vector3(0, 1.3, 0))
			var tw := create_tween()
			tw.tween_property(b, "position:y", b.position.y, 0.0)
		return false
	var parts := bk.split(":")
	var ck: String = parts[0]
	var idx := int(parts[1])
	if not chunks.has(ck):
		return true
	var c: Dictionary = chunks[ck]
	var t: Dictionary = c["trees"][idx]
	t["gone"] = true
	var mm: MultiMesh = c["mms"][int(t["v"])]
	var pos: Vector3 = t["pos"]
	mm.set_instance_transform(int(t["i"]), Transform3D(Basis.from_scale(Vector3.ZERO), pos))
	if b != null and is_instance_valid(b):
		b.queue_free()
	bodies.erase(bk)
	var s: float = t["s"]
	var fall := MeshInstance3D.new()
	fall.mesh = tree_meshes[int(t["v"])]
	add_child(fall)
	fall.position = pos
	fall.scale = Vector3.ONE * s
	var away := Vector3(pos.x - from_pos.x, 0, pos.z - from_pos.z).normalized()
	var axis := Vector3.UP.cross(away).normalized()
	var base_basis := fall.basis
	var tw2 := create_tween()
	tw2.tween_method(func(a: float): fall.basis = Basis(axis, a * PI * 0.5) * base_basis, 0.0, 1.0, 1.3).set_ease(Tween.EASE_IN)
	tw2.tween_callback(_log_fall_done.bind(fall, pos, away, ck))
	G.play(G.sfx["chop"], -2.0)
	return true

func _log_fall_done(fall: Node, pos: Vector3, away: Vector3, ck: String) -> void:
	fall.queue_free()
	for j in 3:
		var p := pos + away * (1.5 + j * 1.8) + Vector3(randf_range(-0.3, 0.3), 0.3, randf_range(-0.3, 0.3))
		p.y = G.height(p.x, p.z) + 0.2
		var n := _pickup("log", p)
		if chunks.has(ck):
			chunks[ck]["nodes"].append(n)
