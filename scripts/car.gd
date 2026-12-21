extends VehicleBody3D

const CarMesh = preload("res://scripts/car_mesh.gd")
const ENGINE_POWER: float = 4500.0

signal drift_banked(points: float, combo: float)
signal crashed(speed: float)

# --- ввод ---
var in_throttle: float = 0.0
var in_brake: float = 0.0
var in_steer: float = 0.0      # +1 = влево
var in_drift: bool = false
var in_nitro: bool = false

# --- тюнинг ---
var engine_mult: float = 1.0
var grip_mult: float = 1.0
var nitro_level: int = 0

# --- состояние ---
var speed_kmh: float = 0.0
var fwd_speed: float = 0.0
var slip_angle: float = 0.0
var gear: int = 1
var rpm_norm: float = 0.2
var nitro: float = 1.0
var nitro_on: bool = false
var drifting: bool = false
var drift_points: float = 0.0
var drift_combo: float = 1.0
var drift_time: float = 0.0
var drift_grace: float = 0.0
var skid_amount: float = 0.0
var in_air: bool = false

var steer_cur: float = 0.0
var grip_r_cur: float = 8.6
var flipped_timer: float = 0.0
var crash_cooldown: float = 0.0

var wheels: Array = []
var front_wheels: Array = []
var rear_wheels: Array = []
var body_mat: StandardMaterial3D
var tail_mat: StandardMaterial3D
var head_mat: StandardMaterial3D
var head_lights: Array = []
var glow_light: OmniLight3D
var smoke: Array = []
var flames: Array = []

var skid_root: Node3D
var skid_pool: Array = []
var skid_idx: int = 0
var skid_has: Array = [false, false]
var skid_last: Array = [Vector3.ZERO, Vector3.ZERO]
const SKID_POOL: int = 160

static var _soft_tex: GradientTexture2D = null


func _ready() -> void:
    mass = 1000.0
    center_of_mass_mode = RigidBody3D.CENTER_OF_MASS_MODE_CUSTOM
    center_of_mass = Vector3(0.0, 0.1, 0.0)
    linear_damp = 0.03
    angular_damp = 1.0
    can_sleep = false
    contact_monitor = true
    max_contacts_reported = 4
    continuous_cd = true

    var cs := CollisionShape3D.new()
    var box := BoxShape3D.new()
    box.size = Vector3(1.9, 0.6, 4.2)
    cs.shape = box
    cs.position = Vector3(0.0, 0.5, 0.0)
    add_child(cs)

    _build_wheels()
    _build_visual()
    _build_fx()
    body_entered.connect(_on_body_entered)


# ------------------------------------------------------------------ сборка

func _build_wheels() -> void:
    var defs: Array = [
        [Vector3(-0.98, 0.42, -1.35), true],
        [Vector3(0.98, 0.42, -1.35), true],
        [Vector3(-0.98, 0.42, 1.30), false],
        [Vector3(0.98, 0.42, 1.30), false],
    ]
    for d in defs:
        var pos: Vector3 = d[0]
        var front: bool = d[1]
        var w := VehicleWheel3D.new()
        w.position = pos
        w.use_as_steering = front
        w.use_as_traction = not front
        w.wheel_radius = 0.35
        w.wheel_rest_length = 0.18
        w.suspension_travel = 0.25
        w.suspension_stiffness = 55.0
        w.suspension_max_force = 14000.0
        w.damping_compression = 0.85
        w.damping_relaxation = 1.0
        w.wheel_friction_slip = 9.0
        w.wheel_roll_influence = 0.08
        add_child(w)
        wheels.append(w)
        if front:
            front_wheels.append(w)
        else:
            rear_wheels.append(w)
        _add_wheel_visual(w)


func _add_wheel_visual(w: VehicleWheel3D) -> void:
    var tire_mat := StandardMaterial3D.new()
    tire_mat.albedo_color = Color(0.04, 0.04, 0.045)
    tire_mat.roughness = 0.9
    var rim_mat := StandardMaterial3D.new()
    rim_mat.albedo_color = Color(0.75, 0.78, 0.82)
    rim_mat.metallic = 0.9
    rim_mat.roughness = 0.25

    var tire := MeshInstance3D.new()
    var tm := CylinderMesh.new()
    tm.top_radius = 0.35
    tm.bottom_radius = 0.35
    tm.height = 0.30
    tm.radial_segments = 20
    tm.rings = 1
    tire.mesh = tm
    tire.material_override = tire_mat
    tire.rotation_degrees = Vector3(0.0, 0.0, 90.0)
    w.add_child(tire)

    var rim := MeshInstance3D.new()
    var rm := CylinderMesh.new()
    rm.top_radius = 0.22
    rm.bottom_radius = 0.22
    rm.height = 0.32
    rm.radial_segments = 12
    rm.rings = 1
    rim.mesh = rm
    rim.material_override = rim_mat
    rim.rotation_degrees = Vector3(0.0, 0.0, 90.0)
    w.add_child(rim)


func _box(size: Vector3, pos: Vector3, mat: Material) -> MeshInstance3D:
    var mi := MeshInstance3D.new()
    var bm := BoxMesh.new()
    bm.size = size
    mi.mesh = bm
    mi.material_override = mat
    mi.position = pos
    add_child(mi)
    return mi


func _emit_mat(c: Color, energy: float) -> StandardMaterial3D:
    var m := StandardMaterial3D.new()
    m.albedo_color = c
    m.emission_enabled = true
    m.emission = c
    m.emission_energy_multiplier = energy
    return m


func _build_visual() -> void:
    body_mat = StandardMaterial3D.new()
    body_mat.albedo_color = Color(0.85, 0.08, 0.1)
    body_mat.metallic = 0.65
    body_mat.roughness = 0.22
    body_mat.clearcoat_enabled = true
    body_mat.clearcoat = 1.0
    body_mat.clearcoat_roughness = 0.05

    var body := MeshInstance3D.new()
    body.mesh = CarMesh.build_body()
    body.material_override = body_mat
    add_child(body)

    var glass := StandardMaterial3D.new()
    glass.albedo_color = Color(0.02, 0.03, 0.04)
    glass.metallic = 0.9
    glass.roughness = 0.06
    var cabin := MeshInstance3D.new()
    cabin.mesh = CarMesh.build_cabin()
    cabin.material_override = glass
    add_child(cabin)

    _box(Vector3(1.1, 0.03, 0.9), Vector3(0.0, 1.185, 0.4), body_mat)
    # спойлер
    var dark := StandardMaterial3D.new()
    dark.albedo_color = Color(0.03, 0.03, 0.035)
    dark.roughness = 0.5
    _box(Vector3(1.7, 0.05, 0.45), Vector3(0.0, 1.0, 1.95), dark)
    _box(Vector3(0.06, 0.26, 0.3), Vector3(-0.6, 0.87, 1.95), dark)
    _box(Vector3(0.06, 0.26, 0.3), Vector3(0.6, 0.87, 1.95), dark)
    # нижний обвес
    _box(Vector3(1.9, 0.06, 0.5), Vector3(0.0, 0.2, -2.1), dark)

    head_mat = _emit_mat(Color(0.85, 0.92, 1.0), 2.5)
    _box(Vector3(0.38, 0.1, 0.05), Vector3(-0.62, 0.5, -2.1), head_mat)
    _box(Vector3(0.38, 0.1, 0.05), Vector3(0.62, 0.5, -2.1), head_mat)
    tail_mat = _emit_mat(Color(1.0, 0.05, 0.05), 1.2)
    _box(Vector3(1.5, 0.09, 0.05), Vector3(0.0, 0.58, 2.19), tail_mat)

    for sx in [-1.0, 1.0]:
        var s := SpotLight3D.new()
        s.position = Vector3(0.62 * sx, 0.55, -2.15)
        s.rotation_degrees = Vector3(-3.0, 0.0, 0.0)
        s.spot_range = 55.0
        s.spot_angle = 28.0
        s.light_energy = 0.0
        add_child(s)
        head_lights.append(s)

    glow_light = OmniLight3D.new()
    glow_light.position = Vector3(0.0, 0.0, 0.0)
    glow_light.omni_range = 5.5
    glow_light.light_color = Color(0.25, 0.5, 1.0)
    glow_light.light_energy = 0.0
    add_child(glow_light)


func _soft_texture() -> GradientTexture2D:
    if _soft_tex == null:
        var g := Gradient.new()
        g.offsets = PackedFloat32Array([0.0, 1.0])
        g.colors = PackedColorArray([Color(1, 1, 1, 1), Color(1, 1, 1, 0)])
        var t := GradientTexture2D.new()
        t.gradient = g
        t.fill = GradientTexture2D.FILL_RADIAL
        t.fill_from = Vector2(0.5, 0.5)
        t.fill_to = Vector2(0.5, 0.0)
        t.width = 64
        t.height = 64
        _soft_tex = t
    return _soft_tex


func _particle_mesh(additive: bool) -> QuadMesh:
    var m := StandardMaterial3D.new()
    m.albedo_texture = _soft_texture()
    m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
    m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
    m.billboard_mode = BaseMaterial3D.BILLBOARD_ENABLED
    m.vertex_color_use_as_albedo = true
    if additive:
        m.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
    var q := QuadMesh.new()
    q.size = Vector2(1.0, 1.0)
    q.material = m
    return q


func _make_smoke(pos: Vector3) -> CPUParticles3D:
    var p := CPUParticles3D.new()
    p.position = pos
    p.amount = 36
    p.lifetime = 1.1
    p.emitting = false
    p.local_coords = false
    p.direction = Vector3(0.0, 1.0, 0.0)
    p.spread = 35.0
    p.gravity = Vector3(0.0, 0.8, 0.0)
    p.initial_velocity_min = 0.6
    p.initial_velocity_max = 1.8
    p.scale_amount_min = 1.4
    p.scale_amount_max = 2.6
    var curve := Curve.new()
    curve.add_point(Vector2(0.0, 0.4))
    curve.add_point(Vector2(1.0, 1.6))
    p.scale_amount_curve = curve
    var ramp := Gradient.new()
    ramp.offsets = PackedFloat32Array([0.0, 0.15, 1.0])
    ramp.colors = PackedColorArray([Color(0.9, 0.9, 0.9, 0.0), Color(0.85, 0.85, 0.85, 0.5), Color(0.7, 0.7, 0.7, 0.0)])
    p.color_ramp = ramp
    p.mesh = _particle_mesh(false)
    add_child(p)
    return p


func _make_flame(pos: Vector3) -> CPUParticles3D:
    var p := CPUParticles3D.new()
    p.position = pos
    p.amount = 24
    p.lifetime = 0.28
    p.emitting = false
    p.local_coords = false
    p.direction = Vector3(0.0, 0.0, 1.0)
    p.spread = 5.0
    p.gravity = Vector3.ZERO
    p.initial_velocity_min = 7.0
    p.initial_velocity_max = 10.0
    p.scale_amount_min = 0.35
    p.scale_amount_max = 0.7
    var ramp := Gradient.new()
    ramp.offsets = PackedFloat32Array([0.0, 0.5, 1.0])
    ramp.colors = PackedColorArray([Color(1.0, 0.95, 0.7, 0.9), Color(1.0, 0.45, 0.1, 0.7), Color(0.2, 0.4, 1.0, 0.0)])
    p.color_ramp = ramp
    p.mesh = _particle_mesh(true)
    add_child(p)
    return p


func _build_fx() -> void:
    smoke.append(_make_smoke(Vector3(-0.98, 0.1, 1.3)))
    smoke.append(_make_smoke(Vector3(0.98, 0.1, 1.3)))
    flames.append(_make_flame(Vector3(-0.45, 0.3, 2.25)))
    flames.append(_make_flame(Vector3(0.45, 0.3, 2.25)))

    skid_root = Node3D.new()
    var skid_mat := StandardMaterial3D.new()
    skid_mat.albedo_color = Color(0.0, 0.0, 0.0, 0.55)
    skid_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
    skid_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
    var plane := PlaneMesh.new()
    plane.size = Vector2(0.3, 1.0)
    plane.material = skid_mat
    for i in range(SKID_POOL):
        var mi := MeshInstance3D.new()
        mi.mesh = plane
        mi.visible = false
        mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
        skid_root.add_child(mi)
        skid_pool.append(mi)
    get_parent().add_child.call_deferred(skid_root)


# ------------------------------------------------------------------ API

func set_paint(c: Color) -> void:
    if body_mat != null:
        body_mat.albedo_color = c


func set_night(n: float) -> void:
    for l in head_lights:
        l.light_energy = 3.0 * n
    glow_light.light_energy = 1.6 * n
    head_mat.emission_energy_multiplier = 1.2 + 2.5 * n


func reset_upright(pos: Vector3, dir: Vector3) -> void:
    var f := Vector3(dir.x, 0.0, dir.z)
    if f.length() < 0.1:
        f = Vector3(0.0, 0.0, -1.0)
    f = f.normalized()
    global_transform = Transform3D(Basis.looking_at(f, Vector3.UP), pos)
    linear_velocity = Vector3.ZERO
    angular_velocity = Vector3.ZERO
    steer_cur = 0.0
    flipped_timer = 0.0
    _lose_drift()


func _lose_drift() -> void:
    drift_points = 0.0
    drift_time = 0.0
    drift_combo = 1.0
    drift_grace = 0.0


func _on_body_entered(body: Node) -> void:
    if crash_cooldown > 0.0:
        return
    if body.is_in_group("solid") and linear_velocity.length() > 7.0:
        crash_cooldown = 0.6
        _lose_drift()
        emit_signal("crashed", linear_velocity.length())


# ------------------------------------------------------------------ физика

func _physics_process(delta: float) -> void:
    var bas: Basis = global_transform.basis
    var fwd: Vector3 = -bas.z
    var vel: Vector3 = linear_velocity
    var speed: float = vel.length()
    fwd_speed = vel.dot(fwd)
    speed_kmh = speed * 3.6
    var lv: Vector3 = bas.inverse() * vel
    slip_angle = 0.0
    if fwd_speed > 2.0:
        slip_angle = atan2(lv.x, -lv.z)

    var contact: int = 0
    for w in wheels:
        if w.is_in_contact():
            contact += 1
    in_air = contact == 0
    crash_cooldown = maxf(0.0, crash_cooldown - delta)

    # ---- газ / тормоз ----
    var eng: float = 0.0
    var brk: float = 0.0
    var pc: float = clampf(1.0 - speed / 95.0, 0.12, 1.0)
    if in_throttle > 0.01:
        eng = in_throttle * ENGINE_POWER * engine_mult * pc
    if in_brake > 0.01:
        if in_throttle > 0.3 and fwd_speed > 2.0:
            brk = in_brake * 8.0
            eng *= 0.8
        elif fwd_speed > 2.0:
            brk = in_brake * 28.0
            eng = 0.0
        elif in_throttle < 0.01:
            eng = -in_brake * 2600.0 * pc

    # ---- нитро ----
    nitro_on = in_nitro and nitro > 0.02 and in_throttle > 0.1 and not in_air
    if nitro_on:
        eng = maxf(eng, ENGINE_POWER * engine_mult * 0.6) * 1.75
        nitro = maxf(0.0, nitro - delta * 0.22 / (1.0 + 0.25 * float(nitro_level)))
        apply_central_force(fwd * 2500.0)
    elif drifting:
        nitro = minf(1.0, nitro + delta * 0.10)
    else:
        nitro = minf(1.0, nitro + delta * 0.015)

    engine_force = eng
    brake = brk

    # ---- дрифт ----
    var was: bool = drifting
    var thr: float = deg_to_rad(10.0) if was else deg_to_rad(15.0)
    drifting = speed > 9.0 and fwd_speed > 3.0 and absf(slip_angle) > thr and not in_air

    var slide: float = clampf(absf(in_steer) * speed / 32.0, 0.0, 1.0)
    var g_r: float = 8.6 * grip_mult
    var g_f: float = 9.4 * grip_mult
    g_r = lerpf(g_r, 5.6 * grip_mult, slide * 0.55)
    if in_drift and speed > 6.0:
        g_r = 2.5 * grip_mult
        g_f = 8.2 * grip_mult
    elif drifting:
        g_r = maxf(g_r, (3.4 + in_throttle * 1.2) * grip_mult)
    grip_r_cur = lerpf(grip_r_cur, g_r, clampf(delta * 7.0, 0.0, 1.0))
    for w in rear_wheels:
        w.wheel_friction_slip = grip_r_cur
    for w in front_wheels:
        w.wheel_friction_slip = g_f

    # ---- руль ----
    var max_steer: float = lerpf(0.55, 0.16, clampf(speed / 55.0, 0.0, 1.0))
    if drifting or in_drift:
        max_steer = maxf(max_steer, 0.42)
    var target: float = in_steer * max_steer
    if speed > 8.0 and fwd_speed > 0.0:
        var vh := Vector3(vel.x, 0.0, vel.z)
        var fh := Vector3(fwd.x, 0.0, fwd.z)
        if vh.length() > 1.0 and fh.length() > 0.1:
            var ang: float = fh.normalized().signed_angle_to(vh.normalized(), Vector3.UP)
            var gain: float = 0.85 if drifting else 0.25
            target += clampf(ang, -0.6, 0.6) * gain
    target = clampf(target, -0.62, 0.62)
    var rate: float = 3.4 if absf(in_steer) > 0.01 else 5.5
    steer_cur = move_toward(steer_cur, target, delta * rate)
    steering = steer_cur

    # ---- вращающий момент для дрифта ----
    if not in_air and speed > 8.0:
        if in_drift:
            apply_torque(Vector3.UP * in_steer * 5200.0 * clampf(speed / 25.0, 0.0, 1.2))
        elif drifting:
            apply_torque(Vector3.UP * in_steer * 1800.0)

    # ---- аэродинамика ----
    apply_central_force(-bas.y * speed * speed * 0.8)
    apply_central_force(-vel * speed * 0.9)
    if in_air:
        angular_damp = 3.0
        apply_torque(bas.y.cross(Vector3.UP) * 2500.0)
    else:
        angular_damp = 1.0

    # ---- очки дрифта ----
    if drifting:
        drift_time += delta
        drift_grace = 0.0
        drift_combo = minf(6.0, 1.0 + floorf(drift_time / 2.5) * 0.5)
        drift_points += absf(rad_to_deg(slip_angle)) * speed * 0.12 * drift_combo * delta
    elif drift_points > 0.0:
        drift_grace += delta
        if drift_grace > 1.0:
            emit_signal("drift_banked", drift_points, drift_combo)
            _lose_drift()
    else:
        drift_time = 0.0

    # ---- переворот ----
    if bas.y.dot(Vector3.UP) < 0.4 and speed < 6.0:
        flipped_timer += delta
        if flipped_timer > 2.2:
            reset_upright(global_position + Vector3(0.0, 1.5, 0.0), fwd)
    else:
        flipped_timer = 0.0

    # ---- обороты и коробка ----
    var gl: float = 52.0
    var g: int = clampi(int(speed_kmh / gl), 0, 5)
    gear = g + 1
    var fr: float = clampf((speed_kmh - float(g) * gl) / gl, 0.0, 1.0)
    var tgt: float = 0.18 + 0.82 * fr * (0.55 + 0.45 * in_throttle)
    rpm_norm = lerpf(rpm_norm, tgt, clampf(delta * 10.0, 0.0, 1.0))

    _update_fx(delta, speed)


func _update_fx(_delta: float, speed: float) -> void:
    skid_amount = 0.0
    var idx: int = 0
    for w in rear_wheels:
        var sk: bool = false
        if w.is_in_contact() and speed > 5.0:
            sk = w.get_skidinfo() < 0.6 or (drifting and speed > 8.0)
        smoke[idx].emitting = sk
        if sk:
            skid_amount = 1.0
            _skid_mark(idx, w)
        else:
            skid_has[idx] = false
        idx += 1
    for f in flames:
        f.emitting = nitro_on
    tail_mat.emission_energy_multiplier = 4.0 if in_brake > 0.1 else 1.2


func _skid_mark(i: int, w: Node3D) -> void:
    var up: Vector3 = global_transform.basis.y
    var p: Vector3 = w.global_position - up * 0.35
    if not skid_has[i]:
        skid_has[i] = true
        skid_last[i] = p
        return
    var last: Vector3 = skid_last[i]
    var seg: Vector3 = p - last
    var seg_len: float = seg.length()
    if seg_len > 6.0:
        skid_last[i] = p
        return
    if seg_len < 0.5:
        return
    var dir: Vector3 = seg / seg_len
    var xa: Vector3 = up.cross(dir).normalized()
    var mi: MeshInstance3D = skid_pool[skid_idx]
    skid_idx = (skid_idx + 1) % SKID_POOL
    mi.global_transform = Transform3D(Basis(xa, up, dir * (seg_len + 0.12)), (last + p) * 0.5 + up * 0.04)
    mi.visible = true
    skid_last[i] = p
