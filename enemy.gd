extends CharacterBody3D

const Tex = preload("res://tex.gd")

signal killed(e)

var player = null
var type := "cannibal"
var home := Vector3.ZERO
var parts := {}
var club: MeshInstance3D = null
var dead := false
var alert := 0.0
var last_known := Vector3.ZERO
var think_t := 0.0
var can_see := false
var dist := 99.0
var walk_t := 0.0
var wander := Vector3.ZERO
var wander_t := 0.0
var avoid_t := 0.0
var avoid_side := 1.0
var torso_hp := 90.0
var attack_t := -1.0
var attack_cd := 0.0
var dmg := 14.0
var base_speed := 3.2
var body_sc := 1.0

func _ready() -> void:
	add_to_group("enemies")
	collision_layer = 4
	collision_mask = 1 | 4
	floor_snap_length = 0.8
	floor_max_angle = deg_to_rad(55.0)
	var mutant := type == "mutant"
	var sc := 1.28 if mutant else randf_range(0.95, 1.08)
	if mutant:
		torso_hp = 170.0
		dmg = 22.0
		base_speed = 3.8
	var cs := CollisionShape3D.new()
	var cap := CapsuleShape3D.new()
	cap.radius = 0.32 * sc
	cap.height = 1.8 * sc
	cs.shape = cap
	cs.position = Vector3(0, 0.9 * sc, 0)
	add_child(cs)
	var tone := Color(0.55, 0.62, 0.5) if mutant else Color(0.78, 0.58, 0.45)
	var skin := StandardMaterial3D.new()
	skin.albedo_texture = Tex.skin(tone, not mutant)
	skin.roughness = 0.85
	var head_m := StandardMaterial3D.new()
	head_m.albedo_texture = Tex.skin(tone, false)
	head_m.roughness = 0.8
	var pants := StandardMaterial3D.new()
	pants.albedo_texture = Tex.fabric(Color(0.22, 0.17, 0.12) if not mutant else Color(0.2, 0.22, 0.2))
	pants.roughness = 1.0
	body_sc = sc
	var root := Node3D.new()
	root.scale = Vector3.ONE * sc
	add_child(root)
	_part(root, "torso", CapsuleMesh.new(), skin, Vector3(0, 1.18, 0), Vector3.ZERO, 0.22, 0.78, 0.0, 0.0, 0.0)
	_part(root, "head", SphereMesh.new(), head_m, Vector3(0, 1.68, 0), Vector3.ZERO, 0.13, 0.26, 0.0, 0.0, 0.0)
	_part(root, "arm_l", CapsuleMesh.new(), skin, Vector3(-0.33, 1.42, 0), Vector3(0, -0.31, 0), 0.055, 0.62, 0.0, 0.0, 0.0)
	_part(root, "arm_r", CapsuleMesh.new(), skin, Vector3(0.33, 1.42, 0), Vector3(0, -0.31, 0), 0.055, 0.62, 0.0, 0.0, 0.0)
	_part(root, "leg_l", CapsuleMesh.new(), pants, Vector3(-0.12, 0.92, 0), Vector3(0, -0.45, 0), 0.09, 0.9, 0.0, 0.0, 0.0)
	_part(root, "leg_r", CapsuleMesh.new(), pants, Vector3(0.12, 0.92, 0), Vector3(0, -0.45, 0), 0.09, 0.9, 0.0, 0.0, 0.0)
	parts["torso"]["hp"] = 9999.0
	parts["head"]["hp"] = 35.0 if not mutant else 70.0
	for k in ["arm_l", "arm_r"]:
		parts[k]["hp"] = 45.0 if not mutant else 80.0
	for k in ["leg_l", "leg_r"]:
		parts[k]["hp"] = 55.0 if not mutant else 90.0
	# ладони, ступни, дубина
	for k in ["arm_l", "arm_r"]:
		var h := MeshInstance3D.new()
		var sm := SphereMesh.new()
		sm.radius = 0.07
		sm.height = 0.14
		h.mesh = sm
		h.material_override = head_m
		h.position = Vector3(0, -0.64, 0)
		parts[k]["pivot"].add_child(h)
	for k in ["leg_l", "leg_r"]:
		var f := MeshInstance3D.new()
		var bm := BoxMesh.new()
		bm.size = Vector3(0.14, 0.08, 0.26)
		f.mesh = bm
		f.material_override = pants
		f.position = Vector3(0, -0.9, 0.06)
		parts[k]["pivot"].add_child(f)
	if not mutant:
		club = MeshInstance3D.new()
		var cm := CylinderMesh.new()
		cm.top_radius = 0.07
		cm.bottom_radius = 0.035
		cm.height = 0.75
		club.mesh = cm
		var wm := StandardMaterial3D.new()
		wm.albedo_texture = Tex.bark()
		club.material_override = wm
		club.position = Vector3(0, -0.72, 0)
		parts["arm_r"]["pivot"].add_child(club)
	home = global_position if home == Vector3.ZERO else home

func _part(root: Node3D, pname: String, mesh: Mesh, mat: Material, pivot_pos: Vector3, off: Vector3, r: float, h: float, a: float, b: float, c: float) -> void:
	var pv := Node3D.new()
	pv.position = pivot_pos
	root.add_child(pv)
	if mesh is CapsuleMesh:
		(mesh as CapsuleMesh).radius = r
		(mesh as CapsuleMesh).height = h
	elif mesh is SphereMesh:
		(mesh as SphereMesh).radius = r
		(mesh as SphereMesh).height = h
	var mi := MeshInstance3D.new()
	mi.mesh = mesh
	mi.material_override = mat
	mi.position = off
	pv.add_child(mi)
	var area := Area3D.new()
	area.collision_layer = 2
	area.collision_mask = 0
	var cs := CollisionShape3D.new()
	var sh := CapsuleShape3D.new()
	sh.radius = r * 1.25
	sh.height = maxf(h * 1.1, r * 2.6)
	cs.shape = sh
	cs.position = off
	area.add_child(cs)
	pv.add_child(area)
	area.set_meta("bot", self)
	area.set_meta("part", pname)
	parts[pname] = {"pivot": pv, "mesh": mi, "area": area, "hp": 50.0, "r": r, "h": h, "off": off}

# ------------------------------------------------------------ ИИ
func hear(pos: Vector3, radius: float) -> void:
	if dead:
		return
	if global_position.distance_to(pos) < radius:
		alert = 8.0
		last_known = pos

func _think() -> void:
	if player.health <= 0.0:
		can_see = false
		return
	var pp: Vector3 = player.global_position
	var eye := global_position + Vector3(0, 1.6, 0)
	var peye: Vector3 = player.cam.global_position
	dist = global_position.distance_to(pp)
	can_see = false
	if dist < 32.0:
		var q := PhysicsRayQueryParameters3D.create(eye, peye, 1)
		var r := get_world_3d().direct_space_state.intersect_ray(q)
		if r.is_empty():
			var fwd := -global_transform.basis.z
			var to := (peye - eye).normalized()
			if alert > 0.0 or dist < 10.0 or fwd.dot(to) > 0.2:
				can_see = true
	if can_see:
		alert = 6.0
		last_known = pp

func _blocked(dir: Vector3) -> bool:
	var from := global_position + Vector3(0, 0.7, 0)
	var q := PhysicsRayQueryParameters3D.create(from, from + dir * 1.8, 1)
	return not get_world_3d().direct_space_state.intersect_ray(q).is_empty()

func _physics_process(delta: float) -> void:
	if dead or player == null:
		return
	think_t -= delta
	if think_t <= 0.0:
		think_t = 0.15 + randf() * 0.1
		_think()
	alert = maxf(0.0, alert - delta)
	attack_cd = maxf(0.0, attack_cd - delta)
	avoid_t = maxf(0.0, avoid_t - delta)
	var legs := int(parts.has("leg_l")) + int(parts.has("leg_r"))
	var speed_mul := 1.0 if legs == 2 else 0.4
	var move_dir := Vector3.ZERO
	var face := Vector3.ZERO
	var spd := base_speed * speed_mul
	var pp: Vector3 = player.global_position
	var flat := Vector3(pp.x - global_position.x, 0, pp.z - global_position.z)
	if attack_t >= 0.0:
		face = flat
		attack_t += delta
		if attack_t > 0.6 and attack_t - delta <= 0.6:
			if flat.length() < 2.4 and player.health > 0.0:
				player.take_damage(dmg, global_position)
		if attack_t > 0.95:
			attack_t = -1.0
			attack_cd = 1.2
		spd = 0.0
	elif can_see and flat.length() > 0.1:
		face = flat
		if dist > 1.7:
			move_dir = flat.normalized()
			spd = base_speed * 1.4 * speed_mul
		elif attack_cd <= 0.0 and parts.has("arm_r"):
			attack_t = 0.0
	elif alert > 0.0:
		var to := Vector3(last_known.x - global_position.x, 0, last_known.z - global_position.z)
		if to.length() < 2.5:
			alert = 0.0
		else:
			move_dir = to.normalized()
			face = move_dir
			spd = base_speed * 1.3 * speed_mul
	else:
		wander_t -= delta
		var to2 := Vector3(wander.x - global_position.x, 0, wander.z - global_position.z)
		if wander_t <= 0.0 or to2.length() < 1.5:
			wander_t = randf_range(4.0, 9.0)
			wander = home + Vector3(randf_range(-12.0, 12.0), 0, randf_range(-12.0, 12.0))
		else:
			move_dir = to2.normalized()
			face = move_dir
			spd = base_speed * 0.5 * speed_mul
	if move_dir.length() > 0.01:
		move_dir = move_dir.normalized()
		if avoid_t > 0.0 or _blocked(move_dir):
			if avoid_t <= 0.0:
				avoid_t = 0.9
				avoid_side = -avoid_side
			move_dir = move_dir.rotated(Vector3.UP, deg_to_rad(75.0) * avoid_side)
	velocity.x = move_dir.x * spd
	velocity.z = move_dir.z * spd
	if is_on_floor():
		velocity.y = -1.0
	else:
		velocity.y -= 20.0 * delta
	move_and_slide()
	if face.length() > 0.01:
		rotation.y = lerp_angle(rotation.y, atan2(-face.x, -face.z), clampf(delta * 8.0, 0.0, 1.0))
	_animate(delta, move_dir.length() > 0.01, spd)

func _animate(delta: float, moving: bool, spd: float) -> void:
	if moving:
		walk_t += delta * spd * 2.0
	var sw := sin(walk_t) * 0.7 if moving else 0.0
	if parts.has("leg_l"):
		parts["leg_l"]["pivot"].rotation.x = sw
	if parts.has("leg_r"):
		parts["leg_r"]["pivot"].rotation.x = -sw
	if parts.has("arm_l"):
		parts["arm_l"]["pivot"].rotation.x = -sw * 0.6
	if parts.has("arm_r"):
		var rx := sw * 0.6
		if attack_t >= 0.0:
			var t := attack_t
			rx = lerpf(0.0, -2.4, clampf(t / 0.5, 0.0, 1.0)) if t < 0.6 else lerpf(-2.4, 1.1, clampf((t - 0.6) / 0.15, 0.0, 1.0))
		parts["arm_r"]["pivot"].rotation.x = rx

# ------------------------------------------------------------ попадания и отрыв конечностей
func hit(pname: String, d: float, pos: Vector3, dir: Vector3) -> bool:
	if dead or not parts.has(pname):
		return false
	G.blood(pos, -dir, 12)
	G.play(G.sfx["thud"], -8.0)
	alert = 10.0
	last_known = player.global_position
	if pname == "torso":
		torso_hp -= d
	else:
		parts[pname]["hp"] = float(parts[pname]["hp"]) - d
		torso_hp -= d * 0.3
	if pname == "head" and float(parts["head"]["hp"]) <= 0.0:
		_sever("head", dir)
		_die(dir)
		return true
	if pname != "torso" and pname != "head" and float(parts[pname]["hp"]) <= 0.0:
		_sever(pname, dir)
		if not parts.has("leg_l") and not parts.has("leg_r"):
			_die(dir)
			return true
	if torso_hp <= 0.0:
		_die(dir)
		return true
	return false

func _debris(pname: String, dir: Vector3, power: float) -> void:
	var p: Dictionary = parts[pname]
	var scene := get_tree().current_scene
	if scene == null:
		return
	var rb := RigidBody3D.new()
	rb.collision_layer = 8
	rb.collision_mask = 1
	rb.mass = 4.0
	var mi: MeshInstance3D = p["mesh"].duplicate()
	mi.scale = Vector3.ONE * body_sc
	mi.position = p["off"] * body_sc
	rb.add_child(mi)
	var cs := CollisionShape3D.new()
	var sh := CapsuleShape3D.new()
	sh.radius = float(p["r"]) * body_sc
	sh.height = maxf(float(p["h"]), float(p["r"]) * 2.1) * body_sc
	cs.shape = sh
	cs.position = p["off"] * body_sc
	rb.add_child(cs)
	if pname == "arm_r" and club != null:
		var cd: Node3D = club.duplicate()
		cd.scale = Vector3.ONE * body_sc
		cd.position = club.position * body_sc
		rb.add_child(cd)
	scene.add_child(rb)
	var pvt: Node3D = p["pivot"]
	rb.global_transform = Transform3D(pvt.global_transform.basis.orthonormalized(), pvt.global_position)
	rb.linear_velocity = dir * power + Vector3(randf_range(-2.0, 2.0), randf_range(2.0, 5.0), randf_range(-2.0, 2.0))
	rb.angular_velocity = Vector3(randf_range(-8.0, 8.0), randf_range(-8.0, 8.0), randf_range(-8.0, 8.0))
	get_tree().create_timer(15.0).timeout.connect(rb.queue_free)

func _sever(pname: String, dir: Vector3) -> void:
	var p: Dictionary = parts[pname]
	var pv: Node3D = p["pivot"]
	G.blood(pv.global_position, dir, 24)
	_debris(pname, dir, 4.0)
	if pname != "head":
		var stump := MeshInstance3D.new()
		var sm := SphereMesh.new()
		sm.radius = 0.07
		sm.height = 0.14
		sm.radial_segments = 6
		sm.rings = 3
		stump.mesh = sm
		var m := StandardMaterial3D.new()
		m.albedo_color = Color(0.55, 0.03, 0.03)
		stump.material_override = m
		stump.position = pv.position
		pv.get_parent().add_child(stump)
	pv.queue_free()
	parts.erase(pname)

func _die(dir: Vector3) -> void:
	if dead:
		return
	dead = true
	G.blood(global_position + Vector3(0, 1.2, 0), dir, 30)
	for pname in parts.keys():
		_debris(pname, dir, randf_range(1.0, 4.0))
	collision_layer = 0
	collision_mask = 0
	killed.emit(self)
	queue_free()
