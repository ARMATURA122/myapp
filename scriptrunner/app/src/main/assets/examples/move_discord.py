from phone import *

# Проверь пути у себя
SRC = "/storage/emulated/0/Pictures/Discord"
DST = "/storage/emulated/0/Pictures/MyDiscord"

watch(SRC, DST, ["*.jpg", "*.jpeg", "*.png", "*.webp", "*.gif"], every=5)
