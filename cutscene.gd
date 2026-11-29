extends Control

var cam: Camera3D
var shots: Array = []
var idx := -1
var t := 0.0
var cur := {}
var done_cb: Callable
var label: Label
var top_bar: ColorRect
var bot_bar: ColorRect
var fade: ColorRect
var skip_btn: Button
var playing := false
var shake := 0.0

func _ready() -> void:
	set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	process_mode = Node.PROCESS_MODE_ALWAYS
	fade = ColorRect.new()
	fade.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	fade.color = Color(0, 0, 0, 0)
	fade.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(fade)
	top_bar = ColorRect.new()
	top_bar.color = Color(0, 0, 0, 1)
	top_bar.set_anchors_and_offsets_preset(Control.PRESET_TOP_WIDE)
	top_bar.custom_minimum_size = Vector2(0, 70)
	top_bar.size = Vector2(1280, 70)
	top_bar.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(top_bar)
	bot_bar = ColorRect.new()
	bot_bar.color = Color(0, 0, 0, 1)
	bot_bar.set_anchors_and_offsets_preset(Control.PRESET_BOTTOM_WIDE)
	bot_bar.custom_minimum_size = Vector2(0, 70)
	bot_bar.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(bot_bar)
	label = Label.new()
	label.set_anchors_and_offsets_preset(Control.PRESET_BOTTOM_WIDE)
	label.offset_top = -190
	label.offset_bottom = -80
	label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	label.add_theme_font_size_override("font_size", 24)
	label.add_theme_color_override("font_color", Color(1, 1, 1))
	label.add_theme_color_override("font_outline_color", Color(0, 0, 0))
	label.add_theme_constant_override("outline_size", 8)
	label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(label)
	skip_btn = Button.new()
	skip_btn.text = "Пропустить"
	skip_btn.position = Vector2(1100, 80)
	skip_btn.custom_minimum_size = Vector2(160, 44)
	skip_btn.pressed.connect(finish)
	add_child(skip_btn)
	_show_ui(false)

func _show_ui(on: bool) -> void:
	top_bar.visible = on
	bot_bar.visible = on
	label.visible = on
	skip_btn.visible = on

func fade_to(col: Color, dur: float) -> Tween:
	var tw := create_tween()
	tw.tween_property(fade, "color", col, dur)
	return tw

func play(list: Array, cb: Callable) -> void:
	shots = list
	idx = -1
	done_cb = cb
	playing = true
	_show_ui(true)
	_next()

func _next() -> void:
	idx += 1
	if idx >= shots.size():
		finish()
		return
	cur = shots[idx]
	t = 0.0
	label.text = str(cur.get("text", ""))
	shake = float(cur.get("shake", 0.0))
	if cur.has("fade"):
		fade_to(cur["fade"], float(cur.get("fade_t", 0.6)))
	if cur.has("sfx"):
		G.play(G.sfx[cur["sfx"]], -2.0)

func _process(delta: float) -> void:
	if not playing:
		return
	t += delta
	var dur := float(cur.get("dur", 3.0))
	if cur.has("from") and cam != null:
		var k := clampf(t / dur, 0.0, 1.0)
		k = k * k * (3.0 - 2.0 * k)
		var from: Vector3 = cur["from"]
		var to: Vector3 = cur.get("to", from)
		var pos := from.lerp(to, k)
		if shake > 0.0:
			pos += Vector3(randf_range(-shake, shake), randf_range(-shake, shake), randf_range(-shake, shake))
		cam.global_position = pos
		var look: Vector3 = cur.get("look", Vector3.ZERO)
		if cur.has("follow") and is_instance_valid(cur["follow"]):
			look = cur["follow"].global_position
		if look.distance_to(pos) > 0.5:
			cam.look_at(look)
	if t >= dur:
		_next()

func finish() -> void:
	if not playing:
		return
	playing = false
	_show_ui(false)
	fade_to(Color(0, 0, 0, 0), 0.8)
	if done_cb.is_valid():
		done_cb.call()
