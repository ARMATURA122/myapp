import json, math, os, threading, traceback
try:
    import ctypes
except Exception:
    ctypes = None

LIMIT = 3.0       # секунд на один кадр или проверку
MAX_ITEMS = 15000  # больше элементов за кадр рисовать не даём

class Timeout(Exception):
    pass

class Canvas:
    sin, cos = staticmethod(math.sin), staticmethod(math.cos)
    def __init__(self): self.items = []
    def _add(self, item):
        if len(self.items) >= MAX_ITEMS:
            raise RuntimeError("Слишком много элементов за один кадр (больше %d)" % MAX_ITEMS)
        self.items.append(item)
    def text(self, x, y, s, color="#ffffff", size=24): self._add(["t", color, x, y, size, str(s)])
    def circle(self, x, y, r, color="#ffffff"): self._add(["c", color, x, y, r])
    def rect(self, x, y, w, h, color="#ffffff"): self._add(["r", color, x, y, w, h])
    def line(self, x1, y1, x2, y2, color="#ffffff", width=3): self._add(["l", color, x1, y1, x2, y2, width])
    def photo(self): self._add(["p"])

cache = {}

def _guard():
    # если скрипт зависает (например, бесконечный цикл), через LIMIT секунд в него бросается исключение
    if ctypes is None:
        return None
    tid = threading.get_ident()
    def kill():
        try:
            ctypes.pythonapi.PyThreadState_SetAsyncExc(ctypes.c_ulong(tid), ctypes.py_object(Timeout))
        except Exception:
            pass
    t = threading.Timer(LIMIT, kill)
    t.daemon = True
    t.start()
    return t

def _line(e, name):
    if isinstance(e, SyntaxError) and e.lineno:
        return " (строка %d)" % e.lineno
    for fr in reversed(traceback.extract_tb(e.__traceback__)):
        if fr.filename == name:
            return " (строка %d)" % fr.lineno
    return ""

def _fail(e, path):
    name = os.path.basename(path)
    if isinstance(e, Timeout):
        return RuntimeError("Скрипт работает дольше %d с: проверь бесконечные циклы" % LIMIT)
    return RuntimeError("%s: %s%s" % (type(e).__name__, e, _line(e, name)))

def _load(path):
    m = os.path.getmtime(path)
    if path not in cache or cache[path][0] != m:
        env = {}
        with open(path, encoding="utf-8-sig") as f:
            src = f.read()
        exec(compile(src, os.path.basename(path), "exec"), env)
        if not callable(env.get("draw")):
            raise RuntimeError("В файле нет функции draw(c, t, o): это скрипт для компьютера, а не для виджета")
        cache[path] = (m, env["draw"], env.get("LOOP", (0, 4)))
    return cache[path]

def render(path, t, text, color, extras="{}"):
    g = _guard()
    try:
        ent = _load(path)
        c = Canvas()
        o = json.loads(extras)
        o.update({"text": text or " ", "color": color})
        ent[1](c, t, o)
        return json.dumps(c.items)
    except BaseException as e:
        raise _fail(e, path)
    finally:
        if g: g.cancel()

def loop(path):
    try:
        render(path, 0, "x", "#ffffff")
        a, b = cache[path][2]
        return "%f,%f" % (a, b)
    except Exception:
        return "0,4"

def check(path):
    """Проверка файла при добавлении: возвращает текст ошибки или пустую строку."""
    g = _guard()
    try:
        ent = _load(path)
        ent[1](Canvas(), 0.5, {"text": "x", "color": "#2f7bff"})
        return ""
    except BaseException as e:
        cache.pop(path, None)
        return str(_fail(e, path))
    finally:
        if g: g.cancel()
