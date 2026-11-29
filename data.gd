extends Node

const SAVE_PATH := "user://forest_save.json"
const MAP := 200.0

const ITEMS := {
	"log": ["Бревно", "Нужно для костра."],
	"stick": ["Палка", "Нужна для крафта."],
	"stone": ["Камень", "Можно использовать для крафта."],
	"cloth": ["Ткань", "Обрывки одежды. Для бинтов и факелов."],
	"can": ["Консервы", "Утоляют голод."],
	"water": ["Вода", "Утоляет жажду."],
	"medkit": ["Аптечка", "Восстанавливает 60 здоровья."],
	"bandage": ["Бинт", "Восстанавливает 25 здоровья."],
	"torch": ["Факел", "Горит рядом с тобой несколько минут."],
	"campfire": ["Костёр", "Ставится перед тобой, согревает и светит."],
	"ammo": ["Патроны", "Для пистолета и винтовки."],
	"radio": ["Рация", "Сломана, но ещё ловит эфир."],
	"case": ["Кейс «Феникс»", "Объект, который ты должен был охранять."],
	"note1": ["Записка: бортжурнал", "«Борт-7 потерял связь. Маршрут изменён без согласования...»"],
	"note2": ["Приказ №44", "«Груз «Феникс» подлежит списанию как утерянный при перевозке. Охрану не информировать. С.»"],
	"note3": ["Лог терминала", "«Пуск ракеты с Точки-9 выполнен по заказу заместителя директора Соколова. ЧВК «Эгида» подтверждает.»"],
}

const RECIPES := [
	{"out": "bandage", "need": {"cloth": 2}},
	{"out": "torch", "need": {"stick": 1, "cloth": 1}},
	{"out": "campfire", "need": {"log": 3, "stick": 2}},
]

const WEAPONS := {
	"axe": {"name": "Топор", "dmg": 35.0, "rpm": 100.0, "mag": 0, "reload": 0.0, "spread": 0.0, "recoil": 0.0, "auto": false, "zoom": 1.0, "pellets": 1, "noise": 25.0},
	"pistol": {"name": "Пистолет", "dmg": 30.0, "rpm": 300.0, "mag": 12, "reload": 1.5, "spread": 0.012, "recoil": 0.9, "auto": false, "zoom": 1.0, "pellets": 1, "noise": 70.0},
	"rifle": {"name": "Винтовка", "dmg": 45.0, "rpm": 420.0, "mag": 20, "reload": 2.4, "spread": 0.008, "recoil": 1.2, "auto": true, "zoom": 1.5, "pellets": 1, "noise": 90.0},
}

var inv := {"ammo": 24, "can": 1, "water": 1, "cloth": 2}
var weapons_owned := {"axe": true, "pistol": true, "rifle": false}
var stage := 0
var found_notes: Array = []
var settings := {"quality": 1, "res": 0.85, "fps_cap": 120, "fov": 75.0, "sens": 0.18}
var hud := {}
var kbm := false
var forest = null
var pois: Array = []
var noise := FastNoiseLite.new()
var ridge := FastNoiseLite.new()
var sfx := {}
var objective := Vector3.ZERO
var boot_text := ""
var boot_done := false
var saved_pos := Vector3.ZERO

var _blood_mesh: SphereMesh
var _blood_mat: StandardMaterial3D
var _tracer_mat: StandardMaterial3D
var _spark_mat: StandardMaterial3D

func _ready() -> void:
	noise.seed = 7
	noise.frequency = 0.006
	noise.fractal_octaves = 4
	ridge.seed = 9
	ridge.frequency = 0.014
	pois = [
		{"id": "crash", "pos": Vector2(-40, 30), "r": 30.0, "h": 3.0},
		{"id": "resort", "pos": Vector2(-110, -110), "r": 32.0, "h": 3.5},
		{"id": "camp", "pos": Vector2(110, -70), "r": 30.0, "h": 3.0},
		{"id": "portal", "pos": Vector2(75, 125), "r": 18.0, "h": 3.5},
	]
	load_data()
	_make_sounds()
	_blood_mesh = SphereMesh.new()
	_blood_mesh.radius = 0.025
	_blood_mesh.height = 0.05
	_blood_mesh.radial_segments = 5
	_blood_mesh.rings = 3
	_blood_mat = StandardMaterial3D.new()
	_blood_mat.albedo_color = Color(0.6, 0.02, 0.02)
	_blood_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	_tracer_mat = StandardMaterial3D.new()
	_tracer_mat.albedo_color = Color(1.0, 0.85, 0.4)
	_tracer_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	_spark_mat = StandardMaterial3D.new()
	_spark_mat.albedo_color = Color(1.0, 0.7, 0.3)
	_spark_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	Engine.max_fps = int(settings["fps_cap"])

# ------------------------------------------------------------ рельеф
func height(x: float, z: float) -> float:
	var h := noise.get_noise_2d(x, z) * 16.0 + ridge.get_noise_2d(x, z) * 5.0 + 2.5
	var e := maxf(absf(x), absf(z))
	if e > MAP - 45.0:
		h += (e - (MAP - 45.0)) * 0.7
	var p2 := Vector2(x, z)
	for p in pois:
		var d := p2.distance_to(p["pos"])
		var r: float = p["r"]
		if d < r:
			var w := 1.0 - smoothstep(r * 0.55, r, d)
			h = lerpf(h, float(p["h"]), w)
	return h

func near_poi(x: float, z: float, extra := 0.0) -> bool:
	var p2 := Vector2(x, z)
	for p in pois:
		if p2.distance_to(p["pos"]) < float(p["r"]) + extra:
			return true
	return false

func poi_pos(id: String) -> Vector3:
	for p in pois:
		if p["id"] == id:
			var v: Vector2 = p["pos"]
			return Vector3(v.x, height(v.x, v.y), v.y)
	return Vector3.ZERO

# ------------------------------------------------------------ предметы
func add_item(id: String, n := 1) -> void:
	inv[id] = int(inv.get(id, 0)) + n

func has_item(id: String, n := 1) -> bool:
	return int(inv.get(id, 0)) >= n

func take_item(id: String, n := 1) -> bool:
	if not has_item(id, n):
		return false
	inv[id] = int(inv[id]) - n
	if int(inv[id]) <= 0:
		inv.erase(id)
	return true

func can_craft(r: Dictionary) -> bool:
	for k in r["need"].keys():
		if not has_item(k, int(r["need"][k])):
			return false
	return true

func craft(r: Dictionary) -> void:
	if not can_craft(r):
		return
	for k in r["need"].keys():
		take_item(k, int(r["need"][k]))
	add_item(r["out"], 1)

# ------------------------------------------------------------ сохранение
func save_data(extra := {}) -> void:
	var f := FileAccess.open(SAVE_PATH, FileAccess.WRITE)
	if f:
		var d := {"settings": settings, "hud": hud, "inv": inv, "owned": weapons_owned, "stage": stage, "notes": found_notes}
		d.merge(extra)
		f.store_string(JSON.stringify(d))

func has_save() -> bool:
	if not FileAccess.file_exists(SAVE_PATH):
		return false
	var d = JSON.parse_string(FileAccess.get_file_as_string(SAVE_PATH))
	return d is Dictionary and int(d.get("stage", 0)) > 0

func load_data() -> void:
	if not FileAccess.file_exists(SAVE_PATH):
		return
	var d = JSON.parse_string(FileAccess.get_file_as_string(SAVE_PATH))
	if not (d is Dictionary):
		return
	var s: Dictionary = d.get("settings", {})
	for k in s.keys():
		settings[k] = s[k]
	hud = d.get("hud", {})

func load_progress() -> void:
	var d = JSON.parse_string(FileAccess.get_file_as_string(SAVE_PATH))
	if not (d is Dictionary):
		return
	inv = {}
	var si: Dictionary = d.get("inv", {})
	for k in si.keys():
		inv[k] = int(si[k])
	weapons_owned = d.get("owned", weapons_owned)
	stage = int(d.get("stage", 0))
	found_notes = d.get("notes", [])
	var pa = d.get("pos", null)
	if pa is Array and pa.size() == 3:
		saved_pos = Vector3(float(pa[0]), float(pa[1]), float(pa[2]))

func hud_pos(id: String, def: Array) -> Array:
	if hud.has(id):
		var h: Array = hud[id]
		if h.size() >= 3:
			return [float(h[0]), float(h[1]), float(h[2])]
	return def

# ------------------------------------------------------------ звуки (синтез)
func _noise_wav(dur: float, decay: float, vol: float, freq: float) -> AudioStreamWAV:
	var rate := 22050
	var n := int(dur * rate)
	var data := PackedByteArray()
	data.resize(n * 2)
	var rng := RandomNumberGenerator.new()
	rng.seed = 5
	for i in n:
		var t := float(i) / rate
		var env := exp(-t * decay)
		var s := (rng.randf() * 2.0 - 1.0) * env * vol + sin(t * freq * TAU) * env * vol * 0.5
		data.encode_s16(i * 2, int(clampf(s, -1.0, 1.0) * 30000.0))
	var w := AudioStreamWAV.new()
	w.format = AudioStreamWAV.FORMAT_16_BITS
	w.mix_rate = rate
	w.stereo = false
	w.data = data
	return w

func _make_sounds() -> void:
	sfx["shot"] = _noise_wav(0.25, 18.0, 0.9, 90.0)
	sfx["click"] = _noise_wav(0.05, 120.0, 0.5, 1800.0)
	sfx["thud"] = _noise_wav(0.18, 25.0, 0.8, 60.0)
	sfx["swish"] = _noise_wav(0.2, 12.0, 0.3, 600.0)
	sfx["chop"] = _noise_wav(0.14, 40.0, 0.9, 260.0)
	sfx["pick"] = _noise_wav(0.08, 60.0, 0.3, 900.0)
	var rate := 22050
	var n := rate * 4
	var data := PackedByteArray()
	data.resize(n * 2)
	var rng := RandomNumberGenerator.new()
	rng.seed = 3
	var lp := 0.0
	for i in n:
		lp += (rng.randf() * 2.0 - 1.0 - lp) * 0.03
		data.encode_s16(i * 2, int(clampf(lp * 0.9, -1.0, 1.0) * 9000.0))
	var w := AudioStreamWAV.new()
	w.format = AudioStreamWAV.FORMAT_16_BITS
	w.mix_rate = rate
	w.stereo = false
	w.data = data
	w.loop_mode = AudioStreamWAV.LOOP_FORWARD
	w.loop_begin = 0
	w.loop_end = n
	sfx["wind"] = w

func play(stream, vol := 0.0) -> void:
	if stream == null:
		return
	var pl := AudioStreamPlayer.new()
	pl.stream = stream
	pl.volume_db = vol
	add_child(pl)
	pl.finished.connect(pl.queue_free)
	pl.play()

# ------------------------------------------------------------ эффекты
func blood(pos: Vector3, dir: Vector3, amount := 14) -> void:
	var scene := get_tree().current_scene
	if scene == null:
		return
	var p := CPUParticles3D.new()
	p.one_shot = true
	p.explosiveness = 1.0
	p.amount = amount
	p.lifetime = 0.6
	p.mesh = _blood_mesh
	p.material_override = _blood_mat
	p.direction = dir
	p.spread = 55.0
	p.initial_velocity_min = 2.0
	p.initial_velocity_max = 5.5
	p.gravity = Vector3(0, -9.0, 0)
	scene.add_child(p)
	p.global_position = pos
	p.emitting = true
	get_tree().create_timer(1.2).timeout.connect(p.queue_free)

func tracer(a: Vector3, b: Vector3) -> void:
	var scene := get_tree().current_scene
	if scene == null:
		return
	var d := a.distance_to(b)
	if d < 0.5:
		return
	var mi := MeshInstance3D.new()
	var bm := BoxMesh.new()
	bm.size = Vector3(0.012, 0.012, d)
	mi.mesh = bm
	mi.material_override = _tracer_mat
	scene.add_child(mi)
	mi.global_position = (a + b) * 0.5
	var up := Vector3.UP
	if absf((b - a).normalized().y) > 0.98:
		up = Vector3.RIGHT
	mi.look_at(b, up)
	get_tree().create_timer(0.05).timeout.connect(mi.queue_free)

func spark(pos: Vector3) -> void:
	var scene := get_tree().current_scene
	if scene == null:
		return
	var mi := MeshInstance3D.new()
	var bm := BoxMesh.new()
	bm.size = Vector3(0.07, 0.07, 0.07)
	mi.mesh = bm
	mi.material_override = _spark_mat
	scene.add_child(mi)
	mi.global_position = pos
	get_tree().create_timer(0.08).timeout.connect(mi.queue_free)

func chips(pos: Vector3, dir: Vector3) -> void:
	spark(pos)
