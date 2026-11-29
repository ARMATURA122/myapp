extends RefCounted

static var _c := {}

static func _tex(img: Image) -> ImageTexture:
	img.generate_mipmaps()
	return ImageTexture.create_from_image(img)

static func noise(c0: Color, c1: Color, freq: float, size := 256) -> NoiseTexture2D:
	var n := FastNoiseLite.new()
	n.frequency = freq
	n.fractal_octaves = 4
	var t := NoiseTexture2D.new()
	t.noise = n
	t.width = size
	t.height = size
	t.seamless = true
	var g := Gradient.new()
	g.set_color(0, c0)
	g.set_color(1, c1)
	t.color_ramp = g
	return t

static func normal_noise(freq: float, bump := 4.0, size := 256) -> NoiseTexture2D:
	var n := FastNoiseLite.new()
	n.frequency = freq
	n.fractal_octaves = 4
	var t := NoiseTexture2D.new()
	t.noise = n
	t.width = size
	t.height = size
	t.seamless = true
	t.as_normal_map = true
	t.bump_strength = bump
	return t

static func bark() -> ImageTexture:
	var key: String = "bark"
	if _c.has(key):
		return _c[key]
	var img := Image.create(128, 128, false, Image.FORMAT_RGBA8)
	var n := FastNoiseLite.new()
	n.frequency = 0.08
	for y in 128:
		for x in 128:
			var v := n.get_noise_2d(x * 3.0, y * 0.35) * 0.5 + 0.5
			var c := Color(0.2, 0.13, 0.08).lerp(Color(0.44, 0.31, 0.2), v)
			if x % 16 < 2:
				c = c.darkened(0.35)
			img.set_pixel(x, y, c)
	var tex := _tex(img)
	_c[key] = tex
	return tex

static func needles() -> ImageTexture:
	var key: String = "needles"
	if _c.has(key):
		return _c[key]
	var img := Image.create(128, 128, false, Image.FORMAT_RGBA8)
	var n := FastNoiseLite.new()
	n.frequency = 0.1
	var rng := RandomNumberGenerator.new()
	rng.seed = 4
	for y in 128:
		for x in 128:
			var v := n.get_noise_2d(x * 2.5, y * 0.7) * 0.5 + 0.5
			var c := Color(0.04, 0.17, 0.07).lerp(Color(0.2, 0.4, 0.13), v)
			if rng.randf() < 0.06:
				c = c.darkened(0.4)
			img.set_pixel(x, y, c)
	var tex := _tex(img)
	_c[key] = tex
	return tex

static func blade() -> ImageTexture:
	var key: String = "blade"
	if _c.has(key):
		return _c[key]
	var w := 64
	var h := 64
	var img := Image.create(w, h, false, Image.FORMAT_RGBA8)
	var rng := RandomNumberGenerator.new()
	rng.seed = 21
	var bx: Array = []
	var ty: Array = []
	for i in 8:
		bx.append((i + 0.5) * w / 8.0 + rng.randf_range(-3.0, 3.0))
		ty.append(h * (0.05 + 0.4 * rng.randf()))
	for y in h:
		for x in w:
			var col := Color(0, 0, 0, 0)
			for i in 8:
				if y >= ty[i]:
					var frac: float = (y - float(ty[i])) / (h - float(ty[i]))
					var cx: float = bx[i] + sin(y * 0.09 + i) * 2.0
					var half := lerpf(0.4, 3.0, frac)
					if absf(x - cx) <= half:
						col = Color(0.5, 0.65, 0.22).lerp(Color(0.1, 0.28, 0.07), frac)
						col.a = 1.0
			img.set_pixel(x, y, col)
	var tex := _tex(img)
	_c[key] = tex
	return tex

static func planks(tint := Color(1, 1, 1)) -> ImageTexture:
	var key: String = "planks" + str(tint)
	if _c.has(key):
		return _c[key]
	var img := Image.create(128, 128, false, Image.FORMAT_RGBA8)
	var n := FastNoiseLite.new()
	n.frequency = 0.05
	var rng := RandomNumberGenerator.new()
	rng.seed = 8
	var shades: Array = []
	for i in 4:
		shades.append(rng.randf_range(0.75, 1.15))
	for y in 128:
		for x in 128:
			var pidx := x / 32
			var g := n.get_noise_2d(x * 0.4, y * 3.0) * 0.5 + 0.5
			var c := Color(0.36, 0.24, 0.13).lerp(Color(0.55, 0.4, 0.24), g) * float(shades[pidx])
			if x % 32 < 2:
				c = c.darkened(0.5)
			c.a = 1.0
			img.set_pixel(x, y, c * tint)
	var tex := _tex(img)
	_c[key] = tex
	return tex

static func metal() -> ImageTexture:
	var key: String = "metal"
	if _c.has(key):
		return _c[key]
	var img := Image.create(128, 128, false, Image.FORMAT_RGBA8)
	var n := FastNoiseLite.new()
	n.frequency = 0.03
	for y in 128:
		for x in 128:
			var v := n.get_noise_2d(x, y) * 0.5 + 0.5
			var c := Color(0.62, 0.64, 0.67).lerp(Color(0.8, 0.82, 0.85), v)
			var soot := n.get_noise_2d(x * 0.5 + 200.0, y * 0.5) * 0.5 + 0.5
			if soot > 0.62:
				c = c.darkened((soot - 0.62) * 2.2)
			if x % 64 < 1 or y % 64 < 1:
				c = c.darkened(0.45)
			if x % 16 == 4 and (y % 64 == 5 or y % 64 == 58):
				c = c.darkened(0.3)
			c.a = 1.0
			img.set_pixel(x, y, c)
	var tex := _tex(img)
	_c[key] = tex
	return tex

static func fabric(base: Color) -> ImageTexture:
	var key: String = "fab" + str(base)
	if _c.has(key):
		return _c[key]
	var img := Image.create(64, 64, false, Image.FORMAT_RGBA8)
	var n := FastNoiseLite.new()
	n.frequency = 0.1
	for y in 64:
		for x in 64:
			var weave := 0.88 if (x / 2 + y / 2) % 2 == 0 else 1.0
			var v := n.get_noise_2d(x, y) * 0.2 + 0.9
			var c := base * weave * v
			c.a = 1.0
			img.set_pixel(x, y, c)
	var tex := _tex(img)
	_c[key] = tex
	return tex

static func skin(tone: Color, paint: bool) -> ImageTexture:
	var key: String = "skin" + str(tone) + str(paint)
	if _c.has(key):
		return _c[key]
	var img := Image.create(64, 64, false, Image.FORMAT_RGBA8)
	var n := FastNoiseLite.new()
	n.frequency = 0.15
	for y in 64:
		for x in 64:
			var v := n.get_noise_2d(x, y) * 0.15 + 0.92
			var c := tone * v
			if paint and (y % 16) < 4:
				c = Color(0.75, 0.75, 0.7) if (y / 16) % 2 == 0 else Color(0.55, 0.08, 0.06)
			c.a = 1.0
			img.set_pixel(x, y, c)
	var tex := _tex(img)
	_c[key] = tex
	return tex
