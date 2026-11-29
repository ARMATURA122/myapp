extends Control

var main = null
var tab := 0
var sel_item := ""
var sel_note := ""
var content: Control
var detail: Label
var use_btn: Button
var stat_label: Label

func _lbl(parent: Node, t: String, pos: Vector2, size: int, col := Color.WHITE) -> Label:
	var l := Label.new()
	l.text = t
	l.position = pos
	l.add_theme_font_size_override("font_size", size)
	l.add_theme_color_override("font_color", col)
	parent.add_child(l)
	return l

func _btn(parent: Node, t: String, pos: Vector2, sz: Vector2, size := 18) -> Button:
	var b := Button.new()
	b.text = t
	b.position = pos
	b.custom_minimum_size = sz
	b.size = sz
	b.add_theme_font_size_override("font_size", size)
	parent.add_child(b)
	return b

func _ready() -> void:
	process_mode = Node.PROCESS_MODE_ALWAYS
	set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	var bg := ColorRect.new()
	bg.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	bg.color = Color(0.04, 0.05, 0.04, 0.94)
	add_child(bg)
	_lbl(self, "РЮКЗАК", Vector2(30, 14), 30, Color(0.85, 0.9, 0.7))
	var names := ["Рюкзак", "Крафт", "Журнал"]
	for i in 3:
		var b := _btn(self, names[i], Vector2(30 + i * 190, 66), Vector2(180, 48), 20)
		b.pressed.connect(_on_tab.bind(i))
	content = Control.new()
	content.position = Vector2(30, 130)
	content.size = Vector2(760, 560)
	add_child(content)
	detail = _lbl(self, "", Vector2(830, 130), 18, Color(0.9, 0.95, 0.9))
	detail.custom_minimum_size = Vector2(420, 200)
	detail.size = Vector2(420, 200)
	detail.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	use_btn = _btn(self, "Использовать", Vector2(830, 350), Vector2(240, 54), 20)
	use_btn.pressed.connect(_on_use)
	stat_label = _lbl(self, "", Vector2(830, 430), 17, Color(0.8, 0.9, 1.0))
	var close := _btn(self, "ЗАКРЫТЬ", Vector2(1030, 640), Vector2(220, 60), 22)
	close.pressed.connect(_on_close)

func _process(_d: float) -> void:
	if visible and main != null and main.player != null:
		var p = main.player
		stat_label.text = "Здоровье: %d\nВыносливость: %d\nСытость: %d\nЖажда: %d\n\nОружие: Топор%s%s" % [
			int(p.health), int(p.stamina), int(p.hunger), int(p.thirst),
			", Пистолет" if G.weapons_owned.get("pistol", false) else "", ", Винтовка" if G.weapons_owned.get("rifle", false) else ""]

func refresh() -> void:
	for c in content.get_children():
		c.queue_free()
	use_btn.visible = false
	match tab:
		0:
			_build_items()
		1:
			_build_craft()
		2:
			_build_journal()

func _build_items() -> void:
	var n := 0
	for id in G.inv.keys():
		var b := _btn(content, "%s\nx%d" % [str(G.ITEMS[id][0]), int(G.inv[id])], Vector2((n % 5) * 148, (n / 5) * 112), Vector2(140, 104), 16)
		b.pressed.connect(_on_item.bind(id))
		if id == sel_item:
			b.modulate = Color(0.8, 1.0, 0.8)
		n += 1
	if n == 0:
		_lbl(content, "Рюкзак пуст", Vector2(10, 10), 20)
	if sel_item != "" and G.inv.has(sel_item):
		detail.text = str(G.ITEMS[sel_item][0]) + "\n\n" + str(G.ITEMS[sel_item][1])
		use_btn.visible = sel_item in ["can", "water", "medkit", "bandage", "torch", "campfire"]
	else:
		detail.text = "Выбери предмет"

func _build_craft() -> void:
	var i := 0
	for r in G.RECIPES:
		var need := []
		for k in r["need"].keys():
			need.append("%s x%d" % [str(G.ITEMS[k][0]), int(r["need"][k])])
		var b := _btn(content, "%s  <-  %s" % [str(G.ITEMS[r["out"]][0]), ", ".join(need)], Vector2(0, i * 66), Vector2(740, 56), 18)
		b.disabled = not G.can_craft(r)
		b.pressed.connect(_on_craft.bind(i))
		i += 1
	detail.text = "Собирай предметы: палки и камни лежат на земле, брёвна получаются при рубке деревьев топором. Ткань падает из ящиков."

func _build_journal() -> void:
	_lbl(content, "ЗАДАЧА: " + main.objective_text(), Vector2(0, 0), 20, Color(1, 0.92, 0.6))
	var i := 0
	for id in G.found_notes:
		var b := _btn(content, str(G.ITEMS[id][0]), Vector2(0, 60 + i * 60), Vector2(740, 52), 18)
		b.pressed.connect(_on_note.bind(id))
		i += 1
	if sel_note != "":
		detail.text = str(G.ITEMS[sel_note][0]) + "\n\n" + str(G.ITEMS[sel_note][1])
	else:
		detail.text = "Найденные записки и документы появляются здесь."

func _on_tab(i: int) -> void:
	tab = i
	refresh()

func _on_item(id: String) -> void:
	sel_item = id
	refresh()

func _on_note(id: String) -> void:
	sel_note = id
	refresh()

func _on_use() -> void:
	if sel_item != "" and main.player != null:
		main.player.use_item(sel_item)
		if not G.inv.has(sel_item):
			sel_item = ""
		refresh()

func _on_craft(i: int) -> void:
	G.craft(G.RECIPES[i])
	refresh()

func _on_close() -> void:
	main.close_inventory()

func _input(event: InputEvent) -> void:
	if visible and event is InputEventKey and event.pressed and not event.echo:
		if event.keycode == KEY_TAB or event.keycode == KEY_ESCAPE or event.keycode == KEY_I:
			main.close_inventory()
