import json, math, os

class Canvas:
    sin, cos = staticmethod(math.sin), staticmethod(math.cos)
    def __init__(self): self.items = []
    def text(self, x, y, s, color="#ffffff", size=24): self.items.append(["t", color, x, y, size, str(s)])
    def circle(self, x, y, r, color="#ffffff"): self.items.append(["c", color, x, y, r])
    def rect(self, x, y, w, h, color="#ffffff"): self.items.append(["r", color, x, y, w, h])
    def line(self, x1, y1, x2, y2, color="#ffffff", width=3): self.items.append(["l", color, x1, y1, x2, y2, width])
    def photo(self): self.items.append(["p"])

cache = {}

def render(path, t, text, color, extras="{}"):
    m = os.path.getmtime(path)
    if path not in cache or cache[path][0] != m:
        env = {}
        exec(compile(open(path, encoding="utf-8").read(), os.path.basename(path), "exec"), env)
        cache[path] = (m, env["draw"], env.get("LOOP", (0, 4)))
    c = Canvas()
    o = json.loads(extras)
    o.update({"text": text or " ", "color": color})
    cache[path][1](c, t, o)
    return json.dumps(c.items)

def loop(path):
    try:
        render(path, 0, "x", "#ffffff")
        a, b = cache[path][2]
        return "%f,%f" % (a, b)
    except Exception:
        return "0,4"
