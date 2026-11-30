import random

LOOP = (0, 1.5)

def draw(c, t, o):
    r = random.Random(3)
    for i in range(120):
        a, speed, off = r.uniform(0, 6.283), r.uniform(.6, 1), r.random()
        p = (t / 1.5 + off * .35) % 1
        d = 190 * speed * (1 - (1 - p) ** 3)
        x, y = 200 + d * c.cos(a), 200 + d * c.sin(a)
        c.line(200 + d * .8 * c.cos(a), 200 + d * .8 * c.sin(a), x, y, o["color"], 5 * (1 - p))
        c.circle(x, y, 4 * (1 - p), "#ffffff")
