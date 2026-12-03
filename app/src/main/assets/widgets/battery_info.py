import math

def draw(c, t, o):
    lv = o.get("battery", 50)
    for i in range(100):
        a = -math.pi / 2 + i / 100 * math.tau
        on = i < lv
        c.circle(200 + 150 * math.cos(a), 200 + 150 * math.sin(a), 6 if on else 2.5, o["color"] if on else "#444444")
    c.text(200, 215, "%d%%" % lv, "#ffffff", 64)
    c.text(200, 255, "заряжается" if o.get("charging") else o.get("track") or "", "#aaaaaa", 20)
