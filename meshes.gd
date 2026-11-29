extends RefCounted

# Добавляет треугольник с правильным направлением обхода (лицевая сторона наружу по вектору out)
static func _tri(st: SurfaceTool, a: Vector3, b: Vector3, c: Vector3, out: Vector3, ua: Vector2, ub: Vector2, uc: Vector2) -> void:
	var n := -(b - a).cross(c - a)
	if n.dot(out) < 0.0:
		var t := b
		b = c
		c = t
		var tu := ub
		ub = uc
		uc = tu
		n = -n
	n = n.normalized()
	st.set_normal(n)
	st.set_uv(ua)
	st.add_vertex(a)
	st.set_normal(n)
	st.set_uv(ub)
	st.add_vertex(b)
	st.set_normal(n)
	st.set_uv(uc)
	st.add_vertex(c)

static func trunk(st: SurfaceTool, h: float, r0: float, r1: float, segs := 8) -> void:
	for i in segs:
		var a0 := TAU * i / segs
		var a1 := TAU * (i + 1) / segs
		var p0 := Vector3(cos(a0) * r0, 0, sin(a0) * r0)
		var p1 := Vector3(cos(a1) * r0, 0, sin(a1) * r0)
		var q0 := Vector3(cos(a0) * r1, h, sin(a0) * r1)
		var q1 := Vector3(cos(a1) * r1, h, sin(a1) * r1)
		var u0 := float(i) / segs * 2.0
		var u1 := float(i + 1) / segs * 2.0
		var mid := Vector3(cos((a0 + a1) * 0.5), 0, sin((a0 + a1) * 0.5))
		_tri(st, p0, p1, q1, mid, Vector2(u0, 1), Vector2(u1, 1), Vector2(u1, 0))
		_tri(st, p0, q1, q0, mid, Vector2(u0, 1), Vector2(u1, 0), Vector2(u0, 0))

static func _cone(st: SurfaceTool, y0: float, h: float, r: float, segs: int, rng: RandomNumberGenerator) -> void:
	var apex := Vector3(rng.randf_range(-0.15, 0.15), y0 + h, rng.randf_range(-0.15, 0.15))
	var prev := Vector3.ZERO
	var first := Vector3.ZERO
	for i in segs + 1:
		var a := TAU * i / segs
		var rr := r * rng.randf_range(0.82, 1.12)
		var p := Vector3(cos(a) * rr, y0 + rng.randf_range(-0.15, 0.15), sin(a) * rr)
		if i == segs:
			p = first
		if i == 0:
			first = p
		elif true:
			var mid := (prev + p) * 0.5
			var out := Vector3(mid.x, 0.4, mid.z)
			_tri(st, prev, p, apex, out, Vector2(float(i - 1) / segs * 3.0, 1), Vector2(float(i) / segs * 3.0, 1), Vector2(float(i) / segs * 3.0 - 0.15, 0))
		prev = p

static func conifer(variant: int) -> ArrayMesh:
	var rng := RandomNumberGenerator.new()
	rng.seed = 100 + variant
	var mesh := ArrayMesh.new()
	var h := 9.0 + variant * 2.5
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	trunk(st, h * 0.9, 0.38 + variant * 0.05, 0.1, 8)
	st.commit(mesh)
	var sf := SurfaceTool.new()
	sf.begin(Mesh.PRIMITIVE_TRIANGLES)
	var layers := 6 + variant
	for i in layers:
		var f := float(i) / layers
		var y0 := h * 0.22 + f * h * 0.7
		var r := lerpf(3.0, 0.7, f) * (1.0 + variant * 0.1)
		_cone(sf, y0, h * 0.2 + 0.6, r, 9, rng)
		_cone(sf, y0 + 0.5, h * 0.18, r * 0.75, 7, rng)
	sf.commit(mesh)
	return mesh

static func log_mesh(len: float, r: float) -> ArrayMesh:
	var mesh := ArrayMesh.new()
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	trunk(st, len, r, r * 0.9, 8)
	st.commit(mesh)
	return mesh

static func rock(seed_i: int) -> ArrayMesh:
	var sm := SphereMesh.new()
	sm.radius = 1.0
	sm.height = 2.0
	sm.radial_segments = 14
	sm.rings = 8
	var arrays := sm.surface_get_arrays(0)
	var verts: PackedVector3Array = arrays[Mesh.ARRAY_VERTEX]
	var norms := PackedVector3Array()
	norms.resize(verts.size())
	var n := FastNoiseLite.new()
	n.seed = seed_i
	n.frequency = 1.4
	for i in verts.size():
		var v: Vector3 = verts[i]
		var k := 1.0 + n.get_noise_3d(v.x, v.y, v.z) * 0.45
		v *= k
		v.y *= 0.7
		verts[i] = v
		norms[i] = v.normalized()
	arrays[Mesh.ARRAY_VERTEX] = verts
	arrays[Mesh.ARRAY_NORMAL] = norms
	var mesh := ArrayMesh.new()
	mesh.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arrays)
	return mesh

static func grass_card() -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var w := 0.55
	var h := 0.8
	for k in 2:
		var dx := Vector3(w, 0, 0) if k == 0 else Vector3(0, 0, w)
		var a := -dx
		var b := dx
		var c := Vector3(0, h, 0) - dx
		var d := Vector3(0, h, 0) + dx
		var out := Vector3(0, 0, 1) if k == 0 else Vector3(1, 0, 0)
		_tri(st, a, b, d, out, Vector2(0, 1), Vector2(1, 1), Vector2(1, 0))
		_tri(st, a, d, c, out, Vector2(0, 1), Vector2(1, 0), Vector2(0, 0))
	var m := st.commit()
	return m

# Пещера: перевёрнутая (видна изнутри) сетка с шумом, с вырезанными проёмами
static func inverted(src: Mesh, disp: float, seed_i: int, doors: Array, radius: float, door_w: float, door_h: float) -> ArrayMesh:
	var arrays := src.surface_get_arrays(0)
	var verts: PackedVector3Array = arrays[Mesh.ARRAY_VERTEX]
	var norms: PackedVector3Array = arrays[Mesh.ARRAY_NORMAL]
	var idx: PackedInt32Array = arrays[Mesh.ARRAY_INDEX]
	var n := FastNoiseLite.new()
	n.seed = seed_i
	n.frequency = 0.25
	for i in verts.size():
		var v: Vector3 = verts[i]
		var nn: Vector3 = norms[i]
		var k := disp if absf(nn.y) < 0.9 else disp * 0.15
		verts[i] = v + nn * n.get_noise_3d(v.x, v.y, v.z) * k
		norms[i] = -nn
	var out_idx := PackedInt32Array()
	var t := 0
	while t < idx.size():
		var a: int = idx[t]
		var b: int = idx[t + 1]
		var c: int = idx[t + 2]
		var cen := (verts[a] + verts[b] + verts[c]) / 3.0
		var skip := false
		for d in doors:
			var dir: Vector3 = d
			var horiz := Vector3(cen.x, 0, cen.z)
			if horiz.length() > radius * 0.6 and horiz.normalized().dot(dir) > 0.0:
				var ang := horiz.normalized().angle_to(dir) * horiz.length()
				if ang < door_w and cen.y < door_h:
					skip = true
		if not skip:
			out_idx.append(a)
			out_idx.append(c)
			out_idx.append(b)
		t += 3
	arrays[Mesh.ARRAY_VERTEX] = verts
	arrays[Mesh.ARRAY_NORMAL] = norms
	arrays[Mesh.ARRAY_INDEX] = out_idx
	var mesh := ArrayMesh.new()
	mesh.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arrays)
	return mesh
