// JavaScript: бегущая волна из точек; o.battery и другие данные тоже доступны
var LOOP = [0, 4];
function draw(c, t, o) {
  for (var i = 0; i < 40; i++) {
    var x = 20 + i * 9;
    var y = 200 + 60 * Math.sin(t * 2 + i * 0.35);
    c.circle(x, y, 4 + 3 * Math.sin(t * 3 + i), o.color);
  }
  c.text(200, 340, o.battery + "%", "#ffffff", 32);
}
