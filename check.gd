extends CanvasLayer

const FILES := ["res://tex.gd", "res://meshes.gd", "res://data.gd", "res://terrain.gd", "res://forest.gd", "res://pois.gd", "res://weapon_model.gd", "res://player.gd", "res://enemy.gd", "res://hud.gd", "res://inventory.gd", "res://cutscene.gd", "res://main.gd"]

var label: Label
var t := 0.0
var bad: Array = []

func _ready() -> void:
	layer = 100
	for f in FILES:
		var sc = load(f)
		if sc == null or not (sc is GDScript) or not sc.can_instantiate():
			bad.append(f)
	label = Label.new()
	label.position = Vector2(20, 12)
	label.add_theme_font_size_override("font_size", 22)
	label.add_theme_color_override("font_color", Color(1, 1, 0.5))
	label.add_theme_color_override("font_outline_color", Color(0, 0, 0))
	label.add_theme_constant_override("outline_size", 6)
	add_child(label)

func _process(delta: float) -> void:
	t += delta
	var g = get_node_or_null("/root/G")
	if not bad.is_empty():
		label.add_theme_color_override("font_color", Color(1, 0.4, 0.4))
		label.text = "ОШИБКА В ФАЙЛАХ (пришли скриншот):\n" + "\n".join(bad)
		return
	if g == null:
		label.text = "Не загрузился data.gd (G)"
		return
	if g.boot_done:
		if t > 3.0 or label.text == "":
			queue_free()
		else:
			label.text = ""
		return
	label.text = "Запуск: " + str(g.boot_text) + "  (" + str(int(t)) + " с)"
