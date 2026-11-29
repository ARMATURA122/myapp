extends Node3D

const Terrain = preload("res://terrain.gd")
const ForestScript = preload("res://forest.gd")
const Pois = preload("res://pois.gd")
const PlayerScript = preload("res://player.gd")
const EnemyScript = preload("res://enemy.gd")
const HudScript = preload("res://hud.gd")
const InvScript = preload("res://inventory.gd")
const CutScript = preload("res://cutscene.gd")

var state := "load"
var inv_return := "play"
var ui: CanvasLayer
var loading_label: Label
var menu_ui: Control
var settings_ui: Control
var world_env: WorldEnvironment
var env: Environment
var psm: ProceduralSkyMaterial
var sun: DirectionalLight3D
var menu_cam: Camera3D
var cut_cam: Camera3D
var forest = null
var player = null
var hud = null
var inv_ui = null
var cut = null
var info: Dictionary = {}
var enemies: Array = []
var time_h := 9.0
var env_t := 0.0
var save_t := 0.0
var respawn_t := 0.0
var enemy_t := 90.0
var in_cave := false
var tele_busy := false
var orbit_t := 0.0
var kb_fire := false
var kb_aim := false
var kb_crouch := false
var q_label: Button
var f_label: Button
var res_lbl: Label
var fov_lbl: Label
var sens_lbl: Label
var continue_btn: Button
var wind_player: AudioStreamPlayer

# ------------------------------------------------------------ запуск и мир
func _ready() -> void:
	get_viewport().msaa_3d = Viewport.MSAA_2X
	get_viewport().scaling_3d_scale = float(G.settings["res"])
	ui = CanvasLayer.new()
	add_child(ui)
	loading_label = Label.new()
	loading_label.text = "Загрузка мира..."
	loading_label.position = Vector2(480, 330)
	loading_label.add_theme_font_size_override("font_size", 38)
	ui.add_child(loading_label)
	_build_env()
	await get_tree().process_frame
	await _build_world()
	G.boot_done = true
	loading_label.queue_free()
	_build_menu()
	_build_settings()
	wind_player = AudioStreamPlayer.new()
	wind_player.stream = G.sfx["wind"]
	wind_player.volume_db = -14.0
	add_child(wind_player)
	wind_player.play()
	show_menu()

func _build_env() -> void:
	world_env = WorldEnvironment.new()
	env = Environment.new()
	var sky := Sky.new()
	psm = ProceduralSkyMaterial.new()
	psm.sky_top_color = Color(0.28, 0.5, 0.8)
	psm.sky_horizon_color = Color(0.7, 0.8, 0.9)
	psm.ground_horizon_color = Color(0.5, 0.58, 0.6)
	psm.ground_bottom_color = Color(0.2, 0.22, 0.2)
	sky.sky_material = psm
	env.background_mode = Environment.BG_SKY
	env.sky = sky
	env.ambient_light_source = Environment.AMBIENT_SOURCE_SKY
	env.ambient_light_energy = 0.8
	env.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	env.fog_enabled = true
	env.fog_light_color = Color(0.62, 0.7, 0.78)
	env.fog_density = 0.006
	env.adjustment_enabled = true
	env.adjustment_saturation = 1.1
	env.adjustment_contrast = 1.08
	world_env.environment = env
	add_child(world_env)
	sun = DirectionalLight3D.new()
	sun.light_color = Color(1.0, 0.93, 0.8)
	sun.light_energy = 1.5
	sun.directional_shadow_mode = DirectionalLight3D.SHADOW_PARALLEL_2_SPLITS
	add_child(sun)
	_apply_quality()
	_update_sky()

func _apply_quality() -> void:
	var q: int = int(G.settings["quality"])
	sun.shadow_enabled = q > 0
	sun.directional_shadow_max_distance = [60.0, 90.0, 130.0][q]
	env.glow_enabled = q > 0
	env.glow_intensity = 0.5
	env.glow_bloom = 0.04

func _update_sky() -> void:
	var day := clampf(sin((time_h - 6.0) / 12.0 * PI), 0.0, 1.0)
	var elev := day
	sun.rotation_degrees = Vector3(-(6.0 + elev * 60.0), (time_h - 12.0) * 9.0 - 30.0, 0)
	sun.light_energy = lerpf(0.0, 1.5, minf(day * 2.0, 1.0))
	if in_cave:
		return
	env.ambient_light_energy = lerpf(0.12, 0.8, day)
	env.fog_light_color = Color(0.03, 0.04, 0.07).lerp(Color(0.62, 0.7, 0.78), day)
	psm.sky_top_color = Color(0.02, 0.03, 0.08).lerp(Color(0.28, 0.5, 0.8), day)
	psm.sky_horizon_color = Color(0.05, 0.06, 0.1).lerp(Color(0.7, 0.8, 0.9), day)
	psm.ground_horizon_color = Color(0.04, 0.05, 0.07).lerp(Color(0.5, 0.58, 0.6), day)

func _step(t: String) -> void:
	G.boot_text = t
	loading_label.text = t
	await get_tree().process_frame

func _build_world() -> void:
	await _step("Рельеф...")
	await Terrain.build(self)
	await _step("Лес...")
	forest = ForestScript.new()
	add_child(forest)
	forest.setup()
	G.forest = forest
	menu_cam = Camera3D.new()
	menu_cam.far = 700.0
	add_child(menu_cam)
	cut_cam = Camera3D.new()
	cut_cam.far = 900.0
	add_child(cut_cam)
	var crash := G.poi_pos("crash")
	menu_cam.global_position = crash + Vector3(60, 30, 0)
	forest.player = menu_cam
	await forest.preload_around(menu_cam.global_position)
	await _step("Постройки и пещера...")
	info = await Pois.build(self)
	await _step("Игрок...")
	player = PlayerScript.new()
	add_child(player)
	player.global_position = crash + Vector3(10, 1, 14)
	player.died.connect(_on_player_died)
	player.picked.connect(_on_picked)
	hud = HudScript.new()
	hud.player = player
	hud.main = self
	ui.add_child(hud)
	player.hit_marker.connect(hud.on_hit)
	player.toast.connect(hud.show_msg)
	inv_ui = InvScript.new()
	inv_ui.main = self
	ui.add_child(inv_ui)
	inv_ui.visible = false
	cut = CutScript.new()
	cut.cam = cut_cam
	ui.add_child(cut)
	for e in info["enemies"]:
		_spawn_enemy(e)
	for e in info["cave_enemies"]:
		_spawn_enemy(e)
	_make_trigger(info["portal_trigger"], "in")
	_make_trigger(info["cave_exit"], "out")
	_set_player_active(false)

func _spawn_enemy(d: Dictionary) -> void:
	var e = EnemyScript.new()
	e.type = str(d["type"])
	e.home = d["home"]
	e.player = player
	add_child(e)
	e.global_position = d["pos"]
	e.killed.connect(_on_enemy_killed)
	e.process_mode = Node.PROCESS_MODE_DISABLED if state != "play" else Node.PROCESS_MODE_INHERIT
	enemies.append(e)

func _make_trigger(pos: Vector3, mode: String) -> void:
	var a := Area3D.new()
	a.collision_layer = 0
	a.collision_mask = 16
	var cs := CollisionShape3D.new()
	var bs := BoxShape3D.new()
	bs.size = Vector3(4.0, 3.0, 2.0)
	cs.shape = bs
	a.add_child(cs)
	add_child(a)
	a.global_position = pos
	a.body_entered.connect(_on_portal.bind(mode))

func _on_enemy_killed(e) -> void:
	enemies.erase(e)

func _set_player_active(on: bool) -> void:
	player.visible = on
	player.set_process(on)
	player.set_physics_process(on)

# ------------------------------------------------------------ меню
func _lbl(parent: Node, t: String, pos: Vector2, size: int, col := Color.WHITE) -> Label:
	var l := Label.new()
	l.text = t
	l.position = pos
	l.add_theme_font_size_override("font_size", size)
	l.add_theme_color_override("font_color", col)
	parent.add_child(l)
	return l

func _btn(parent: Node, t: String, pos: Vector2, sz: Vector2, size := 22) -> Button:
	var b := Button.new()
	b.text = t
	b.position = pos
	b.custom_minimum_size = sz
	b.size = sz
	b.add_theme_font_size_override("font_size", size)
	parent.add_child(b)
	return b

func _build_menu() -> void:
	menu_ui = Control.new()
	menu_ui.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	ui.add_child(menu_ui)
	var panel := ColorRect.new()
	panel.color = Color(0.03, 0.05, 0.04, 0.62)
	panel.size = Vector2(540, 720)
	menu_ui.add_child(panel)
	_lbl(menu_ui, "ФЕНИКС", Vector2(40, 50), 84, Color(0.9, 0.95, 0.75))
	_lbl(menu_ui, "Дикий лес. Выжить и узнать правду.", Vector2(46, 150), 20, Color(0.8, 0.9, 0.8))
	var nb := _btn(menu_ui, "НОВАЯ ИГРА", Vector2(40, 230), Vector2(420, 76), 28)
	nb.pressed.connect(new_game)
	continue_btn = _btn(menu_ui, "ПРОДОЛЖИТЬ", Vector2(40, 320), Vector2(420, 66), 24)
	continue_btn.pressed.connect(continue_game)
	var sb := _btn(menu_ui, "НАСТРОЙКИ", Vector2(40, 400), Vector2(420, 66), 24)
	sb.pressed.connect(_open_settings)
	_lbl(menu_ui, "Клавиатура и мышь поддерживаются:\nWASD, мышь, E, F, R, 1/2/3, Shift, C, Tab", Vector2(46, 500), 15, Color(0.8, 0.85, 0.8))

func _build_settings() -> void:
	settings_ui = Control.new()
	settings_ui.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	settings_ui.visible = false
	ui.add_child(settings_ui)
	var bg := ColorRect.new()
	bg.color = Color(0.03, 0.05, 0.04, 0.9)
	bg.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	settings_ui.add_child(bg)
	_lbl(settings_ui, "НАСТРОЙКИ", Vector2(40, 20), 38, Color(0.9, 0.95, 0.75))
	q_label = _btn(settings_ui, "", Vector2(40, 90), Vector2(420, 56), 20)
	q_label.pressed.connect(_on_quality)
	f_label = _btn(settings_ui, "", Vector2(480, 90), Vector2(380, 56), 20)
	f_label.pressed.connect(_on_fps)
	res_lbl = _lbl(settings_ui, "", Vector2(40, 170), 18)
	var s1 := _slider(Vector2(40, 200), 420, 0.5, 1.0, 0.05, float(G.settings["res"]))
	s1.value_changed.connect(_on_res)
	fov_lbl = _lbl(settings_ui, "", Vector2(40, 250), 18)
	var s2 := _slider(Vector2(40, 280), 420, 60.0, 100.0, 1.0, float(G.settings["fov"]))
	s2.value_changed.connect(_on_fov)
	sens_lbl = _lbl(settings_ui, "", Vector2(40, 330), 18)
	var s3 := _slider(Vector2(40, 360), 420, 0.05, 0.5, 0.01, float(G.settings["sens"]))
	s3.value_changed.connect(_on_sens)
	var lay := _btn(settings_ui, "Раскладка кнопок", Vector2(40, 430), Vector2(420, 60), 22)
	lay.pressed.connect(_on_layout)
	var back := _btn(settings_ui, "НАЗАД", Vector2(40, 520), Vector2(420, 64), 24)
	back.pressed.connect(_close_settings)
	_lbl(settings_ui, "Качество леса и теней применяется при следующем запуске игры.\nЕсли FPS низкий, уменьши «Разрешение 3D» и качество.", Vector2(480, 180), 16, Color(0.85, 0.9, 0.85))
	_refresh_settings()

func _slider(pos: Vector2, w: float, mn: float, mx: float, step: float, val: float) -> HSlider:
	var s := HSlider.new()
	s.position = pos
	s.custom_minimum_size = Vector2(w, 30)
	s.size = Vector2(w, 30)
	s.min_value = mn
	s.max_value = mx
	s.step = step
	s.value = val
	settings_ui.add_child(s)
	return s

func _refresh_settings() -> void:
	q_label.text = "Качество: " + ["Низкое", "Среднее", "Высокое"][int(G.settings["quality"])]
	var cap := int(G.settings["fps_cap"])
	f_label.text = "Лимит FPS: " + (str(cap) if cap > 0 else "без лимита")
	res_lbl.text = "Разрешение 3D: %d%%" % int(float(G.settings["res"]) * 100.0)
	fov_lbl.text = "Угол обзора: %d" % int(float(G.settings["fov"]))
	sens_lbl.text = "Чувствительность: %.2f" % float(G.settings["sens"])

func _on_quality() -> void:
	G.settings["quality"] = (int(G.settings["quality"]) + 1) % 3
	_apply_quality()
	_refresh_settings()

func _on_fps() -> void:
	var opts := [60, 90, 120, 0]
	var i := opts.find(int(G.settings["fps_cap"]))
	G.settings["fps_cap"] = opts[(i + 1) % opts.size()]
	Engine.max_fps = int(G.settings["fps_cap"])
	_refresh_settings()

func _on_res(v: float) -> void:
	G.settings["res"] = v
	get_viewport().scaling_3d_scale = v
	_refresh_settings()

func _on_fov(v: float) -> void:
	G.settings["fov"] = v
	_refresh_settings()

func _on_sens(v: float) -> void:
	G.settings["sens"] = v
	_refresh_settings()

func _on_layout() -> void:
	settings_ui.visible = false
	hud.visible = true
	hud.edit_mode = true

func finish_layout_edit() -> void:
	hud.edit_mode = false
	hud.visible = false
	settings_ui.visible = true
	G.save_data()

func _open_settings() -> void:
	menu_ui.visible = false
	settings_ui.visible = true

func _close_settings() -> void:
	G.save_data()
	settings_ui.visible = false
	menu_ui.visible = true

func show_menu() -> void:
	state = "menu"
	hud.visible = false
	menu_ui.visible = true
	settings_ui.visible = false
	inv_ui.visible = false
	continue_btn.visible = G.has_save()
	_set_player_active(false)
	forest.player = menu_cam
	forest.active = true
	menu_cam.make_current()
	for e in enemies:
		if is_instance_valid(e):
			e.process_mode = Node.PROCESS_MODE_DISABLED
	Input.mouse_mode = Input.MOUSE_MODE_VISIBLE
	get_tree().paused = false

# ------------------------------------------------------------ новая игра и продолжение
func spawn_point() -> Vector3:
	var c: Vector3 = info["crash"]
	var p := c + Vector3(10, 0, 14)
	p.y = G.height(p.x, p.z) + 0.6
	return p

func new_game() -> void:
	G.inv = {"ammo": 24, "can": 1, "water": 1, "cloth": 2}
	G.weapons_owned = {"axe": true, "pistol": true, "rifle": false}
	G.stage = 0
	G.found_notes = []
	player.ammo = {"pistol": 12, "rifle": 20}
	player.hunger = 100.0
	player.thirst = 100.0
	time_h = 9.0
	_set_cave(false)
	_begin(spawn_point(), true)

func continue_game() -> void:
	G.load_progress()
	var pos := spawn_point()
	var cave := false
	if G.saved_pos != Vector3.ZERO:
		pos = G.saved_pos
		cave = pos.y < -50.0
	_set_cave(cave)
	if cave:
		pos = info["cave_spawn"]
	_begin(pos, false)

func _begin(pos: Vector3, intro: bool) -> void:
	menu_ui.visible = false
	settings_ui.visible = false
	_set_player_active(true)
	player.reset(pos)
	forest.player = player
	if not in_cave:
		await forest.preload_around(pos)
	for e in enemies:
		if is_instance_valid(e):
			e.player = player
			e.process_mode = Node.PROCESS_MODE_INHERIT
	_update_objective()
	if intro:
		_play_intro()
	else:
		_start_play()

func _start_play() -> void:
	state = "play"
	hud.visible = true
	player.cam.make_current()
	player.wake_k = 0.0
	create_tween().tween_property(player, "wake_k", 1.0, 3.5)
	_capture(true)
	hud.show_msg(objective_text(), 4.0)

func _capture(on: bool) -> void:
	Input.mouse_mode = Input.MOUSE_MODE_CAPTURED if (on and G.kbm) else Input.MOUSE_MODE_VISIBLE

# ------------------------------------------------------------ сюжет и катсцены
func objective_text() -> String:
	match G.stage:
		0:
			return "Найди рацию в хвосте самолёта"
		1:
			return "Найди улики на заброшенном курорте"
		2:
			return "Найди вход в пещеру"
		3:
			return "Найди кейс «Феникс» в пещере"
	return "Выживи"

func _update_objective() -> void:
	match G.stage:
		0:
			G.objective = info["radio"]
		1:
			G.objective = info["resort_crate"]
		2:
			G.objective = info["portal"]
		3:
			G.objective = info["case"]
		_:
			G.objective = Vector3.ZERO
	hud.objective = "Задача: " + objective_text()

func _play_intro() -> void:
	state = "cut"
	hud.visible = false
	get_tree().paused = false
	var crash: Vector3 = info["crash"]
	var plane_node := Pois.plane(self, false)
	var yaw := -rad_to_deg(atan2(95.0, 140.0))
	plane_node.position = crash + Vector3(-140, 95, -95)
	plane_node.rotation_degrees = Vector3(0, yaw, 0)
	var smoke := CPUParticles3D.new()
	smoke.amount = 70
	smoke.lifetime = 3.0
	smoke.local_coords = false
	var sm := SphereMesh.new()
	sm.radius = 0.9
	sm.height = 1.8
	sm.radial_segments = 6
	sm.rings = 3
	smoke.mesh = sm
	var smat := StandardMaterial3D.new()
	smat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	smat.vertex_color_use_as_albedo = true
	smat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	smoke.material_override = smat
	var sg := Gradient.new()
	sg.set_color(0, Color(0.15, 0.13, 0.12, 0.8))
	sg.set_color(1, Color(0.4, 0.4, 0.4, 0.0))
	smoke.color_ramp = sg
	smoke.direction = Vector3(0, 1, 0)
	smoke.spread = 25.0
	smoke.initial_velocity_min = 1.0
	smoke.initial_velocity_max = 3.0
	smoke.gravity = Vector3(0, 0.5, 0)
	smoke.position = Vector3(-14, 0, 0)
	plane_node.add_child(smoke)
	var tw := create_tween()
	tw.tween_interval(4.5)
	tw.tween_property(plane_node, "position", crash + Vector3(0, 3, 0), 9.5).set_ease(Tween.EASE_IN).set_trans(Tween.TRANS_SINE)
	var tw2 := create_tween()
	tw2.tween_interval(4.5)
	tw2.tween_property(plane_node, "rotation_degrees", Vector3(8, yaw, -22), 9.5)
	cut_cam.make_current()
	cut.fade.color = Color(0, 0, 0, 1)
	var cam_a := crash + Vector3(50, 55, -40)
	var cam_b := crash + Vector3(30, 8, 20)
	var shots := [
		{"text": "Борт-7. Сопровождение груза «Феникс». Охрана: сержант Орлов.", "dur": 4.5},
		{"text": "— Орлов, держись. Заходим на посадку.\n— Что это на радаре?..", "dur": 3.5, "from": cam_a, "to": cam_a + Vector3(4, -2, 2), "follow": plane_node, "fade": Color(0, 0, 0, 0), "fade_t": 1.0},
		{"text": "— Ракета! Борт-7 теряет высоту! Мэйдэй, мэйдэй!", "dur": 4.0, "from": cam_a + Vector3(4, -2, 2), "to": cam_a + Vector3(8, -6, 4), "follow": plane_node, "shake": 0.05, "fade": Color(1, 0.2, 0.1, 0.18)},
		{"text": "", "dur": 3.0, "from": cam_b + Vector3(10, 0, 4), "to": cam_b, "follow": plane_node, "shake": 0.08, "fade": Color(1, 0.2, 0.1, 0.0)},
		{"text": "", "dur": 1.2, "fade": Color(1, 1, 1, 1), "fade_t": 0.15, "sfx": "thud"},
		{"text": "Темнота. Дым. Тишина.", "dur": 3.5, "fade": Color(0, 0, 0, 1), "fade_t": 0.4},
	]
	cut.play(shots, _after_intro.bind(plane_node))

func _after_intro(plane_node: Node) -> void:
	plane_node.queue_free()
	_start_play()

func _on_picked(item: String) -> void:
	_update_objective()
	if item == "radio" and G.stage == 0:
		_radio_cutscene()
	elif item == "loot" and G.stage == 1 and G.found_notes.has("note2"):
		_note_cutscene()
	elif item == "case":
		_ending()

func _talk(lines: Array, cb: Callable) -> void:
	state = "cut"
	hud.visible = false
	player.move_in = Vector2.ZERO
	player.fire_held = false
	var shots := []
	for l in lines:
		shots.append({"text": l, "dur": 4.2})
	cut.play(shots, cb)

func _radio_cutscene() -> void:
	_talk([
		"[Рация, помехи] ...Орлов? Это Центр. Мы потеряли ваш борт.",
		"Кейс «Феникс» не должен попасть в чужие руки. Трекер показывает сигнал у заброшенного курорта.",
		"— Центр, нас сбили. Кто знал наш маршрут?.. Центр? Ответьте!",
	], _after_radio)

func _after_radio() -> void:
	G.stage = 1
	_update_objective()
	if G.found_notes.has("note2"):
		_note_cutscene()
	else:
		_back_to_play()

func _note_cutscene() -> void:
	_talk([
		"«Приказ №44. Груз «Феникс» подлежит списанию как утерянный при перевозке. Охрану не информировать.»",
		"— Нас списали заранее. Борт сбили не случайно.",
		"В бумагах упомянута Точка-9. Вход на неё ведёт через пещеру на северо-востоке.",
	], _after_note)

func _after_note() -> void:
	G.stage = 2
	_update_objective()
	_back_to_play()

func _back_to_play() -> void:
	state = "play"
	hud.visible = true
	hud.show_msg(objective_text(), 4.0)
	_save()
	_capture(true)

func _ending() -> void:
	G.stage = 4
	_update_objective()
	_talk([
		"Лог терминала: «Пуск ракеты с Точки-9 выполнен по заказу заместителя директора Соколова. ЧВК «Эгида» подтверждает.»",
		"— Значит, это были не враги. Нас сдали свои.",
		"Кейс «Феникс» теперь у тебя. Но те, кто стоял за ракетой, уже знают, что ты жив.",
		"КОНЕЦ ПЕРВОЙ ГЛАВЫ",
	], _end_to_menu)

func _end_to_menu() -> void:
	_save()
	_set_cave(false)
	player.global_position = spawn_point()
	show_menu()

# ------------------------------------------------------------ пещера
func _set_cave(on: bool) -> void:
	in_cave = on
	forest.active = not on
	sun.visible = not on
	if on:
		env.background_mode = Environment.BG_COLOR
		env.background_color = Color(0, 0, 0)
		env.ambient_light_energy = 0.05
		env.fog_density = 0.02
		env.fog_light_color = Color(0.02, 0.02, 0.03)
		player.flashlight.visible = true
	else:
		env.background_mode = Environment.BG_SKY
		env.fog_density = 0.006
		_update_sky()

func _on_portal(body: Node, mode: String) -> void:
	if body != player or state != "play" or tele_busy:
		return
	if mode == "in":
		_teleport(info["cave_spawn"], true)
		if G.stage < 3:
			G.stage = 3
			_update_objective()
			hud.show_msg(objective_text(), 4.0)
	else:
		var pt: Vector3 = info["portal"]
		_teleport(Vector3(pt.x, G.height(pt.x, pt.z + 6.0) + 1.0, pt.z + 6.0), false)

func _teleport(pos: Vector3, cave: bool) -> void:
	tele_busy = true
	var tw: Tween = cut.fade_to(Color(0, 0, 0, 1), 0.5)
	await tw.finished
	player.global_position = pos
	player.velocity = Vector3.ZERO
	_set_cave(cave)
	if not cave:
		await forest.preload_around(pos)
	await get_tree().create_timer(0.3).timeout
	cut.fade_to(Color(0, 0, 0, 0), 0.6)
	tele_busy = false

# ------------------------------------------------------------ смерть, огонь, сохранение
func _on_player_died() -> void:
	hud.show_msg("Вы погибли", 3.0)
	respawn_t = 3.0
	player.fire_held = false

func place_fire(pos: Vector3) -> void:
	Pois.campfire(self, pos)

func _save() -> void:
	var p: Vector3 = player.global_position
	G.save_data({"pos": [p.x, p.y, p.z]})

# ------------------------------------------------------------ инвентарь
func open_inventory() -> void:
	if state != "play":
		return
	inv_return = state
	state = "inv"
	get_tree().paused = true
	hud.visible = false
	inv_ui.visible = true
	inv_ui.refresh()
	Input.mouse_mode = Input.MOUSE_MODE_VISIBLE

func close_inventory() -> void:
	_save()
	inv_ui.visible = false
	get_tree().paused = false
	state = "play"
	hud.visible = true
	_capture(true)

# ------------------------------------------------------------ кадр и ввод
func _process(delta: float) -> void:
	if state == "menu":
		orbit_t += delta * 0.1
		var c: Vector3 = info["crash"]
		menu_cam.global_position = c + Vector3(cos(orbit_t) * 70.0, 28.0, sin(orbit_t) * 70.0)
		menu_cam.look_at(c + Vector3(0, 6, 0))
	if state == "menu" or state == "play" or state == "cut":
		time_h = fmod(time_h + delta / 45.0, 24.0)
		env_t -= delta
		if env_t <= 0.0:
			env_t = 0.6
			_update_sky()
	if state != "play":
		return
	hud.clock = "%02d:%02d" % [int(time_h), int(fmod(time_h, 1.0) * 60.0)]
	if G.kbm:
		var mv := Vector2(float(Input.is_key_pressed(KEY_D)) - float(Input.is_key_pressed(KEY_A)), float(Input.is_key_pressed(KEY_W)) - float(Input.is_key_pressed(KEY_S)))
		player.move_in = mv
		player.sprint_in = Input.is_key_pressed(KEY_SHIFT)
		player.want_crouch = kb_crouch or Input.is_key_pressed(KEY_CTRL)
		player.fire_held = kb_fire
		player.aim_held = kb_aim
	else:
		hud.apply()
	if respawn_t > 0.0:
		respawn_t -= delta
		if respawn_t <= 0.0:
			var pos := spawn_point()
			if in_cave:
				pos = info["cave_spawn"]
			player.reset(pos)
			hud.show_msg("Ты очнулся...", 2.0)
	save_t -= delta
	if save_t <= 0.0:
		save_t = 45.0
		_save()
	enemy_t -= delta
	if enemy_t <= 0.0:
		enemy_t = 90.0
		var alive := 0
		for e in enemies:
			if is_instance_valid(e) and e.type == "cannibal":
				alive += 1
		if alive < 6:
			var camp: Vector3 = info["camp"]
			_spawn_enemy({"pos": camp + Vector3(randf_range(-8, 8), 1.0, randf_range(-8, 8)), "type": "cannibal", "home": camp})

func _input(event: InputEvent) -> void:
	if event is InputEventScreenTouch:
		G.kbm = false
		kb_fire = false
		kb_aim = false
		return
	var real := false
	if event is InputEventMouse or event is InputEventKey:
		real = event.device != -1
	if not real:
		return
	if not G.kbm:
		G.kbm = true
		if state == "play":
			_capture(true)
	if state != "play":
		return
	if event is InputEventMouseMotion:
		player.look_in += event.relative
	elif event is InputEventMouseButton:
		if event.button_index == MOUSE_BUTTON_LEFT:
			kb_fire = event.pressed
		elif event.button_index == MOUSE_BUTTON_RIGHT:
			kb_aim = event.pressed
		elif event.pressed and event.button_index == MOUSE_BUTTON_WHEEL_UP:
			player.switch_to(clampi(player.cur - 1, 0, 2))
		elif event.pressed and event.button_index == MOUSE_BUTTON_WHEEL_DOWN:
			player.switch_to(clampi(player.cur + 1, 0, 2))
	elif event is InputEventKey and event.pressed and not event.echo:
		match event.keycode:
			KEY_R:
				player.do_reload()
			KEY_1:
				player.switch_to(0)
			KEY_2:
				player.switch_to(1)
			KEY_3:
				player.switch_to(2)
			KEY_E:
				player.interact()
			KEY_F:
				player.toggle_flashlight()
			KEY_SPACE:
				player.do_jump()
			KEY_C:
				kb_crouch = not kb_crouch
			KEY_TAB, KEY_ESCAPE, KEY_I:
				open_inventory()
