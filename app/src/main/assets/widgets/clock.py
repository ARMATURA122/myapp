import math, time

def draw(c, t, o):
    n = time.localtime()
    for i in range(60):
        a = i / 60 * math.tau - math.pi / 2
        on = i <= n.tm_sec
        c.circle(200 + 175*math.cos(a), 200 + 175*math.sin(a), 5 if on else 2, o["color"] if on else "#555b66")
    c.text(200, 220, time.strftime("%H:%M", n), "#ffffff", 80)
    c.text(200, 270, time.strftime("%d.%m.%Y", n), "#9aa3b2", 26)
