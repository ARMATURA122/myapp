extends Node

# Синтез звука двигателя, шин и ветра прямо в коде (без аудиофайлов).

const RATE: float = 22050.0

var player: AudioStreamPlayer
var pb = null
var phase: float = 0.0
var skid_phase: float = 0.0
var wind_lp: float = 0.0
var skid_lp: float = 0.0

var rpm: float = 0.2
var throttle: float = 0.0
var speed: float = 0.0
var skid: float = 0.0
var nitro: float = 0.0
var enabled: bool = true


func _ready() -> void:
    player = AudioStreamPlayer.new()
    var gen := AudioStreamGenerator.new()
    gen.mix_rate = RATE
    gen.buffer_length = 0.15
    player.stream = gen
    player.volume_db = -5.0
    add_child(player)
    player.play()
    pb = player.get_stream_playback()


func _process(_delta: float) -> void:
    if pb == null:
        return
    var n: int = pb.get_frames_available()
    if n <= 0:
        return
    n = mini(n, 2048)
    var buf := PackedVector2Array()
    buf.resize(n)
    var f0: float = 34.0 + rpm * 150.0
    var inc: float = f0 / RATE
    var amp: float = (0.10 + 0.14 * throttle) if enabled else 0.0
    var wind_amp: float = clampf(speed / 80.0, 0.0, 1.0) * 0.28
    var skid_amp: float = skid * 0.22
    var turbo: float = 0.03 * rpm * (0.4 + throttle)
    for i in range(n):
        phase += inc
        if phase >= 1.0:
            phase -= 1.0
        var saw: float = phase * 2.0 - 1.0
        var s: float = 0.55 * saw + 0.30 * sin(phase * TAU * 2.0) + 0.15 * sin(phase * TAU * 3.0)
        s *= amp
        s += turbo * sin(phase * TAU * 6.0)
        var nz: float = randf() * 2.0 - 1.0
        wind_lp += (nz - wind_lp) * 0.08
        s += wind_lp * wind_amp
        skid_lp += (nz - skid_lp) * 0.45
        skid_phase += (700.0 + 300.0 * rpm) / RATE
        if skid_phase >= 1.0:
            skid_phase -= 1.0
        s += (skid_lp * 0.7 + sin(skid_phase * TAU) * 0.3) * skid_amp * 0.8
        s += nz * nitro * 0.12
        s = clampf(s, -0.95, 0.95)
        buf[i] = Vector2(s, s)
    pb.push_buffer(buf)
