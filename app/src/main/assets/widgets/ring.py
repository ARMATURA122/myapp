LOOP = (0, 1.6)

def draw(c, t, o):
    for k in range(3):
        p = (t / 1.6 + k / 3) % 1
        r = 40 + 150 * p
        a = "#%02x" % int(255 * (1 - p))
        for i in range(72):
            q = i / 72 * 6.283 + t * (k + 1)
            c.circle(200 + r * c.cos(q), 200 + r * c.sin(q), 1 + 4 * (1 - p), a + o["color"][1:7])
