import os, glob, shutil, time
from java import jclass

_Phone = jclass("com.armatura.scriptrunner.Phone")
_stop = False


class Stopped(Exception):
    pass


def request_stop():
    global _stop
    _stop = True


def _reset():
    global _stop
    _stop = False


def _check():
    if _stop:
        raise Stopped()


def _need(ok):
    if not ok:
        raise RuntimeError("Не удалось: включи службу ScriptRunner в «Доступность»")


def tap(x, y):
    """Нажать в точку (x, y) в пикселях."""
    _check(); _need(_Phone.hold(int(x), int(y), 50))


def hold(x, y, ms=800):
    """Зажать точку на ms миллисекунд."""
    _check(); _need(_Phone.hold(int(x), int(y), int(ms)))


def swipe(x1, y1, x2, y2, ms=300):
    _check(); _need(_Phone.swipe(int(x1), int(y1), int(x2), int(y2), int(ms)))


def back():
    _check(); _need(_Phone.back())


def home():
    _check(); _need(_Phone.home())


def sleep(sec):
    """Пауза в секундах (можно прервать кнопкой Стоп)."""
    end = time.time() + sec
    while True:
        _check()
        left = end - time.time()
        if left <= 0:
            return
        time.sleep(min(0.05, left))


def move_files(src, dst, patterns="*", copy=False):
    """Переместить (или скопировать) файлы из src в dst. patterns: '*.jpg' или список."""
    if isinstance(patterns, str):
        patterns = [patterns]
    os.makedirs(dst, exist_ok=True)
    n = 0
    for pat in patterns:
        for f in sorted(glob.glob(os.path.join(src, pat))):
            if not os.path.isfile(f):
                continue
            t = os.path.join(dst, os.path.basename(f))
            if os.path.exists(t):
                b, e = os.path.splitext(t)
                i = 1
                while os.path.exists("%s_%d%s" % (b, i, e)):
                    i += 1
                t = "%s_%d%s" % (b, i, e)
            (shutil.copy2 if copy else shutil.move)(f, t)
            n += 1
    if n:
        print("файлов: %d -> %s" % (n, dst))
    return n


def watch(src, dst, patterns="*", every=5):
    """Бесконечно переносить новые файлы каждые every секунд."""
    print("слежу за", src)
    while True:
        move_files(src, dst, patterns)
        sleep(every)
