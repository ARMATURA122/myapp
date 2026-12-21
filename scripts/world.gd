extends Node3D

# Бесконечный открытый мир: холмы, сетка извилистых дорог, город рядом с центром,
# деревья и фонари. Дороги и рельеф считаются формулами (те же, что в шейдере).

const S: float = 220.0          # расстояние между дорогами
const HW: float = 6.5           # половина ширины дороги
const SHOULDER: float = 16.0    # плавный переход дороги в рельеф
const CHUNK: float = 96.0
const SEG: int = 24

var noise_low: FastNoiseLite
var noise_hi: FastNoiseLite
var terrain_mat: ShaderMaterial
var bld_mat: ShaderMaterial
var bld_mesh: BoxMesh
var tree_mesh: CylinderMesh
var tree_mat: StandardMaterial3D
var pole_mesh: CylinderMesh
var head_mesh: BoxMesh
var pole_mat: StandardMaterial3D
var head_mat: StandardMaterial3D

var chunks: Dictionary = {}
var queue: Array = []
var radius: int = 3
var last_center: Vector2i = Vector2i(99999, 99999)


func _ready() -> void:
    noise_low = FastNoiseLite.new()
    noise_low.seed = 1337
    noise_low.noise_type = FastNoiseLite.TYPE_SIMPLEX_SMOOTH
    noise_low.frequency = 0.0007
    noise_hi = FastNoiseLite.new()
    noise_hi.seed = 4242
    noise_hi.noise_type = FastNoiseLite.TYPE_SIMPLEX_SMOOTH
    noise_hi.frequency = 0.006
    noise_hi.fractal_type = FastNoiseLite.FRACTAL_FBM
    noise_hi.fractal_octaves = 3

    terrain_mat = ShaderMaterial.new()
    terrain_mat.shader = load("res://shaders/terrain.gdshader")
    terrain_mat.set_shader_parameter("S", S)
    terrain_mat.set_shader_parameter("HW", HW)

    bld_mat = ShaderMaterial.new()
    bld_mat.shader = load("res://shaders/building.gdshader")
    bld_mesh = BoxMesh.new()
    bld_mesh.size = Vector3.ONE

    tree_mesh = CylinderMesh.new()
    tree_mesh.top_radius = 0.0
    tree_mesh.bottom_radius = 2.4
    tree_mesh.height = 8.0
    tree_mesh.radial_segments = 7
    tree_mesh.rings = 1
    tree_mat = StandardMaterial3D.new()
    tree_mat.vertex_color_use_as_albedo = true
    tree_mat.roughness = 1.0

    pole_mesh = CylinderMesh.new()
    pole_mesh.top_radius = 0.1
    pole_mesh.bottom_radius = 0.14
    pole_mesh.height = 7.0
    pole_mesh.radial_segments = 6
    pole_mesh.rings = 1
    pole_mat = StandardMaterial3D.new()
    pole_mat.albedo_color = Color(0.25, 0.27, 0.3)
    pole_mat.roughness = 0.7
    head_mesh = BoxMesh.new()
    head_mesh.size = Vector3(0.45, 0.16, 1.1)
    head_mat = StandardMaterial3D.new()
    head_mat.albedo_color = Color(1.0, 0.85, 0.55)
    head_mat.emission_enabled = true
    head_mat.emission = Color(1.0, 0.8, 0.45)
    head_mat.emission_energy_multiplier = 3.0


# ------------------------------------------------------------------ формулы мира

func wig_x(z: float) -> float:
    return 22.0 * sin(z * 0.0061 + 1.3) + 9.0 * sin(z * 0.0163)


func wig_z(x: float) -> float:
    return 22.0 * sin(x * 0.0057 + 0.4) + 9.0 * sin(x * 0.017 + 2.0)


func road_dist(x: float, z: float) -> float:
    var dx: float = absf(fposmod(x - wig_x(z) + S * 0.5, S) - S * 0.5)
    var dz: float = absf(fposmod(z - wig_z(x) + S * 0.5, S) - S * 0.5)
    return minf(dx, dz)


func road_mask(d: float) -> float:
    return 1.0 - smoothstep(HW, HW + SHOULDER, d)


func height(x: float, z: float) -> float:
    var r: float = sqrt(x * x + z * z)
    var amp: float = 4.0 + 75.0 * smoothstep(350.0, 2200.0, r)
    var lo: float = noise_low.get_noise_2d(x, z) * 0.5 + 0.5
    var hi: float = noise_hi.get_noise_2d(x, z) * 0.5 + 0.5
    var hill: float = amp * (0.7 * lo + 0.3 * hi)
    var base: float = amp * 0.7 * lo + amp * 0.05 + 1.5
    var m: float = road_mask(road_dist(x, z))
    return lerpf(hill, base, m)


func set_night(n: float) -> void:
    terrain_mat.set_shader_parameter("night", n)
    bld_mat.set_shader_parameter("night", n)


func set_radius(r: int) -> void:
    radius = r
    last_center = Vector2i(99999, 99999)


# Маршрут гонки вдоль ближайшей дороги в направлении взгляда.
func make_route(p: Vector3, f: Vector3, count: int, step: float) -> Array:
    var pos := PackedVector3Array()
    var dirs := PackedVector3Array()
    if absf(f.z) >= absf(f.x):
        var k: float = roundf((p.x - wig_x(p.z)) / S)
        var s: float = signf(f.z)
        if s == 0.0:
            s = -1.0
        for i in range(count):
            var t: float = p.z + s * (60.0 + float(i) * step)
            var x: float = k * S + wig_x(t)
            pos.append(Vector3(x, height(x, t), t))
            var t2: float = t + s * 4.0
            dirs.append(Vector3(wig_x(t2) - wig_x(t), 0.0, t2 - t).normalized())
    else:
        var k2: float = roundf((p.z - wig_z(p.x)) / S)
        var s2: float = signf(f.x)
        if s2 == 0.0:
            s2 = 1.0
        for i in range(count):
            var t: float = p.x + s2 * (60.0 + float(i) * step)
            var z: float = k2 * S + wig_z(t)
            pos.append(Vector3(t, height(t, z), z))
            var t2: float = t + s2 * 4.0
            dirs.append(Vector3(t2 - t, 0.0, wig_z(t2) - wig_z(t)).normalized())
    return [pos, dirs]


# ------------------------------------------------------------------ стриминг

func build_all(p: Vector3) -> void:
    var pc := Vector2i(floori(p.x / CHUNK), floori(p.z / CHUNK))
    last_center = pc
    for dz in range(-radius, radius + 1):
        for dx in range(-radius, radius + 1):
            build_chunk(pc.x + dx, pc.y + dz)


func update_stream(p: Vector3) -> void:
    var pc := Vector2i(floori(p.x / CHUNK), floori(p.z / CHUNK))
    if pc != last_center:
        last_center = pc
        queue.clear()
        for dz in range(-radius, radius + 1):
            for dx in range(-radius, radius + 1):
                var k := Vector2i(pc.x + dx, pc.y + dz)
                if not chunks.has(k):
                    queue.append(k)
        queue.sort_custom(func(a: Vector2i, b: Vector2i) -> bool:
            return (a - pc).length_squared() < (b - pc).length_squared())
        var rm: Array = []
        for key in chunks.keys():
            var kk: Vector2i = key
            if absi(kk.x - pc.x) > radius + 1 or absi(kk.y - pc.y) > radius + 1:
                rm.append(kk)
        for kk in rm:
            var node: Node = chunks[kk]
            node.queue_free()
            chunks.erase(kk)
    if queue.size() > 0:
        var k2: Vector2i = queue.pop_front()
        if not chunks.has(k2):
            build_chunk(k2.x, k2.y)


func _mm(mesh: Mesh, count: int, mat: Material, colors: bool) -> MultiMeshInstance3D:
    var mm := MultiMesh.new()
    mm.transform_format = MultiMesh.TRANSFORM_3D
    mm.use_colors = colors
    mm.mesh = mesh
    mm.instance_count = count
    var mi := MultiMeshInstance3D.new()
    mi.multimesh = mm
    mi.material_override = mat
    return mi


func build_chunk(cx: int, cz: int) -> void:
    var key := Vector2i(cx, cz)
    if chunks.has(key):
        return
    var ox: float = float(cx) * CHUNK
    var oz: float = float(cz) * CHUNK
    var n: int = SEG + 3
    var step: float = CHUNK / float(SEG)

    # сетка высот с запасом в 1 клетку для нормалей
    var hg := PackedFloat32Array()
    hg.resize(n * n)
    for j in range(n):
        for i in range(n):
            hg[j * n + i] = height(ox + float(i - 1) * step, oz + float(j - 1) * step)

    var verts := PackedVector3Array()
    var norms := PackedVector3Array()
    var idx := PackedInt32Array()
    for j in range(SEG + 1):
        for i in range(SEG + 1):
            var gi: int = i + 1
            var gj: int = j + 1
            var h: float = hg[gj * n + gi]
            verts.append(Vector3(float(i) * step, h, float(j) * step))
            var hl: float = hg[gj * n + gi - 1]
            var hr: float = hg[gj * n + gi + 1]
            var hd: float = hg[(gj - 1) * n + gi]
            var hu: float = hg[(gj + 1) * n + gi]
            norms.append(Vector3(hl - hr, 2.0 * step, hd - hu).normalized())
    for j in range(SEG):
        for i in range(SEG):
            var a: int = j * (SEG + 1) + i
            var b: int = a + 1
            var c: int = a + (SEG + 1)
            var d: int = c + 1
            idx.append(a)
            idx.append(b)
            idx.append(c)
            idx.append(b)
            idx.append(d)
            idx.append(c)

    var arrays: Array = []
    arrays.resize(Mesh.ARRAY_MAX)
    arrays[Mesh.ARRAY_VERTEX] = verts
    arrays[Mesh.ARRAY_NORMAL] = norms
    arrays[Mesh.ARRAY_INDEX] = idx
    var mesh := ArrayMesh.new()
    mesh.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arrays)

    var cn := Node3D.new()
    cn.position = Vector3(ox, 0.0, oz)

    var mi := MeshInstance3D.new()
    mi.mesh = mesh
    mi.material_override = terrain_mat
    mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
    cn.add_child(mi)

    var tbody := StaticBody3D.new()
    var tcs := CollisionShape3D.new()
    var shape: ConcavePolygonShape3D = mesh.create_trimesh_shape()
    shape.backface_collision = true
    tcs.shape = shape
    tbody.add_child(tcs)
    cn.add_child(tbody)

    var rng := RandomNumberGenerator.new()
    rng.seed = absi(hash(key)) + 7
    var mx: float = ox + CHUNK * 0.5
    var mz: float = oz + CHUNK * 0.5
    var city: float = 1.0 - smoothstep(450.0, 1000.0, sqrt(mx * mx + mz * mz))

    # ---- здания ----
    var blds: Array = []
    var placed: Array = []
    if city > 0.05:
        var tries: int = int(14.0 * city) + 2
        for t in range(tries):
            var sx: float = rng.randf_range(14.0, 30.0)
            var sz: float = rng.randf_range(14.0, 30.0)
            var lx: float = rng.randf_range(sx * 0.5 + 2.0, CHUNK - sx * 0.5 - 2.0)
            var lz: float = rng.randf_range(sz * 0.5 + 2.0, CHUNK - sz * 0.5 - 2.0)
            var wx: float = ox + lx
            var wz: float = oz + lz
            var need: float = HW + 7.0 + maxf(sx, sz) * 0.5
            if road_dist(wx, wz) < need:
                continue
            if road_dist(wx - sx * 0.5, wz - sz * 0.5) < HW + 5.0 or road_dist(wx + sx * 0.5, wz + sz * 0.5) < HW + 5.0:
                continue
            if road_dist(wx - sx * 0.5, wz + sz * 0.5) < HW + 5.0 or road_dist(wx + sx * 0.5, wz - sz * 0.5) < HW + 5.0:
                continue
            var rect := Rect2(lx - sx * 0.5 - 3.0, lz - sz * 0.5 - 3.0, sx + 6.0, sz + 6.0)
            var overlap: bool = false
            for q in placed:
                var qr: Rect2 = q
                if rect.intersects(qr):
                    overlap = true
                    break
            if overlap:
                continue
            placed.append(rect)
            var hmax: float = 22.0 + 110.0 * city * city
            var bh: float = rng.randf_range(16.0, hmax)
            var gy: float = minf(height(wx, wz), minf(height(wx - sx * 0.5, wz - sz * 0.5), minf(height(wx + sx * 0.5, wz + sz * 0.5), minf(height(wx - sx * 0.5, wz + sz * 0.5), height(wx + sx * 0.5, wz - sz * 0.5)))))
            var col := Color.from_hsv(rng.randf(), rng.randf_range(0.0, 0.18), rng.randf_range(0.35, 0.68))
            blds.append([lx, gy, lz, sx, bh, sz, col])

    if blds.size() > 0:
        var bmi: MultiMeshInstance3D = _mm(bld_mesh, blds.size(), bld_mat, true)
        var bbody := StaticBody3D.new()
        bbody.add_to_group("solid")
        for i in range(blds.size()):
            var b: Array = blds[i]
            var lx2: float = b[0]
            var gy2: float = b[1]
            var lz2: float = b[2]
            var sx2: float = b[3]
            var bh2: float = b[4]
            var sz2: float = b[5]
            var c2: Color = b[6]
            var full: float = bh2 + 6.0
            var cy: float = gy2 - 6.0 + full * 0.5
            bmi.multimesh.set_instance_transform(i, Transform3D(Basis.from_scale(Vector3(sx2, full, sz2)), Vector3(lx2, cy, lz2)))
            bmi.multimesh.set_instance_color(i, c2)
            var bcs := CollisionShape3D.new()
            var bs := BoxShape3D.new()
            bs.size = Vector3(sx2, full, sz2)
            bcs.shape = bs
            bcs.position = Vector3(lx2, cy, lz2)
            bbody.add_child(bcs)
        cn.add_child(bmi)
        cn.add_child(bbody)

    # ---- деревья ----
    if city < 0.85:
        var tcount: int = int(34.0 * (1.0 - city))
        var tpos: Array = []
        for t in range(tcount * 2):
            if tpos.size() >= tcount:
                break
            var lx: float = rng.randf_range(2.0, CHUNK - 2.0)
            var lz: float = rng.randf_range(2.0, CHUNK - 2.0)
            var wx: float = ox + lx
            var wz: float = oz + lz
            if road_dist(wx, wz) < HW + SHOULDER + 2.0:
                continue
            var gy: float = height(wx, wz)
            if gy > 66.0:
                continue
            tpos.append([lx, gy, lz, rng.randf_range(0.7, 1.6), rng.randf()])
        if tpos.size() > 0:
            var tmi: MultiMeshInstance3D = _mm(tree_mesh, tpos.size(), tree_mat, true)
            tmi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
            for i in range(tpos.size()):
                var tp: Array = tpos[i]
                var sc: float = tp[3]
                var g: float = tp[1]
                tmi.multimesh.set_instance_transform(i, Transform3D(Basis.from_scale(Vector3(sc, sc, sc)), Vector3(tp[0], g + 4.0 * sc - 0.2, tp[2])))
                tmi.multimesh.set_instance_color(i, Color.from_hsv(0.27 + 0.07 * float(tp[4]), 0.55, 0.20 + 0.15 * float(tp[4])))
            cn.add_child(tmi)

    # ---- фонари ----
    var posts: Array = []
    if city > 0.25:
        var kmin: int = floori((ox - 45.0) / S)
        var kmax: int = ceili((ox + CHUNK + 45.0) / S)
        for k in range(kmin, kmax + 1):
            var s: float = 0.0
            while s < CHUNK:
                var zz: float = oz + s
                for side in range(2):
                    var sd: float = -1.0 if side == 0 else 1.0
                    var xx: float = float(k) * S + wig_x(zz) + sd * (HW + 1.6)
                    if xx >= ox and xx < ox + CHUNK and road_dist(xx, zz) > HW + 0.9:
                        posts.append(Vector3(xx - ox, height(xx, zz), zz - oz))
                s += 36.0
        var lmin: int = floori((oz - 45.0) / S)
        var lmax: int = ceili((oz + CHUNK + 45.0) / S)
        for k in range(lmin, lmax + 1):
            var s2: float = 0.0
            while s2 < CHUNK:
                var xx2: float = ox + s2
                for side in range(2):
                    var sd2: float = -1.0 if side == 0 else 1.0
                    var zz2: float = float(k) * S + wig_z(xx2) + sd2 * (HW + 1.6)
                    if zz2 >= oz and zz2 < oz + CHUNK and road_dist(xx2, zz2) > HW + 0.9:
                        posts.append(Vector3(xx2 - ox, height(xx2, zz2), zz2 - oz))
                s2 += 36.0
    if posts.size() > 0:
        var pmi: MultiMeshInstance3D = _mm(pole_mesh, posts.size(), pole_mat, false)
        var hmi: MultiMeshInstance3D = _mm(head_mesh, posts.size(), head_mat, false)
        pmi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
        hmi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
        for i in range(posts.size()):
            var pp: Vector3 = posts[i]
            pmi.multimesh.set_instance_transform(i, Transform3D(Basis(), pp + Vector3(0.0, 3.5, 0.0)))
            hmi.multimesh.set_instance_transform(i, Transform3D(Basis(), pp + Vector3(0.0, 7.0, 0.0)))
        cn.add_child(pmi)
        cn.add_child(hmi)

    add_child(cn)
    chunks[key] = cn
