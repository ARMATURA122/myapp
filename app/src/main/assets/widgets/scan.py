LOOP = (0, 1.6)

def draw(c, t, o):
    sy = 90 + 220 * ((t / 1.6) % 1)
    for r in range(25, 150, 15):
        for i in range(80):
            a = 1.0 + i / 80 * 4.9
            x, y = 200 + r * c.cos(a), 215 + r * 1.25 * c.sin(a)
            hot = abs(y - sy) < 22
            c.circle(x, y, 3.5 if hot else 2.4, "#ffffff" if hot else o["color"])
