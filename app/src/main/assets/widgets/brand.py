import math, random, time

# контуры знака (координаты исходной картинки 736x736)
TIP = [(336,92),(358,106),(369,65),(379,106),(397,94),(382,128),(355,128)]
STEM = [(355,110),(382,110),(382,650),(355,650)]
TOP = [(290,101),(234,202),(369,325),(504,203),(446,101),(548,203),(369,372),(189,203)]
OUT = [(369,325),(550,495),(371,672),(188,495)]
IN = [(369,370),(501,496),(371,625),(239,496)]

def inside(x, y, poly):
    hit = False
    for (x1, y1), (x2, y2) in zip(poly, poly[1:] + poly[:1]):
        if (y1 > y) != (y2 > y) and x < x1 + (y - y1) * (x2 - x1) / (y2 - y1):
            hit = not hit
    return hit

def solid(x, y):
    return (inside(x, y, TIP) or inside(x, y, STEM) or inside(x, y, TOP)
            or (inside(x, y, OUT) and not inside(x, y, IN)))

SX, SY = 6, 8
CELLS = []
for gy in range(30, 372, SY):
    for gx in range(98, 306, SX):
        if solid(gx * 1.84, gy * 1.84):
            CELLS.append((gx, gy, not solid(gx * 1.84, (gy + SY) * 1.84)))
EDGES = [(x, y) for x, y, bottom in CELLS if bottom]

def red(v):
    v = max(0.0, min(1.0, v))
    return "#%02x%02x%02x" % (int(40 + 215 * v), int(70 * v ** 6), int(55 * v ** 6))

LOOP = (0, 1.4)

def heartbeat(t):
    p = t % 1.4
    return math.exp(-((p - .15) / .08) ** 2) + .6 * math.exp(-((p - .43) / .09) ** 2)

def draw(c, t, o):
    beat = heartbeat(t)
    s = 1 + .045 * beat
    word = "BLOOD"
    # капли, стекающие с нижних краёв
    rnd = random.Random(7)
    for i in range(34):
        x, y = rnd.choice(EDGES)
        speed, phase = rnd.uniform(.18, .45), rnd.random()
        p = (t * speed + phase) % 1
        fall = p * p * (395 - y)
        x = 200 + (x - 200) * s
        for k in range(5):                      # хвост капли
            yy = y + fall - k * 7
            if yy > y:
                c.text(x, yy, "|" if k else "o", red((.85 - k * .15) * (1 - p * .6)), 11)
    # сам знак: форма не меняется, кровь течёт внутри неё
    for i, (x, y, bottom) in enumerate(CELLS):
        col = x // SX
        lag = math.sin(col * 12.9898) * 6
        flow = (math.sin(y * .055 - t * 4 + lag) + 1) / 2
        v = .45 + .4 * flow ** 3 + .35 * beat
        ch = word[(col + int(y / SY - t * 7 + lag)) % len(word)]
        c.text(200 + (x - 200) * s, 200 + (y - 200) * s, ch, red(v), 11)

# запуск в окне на компьютере (в виджете этот блок не выполняется)
if __name__ == "__main__":
    import tkinter as tk
    root = tk.Tk()
    root.title("brand")
    cv = tk.Canvas(root, width=800, height=800, bg="black", highlightthickness=0)
    cv.pack()

    class Screen:
        def text(self, x, y, s, color, size):
            cv.create_text(x * 2, y * 2, text=s, fill=color, font=("Consolas", -size * 2, "bold"))

    start = time.time()
    def loop():
        cv.delete("all")
        draw(Screen(), time.time() - start, {})
        root.after(30, loop)
    loop()
    root.mainloop()
