import time

def draw(c, t, o):
    c.photo()
    c.rect(0, 310, 400, 90, "#99000000")
    c.text(200, 368, time.strftime("%H:%M"), "#ffffff", 48)
