extends Node3D

const CarScript = preload("res://scripts/car.gd")
const WorldScript = preload("res://scripts/world.gd")
const TrafficScript = preload("res://scripts/traffic.gd")
const HudScript = preload("res://scripts/hud.gd")
const AudioScript = preload("res://scripts/audio.gd")

const SAVE_PATH: String = "user://nightdrift.cfg"
const DAY_LEN: float = 480.0
const PAINTS: Array = [
    Color(0.85, 0.08, 0.10), Color(0.10, 0.35, 0.95), Color(0.95, 0.75, 0.05),
    Color(0.10, 0.80, 0.45), Color(0.90, 0.90, 0.92), Color(0.55, 0.15, 0.90), Color(0.05, 0.05, 0.07)
]
const TIMES: Array = [0.30, 0.50, 0.73, 0.95]
const TIME_NAMES: Array = ["Утро", "День", "Закат", "Ночь"]
const QUALITY_NAMES: Array = ["Низкая", "Средняя", "Высокая"]
const VIEW_NAMES: Array = ["Сзади", "Далеко", "Капот"]

var world = null
var car = null
var traffic = null
var hud = null
var audio = null
var cam: Camera3D
var sun: DirectionalLight3D
var env: Environment
var sky_mat: ProceduralSkyMaterial
var speed_mat: ShaderMaterial

# --- сохраняемое ---
var cash: int = 0
var eng_lvl: int = 0
var nit_lvl: int = 0
var grip_lvl: int = 0
var color_idx: int = 0
var quality: int = 1
var tilt_mode: bool = false
var tilt_sign: float = 1.0
var auto_gas: bool = false
var cam_view: int = 0
var day_t: float = 0.73
var auto_day: bool = true

# --- состояние ---
var menu_open: bool = false
var night_val: float = 0.0
var sky_timer: float = 0.0
var cam_dir: Vector3 = Vector3(0.0, 0.0, -1.0)
var shake: float = 0.0
var toasts: Array = []
var time_acc: float = 0.0

var race_active: bool = false
var race_pos := PackedVector3Array()
var race_dir := PackedVector3Array()
var gates: Array = []
var cp_index: int = 0
var race_time: float = 0.0

var gate_mat_active: StandardMaterial3D
var gate_mat_next: StandardMaterial3D
var gate_mat_finish: StandardMaterial3D
var beam_mat_active: StandardMaterial3D
var beam_mat_next: StandardMaterial3D

var menu_layer: CanvasLayer
var menu_root: Control
var menu_box: VBoxContainer


func _ready() -> void:
    process_mode = Node.PROCESS_MODE_ALWAYS
    Engine.max_fps = 60
    randomize()
    _load_save()
    _setup_environment()
    _setup_sun()
    _make_gate_materials()

    world = WorldScript.new()
    world.process_mode = Node.PROCESS_MODE_PAUSABLE
    add_child(world)
    world.set_radius(_quality_radius())

    car = CarScript.new()
    car.process_mode = Node.PROCESS_MODE_PAUSABLE
    add_child(car)
    var sx: float = world.wig_x(0.0)
    var sy: float = world.height(sx, 0.0)
    world.build_all(Vector3(sx, sy, 0.0))
    car.global_position = Vector3(sx, sy + 1.3, 0.0)
    car.drift_banked.connect(_on_drift_banked)
    car.crashed.connect(_on_crashed)

    traffic = TrafficScript.new()
    traffic.process_mode = Node.PROCESS_MODE_PAUSABLE
    traffic.world = world
    traffic.player = car
    add_child(traffic)

    cam = Camera3D.new()
    cam.fov = 68.0
    cam.near = 0.1
    cam.far = 1200.0
    add_child(cam)
    cam.make_current()

    audio = AudioScript.new()
    audio.process_mode = Node.PROCESS_MODE_PAUSABLE
    add_child(audio)

    _setup_speedlines()
    _setup_hud()
    _setup_menu()
    apply_upgrades()
    apply_quality()
    _update_sky()
    toast("Добро пожаловать! Нажмите ГОНКА", Color(0.5, 0.95, 1.0), 4.0)


# ================================================================ сохранение

func _load_save() -> void:
    var cf := ConfigFile.new()
    if cf.load(SAVE_PATH) != OK:
        return
    cash = int(cf.get_value("g", "cash", 0))
    eng_lvl = int(cf.get_value("g", "eng", 0))
    nit_lvl = int(cf.get_value("g", "nit", 0))
    grip_lvl = int(cf.get_value("g", "grip", 0))
    color_idx = int(cf.get_value("g", "color", 0)) % PAINTS.size()
    quality = clampi(int(cf.get_value("g", "quality", 1)), 0, 2)
    tilt_mode = bool(cf.get_value("g", "tilt", false))
    tilt_sign = float(cf.get_value("g", "tilt_sign", 1.0))
    auto_gas = bool(cf.get_value("g", "auto_gas", false))
    cam_view = int(cf.get_value("g", "view", 0)) % 3


func _save() -> void:
    var cf := ConfigFile.new()
    cf.set_value("g", "cash", cash)
    cf.set_value("g", "eng", eng_lvl)
    cf.set_value("g", "nit", nit_lvl)
    cf.set_value("g", "grip", grip_lvl)
    cf.set_value("g", "color", color_idx)
    cf.set_value("g", "quality", quality)
    cf.set_value("g", "tilt", tilt_mode)
    cf.set_value("g", "tilt_sign", tilt_sign)
    cf.set_value("g", "auto_gas", auto_gas)
    cf.set_value("g", "view", cam_view)
    cf.save(SAVE_PATH)


# ================================================================ окружение

func _setup_environment() -> void:
    env = Environment.new()
    var sky := Sky.new()
    sky_mat = ProceduralSkyMaterial.new()
    sky.sky_material = sky_mat
    env.background_mode = Environment.BG_SKY
    env.sky = sky
    env.ambient_light_source = Environment.AMBIENT_SOURCE_SKY
    env.ambient_light_energy = 1.0
    env.tonemap_mode = Environment.TONE_MAPPER_ACES
    env.tonemap_exposure = 1.0
    env.glow_enabled = true
    env.glow_intensity = 0.8
    env.glow_bloom = 0.1
    env.glow_hdr_threshold = 1.0
    env.fog_enabled = true
    env.fog_density = 0.007
    env.fog_sky_affect = 0.5
    env.adjustment_enabled = true
    env.adjustment_saturation = 1.15
    env.adjustment_contrast = 1.05
    var we := WorldEnvironment.new()
    we.environment = env
    add_child(we)


func _setup_sun() -> void:
    sun = DirectionalLight3D.new()
    sun.shadow_enabled = true
    sun.directional_shadow_mode = DirectionalLight3D.SHADOW_PARALLEL_2_SPLITS
    sun.directional_shadow_max_distance = 140.0
    sun.light_energy = 1.4
    add_child(sun)


func _update_sky() -> void:
    var elev: float = sin((day_t - 0.25) * TAU)
    var day: float = smoothstep(-0.12, 0.25, elev)
    var dusk: float = clampf(1.0 - absf(elev) / 0.35, 0.0, 1.0)
    night_val = 1.0 - smoothstep(-0.25, 0.05, elev)

    var top: Color = Color(0.01, 0.02, 0.06).lerp(Color(0.22, 0.46, 0.85), day)
    var hor: Color = Color(0.04, 0.06, 0.14).lerp(Color(0.62, 0.76, 0.92), day)
    top = top.lerp(Color(0.20, 0.25, 0.50), dusk * 0.7)
    hor = hor.lerp(Color(1.0, 0.55, 0.25), dusk * 0.8)
    sky_mat.sky_top_color = top
    sky_mat.sky_horizon_color = hor
    sky_mat.ground_horizon_color = hor.lerp(Color(0.2, 0.22, 0.2), 0.5)
    sky_mat.ground_bottom_color = Color(0.04, 0.05, 0.05).lerp(Color(0.2, 0.22, 0.2), day)
    env.fog_light_color = hor
    env.ambient_light_energy = lerpf(1.7, 1.0, day)

    if elev > 0.02:
        var deg: float = rad_to_deg(asin(clampf(elev, -1.0, 1.0)))
        sun.rotation_degrees = Vector3(-deg, 40.0, 0.0)
    else:
        sun.rotation_degrees = Vector3(-40.0, 220.0, 0.0)
    var e_sun: float = smoothstep(0.02, 0.3, elev)
    sun.light_energy = lerpf(0.28, 1.6, e_sun)
    sun.light_color = Color(0.55, 0.65, 1.0).lerp(Color(1.0, 0.9, 0.75).lerp(Color(1.0, 0.6, 0.35), dusk), e_sun)

    world.set_night(night_val)
    car.set_night(night_val)


func _setup_speedlines() -> void:
    var layer := CanvasLayer.new()
    layer.layer = 4
    layer.process_mode = Node.PROCESS_MODE_PAUSABLE
    add_child(layer)
    var rect := ColorRect.new()
    rect.set_anchors_preset(Control.PRESET_FULL_RECT)
    rect.mouse_filter = Control.MOUSE_FILTER_IGNORE
    speed_mat = ShaderMaterial.new()
    speed_mat.shader = load("res://shaders/speedlines.gdshader")
    rect.material = speed_mat
    layer.add_child(rect)


func _setup_hud() -> void:
    var layer := CanvasLayer.new()
    layer.layer = 5
    layer.process_mode = Node.PROCESS_MODE_PAUSABLE
    add_child(layer)
    hud = HudScript.new()
    hud.game = self
    layer.add_child(hud)


func _quality_radius() -> int:
    return 2 if quality == 0 else 3


func apply_quality() -> void:
    var vp: Viewport = get_viewport()
    vp.scaling_3d_mode = Viewport.SCALING_3D_MODE_BILINEAR
    match quality:
        0:
            vp.scaling_3d_scale = 0.62
            vp.msaa_3d = Viewport.MSAA_DISABLED
            sun.shadow_enabled = false
            env.glow_enabled = false
            env.fog_density = 0.010
        1:
            vp.scaling_3d_scale = 0.8
            vp.msaa_3d = Viewport.MSAA_DISABLED
            sun.shadow_enabled = true
            env.glow_enabled = true
            env.fog_density = 0.007
        _:
            vp.scaling_3d_scale = 1.0
            vp.msaa_3d = Viewport.MSAA_2X
            sun.shadow_enabled = true
            env.glow_enabled = true
            env.fog_density = 0.007
    world.set_radius(_quality_radius())


func apply_upgrades() -> void:
    car.engine_mult = 1.0 + 0.09 * float(eng_lvl)
    car.grip_mult = 1.0 + 0.04 * float(grip_lvl)
    car.nitro_level = nit_lvl
    car.set_paint(PAINTS[color_idx])


# ================================================================ цикл

func _physics_process(delta: float) -> void:
    if get_tree().paused:
        return
    _gather_input()
    world.update_stream(car.global_position)
    _update_race(delta)
    # провал под землю
    var p: Vector3 = car.global_position
    if p.y < world.height(p.x, p.z) - 6.0:
        reset_car()


func _process(delta: float) -> void:
    if get_tree().paused:
        return
    time_acc += delta
    if auto_day:
        day_t = fposmod(day_t + delta / DAY_LEN, 1.0)
    sky_timer -= delta
    if sky_timer <= 0.0:
        sky_timer = 0.25
        _update_sky()
    shake = maxf(0.0, shake - delta * 2.0)
    _update_camera(delta)
    _update_toasts(delta)

    audio.rpm = car.rpm_norm
    audio.throttle = car.in_throttle
    audio.speed = car.speed_kmh / 3.6
    audio.skid = car.skid_amount * clampf(car.speed_kmh / 60.0, 0.0, 1.0)
    audio.nitro = 1.0 if car.nitro_on else 0.0

    var si: float = clampf((car.speed_kmh - 120.0) / 140.0, 0.0, 1.0) * 0.6
    if car.nitro_on:
        si += 0.45
    speed_mat.set_shader_parameter("intensity", clampf(si, 0.0, 1.0))
    speed_mat.set_shader_parameter("time_s", time_acc)


func _gather_input() -> void:
    var t: float = 0.0
    var b: float = 0.0
    var s: float = 0.0
    var d: bool = false
    var n: bool = false
    if hud != null:
        t = hud.in_throttle
        b = hud.in_brake
        s = hud.in_steer
        d = hud.in_drift
        n = hud.in_nitro
    if Input.is_key_pressed(KEY_W) or Input.is_key_pressed(KEY_UP):
        t = 1.0
    if Input.is_key_pressed(KEY_S) or Input.is_key_pressed(KEY_DOWN):
        b = 1.0
    if Input.is_key_pressed(KEY_A) or Input.is_key_pressed(KEY_LEFT):
        s += 1.0
    if Input.is_key_pressed(KEY_D) or Input.is_key_pressed(KEY_RIGHT):
        s -= 1.0
    if Input.is_key_pressed(KEY_SPACE):
        d = true
    if Input.is_key_pressed(KEY_SHIFT):
        n = true
    if tilt_mode:
        var acc: Vector3 = Input.get_accelerometer()
        var tv: float = clampf(acc.y / 5.0 * tilt_sign, -1.0, 1.0)
        if absf(tv) < 0.08:
            tv = 0.0
        s = tv
    if auto_gas and b < 0.1:
        t = 1.0
    car.in_throttle = t
    car.in_brake = b
    car.in_steer = clampf(s, -1.0, 1.0)
    car.in_drift = d
    car.in_nitro = n


func _input(event: InputEvent) -> void:
    if event is InputEventKey:
        var k: InputEventKey = event
        if k.pressed and not k.echo:
            if k.keycode == KEY_ESCAPE:
                toggle_menu()
            elif not menu_open:
                if k.keycode == KEY_C:
                    cam_view = (cam_view + 1) % 3
                elif k.keycode == KEY_R:
                    reset_car()
                elif k.keycode == KEY_ENTER:
                    start_race()


func _notification(what: int) -> void:
    if what == NOTIFICATION_WM_GO_BACK_REQUEST:
        toggle_menu()


# ================================================================ камера

func _update_camera(delta: float) -> void:
    var cp: Vector3 = car.global_position
    var cb: Basis = car.global_transform.basis
    var fwd: Vector3 = -cb.z
    fwd.y = 0.0
    if fwd.length() < 0.01:
        fwd = Vector3(0.0, 0.0, -1.0)
    fwd = fwd.normalized()
    var vel: Vector3 = car.linear_velocity
    vel.y = 0.0
    var target_dir: Vector3 = fwd
    if vel.length() > 6.0 and car.fwd_speed > 0.0:
        target_dir = fwd.lerp(vel.normalized(), 0.55).normalized()
    cam_dir = cam_dir.lerp(target_dir, clampf(delta * 4.0, 0.0, 1.0)).normalized()

    var sk: float = clampf(car.speed_kmh / 250.0, 0.0, 1.0)
    var fov_t: float = 66.0 + sk * 16.0 + (14.0 if car.nitro_on else 0.0)
    if cam_view == 2:
        var hp: Vector3 = car.to_global(Vector3(0.0, 1.05, -0.35))
        cam.global_position = hp
        cam.look_at(hp + cam_dir * 10.0 + Vector3(0.0, -0.3, 0.0), Vector3.UP)
        fov_t += 6.0
    else:
        var dist: float = 6.2 + sk * 1.6
        var h: float = 2.3
        if cam_view == 1:
            dist = 9.5 + sk * 2.0
            h = 3.4
        var desired: Vector3 = cp - cam_dir * dist + Vector3.UP * h
        cam.global_position = cam.global_position.lerp(desired, clampf(delta * 8.0, 0.0, 1.0))
        var gy: float = world.height(cam.global_position.x, cam.global_position.z) + 1.2
        if cam.global_position.y < gy:
            cam.global_position = Vector3(cam.global_position.x, gy, cam.global_position.z)
        cam.look_at(cp + Vector3.UP * 1.1 + cam_dir * 3.0, Vector3.UP)
    cam.fov = lerpf(cam.fov, fov_t, clampf(delta * 4.0, 0.0, 1.0))
    var sh: float = shake + (0.35 if car.nitro_on else 0.0) + sk * 0.1
    cam.h_offset = randf_range(-1.0, 1.0) * sh * 0.05
    cam.v_offset = randf_range(-1.0, 1.0) * sh * 0.05


# ================================================================ сообщения

func toast(text: String, color: Color = Color.WHITE, dur: float = 2.2) -> void:
    toasts.append({"text": text, "color": color, "t": dur})
    while toasts.size() > 3:
        toasts.pop_front()


func _update_toasts(delta: float) -> void:
    for t in toasts:
        t["t"] = float(t["t"]) - delta
    var keep: Array = []
    for t in toasts:
        if float(t["t"]) > 0.0:
            keep.append(t)
    toasts = keep


func _on_drift_banked(points: float, combo: float) -> void:
    var gain: int = int(points * 0.08)
    cash += gain
    toast("ДРИФТ +%d   x%.1f" % [int(points), combo], Color(1.0, 0.75, 0.25), 2.4)
    _save()


func _on_crashed(_spd: float) -> void:
    shake = 1.0
    toast("Столкновение!", Color(1.0, 0.35, 0.3), 1.5)


func reset_car() -> void:
    var p: Vector3 = car.global_position
    var f: Vector3 = -car.global_transform.basis.z
    var gy: float = world.height(p.x, p.z)
    car.reset_upright(Vector3(p.x, gy + 1.4, p.z), f)


# ================================================================ гонка

func _make_gate_materials() -> void:
    gate_mat_active = _emit(Color(0.2, 0.9, 1.0), 3.0)
    gate_mat_next = _emit(Color(1.0, 0.55, 0.15), 1.6)
    gate_mat_finish = _emit(Color(0.4, 1.0, 0.4), 3.0)
    beam_mat_active = _beam(Color(0.2, 0.9, 1.0, 0.22))
    beam_mat_next = _beam(Color(1.0, 0.55, 0.15, 0.12))


func _emit(c: Color, e: float) -> StandardMaterial3D:
    var m := StandardMaterial3D.new()
    m.albedo_color = c
    m.emission_enabled = true
    m.emission = c
    m.emission_energy_multiplier = e
    return m


func _beam(c: Color) -> StandardMaterial3D:
    var m := StandardMaterial3D.new()
    m.albedo_color = c
    m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
    m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
    m.cull_mode = BaseMaterial3D.CULL_DISABLED
    return m


func _make_gate(pos: Vector3, dir: Vector3) -> Node3D:
    var g := Node3D.new()
    g.transform = Transform3D(Basis.looking_at(dir, Vector3.UP), pos)
    var half: float = 7.8
    var specs: Array = [
        [Vector3(0.7, 7.0, 0.7), Vector3(-half, 3.5, 0.0)],
        [Vector3(0.7, 7.0, 0.7), Vector3(half, 3.5, 0.0)],
        [Vector3(half * 2.0 + 0.7, 0.7, 0.7), Vector3(0.0, 7.0, 0.0)],
    ]
    for s in specs:
        var mi := MeshInstance3D.new()
        var bm := BoxMesh.new()
        bm.size = s[0]
        mi.mesh = bm
        mi.position = s[1]
        mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
        g.add_child(mi)
    var beam := MeshInstance3D.new()
    var cm := CylinderMesh.new()
    cm.top_radius = 0.4
    cm.bottom_radius = 0.4
    cm.height = 90.0
    cm.radial_segments = 8
    cm.rings = 1
    beam.mesh = cm
    beam.position = Vector3(0.0, 45.0, 0.0)
    beam.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
    g.add_child(beam)
    return g


func _style_gates() -> void:
    for i in range(gates.size()):
        var g: Node3D = gates[i]
        if i < cp_index or i > cp_index + 2:
            g.visible = false
            continue
        g.visible = true
        var last: bool = i == gates.size() - 1
        var active: bool = i == cp_index
        var fm: StandardMaterial3D = gate_mat_finish if last else (gate_mat_active if active else gate_mat_next)
        for c in range(3):
            var mi: MeshInstance3D = g.get_child(c)
            mi.material_override = fm
        var beam: MeshInstance3D = g.get_child(3)
        beam.material_override = beam_mat_active if active else beam_mat_next


func _clear_gates() -> void:
    for g in gates:
        var n: Node = g
        n.queue_free()
    gates.clear()
    race_pos = PackedVector3Array()
    race_dir = PackedVector3Array()


func start_race() -> void:
    if menu_open:
        return
    _clear_gates()
    var p: Vector3 = car.global_position
    var f: Vector3 = -car.global_transform.basis.z
    var route: Array = world.make_route(p, f, 12, 130.0)
    race_pos = route[0]
    race_dir = route[1]
    for i in range(race_pos.size()):
        var g: Node3D = _make_gate(race_pos[i], race_dir[i])
        add_child(g)
        gates.append(g)
    cp_index = 0
    race_time = 26.0
    race_active = true
    _style_gates()
    toast("ГОНКА! Проезжайте через ворота", Color(0.4, 0.95, 1.0), 3.0)


func _update_race(delta: float) -> void:
    if not race_active:
        return
    race_time -= delta
    var gp: Vector3 = race_pos[cp_index]
    var cp: Vector3 = car.global_position
    if Vector2(cp.x - gp.x, cp.z - gp.z).length() < 12.0:
        cp_index += 1
        if cp_index >= race_pos.size():
            _finish_race()
            return
        race_time += 6.5
        toast("Контрольная точка  +6.5 с", Color(0.5, 0.95, 1.0), 1.4)
        _style_gates()
    elif race_time <= 0.0:
        race_active = false
        toast("Время вышло!", Color(1.0, 0.35, 0.3), 3.0)
        _clear_gates()


func _finish_race() -> void:
    race_active = false
    var reward: int = 300 + int(race_time * 30.0)
    cash += reward
    toast("ФИНИШ!  +$%d" % reward, Color(0.5, 1.0, 0.5), 3.5)
    _clear_gates()
    _save()


# ================================================================ меню

func toggle_menu() -> void:
    menu_open = not menu_open
    menu_root.visible = menu_open
    get_tree().paused = menu_open
    if menu_open:
        _show_page("main")
    else:
        _save()


func _setup_menu() -> void:
    menu_layer = CanvasLayer.new()
    menu_layer.layer = 20
    menu_layer.process_mode = Node.PROCESS_MODE_ALWAYS
    add_child(menu_layer)
    menu_root = Control.new()
    menu_root.set_anchors_preset(Control.PRESET_FULL_RECT)
    menu_layer.add_child(menu_root)
    var dim := ColorRect.new()
    dim.color = Color(0.0, 0.0, 0.0, 0.6)
    dim.set_anchors_preset(Control.PRESET_FULL_RECT)
    menu_root.add_child(dim)
    var center := CenterContainer.new()
    center.set_anchors_preset(Control.PRESET_FULL_RECT)
    menu_root.add_child(center)
    var panel := PanelContainer.new()
    center.add_child(panel)
    var pad := MarginContainer.new()
    pad.add_theme_constant_override("margin_left", 24)
    pad.add_theme_constant_override("margin_right", 24)
    pad.add_theme_constant_override("margin_top", 16)
    pad.add_theme_constant_override("margin_bottom", 16)
    panel.add_child(pad)
    menu_box = VBoxContainer.new()
    menu_box.add_theme_constant_override("separation", 8)
    pad.add_child(menu_box)
    menu_root.visible = false


func _mbtn(text: String, cb: Callable) -> Button:
    var b := Button.new()
    b.text = text
    b.custom_minimum_size = Vector2(520, 58)
    b.add_theme_font_size_override("font_size", 25)
    b.pressed.connect(cb)
    menu_box.add_child(b)
    return b


func _mlabel(text: String, size: int, color: Color = Color.WHITE) -> Label:
    var l := Label.new()
    l.text = text
    l.add_theme_font_size_override("font_size", size)
    l.add_theme_color_override("font_color", color)
    l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
    menu_box.add_child(l)
    return l


func _show_page(page: String) -> void:
    for c in menu_box.get_children():
        c.queue_free()
    match page:
        "main":
            _mlabel("NIGHT DRIFT", 42, Color(1.0, 0.45, 0.25))
            _mlabel("Деньги: $%d" % cash, 24, Color(0.6, 1.0, 0.6))
            _mbtn("Продолжить", toggle_menu)
            _mbtn("Новая гонка", func() -> void:
                toggle_menu()
                start_race())
            _mbtn("Гараж", func() -> void: _show_page("garage"))
            _mbtn("Настройки", func() -> void: _show_page("settings"))
            _mbtn("Выйти из игры", func() -> void: get_tree().quit())
        "garage":
            _mlabel("ГАРАЖ", 36, Color(1.0, 0.75, 0.3))
            _mlabel("Деньги: $%d" % cash, 24, Color(0.6, 1.0, 0.6))
            _mbtn(_upg_text("Двигатель", eng_lvl, 400), func() -> void: _buy("eng"))
            _mbtn(_upg_text("Нитро", nit_lvl, 300), func() -> void: _buy("nit"))
            _mbtn(_upg_text("Шины (сцепление)", grip_lvl, 350), func() -> void: _buy("grip"))
            _mbtn("Цвет кузова  >", func() -> void:
                color_idx = (color_idx + 1) % PAINTS.size()
                apply_upgrades()
                _save())
            _mbtn("Назад", func() -> void: _show_page("main"))
        "settings":
            _mlabel("НАСТРОЙКИ", 36, Color(1.0, 0.75, 0.3))
            _mbtn("Графика: %s" % QUALITY_NAMES[quality], func() -> void:
                quality = (quality + 1) % 3
                apply_quality()
                _save()
                _show_page("settings"))
            _mbtn("Камера: %s" % VIEW_NAMES[cam_view], func() -> void:
                cam_view = (cam_view + 1) % 3
                _save()
                _show_page("settings"))
            _mbtn("Руль: %s" % ("наклон телефона" if tilt_mode else "кнопки"), func() -> void:
                tilt_mode = not tilt_mode
                _save()
                _show_page("settings"))
            _mbtn("Инверсия наклона: %s" % ("да" if tilt_sign < 0.0 else "нет"), func() -> void:
                tilt_sign = -tilt_sign
                _save()
                _show_page("settings"))
            _mbtn("Автогаз: %s" % ("вкл" if auto_gas else "выкл"), func() -> void:
                auto_gas = not auto_gas
                _save()
                _show_page("settings"))
            _mbtn("Время суток: перейти (%s)" % TIME_NAMES[_nearest_time()], func() -> void:
                day_t = TIMES[(_nearest_time() + 1) % TIMES.size()]
                _update_sky()
                _show_page("settings"))
            _mbtn("Смена дня и ночи: %s" % ("вкл" if auto_day else "выкл"), func() -> void:
                auto_day = not auto_day
                _show_page("settings"))
            _mbtn("Назад", func() -> void: _show_page("main"))


func _nearest_time() -> int:
    var best: int = 0
    var bd: float = 9.0
    for i in range(TIMES.size()):
        var d: float = absf(float(TIMES[i]) - day_t)
        d = minf(d, 1.0 - d)
        if d < bd:
            bd = d
            best = i
    return best


func _upg_text(name: String, lvl: int, base: int) -> String:
    if lvl >= 5:
        return "%s  ур. %d/5  (МАКС)" % [name, lvl]
    return "%s  ур. %d/5  -  $%d" % [name, lvl, base * (lvl + 1)]


func _buy(kind: String) -> void:
    var lvl: int = 0
    var base: int = 400
    match kind:
        "eng":
            lvl = eng_lvl
            base = 400
        "nit":
            lvl = nit_lvl
            base = 300
        _:
            lvl = grip_lvl
            base = 350
    if lvl >= 5:
        return
    var price: int = base * (lvl + 1)
    if cash < price:
        toast("Не хватает денег", Color(1.0, 0.4, 0.3), 1.5)
        return
    cash -= price
    match kind:
        "eng":
            eng_lvl += 1
        "nit":
            nit_lvl += 1
        _:
            grip_lvl += 1
    apply_upgrades()
    _save()
    _show_page("garage")
