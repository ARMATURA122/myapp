-- Lua: спираль; o.hour и o.minute дают время
LOOP = {0, 6.28}
function draw(c, t, o)
  for i = 0, 120 do
    local a = i * 0.25 + t
    local r = 8 + i * 1.4
    c:circle(200 + r * math.cos(a), 200 + r * math.sin(a), 1 + i / 40, o.color)
  end
  c:text(200, 360, string.format("%02d:%02d", o.hour, o.minute), "#ffffff", 30)
end
