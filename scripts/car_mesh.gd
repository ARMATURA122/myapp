extends RefCounted

# Процедурные меши кузова. Нос машины смотрит в -Z.

static func _tri(st: SurfaceTool, a: Vector3, b: Vector3, c: Vector3) -> void:
    st.add_vertex(a)
    st.add_vertex(b)
    st.add_vertex(c)


static func _loft(rings: Array, caps: bool) -> ArrayMesh:
    var st := SurfaceTool.new()
    st.begin(Mesh.PRIMITIVE_TRIANGLES)
    st.set_smooth_group(0)
    var count: int = rings.size()
    for i in range(count - 1):
        var a: PackedVector3Array = rings[i]
        var b: PackedVector3Array = rings[i + 1]
        var m: int = a.size()
        for j in range(m):
            var j2: int = (j + 1) % m
            _tri(st, a[j], a[j2], b[j])
            _tri(st, a[j2], b[j2], b[j])
    if caps:
        st.set_smooth_group(-1)
        var first: PackedVector3Array = rings[0]
        var last: PackedVector3Array = rings[count - 1]
        _cap(st, first, true)
        _cap(st, last, false)
    st.generate_normals()
    return st.commit()


static func _cap(st: SurfaceTool, ring: PackedVector3Array, flip: bool) -> void:
    var c := Vector3.ZERO
    for p in ring:
        c += p
    c /= float(ring.size())
    var m: int = ring.size()
    for j in range(m):
        var j2: int = (j + 1) % m
        if flip:
            _tri(st, ring[j2], ring[j], c)
        else:
            _tri(st, ring[j], ring[j2], c)


static func build_body() -> ArrayMesh:
    # z, y низ, y середина, y верх, полуширина низа, полуширина верха
    var data: Array = [
        [-2.20, 0.30, 0.38, 0.46, 0.66, 0.56],
        [-2.05, 0.20, 0.40, 0.58, 0.88, 0.74],
        [-1.30, 0.17, 0.42, 0.66, 0.96, 0.80],
        [-0.50, 0.17, 0.44, 0.72, 0.96, 0.82],
        [0.80, 0.17, 0.46, 0.74, 0.96, 0.84],
        [1.70, 0.17, 0.46, 0.72, 0.96, 0.80],
        [2.05, 0.20, 0.44, 0.68, 0.90, 0.72],
        [2.20, 0.28, 0.42, 0.58, 0.72, 0.58],
    ]
    var rings: Array = []
    for s in data:
        var z: float = s[0]
        var yb: float = s[1]
        var ym: float = s[2]
        var yt: float = s[3]
        var wb: float = s[4]
        var wt: float = s[5]
        rings.append(PackedVector3Array([
            Vector3(-wb, yb, z), Vector3(-wb, ym, z), Vector3(-wt, yt, z),
            Vector3(wt, yt, z), Vector3(wb, ym, z), Vector3(wb, yb, z)
        ]))
    return _loft(rings, true)


static func build_cabin() -> ArrayMesh:
    # z, y база, y крыша, полуширина базы, полуширина крыши
    var data: Array = [
        [-0.62, 0.72, 0.73, 0.80, 0.70],
        [-0.05, 0.72, 1.16, 0.80, 0.60],
        [0.85, 0.72, 1.18, 0.80, 0.60],
        [1.45, 0.72, 0.98, 0.82, 0.62],
        [1.85, 0.72, 0.76, 0.84, 0.70],
    ]
    var rings: Array = []
    for s in data:
        var z: float = s[0]
        var yb: float = s[1]
        var yr: float = s[2]
        var wb: float = s[3]
        var wr: float = s[4]
        rings.append(PackedVector3Array([
            Vector3(-wb, yb, z), Vector3(-wr, yr, z), Vector3(wr, yr, z), Vector3(wb, yb, z)
        ]))
    return _loft(rings, false)
