from phone import *

X, Y = 540, 1200    # куда жать (пиксели)
COUNT = 100         # сколько раз
DELAY = 0.5         # пауза между нажатиями, сек

sleep(3)            # время переключиться в нужное приложение
for i in range(COUNT):
    tap(X, Y)
    if (i + 1) % 10 == 0:
        print("нажатий:", i + 1)
    sleep(DELAY)
