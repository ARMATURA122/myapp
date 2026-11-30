import math, random

LOOP = (2.6, 6.98)

def draw(c, t, o):
    p = t % 12
    k = max(0, min(1, p / 2.5, (12 - p) / 1.5))   # сборка и распад
    word, a, i = o["text"] + " ", t * 0.9, 0
    rnd = random.Random(1)
    for row in range(33):
        for col in range(45):
            x, y = (col - 22) / 22, (row - 16) / 16
            if x*x + y*y > 0.66: continue
            u = x*math.cos(a) + y*math.sin(a)
            v = -x*math.sin(a) + y*math.cos(a)
            light = u > 0
            top, low = math.hypot(u, v - .4), math.hypot(u, v + .4)
            if top < .4: light = True
            if low < .4: light = False
            if top < .13: light = False
            if low < .13: light = True
            sx, sy = rnd.uniform(-1, 1), rnd.uniform(-1, 1)
            e = k * k * (3 - 2*k)
            px = 200 + 180 * (x*e + sx*(1-e))
            py = 200 + 180 * (y*e + sy*(1-e))
            c.text(px, py, word[i % len(word)], "#eef0f4" if light else o["color"], 12)
            i += 1
    for n in range(80):
        q = n / 80 * math.tau - t * .4
        if n / 80 < k:
            c.text(200 + 183*math.cos(q), 204 + 183*math.sin(q), ":", o["color"], 14)
