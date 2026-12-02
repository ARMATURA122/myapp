LOOP = (0, 1.5)
COLS = ["#4285f4", "#ea4335", "#fbbc05", "#34a853"]

def draw(c, t, o):
    p = (t / 1.5) % 1
    for i in range(48):
        a = i / 48 * 6.283 + p * 3
        r = 20 + 170 * (1 - (1 - p) ** 2) * (.5 + (i % 4) * .15)
        c.circle(200 + r * c.cos(a), 200 + r * c.sin(a), 9 * (1 - p) + 2, COLS[i % 4])
