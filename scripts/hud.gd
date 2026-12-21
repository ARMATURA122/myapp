extends Control

# HUD и мультитач-управление: все кнопки рисуются кодом, каждый палец отслеживается отдельно.

var game = null
var touches: Dictionary = {}
var zones: Dictionary = {}

var in_throttle: float = 0.0
var in_brake: float = 0.0
var in_steer: float = 0.0
var in_drift: bool = false
var in_nitro: bool = false

const MINI_N: int = 25
const MINI_STEP: float = 12.0
var mini_cache := PackedByteArray()
var mini_timer: float = 0.0
var u: float = 1.0


func _ready() -> void:
    set_anchors_preset(Control.PRESET_FULL_RECT)
    mouse_filter = Control.MOUSE_FILTER_IGNORE
    mini_cache.resize(MINI_N * MINI_N)


func _notification(what: int) -> void:
    if what == NOTIFICATION_APPLICATION_FOCUS_OUT or what == NOTIFICATION_PAUSED:
        touches.clear()


func _calc_zones() -> void:
    var sz: Vector2 = get_viewport_rect().size
    u = sz.y / 720.0
    zones.clear()
    zones["pause"] = Rect2(sz.x - 84.0 * u, 16.0 * u, 68.0 * u, 68.0 * u)
    zones["reset"] = Rect2(sz.x - 164.0 * u, 16.0 * u, 68.0 * u, 68.0 * u)
    if game != null and not game.race_active:
        zones["race"] = Rect2(sz.x * 0.5 - 100.0 * u, 14.0 * u, 200.0 * u, 58.0 * u)
    zones["left"] = Rect2(30.0 * u, sz.y - 200.0 * u, 170.0 * u, 170.0 * u)
    zones["right"] = Rect2(215.0 * u, sz.y - 200.0 * u, 170.0 * u, 170.0 * u)
    zones["gas"] = Rect2(sz.x - 215.0 * u, sz.y - 215.0 * u, 195.0 * u, 195.0 * u)
    zones["brake"] = Rect2(sz.x - 425.0 * u, sz.y - 175.0 * u, 170.0 * u, 150.0 * u)
    zones["drift"] = Rect2(sz.x - 425.0 * u, sz.y - 345.0 * u, 170.0 * u, 150.0 * u)
    zones["nitro"] = Rect2(sz.x - 215.0 * u, sz.y - 410.0 * u, 195.0 * u, 175.0 * u)


func _zone_at(p: Vector2) -> String:
    for k in zones.keys():
        var r: Rect2 = zones[k]
        if r.has_point(p):
            return k
    return ""


func _input(event: InputEvent) -> void:
    if game == null or game.menu_open:
        return
    if event is InputEventScreenTouch:
        var e: InputEventScreenTouch = event
        if e.pressed:
            var z: String = _zone_at(e.position)
            if z == "pause":
                game.toggle_menu()
            elif z == "reset":
                game.reset_car()
            elif z == "race":
                game.start_race()
            elif z != "":
                touches[e.index] = z
        else:
            touches.erase(e.index)
    elif event is InputEventScreenDrag:
        var d: InputEventScreenDrag = event
        if touches.has(d.index):
            var z2: String = _zone_at(d.position)
            if z2 == "left" or z2 == "right" or z2 == "gas" or z2 == "brake" or z2 == "drift" or z2 == "nitro":
                touches[d.index] = z2


func _process(delta: float) -> void:
    if game == null or game.car == null:
        return
    _calc_zones()
    var vals: Array = touches.values()
    var l: bool = vals.has("left")
    var r: bool = vals.has("right")
    in_steer = (1.0 if l else 0.0) - (1.0 if r else 0.0)
    in_throttle = 1.0 if vals.has("gas") else 0.0
    in_brake = 1.0 if vals.has("brake") else 0.0
    in_drift = vals.has("drift")
    in_nitro = vals.has("nitro")
    mini_timer -= delta
    if mini_timer <= 0.0:
        mini_timer = 0.15
        _update_mini()
    queue_redraw()


func _update_mini() -> void:
    var p: Vector3 = game.car.global_position
    var half: int = MINI_N / 2
    for j in range(MINI_N):
        for i in range(MINI_N):
            var wx: float = p.x + float(i - half) * MINI_STEP
            var wz: float = p.z + float(j - half) * MINI_STEP
            mini_cache[j * MINI_N + i] = 1 if game.world.road_dist(wx, wz) < 7.0 else 0


# ------------------------------------------------------------------ рисование

func _draw() -> void:
    if game == null or game.car == null:
        return
    var font: Font = ThemeDB.fallback_font
    var sz: Vector2 = get_viewport_rect().size
    _draw_minimap(font)
    _draw_speedo(font, sz)
    _draw_race(font, sz)
    _draw_drift(font, sz)
    _draw_toasts(font, sz)
    _draw_touch(font, sz)
    # деньги
    draw_string(font, Vector2(sz.x - 330.0 * u, 62.0 * u), "$%d" % game.cash, HORIZONTAL_ALIGNMENT_RIGHT, 150.0 * u, int(30.0 * u), Color(0.6, 1.0, 0.6))


func _draw_minimap(font: Font) -> void:
    var c := Vector2(110.0 * u, 120.0 * u)
    var rad: float = 88.0 * u
    var car = game.car
    draw_circle(c, rad + 3.0 * u, Color(0, 0, 0, 0.45))
    draw_circle(c, rad, Color(0.07, 0.09, 0.12, 0.85))
    var f: Vector3 = -car.global_transform.basis.z
    var rot: float = -PI / 2.0 - atan2(f.z, f.x)
    var sc: float = rad / 150.0
    var half: int = MINI_N / 2
    var cell: float = MINI_STEP * sc
    for j in range(MINI_N):
        for i in range(MINI_N):
            if mini_cache[j * MINI_N + i] == 1:
                var off := Vector2(float(i - half) * MINI_STEP, float(j - half) * MINI_STEP).rotated(rot) * sc
                if off.length() < rad - cell * 0.5:
                    draw_rect(Rect2(c + off - Vector2(cell, cell) * 0.5, Vector2(cell, cell)), Color(0.75, 0.78, 0.85, 0.9))
    if game.race_active and game.race_pos.size() > game.cp_index:
        var g: Vector3 = game.race_pos[game.cp_index]
        var d := Vector2(g.x - car.global_position.x, g.z - car.global_position.z)
        var o: Vector2 = d.rotated(rot) * sc
        if o.length() > rad - 8.0 * u:
            o = o.normalized() * (rad - 8.0 * u)
        draw_circle(c + o, 6.0 * u, Color(0.2, 0.9, 1.0))
    var tri := PackedVector2Array([c + Vector2(0, -9.0 * u), c + Vector2(6.0 * u, 7.0 * u), c + Vector2(-6.0 * u, 7.0 * u)])
    draw_colored_polygon(tri, Color(1.0, 0.45, 0.2))


func _draw_speedo(font: Font, sz: Vector2) -> void:
    var car = game.car
    var c := Vector2(sz.x * 0.5, sz.y - 112.0 * u)
    var rad: float = 92.0 * u
    var a0: float = deg_to_rad(135.0)
    var sweep: float = deg_to_rad(270.0)
    draw_arc(c, rad, a0, a0 + sweep, 48, Color(1, 1, 1, 0.18), 9.0 * u, true)
    var ratio: float = clampf(car.speed_kmh / 320.0, 0.0, 1.0)
    var col: Color = Color(1, 1, 1).lerp(Color(1.0, 0.3, 0.15), ratio)
    if car.nitro_on:
        col = Color(0.3, 0.8, 1.0)
    if ratio > 0.01:
        draw_arc(c, rad, a0, a0 + sweep * ratio, 48, col, 9.0 * u, true)
    draw_string(font, c + Vector2(-80.0 * u, 18.0 * u), str(int(car.speed_kmh)), HORIZONTAL_ALIGNMENT_CENTER, 160.0 * u, int(58.0 * u), Color.WHITE)
    draw_string(font, c + Vector2(-60.0 * u, 44.0 * u), "км/ч", HORIZONTAL_ALIGNMENT_CENTER, 120.0 * u, int(20.0 * u), Color(1, 1, 1, 0.7))
    draw_string(font, c + Vector2(-30.0 * u, -34.0 * u), str(car.gear), HORIZONTAL_ALIGNMENT_CENTER, 60.0 * u, int(30.0 * u), Color(1.0, 0.8, 0.3))
    # нитро
    var bw: float = 200.0 * u
    var bx: float = c.x - bw * 0.5
    var by: float = sz.y - 18.0 * u
    draw_rect(Rect2(bx, by, bw, 9.0 * u), Color(1, 1, 1, 0.18))
    draw_rect(Rect2(bx, by, bw * car.nitro, 9.0 * u), Color(0.25, 0.75, 1.0))


func _draw_race(font: Font, sz: Vector2) -> void:
    var x: float = 226.0 * u
    if not game.race_active:
        var r: Rect2 = zones.get("race", Rect2())
        draw_rect(r, Color(0.1, 0.7, 1.0, 0.85), true)
        draw_string(font, r.position + Vector2(0, 38.0 * u), "ГОНКА", HORIZONTAL_ALIGNMENT_CENTER, r.size.x, int(30.0 * u), Color.WHITE)
        return
    draw_string(font, Vector2(x, 44.0 * u), "КП %d/%d" % [game.cp_index + 1, game.race_pos.size()], HORIZONTAL_ALIGNMENT_LEFT, -1, int(30.0 * u), Color(0.5, 0.95, 1.0))
    var tl: float = maxf(0.0, game.race_time)
    var tc: Color = Color.WHITE if tl > 8.0 else Color(1.0, 0.35, 0.3)
    draw_string(font, Vector2(x, 82.0 * u), "%.1f с" % tl, HORIZONTAL_ALIGNMENT_LEFT, -1, int(34.0 * u), tc)
    if game.race_pos.size() > game.cp_index:
        var g: Vector3 = game.race_pos[game.cp_index]
        var p: Vector3 = game.car.global_position
        var dist: float = Vector2(g.x - p.x, g.z - p.z).length()
        draw_string(font, Vector2(x, 112.0 * u), "%d м" % int(dist), HORIZONTAL_ALIGNMENT_LEFT, -1, int(24.0 * u), Color(1, 1, 1, 0.8))


func _draw_drift(font: Font, sz: Vector2) -> void:
    var car = game.car
    if car.drift_points < 1.0:
        return
    var a: float = 1.0 if car.drifting else 0.6
    draw_string(font, Vector2(0.0, 130.0 * u), "ДРИФТ  %d" % int(car.drift_points), HORIZONTAL_ALIGNMENT_CENTER, sz.x, int(46.0 * u), Color(1.0, 0.7, 0.2, a))
    draw_string(font, Vector2(0.0, 166.0 * u), "x%.1f" % car.drift_combo, HORIZONTAL_ALIGNMENT_CENTER, sz.x, int(30.0 * u), Color(1.0, 0.9, 0.5, a))


func _draw_toasts(font: Font, sz: Vector2) -> void:
    var y: float = 230.0 * u
    for t in game.toasts:
        var a: float = clampf(float(t["t"]) * 2.0, 0.0, 1.0)
        var c: Color = t["color"]
        c.a = a
        draw_string(font, Vector2(0.0, y), str(t["text"]), HORIZONTAL_ALIGNMENT_CENTER, sz.x, int(34.0 * u), c)
        y += 42.0 * u


func _btn(font: Font, zone: String, label: String, col: Color, size: int) -> void:
    if not zones.has(zone):
        return
    var r: Rect2 = zones[zone]
    var c: Vector2 = r.get_center()
    var rad: float = minf(r.size.x, r.size.y) * 0.5
    var down: bool = touches.values().has(zone)
    var fill: Color = col
    fill.a = 0.55 if down else 0.28
    draw_circle(c, rad, fill)
    draw_arc(c, rad, 0.0, TAU, 40, Color(col.r, col.g, col.b, 0.9), 3.0 * u, true)
    draw_string(font, c + Vector2(-rad, 10.0 * u), label, HORIZONTAL_ALIGNMENT_CENTER, rad * 2.0, int(float(size) * u), Color.WHITE)


func _draw_touch(font: Font, sz: Vector2) -> void:
    _btn(font, "gas", "ГАЗ", Color(0.2, 0.9, 0.35), 34)
    _btn(font, "brake", "ТОРМОЗ", Color(1.0, 0.25, 0.25), 24)
    _btn(font, "drift", "ДРИФТ", Color(1.0, 0.6, 0.15), 26)
    _btn(font, "nitro", "NITRO", Color(0.3, 0.8, 1.0), 30)
    if not game.tilt_mode:
        _btn(font, "left", "<", Color(0.85, 0.85, 0.95), 56)
        _btn(font, "right", ">", Color(0.85, 0.85, 0.95), 56)
    _btn(font, "pause", "II", Color(0.8, 0.8, 0.8), 28)
    _btn(font, "reset", "R", Color(0.8, 0.8, 0.8), 28)
