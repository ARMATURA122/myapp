extends Node3D

# Транспорт на дорогах: машины едут по правой полосе по формулам дорог
# и сталкиваются с игроком (AnimatableBody3D).

const COUNT: int = 12

var world = null
var player = null
var cars: Array = []

class TCar:
    var node: AnimatableBody3D
    var axis: int = 0      # 0 = дорога вдоль Z, 1 = вдоль X
    var k: int = 0
    var t: float = 0.0
    var dir: float = 1.0
    var spd: float = 15.0
    var lane: float = 3.0


func _ready() -> void:
    for i in range(COUNT):
        var c := TCar.new()
        c.node = _make_car()
        add_child(c.node)
        cars.append(c)
        _respawn(c, true)


func _make_car() -> AnimatableBody3D:
    var body := AnimatableBody3D.new()
    body.sync_to_physics = true
    body.add_to_group("solid")
    var cs := CollisionShape3D.new()
    var bs := BoxShape3D.new()
    bs.size = Vector3(1.8, 1.3, 4.2)
    cs.shape = bs
    cs.position = Vector3(0.0, 0.75, 0.0)
    body.add_child(cs)

    var col := Color.from_hsv(randf(), randf_range(0.0, 0.7), randf_range(0.25, 0.85))
    var paint := StandardMaterial3D.new()
    paint.albedo_color = col
    paint.metallic = 0.5
    paint.roughness = 0.35
    var glass := StandardMaterial3D.new()
    glass.albedo_color = Color(0.03, 0.04, 0.05)
    glass.metallic = 0.8
    glass.roughness = 0.1

    var b1 := MeshInstance3D.new()
    var m1 := BoxMesh.new()
    m1.size = Vector3(1.8, 0.65, 4.2)
    b1.mesh = m1
    b1.material_override = paint
    b1.position = Vector3(0.0, 0.62, 0.0)
    body.add_child(b1)

    var b2 := MeshInstance3D.new()
    var m2 := BoxMesh.new()
    m2.size = Vector3(1.55, 0.55, 2.1)
    b2.mesh = m2
    b2.material_override = glass
    b2.position = Vector3(0.0, 1.2, 0.3)
    body.add_child(b2)

    var tail := StandardMaterial3D.new()
    tail.albedo_color = Color(1.0, 0.05, 0.05)
    tail.emission_enabled = true
    tail.emission = Color(1.0, 0.05, 0.05)
    tail.emission_energy_multiplier = 2.0
    var t1 := MeshInstance3D.new()
    var tm := BoxMesh.new()
    tm.size = Vector3(1.5, 0.12, 0.06)
    t1.mesh = tm
    t1.material_override = tail
    t1.position = Vector3(0.0, 0.8, 2.12)
    body.add_child(t1)

    var head := StandardMaterial3D.new()
    head.albedo_color = Color(1.0, 0.95, 0.8)
    head.emission_enabled = true
    head.emission = Color(1.0, 0.95, 0.8)
    head.emission_energy_multiplier = 2.0
    var h1 := MeshInstance3D.new()
    var hm := BoxMesh.new()
    hm.size = Vector3(1.4, 0.12, 0.06)
    h1.mesh = hm
    h1.material_override = head
    h1.position = Vector3(0.0, 0.75, -2.12)
    body.add_child(h1)
    return body


func _pos(c: TCar, t: float) -> Vector3:
    var x: float
    var z: float
    if c.axis == 0:
        x = float(c.k) * world.S + world.wig_x(t) - c.dir * c.lane
        z = t
    else:
        x = t
        z = float(c.k) * world.S + world.wig_z(t) + c.dir * c.lane
    return Vector3(x, world.height(x, z), z)


func _respawn(c: TCar, anywhere: bool) -> void:
    var pp: Vector3 = Vector3.ZERO
    if player != null:
        pp = player.global_position
    for attempt in range(6):
        c.axis = randi() % 2
        c.dir = 1.0 if randf() < 0.5 else -1.0
        c.spd = randf_range(13.0, 22.0)
        if c.axis == 0:
            c.k = int(roundf((pp.x - world.wig_x(pp.z)) / world.S)) + randi_range(-1, 1)
            c.t = pp.z + randf_range(-240.0, 240.0)
        else:
            c.k = int(roundf((pp.z - world.wig_z(pp.x)) / world.S)) + randi_range(-1, 1)
            c.t = pp.x + randf_range(-240.0, 240.0)
        var p: Vector3 = _pos(c, c.t)
        if Vector2(p.x - pp.x, p.z - pp.z).length() > 100.0:
            break
    _apply(c)


func _apply(c: TCar) -> void:
    var p: Vector3 = _pos(c, c.t)
    var ahead: Vector3 = _pos(c, c.t + c.dir * 3.0)
    var d: Vector3 = ahead - p
    d.y = 0.0
    if d.length() < 0.01:
        d = Vector3(0.0, 0.0, -1.0)
    var look: Basis = Basis.looking_at(d.normalized(), Vector3.UP)
    c.node.global_transform = Transform3D(look, p + Vector3(0.0, 0.05, 0.0))


func _physics_process(delta: float) -> void:
    if world == null or player == null:
        return
    var pp: Vector3 = player.global_position
    for c in cars:
        c.t += c.dir * c.spd * delta
        _apply(c)
        var gp: Vector3 = c.node.global_position
        if Vector2(gp.x - pp.x, gp.z - pp.z).length() > 320.0:
            _respawn(c, false)
