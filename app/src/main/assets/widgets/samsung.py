LOOP = (0, 1.8)

def draw(c, t, o):
    p = (t / 1.8) % 1
    for k in range(14):
        f = k / 14
        r = 190 * p * (1 - f * .85)
        a = int(110 * (1 - p) * (.3 + f))
        c.circle(200, 200, r, "#%02x%s" % (a, o["color"][1:7]))
    for i in range(24):
        q = i / 24 * 6.283 + p * 2
        c.circle(200 + 190 * p * c.cos(q), 200 + 190 * p * c.sin(q), 4 * (1 - p) + 1, "#ffffff")
