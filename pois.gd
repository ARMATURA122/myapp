extends RefCounted

const Tex = preload("res://tex.gd")
const MeshB = preload("res://meshes.gd")

static var wood: StandardMaterial3D
static var bark: StandardMaterial3D
static var metal: StandardMaterial3D
static var straw: StandardMaterial3D
static var rock: StandardMaterial3D
static var bone: StandardMaterial3D
static var dark: StandardMaterial3D
static var rust: StandardMaterial3D
static var crate_m: StandardMaterial3D
static var glass: StandardMaterial3D
static var cloth: StandardMaterial3D

static func _mat(tex: Texture2D, tint := Color.WHITE, rough := 0.85, metal_v := 0.0, uv := 1.0) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	if tex != null:
		m.albedo_texture = tex
	m.albedo_color = tint
	m.roughness = rough
	m.metallic = metal_v
	m.uv1_scale = Vector3(uv, uv, uv)
	return m

static func _init_mats() -> void:
	if wood != null:
		return
	wood = _mat(Tex.planks(), Color.WHITE, 0.85, 0.0, 1.0)
	bark = _mat(Tex.bark(), Color.WHITE, 0.95, 0.0, 2.0)
	metal = _mat(Tex.metal(), Color.WHITE, 0.45, 0.6, 1.0)
	straw = _mat(Tex.fabric(Color(0.62, 0.5, 0.24)), Color.WHITE, 1.0, 0.0, 3.0)
	rock = _mat(Tex.noise(Color(0.18, 0.18, 0.19), Color(0.5, 0.48, 0.45), 0.05), Color.WHITE, 0.95)
	rock.uv1_triplanar = true
	rock.uv1_scale = Vector3.ONE * 0.4
	bone = _mat(null, Color(0.85, 0.82, 0.72), 0.7)
	dark = _mat(null, Color(0.04, 0.04, 0.05), 0.8)
	rust = _mat(Tex.metal(), Color(0.65, 0.33, 0.2), 0.8, 0.4, 1.0)
	crate_m = _mat(Tex.planks(), Color(0.45, 0.55, 0.38), 0.85, 0.0, 1.0)
	glass = _mat(null, Color(0.03, 0.05, 0.07), 0.05, 0.9)
	cloth = _mat(Tex.fabric(Color(0.45, 0.2, 0.15)), Color.WHITE, 1.0, 0.0, 2.0)

static func _mesh(parent: Node, mesh: Mesh, mat: Material, pos: Vector3, rot := Vector3.ZERO, scl := Vector3.ONE) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	mi.material_override = mat
	parent.add_child(mi)
	mi.position = pos
	mi.rotation_degrees = rot
	mi.scale = scl
	return mi

static func _cyl(r0: float, r1: float, h: float, seg := 16) -> CylinderMesh:
	var c := CylinderMesh.new()
	c.top_radius = r0
	c.bottom_radius = r1
	c.height = h
	c.radial_segments = seg
	c.rings = 1
	return c

static func _box(size: Vector3) -> BoxMesh:
	var b := BoxMesh.new()
	b.size = size
	return b

static func _sph(r: float) -> SphereMesh:
	var s := SphereMesh.new()
	s.radius = r
	s.height = r * 2.0
	s.radial_segments = 10
	s.rings = 6
	return s

static func _solid_box(body: StaticBody3D, pos: Vector3, size: Vector3, yaw := 0.0) -> void:
	var cs := CollisionShape3D.new()
	var sh := BoxShape3D.new()
	sh.size = size
	cs.shape = sh
	cs.position = pos
	cs.rotation.y = deg_to_rad(yaw)
	body.add_child(cs)

static func _solid_cyl(body: StaticBody3D, pos: Vector3, r: float, h: float) -> void:
	var cs := CollisionShape3D.new()
	var sh := CylinderShape3D.new()
	sh.radius = r
	sh.height = h
	cs.shape = sh
	cs.position = pos
	body.add_child(cs)

static func _label(parent: Node, text: String, pos: Vector3, size := 48, rot_y := 0.0) -> void:
	var l := Label3D.new()
	l.text = text
	l.font_size = size
	l.pixel_size = 0.01
	l.modulate = Color(0.9, 0.85, 0.7)
	l.outline_modulate = Color(0, 0, 0)
	parent.add_child(l)
	l.position = pos
	l.rotation_degrees.y = rot_y

static func _pickup(parent: Node, item: String, pos: Vector3, mesh: Mesh, mat: Material, col_r := 0.5) -> StaticBody3D:
	var sb := StaticBody3D.new()
	sb.collision_layer = 32
	var cs := CollisionShape3D.new()
	var ss := SphereShape3D.new()
	ss.radius = col_r
	cs.shape = ss
	sb.add_child(cs)
	_mesh(sb, mesh, mat, Vector3.ZERO)
	parent.add_child(sb)
	sb.position = pos
	sb.set_meta("pickup", item)
	return sb

static func crate(parent: Node, pos: Vector3, yaw: float, loot: Array) -> void:
	var sb := StaticBody3D.new()
	sb.collision_layer = 33
	_solid_box(sb, Vector3(0, 0.4, 0), Vector3(1.2, 0.8, 0.8))
	_mesh(sb, _box(Vector3(1.2, 0.8, 0.8)), crate_m, Vector3(0, 0.4, 0))
	_mesh(sb, _box(Vector3(1.25, 0.08, 0.85)), metal, Vector3(0, 0.82, 0))
	parent.add_child(sb)
	sb.position = pos
	sb.rotation_degrees.y = yaw
	sb.set_meta("loot", loot)

# ------------------------------------------------------------ самолёт
static func plane(parent: Node3D, with_col: bool) -> Node3D:
	_init_mats()
	var root := Node3D.new()
	parent.add_child(root)
	var blue := _mat(Tex.metal(), Color(0.15, 0.5, 0.75), 0.45, 0.5)
	_mesh(root, _cyl(2.0, 2.0, 20.0, 24), metal, Vector3.ZERO, Vector3(0, 0, 90))
	_mesh(root, _cyl(0.15, 2.0, 5.0, 24), metal, Vector3(12.5, 0, 0), Vector3(0, 0, -90))
	_mesh(root, _cyl(0.9, 2.0, 7.0, 24), metal, Vector3(-13.5, 0.6, 0), Vector3(0, 0, 90))
	_mesh(root, _box(Vector3(2.4, 4.6, 0.3)), blue, Vector3(-15.0, 3.6, 0), Vector3(0, 0, -18))
	_mesh(root, _box(Vector3(2.2, 0.2, 7.0)), metal, Vector3(-15.5, 1.6, 0))
	_mesh(root, _box(Vector3(5.0, 0.35, 11.0)), metal, Vector3(1.0, -0.7, 5.5), Vector3(4, 0, 0))
	_mesh(root, _box(Vector3(5.0, 0.35, 11.0)), metal, Vector3(1.0, -0.7, -5.5), Vector3(-4, 0, 0))
	for sgn in [-1.0, 1.0]:
		_mesh(root, _cyl(0.75, 0.8, 3.0, 14), rust, Vector3(2.0, -1.6, sgn * 5.0), Vector3(0, 0, 90))
		for i in 11:
			_mesh(root, _box(Vector3(0.5, 0.45, 0.1)), glass, Vector3(-9.0 + i * 1.7, 0.6, sgn * 1.96))
	if with_col:
		var sb := StaticBody3D.new()
		sb.collision_layer = 1
		_solid_box(sb, Vector3(0, 0, 0), Vector3(20, 3.6, 3.6))
		_solid_box(sb, Vector3(12.5, 0, 0), Vector3(4, 3, 3))
		_solid_box(sb, Vector3(-13.5, 0.6, 0), Vector3(7, 2.4, 2.4))
		_solid_box(sb, Vector3(1.0, -0.7, 0), Vector3(5, 0.4, 22))
		root.add_child(sb)
	return root

# ------------------------------------------------------------ гольф-кар
static func golf_cart(parent: Node3D, pos: Vector3, yaw: float, col: Color) -> void:
	var root := Node3D.new()
	parent.add_child(root)
	root.position = pos
	root.rotation_degrees = Vector3(randf_range(-4, 4), yaw, randf_range(-3, 3))
	var body_m := _mat(Tex.metal(), col, 0.5, 0.3)
	var seat_m := _mat(Tex.fabric(Color(0.75, 0.7, 0.55)), Color.WHITE, 0.9)
	_mesh(root, _box(Vector3(2.3, 0.16, 1.15)), dark, Vector3(0, 0.3, 0))
	_mesh(root, _box(Vector3(0.95, 0.5, 1.15)), body_m, Vector3(0.85, 0.62, 0))
	_mesh(root, _box(Vector3(0.9, 0.12, 1.1)), body_m, Vector3(-0.85, 0.42, 0))
	_mesh(root, _box(Vector3(0.55, 0.14, 1.0)), seat_m, Vector3(0.0, 0.5, 0))
	_mesh(root, _box(Vector3(0.1, 0.45, 1.0)), seat_m, Vector3(-0.3, 0.78, 0))
	_mesh(root, _box(Vector3(2.0, 0.07, 1.2)), body_m, Vector3(0.0, 1.78, 0))
	for sx in [-1.0, 1.0]:
		for sz in [-1.0, 1.0]:
			_mesh(root, _cyl(0.03, 0.03, 1.4, 6), metal, Vector3(sx * 0.95, 1.1, sz * 0.55))
			var w := _mesh(root, _cyl(0.26, 0.26, 0.16, 14), dark, Vector3(sx * 0.8, 0.26, sz * 0.62), Vector3(90, 0, 0))
			_mesh(w, _cyl(0.13, 0.13, 0.17, 8), metal, Vector3.ZERO)
	_mesh(root, _cyl(0.17, 0.17, 0.03, 12), dark, Vector3(0.45, 0.95, 0.0), Vector3(0, 0, 60))
	var sb := StaticBody3D.new()
	sb.collision_layer = 1
	_solid_box(sb, Vector3(0, 0.9, 0), Vector3(2.3, 1.8, 1.2))
	root.add_child(sb)

# ------------------------------------------------------------ костёр, хижины, тотемы
static func campfire(parent: Node3D, pos: Vector3) -> void:
	var root := Node3D.new()
	parent.add_child(root)
	root.position = pos
	for i in 8:
		var a := TAU * i / 8.0
		_mesh(root, MeshB.rock(40 + i), rock, Vector3(cos(a) * 0.9, 0.12, sin(a) * 0.9), Vector3.ZERO, Vector3.ONE * 0.3)
	for i in 3:
		_mesh(root, MeshB.log_mesh(1.2, 0.07), bark, Vector3(0, 0.12, 0), Vector3(80, i * 60.0, 0))
	var p := CPUParticles3D.new()
	p.amount = 24
	p.lifetime = 0.8
	p.mesh = _sph(0.06)
	var pm := StandardMaterial3D.new()
	pm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	pm.vertex_color_use_as_albedo = true
	pm.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	p.material_override = pm
	var g := Gradient.new()
	g.set_color(0, Color(1.0, 0.75, 0.2, 1.0))
	g.set_color(1, Color(1.0, 0.1, 0.0, 0.0))
	p.color_ramp = g
	p.direction = Vector3.UP
	p.spread = 14.0
	p.initial_velocity_min = 0.8
	p.initial_velocity_max = 1.8
	p.gravity = Vector3(0, 1.0, 0)
	p.position = Vector3(0, 0.25, 0)
	root.add_child(p)
	var l := OmniLight3D.new()
	l.light_color = Color(1.0, 0.6, 0.25)
	l.omni_range = 16.0
	l.light_energy = 2.0
	l.position = Vector3(0, 0.8, 0)
	root.add_child(l)
	var tw := l.create_tween().set_loops()
	tw.tween_property(l, "light_energy", 2.8, 0.17)
	tw.tween_property(l, "light_energy", 1.8, 0.23)

static func hut(parent: Node3D, body: StaticBody3D, pos: Vector3, yaw: float) -> void:
	var root := Node3D.new()
	parent.add_child(root)
	root.position = pos
	root.rotation_degrees.y = yaw
	_mesh(root, _cyl(2.4, 2.5, 2.2, 14), bark, Vector3(0, 1.1, 0))
	_mesh(root, _cyl(0.0, 3.6, 2.6, 14), straw, Vector3(0, 3.4, 0))
	_mesh(root, _box(Vector3(1.0, 1.7, 0.15)), dark, Vector3(0, 0.85, 2.42))
	_solid_cyl(body, pos + Vector3(0, 1.1, 0), 2.5, 2.2)

static func totem(parent: Node3D, body: StaticBody3D, pos: Vector3) -> void:
	var root := Node3D.new()
	parent.add_child(root)
	root.position = pos
	for i in 3:
		_mesh(root, _cyl(0.26, 0.28, 0.9, 10), wood, Vector3(0, 0.45 + i * 0.9, 0))
	_mesh(root, _sph(0.3), bone, Vector3(0, 3.0, 0))
	for sx in [-1.0, 1.0]:
		_mesh(root, _sph(0.07), dark, Vector3(sx * 0.11, 3.05, 0.25))
	_mesh(root, _box(Vector3(1.4, 0.12, 0.12)), wood, Vector3(0, 2.2, 0))
	_solid_cyl(body, pos + Vector3(0, 1.4, 0), 0.4, 2.8)

static func tent(parent: Node3D, body: StaticBody3D, pos: Vector3, yaw: float) -> void:
	var root := Node3D.new()
	parent.add_child(root)
	root.position = pos
	root.rotation_degrees.y = yaw
	var pr := PrismMesh.new()
	pr.size = Vector3(3.2, 2.0, 3.6)
	_mesh(root, pr, cloth, Vector3(0, 1.0, 0))
	_solid_box(body, pos + Vector3(0, 0.9, 0), Vector3(3.0, 1.8, 3.4), yaw)

static func rack(parent: Node3D, pos: Vector3, yaw: float) -> void:
	var root := Node3D.new()
	parent.add_child(root)
	root.position = pos
	root.rotation_degrees.y = yaw
	for sx in [-1.0, 1.0]:
		_mesh(root, _cyl(0.05, 0.06, 1.8, 6), bark, Vector3(sx * 1.2, 0.9, 0))
	_mesh(root, _cyl(0.04, 0.04, 2.5, 6), bark, Vector3(0, 1.75, 0), Vector3(0, 0, 90))
	for i in 3:
		var q := QuadMesh.new()
		q.size = Vector2(0.5, 0.9)
		var hm := _mesh(root, q, cloth, Vector3(-0.8 + i * 0.8, 1.25, 0))
		hm.rotation_degrees.y = 12.0 * i

# ------------------------------------------------------------ главная сборка
static func build(root: Node3D) -> Dictionary:
	_init_mats()
	var out := {"enemies": []}
	var solid := StaticBody3D.new()
	solid.collision_layer = 1
	root.add_child(solid)
	var rng := RandomNumberGenerator.new()
	rng.seed = 555

	# --- место крушения
	var c := G.poi_pos("crash")
	var pl := plane(root, true)
	pl.position = c + Vector3(0, 1.6, 0)
	pl.rotation_degrees = Vector3(-4, 25, 6)
	var scorch := _mesh(root, _cyl(14.0, 14.0, 0.04, 24), dark, c + Vector3(0, 0.03, 0))
	scorch.material_override = _mat(Tex.noise(Color(0.03, 0.03, 0.03), Color(0.12, 0.1, 0.09), 0.05), Color.WHITE, 1.0)
	var tail := c + Vector3(-13.0, 0, -8.0)
	tail.y = G.height(tail.x, tail.z)
	var radio_m := _mat(null, Color(0.12, 0.14, 0.12), 0.5, 0.4)
	_pickup(root, "radio", tail + Vector3(0, 0.25, 0), _box(Vector3(0.4, 0.25, 0.2)), radio_m, 0.6)
	out["radio"] = tail
	out["crash"] = c
	for i in 14:
		var a := rng.randf() * TAU
		var d := rng.randf_range(6.0, 20.0)
		var p := c + Vector3(cos(a) * d, 0, sin(a) * d)
		p.y = G.height(p.x, p.z) + 0.15
		_mesh(root, _box(Vector3(rng.randf_range(0.5, 1.8), 0.1, rng.randf_range(0.4, 1.2))), metal, p, Vector3(rng.randf_range(-20, 20), rng.randf() * 360.0, rng.randf_range(-20, 20)))
	for i in 3:
		var p := c + Vector3(rng.randf_range(-9, 9), 0, rng.randf_range(8, 14))
		p.y = G.height(p.x, p.z)
		crate(root, p, rng.randf() * 360.0, [["medkit", 1], ["ammo", 12], ["cloth", 2], ["can", 1]] if i == 0 else [["cloth", 2], ["water", 1], ["ammo", 6]])

	await root.get_tree().process_frame
	# --- курорт с гольф-карами
	var r := G.poi_pos("resort")
	out["resort"] = r
	var cart_cols := [Color(0.9, 0.9, 0.85), Color(0.2, 0.55, 0.35), Color(0.75, 0.75, 0.2)]
	for i in 3:
		var p := r + Vector3(-12 + i * 11, 0, rng.randf_range(-10, 6))
		p.y = G.height(p.x, p.z)
		golf_cart(root, p, rng.randf() * 360.0, cart_cols[i])
	for sx in [-1.0, 1.0]:
		for sz in [-1.0, 1.0]:
			var pp := r + Vector3(sx * 5, 0, sz * 4 - 18)
			pp.y = G.height(pp.x, pp.z)
			_mesh(root, _cyl(0.15, 0.17, 3.2, 8), wood, pp + Vector3(0, 1.6, 0))
			_solid_cyl(solid, pp + Vector3(0, 1.6, 0), 0.2, 3.2)
	var proof := r + Vector3(0, 3.3, -18)
	proof.y = G.height(r.x, r.z - 18) + 3.3
	_mesh(root, _box(Vector3(12.0, 0.25, 10.0)), wood, proof, Vector3(3, 0, 2))
	_label(root, "КУРОРТ «СОЛНЕЧНЫЙ»\nЗАКРЫТО", r + Vector3(0, 2.6, -13.2), 40)
	for i in 4:
		var p := r + Vector3(rng.randf_range(-14, 14), 0, rng.randf_range(-24, -12))
		p.y = G.height(p.x, p.z) + 0.45
		_mesh(root, _cyl(0.4, 0.4, 0.9, 12), rust, p)
		_solid_cyl(solid, p, 0.42, 0.9)
	var cp := r + Vector3(6, 0, -8)
	cp.y = G.height(cp.x, cp.z)
	crate(root, cp, 20.0, [["note2", 1], ["rifle", 1], ["ammo", 20], ["medkit", 1]])
	out["resort_crate"] = cp
	for i in 2:
		var ep := r + Vector3(rng.randf_range(-12, 12), 0, rng.randf_range(-10, 10))
		ep.y = G.height(ep.x, ep.z) + 0.5
		out["enemies"].append({"pos": ep, "type": "cannibal", "home": r})

	await root.get_tree().process_frame
	# --- лагерь аборигенов
	var camp := G.poi_pos("camp")
	out["camp"] = camp
	campfire(root, camp + Vector3(0, 0.05, 0))
	for i in 5:
		var a := TAU * i / 5.0 + 0.3
		var p := camp + Vector3(cos(a) * 14.0, 0, sin(a) * 14.0)
		p.y = G.height(p.x, p.z)
		hut(root, solid, p, -rad_to_deg(a) + 90.0)
	for i in 3:
		var a := TAU * i / 3.0 + 0.9
		var p := camp + Vector3(cos(a) * 8.0, 0, sin(a) * 8.0)
		p.y = G.height(p.x, p.z)
		totem(root, solid, p)
	for i in 2:
		var p := camp + Vector3(-6 + i * 12, 0, 20)
		p.y = G.height(p.x, p.z)
		tent(root, solid, p, i * 40.0)
	for i in 2:
		var p := camp + Vector3(-18 + i * 36, 0, 4)
		p.y = G.height(p.x, p.z)
		rack(root, p, 90.0)
	for i in 14:
		var a := rng.randf() * TAU
		var d := rng.randf_range(2.0, 12.0)
		var p := camp + Vector3(cos(a) * d, 0.0, sin(a) * d)
		p.y = G.height(p.x, p.z) + 0.05
		var cm := CapsuleMesh.new()
		cm.radius = 0.04
		cm.height = rng.randf_range(0.3, 0.6)
		_mesh(root, cm, bone, p, Vector3(90, rng.randf() * 360.0, 0))
	var lp := camp + Vector3(3, 0, 5)
	lp.y = G.height(lp.x, lp.z)
	crate(root, lp, 70.0, [["can", 2], ["water", 1], ["cloth", 3]])
	for i in 5:
		var a := TAU * i / 5.0
		var ep := camp + Vector3(cos(a) * 5.0, 0.5, sin(a) * 5.0)
		ep.y = G.height(ep.x, ep.z) + 0.5
		out["enemies"].append({"pos": ep, "type": "cannibal", "home": camp})

	await root.get_tree().process_frame
	# --- вход в пещеру
	var pt := G.poi_pos("portal")
	out["portal"] = pt
	_mesh(root, MeshB.rock(5), rock, pt + Vector3(-3.4, 2.0, 0), Vector3.ZERO, Vector3(2.0, 3.6, 2.0))
	_mesh(root, MeshB.rock(6), rock, pt + Vector3(3.4, 2.0, 0), Vector3.ZERO, Vector3(2.0, 3.6, 2.0))
	_mesh(root, MeshB.rock(7), rock, pt + Vector3(0, 4.6, 0), Vector3.ZERO, Vector3(4.4, 1.6, 2.2))
	_mesh(root, MeshB.rock(8), rock, pt + Vector3(0, 3.0, -3.0), Vector3.ZERO, Vector3(6.0, 4.5, 3.0))
	var blk := QuadMesh.new()
	blk.size = Vector2(4.6, 4.2)
	var bm := StandardMaterial3D.new()
	bm.albedo_color = Color(0, 0, 0)
	bm.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	_mesh(root, blk, bm, pt + Vector3(0, 2.1, -0.5))
	_label(root, "ПЕЩЕРА", pt + Vector3(0, 6.2, 0), 60)
	_solid_box(solid, pt + Vector3(-3.4, 2.0, 0), Vector3(3.2, 4.0, 3.0))
	_solid_box(solid, pt + Vector3(3.4, 2.0, 0), Vector3(3.2, 4.0, 3.0))
	_solid_box(solid, pt + Vector3(0, 3.0, -3.0), Vector3(8, 6, 3))
	out["portal_trigger"] = pt + Vector3(0, 1.2, -0.2)

	await root.get_tree().process_frame
	var cave := build_cave(root, rng)
	for k in cave.keys():
		out[k] = cave[k]
	return out

# ------------------------------------------------------------ пещера
static func build_cave(root: Node3D, rng: RandomNumberGenerator) -> Dictionary:
	var base := Vector3(2000, -100, 2000)
	var centers := [Vector3(0, 0, 0), Vector3(34, 0, 14), Vector3(66, 0, -8), Vector3(100, 0, 16), Vector3(134, 0, -4)]
	var radii := [11.0, 14.0, 12.0, 15.0, 16.0]
	var body := StaticBody3D.new()
	body.collision_layer = 1
	root.add_child(body)
	var cave_rock := _mat(Tex.noise(Color(0.1, 0.09, 0.09), Color(0.3, 0.27, 0.24), 0.06), Color.WHITE, 1.0)
	cave_rock.uv1_triplanar = true
	cave_rock.uv1_scale = Vector3.ONE * 0.3
	var enemies: Array = []
	for i in centers.size():
		var c: Vector3 = base + centers[i]
		var doors: Array = []
		if i > 0:
			doors.append((centers[i - 1] - centers[i]).normalized())
		if i < centers.size() - 1:
			doors.append((centers[i + 1] - centers[i]).normalized())
		var cm := CylinderMesh.new()
		cm.top_radius = radii[i]
		cm.bottom_radius = radii[i]
		cm.height = 8.0
		cm.radial_segments = 36
		cm.rings = 5
		var inv := MeshB.inverted(cm, 1.3, 70 + i, doors, radii[i], 2.4, 0.6)
		var mi := _mesh(root, inv, cave_rock, c + Vector3(0, 4, 0))
		var cs := CollisionShape3D.new()
		cs.shape = inv.create_trimesh_shape()
		cs.position = c + Vector3(0, 4, 0)
		body.add_child(cs)
		for k in 7:
			var a := rng.randf() * TAU
			var d := rng.randf_range(2.0, radii[i] - 2.0)
			var sp := c + Vector3(cos(a) * d, 0, sin(a) * d)
			_mesh(root, _cyl(0.0, rng.randf_range(0.4, 0.9), rng.randf_range(1.0, 2.4), 7), cave_rock, sp + Vector3(0, 0.7, 0))
		var gl := OmniLight3D.new()
		gl.light_color = Color(0.3, 0.8, 0.8) if i % 2 == 0 else Color(1.0, 0.55, 0.25)
		gl.omni_range = 16.0
		gl.light_energy = 1.3
		root.add_child(gl)
		gl.position = c + Vector3(0, 3.2, 0)
		var shroom := StandardMaterial3D.new()
		shroom.albedo_color = Color(0.3, 0.9, 0.9)
		shroom.emission_enabled = true
		shroom.emission = Color(0.3, 0.9, 0.9)
		shroom.emission_energy_multiplier = 2.0
		for k in 5:
			var a2 := rng.randf() * TAU
			var d2 := rng.randf_range(3.0, radii[i] - 2.0)
			_mesh(root, _sph(0.18), shroom, c + Vector3(cos(a2) * d2, 0.2, sin(a2) * d2))
		if i >= 2:
			for k in (2 if i < 4 else 3):
				var a3 := rng.randf() * TAU
				var d3 := rng.randf_range(3.0, radii[i] * 0.6)
				enemies.append({"pos": c + Vector3(cos(a3) * d3, 0.6, sin(a3) * d3), "type": "mutant", "home": c})
		if i < centers.size() - 1:
			var a_c: Vector3 = centers[i]
			var b_c: Vector3 = centers[i + 1]
			var dir := (b_c - a_c).normalized()
			var s_p: Vector3 = base + a_c + dir * (float(radii[i]) * 0.8)
			var e_p: Vector3 = base + b_c - dir * (float(radii[i + 1]) * 0.8)
			var tlen := s_p.distance_to(e_p)
			var tm := CylinderMesh.new()
			tm.top_radius = 3.2
			tm.bottom_radius = 3.2
			tm.height = tlen
			tm.radial_segments = 14
			tm.rings = 4
			tm.cap_top = false
			tm.cap_bottom = false
			var tinv := MeshB.inverted(tm, 0.5, 90 + i, [], 1.0, 0.0, 0.0)
			var tb := Basis(Quaternion(Vector3.UP, dir))
			var mid := (s_p + e_p) * 0.5 + Vector3(0, 3.2, 0)
			var tmi := MeshInstance3D.new()
			tmi.mesh = tinv
			tmi.material_override = cave_rock
			root.add_child(tmi)
			tmi.transform = Transform3D(tb, mid)
			var tcs := CollisionShape3D.new()
			tcs.shape = tinv.create_trimesh_shape()
			tcs.transform = Transform3D(tb, mid)
			body.add_child(tcs)
	# кейс и терминал в последней камере
	var last: Vector3 = base + centers[centers.size() - 1]
	var case_m := _mat(Tex.metal(), Color(0.25, 0.27, 0.3), 0.4, 0.8)
	var glow := StandardMaterial3D.new()
	glow.albedo_color = Color(1.0, 0.5, 0.1)
	glow.emission_enabled = true
	glow.emission = Color(1.0, 0.5, 0.1)
	glow.emission_energy_multiplier = 2.5
	var case_pos := last + Vector3(0, 0.45, 0)
	var cb := _pickup(root, "case", case_pos, _box(Vector3(0.6, 0.32, 0.4)), case_m, 0.8)
	_mesh(cb, _box(Vector3(0.62, 0.05, 0.1)), glow, Vector3(0, 0.1, 0))
	var cl := OmniLight3D.new()
	cl.light_color = Color(1.0, 0.55, 0.2)
	cl.omni_range = 10.0
	cl.light_energy = 2.0
	root.add_child(cl)
	cl.position = case_pos + Vector3(0, 1.0, 0)
	var tp := last + Vector3(4.0, 0.5, 3.0)
	_pickup(root, "note3", tp, _box(Vector3(0.3, 0.05, 0.22)), glow, 0.6)
	_label(root, "ТОЧКА-9: АРХИВ", last + Vector3(0, 3.5, -8), 50)
	return {
		"cave_spawn": base + Vector3(-radii[0] * 0.5, 0.2, 0),
		"cave_exit": base + Vector3(-radii[0] * 0.8, 1.2, 0),
		"case": case_pos,
		"cave_enemies": enemies,
	}
