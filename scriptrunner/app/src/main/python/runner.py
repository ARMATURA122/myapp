import sys, threading, traceback, contextlib
import phone

_buf = []
_lock = threading.Lock()


class _W:
    def write(self, s):
        with _lock:
            _buf.append(s)
        return len(s)

    def flush(self):
        pass


def read_log():
    with _lock:
        s = "".join(_buf)
        _buf.clear()
    return s


def run(path):
    phone._reset()
    g = {"__name__": "__main__", "__file__": path}
    exec("from phone import *", g)
    w = _W()
    with contextlib.redirect_stdout(w), contextlib.redirect_stderr(w):
        print("[старт] " + path)
        try:
            with open(path, encoding="utf-8") as f:
                code = compile(f.read(), path, "exec")
            exec(code, g)
        except phone.Stopped:
            print("[остановлено]")
        except BaseException:
            traceback.print_exc()
        print("[конец]")
