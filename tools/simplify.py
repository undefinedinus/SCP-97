"""Reduces the faces of a closed mesh while staying within a distance of its original surface.

Edges collapse onto one of their ends, cheapest quadric error first (Garland & Heckbert), so every remaining corner keeps an
original position, uv and normal. Texture seams stay where they are.
"""
import heapq
import math


def sub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def plane(a, b, c):
    n = cross(sub(b, a), sub(c, a))
    length = math.sqrt(dot(n, n))
    if length < 1e-9:
        return None
    n = (n[0] / length, n[1] / length, n[2] / length)
    return (*n, -dot(n, a))


def quadric(p):
    a, b, c, d = p
    return (a * a, a * b, a * c, a * d, b * b, b * c, b * d, c * c, c * d, d * d)


def error(q, p):
    x, y, z = p
    return (q[0] * x * x + 2 * q[1] * x * y + 2 * q[2] * x * z + 2 * q[3] * x + q[4] * y * y + 2 * q[5] * y * z
            + 2 * q[6] * y + q[7] * z * z + 2 * q[8] * z + q[9])


def simplify(faces, tolerance):
    """``faces`` are quads of (position, uv, normal), triangles repeating a corner. Returns the same kind of list."""
    points, index = [], {}
    corners, triangles = [], []  # corner: (point, uv, normal)
    corner_index = {}

    def corner(vertex):
        position = tuple(round(x, 4) for x in vertex[0])
        if position not in index:
            index[position] = len(points)
            points.append(tuple(vertex[0]))
        key = (index[position], tuple(vertex[1]), tuple(vertex[2]))
        if key not in corner_index:
            corner_index[key] = len(corners)
            corners.append(key)
        return corner_index[key]

    for face in faces:
        ids = [corner(v) for v in face]
        for tri in ((ids[0], ids[1], ids[2]), (ids[2], ids[3], ids[0])):
            if len({corners[c][0] for c in tri}) == 3:
                triangles.append(tri)

    around = [set() for _ in points]
    quadrics = [(0.0,) * 10 for _ in points]
    for t, tri in enumerate(triangles):
        p = plane(*(points[corners[c][0]] for c in tri))
        for c in tri:
            v = corners[c][0]
            around[v].add(t)
            if p:
                quadrics[v] = tuple(a + b for a, b in zip(quadrics[v], quadric(p)))
    alive = [True] * len(triangles)
    version = [0] * len(points)
    limit = tolerance * tolerance

    def neighbours(v):
        return {corners[c][0] for t in around[v] for c in triangles[t]} - {v}

    heap = []

    def offer(u, v):
        q = tuple(a + b for a, b in zip(quadrics[u], quadrics[v]))
        cost = error(q, points[v])
        if cost <= limit:
            # Short edges first where the surface is flat.
            d = sub(points[u], points[v])
            heapq.heappush(heap, (cost + 1e-6 * dot(d, d), u, v, version[u], version[v]))

    for u in range(len(points)):
        for v in neighbours(u):
            offer(u, v)

    while heap:
        _, u, v, at_u, at_v = heapq.heappop(heap)
        if version[u] != at_u or version[v] != at_v or not around[u]:
            continue
        shared = around[u] & around[v]
        if len(shared) != 2 or len(neighbours(u) & neighbours(v)) != 2:
            continue
        # Each uv corner of u needs the corner of v on its own side of any seam.
        move = {}
        for t in shared:
            ends = {corners[c][0]: c for c in triangles[t]}
            if move.setdefault(corners[ends[u]][1], ends[v]) != ends[v] and corners[move[corners[ends[u]][1]]][1] != corners[ends[v]][1]:
                move = None
                break
        if move is None:
            continue
        changes = []
        for t in around[u] - shared:
            old = triangles[t]
            new = tuple(move.get(corners[c][1]) if corners[c][0] == u else c for c in old)
            if None in new:
                break
            before = plane(*(points[corners[c][0]] for c in old))
            after = plane(*(points[corners[c][0]] for c in new))
            if after is None or before is not None and dot(before, after) < 0.3:
                break
            changes.append((t, new))
        else:
            for t in shared:
                alive[t] = False
                for c in triangles[t]:
                    around[corners[c][0]].discard(t)
            for t, new in changes:
                triangles[t] = new
                around[v].add(t)
            around[u].clear()
            quadrics[v] = tuple(a + b for a, b in zip(quadrics[u], quadrics[v]))
            version[u] += 1
            version[v] += 1
            for w in neighbours(v):
                offer(v, w)
                offer(w, v)

    return quads([[corners[c] for c in tri] for t, tri in enumerate(triangles) if alive[t]], points)


def quads(triangles, points):
    """Joins neighbouring triangles, flattest pairs first; Minecraft pays for four corners either way."""
    edges = {}
    for t, tri in enumerate(triangles):
        for i in range(3):
            edges.setdefault(frozenset((tri[i], tri[(i + 1) % 3])), []).append((t, i))
    planes = [plane(*(points[c[0]] for c in tri)) for tri in triangles]
    pairs = [(-dot(planes[p[0][0]], planes[p[1][0]]) if planes[p[0][0]] and planes[p[1][0]] else 0, p)
             for p in edges.values() if len(p) == 2]
    used, out = set(), []
    for flat, ((a, i), (b, j)) in sorted(pairs):
        # Never fold a quad so far that its halves could face opposite ways.
        if a in used or b in used or flat > -0.5:
            continue
        used |= {a, b}
        first, second = triangles[a], triangles[b]
        # Split along the shared edge: corners 0-1-2 are the first triangle and 2-3-0 the second.
        out.append([first[(i + 1) % 3], first[(i + 2) % 3], first[i], second[(j + 2) % 3]])
    out += [[*tri, tri[2]] for t, tri in enumerate(triangles) if t not in used]
    return [[(points[p], uv, normal) for p, uv, normal in face] for face in out]
