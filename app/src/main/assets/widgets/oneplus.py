LOOP = (0, 1.6)

def draw(c, t, o):
    for k in range(3):
        p = (t / 1.6 - k * .18) % 1
        r = 25 + 165 * p
        a = int(220 * (1 - p) ** 1.5)
        for i in range(60):
            q = i / 60 * 6.283
            c.circle(200 + r * c.cos(q), 200 + r * c.sin(q), 3.2 * (1 - p) + 1.2, "#%02x%s" % (a, o["color"][1:7]))
    c.circle(200, 200, 14 + 4 * c.sin(t * 6), "#ffffff")
