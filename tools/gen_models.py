#!/usr/bin/env python3
"""WIN Client - generator wlasnych modeli 3D (bez zadnych tekstur Minecrafta).

Tworzy w common/src/main/resources/assets/win_client/:
  models/item/<nazwa>.json   modele (zwykly format modeli itemow - otwiera je Blockbench)
  items/<nazwa>.json         definicje itemow (1.21.4+)
  textures/item/palette.png  paleta kolorow 256x256 (16x16 komorek po 16 px), rysowana tutaj

Uzycie:  python3 tools/gen_models.py [--preview plik.png]
Wymaga:  Pillow
"""
import json, math, os, sys
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, "..", "common", "src", "main", "resources", "assets", "win_client"))
FACES = ["north", "south", "east", "west", "up", "down"]


# ---------------------------------------------------------------- paleta
class Palette:
    def __init__(self):
        self.cols, self.map = [], {}
        self.idx((255, 255, 255, 255))  # 0 = biel (do tintowania)

    def idx(self, c):
        c = rgba(c)
        if c not in self.map:
            assert len(self.cols) < 256, "paleta pelna"
            self.map[c] = len(self.cols)
            self.cols.append(c)
        return self.map[c]


def rgba(c):
    if isinstance(c, str):
        c = c.lstrip("#")
        v = [int(c[i:i + 2], 16) for i in range(0, len(c), 2)]
        return tuple(v + [255] * (4 - len(v)))
    return tuple(c) + (255,) * (4 - len(c))


PAL = Palette()


# ---------------------------------------------------------------- szescian
def cube(x1, y1, z1, x2, y2, z2, col, tint=False, rot=None, faces=None):
    return dict(f=[x1, y1, z1], t=[x2, y2, z2], c=PAL.idx(col), tint=tint, rot=rot, faces=faces)


def elem(c):
    u, v = c["c"] % 16, c["c"] // 16
    uv = [u + .25, v + .25, u + .75, v + .75]
    face = {"uv": uv, "texture": "#0"}
    if c["tint"]:
        face["tintindex"] = 0
    e = {"from": [round(a, 4) for a in c["f"]], "to": [round(a, 4) for a in c["t"]]}
    if c["rot"]:
        ax, ang, org = c["rot"]
        e["rotation"] = {"angle": ang, "axis": ax, "origin": list(org)}
    e["faces"] = {n: dict(face) for n in (c["faces"] or FACES)}
    return e


# ---------------------------------------------------------------- siatka 2D -> prostopadloscany
N4 = [(1, 0), (-1, 0), (0, 1), (0, -1)]


class Canvas:
    """Rysuje 'pikselowa' ksztalty 2D (z dowolnym obrotem) i wyciaga je w 3D bez nakladajacych sie szescianow."""

    def __init__(self, res=0.5, rot=0.0, pivot=(8, 1), plane="xy"):
        self.res, self.cells, self.rot, self.pv, self.plane = res, {}, math.radians(rot), pivot, plane

    def _inv(self, x, y):
        if not self.rot:
            return x, y
        dx, dy = x - self.pv[0], y - self.pv[1]
        c, s = math.cos(-self.rot), math.sin(-self.rot)
        return self.pv[0] + dx * c - dy * s, self.pv[1] + dx * s + dy * c

    def paint(self, pred, bbox, col, t0, t1, tint=False, part=0):
        x0, y0, x1, y1 = bbox
        pts = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
        if self.rot:
            c, s = math.cos(self.rot), math.sin(self.rot)
            pts = [(self.pv[0] + (x - self.pv[0]) * c - (y - self.pv[1]) * s,
                    self.pv[1] + (x - self.pv[0]) * s + (y - self.pv[1]) * c) for x, y in pts]
        r = self.res
        i0, i1 = int(math.floor(min(p[0] for p in pts) / r)), int(math.ceil(max(p[0] for p in pts) / r))
        j0, j1 = int(math.floor(min(p[1] for p in pts) / r)), int(math.ceil(max(p[1] for p in pts) / r))
        ci = PAL.idx(col)
        for i in range(i0, i1 + 1):
            for j in range(j0, j1 + 1):
                lx, ly = self._inv((i + .5) * r, (j + .5) * r)
                if pred(lx, ly):
                    self.cells[(i, j)] = (ci, tint, t0, t1, part)

    def recolor_edge(self, part, col, tint=False):
        ci = PAL.idx(col)
        for k, v in list(self.cells.items()):
            if v[4] == part and any(((k[0] + a, k[1] + b) not in self.cells) for a, b in N4):
                self.cells[k] = (ci, tint, v[2], v[3], v[4])

    def emit(self, mirror=False, dt=0.0, shear=0.0, maxw=None, boundary=False):
        cells = self.cells
        if boundary:
            cells = {k: v for k, v in cells.items()
                     if any(((k[0] + a, k[1] + b) not in self.cells or self.cells[(k[0] + a, k[1] + b)][4] != v[4]) for a, b in N4)}
        r = self.res
        groups = {}
        for k, v in cells.items():
            groups.setdefault(v[:4], set()).add(k)

        def covered(i, j, t0, t1):
            v = cells.get((i, j))
            return v is not None and v[2] <= t0 + 1e-6 and v[3] >= t1 - 1e-6

        out = []
        for key, ks in groups.items():
            ci, tint, t0, t1 = key
            rem = set(ks)
            for (i, j) in sorted(ks, key=lambda k: (k[1], k[0])):
                if (i, j) not in rem:
                    continue
                w = 1
                while (i + w, j) in rem and (maxw is None or w < maxw):
                    w += 1
                h = 1
                while all((i + a, j + h) in rem for a in range(w)):
                    h += 1
                for a in range(w):
                    for b in range(h):
                        rem.discard((i + a, j + b))
                a1, a2, b1, b2 = i * r, (i + w) * r, j * r, (j + h) * r
                zc = (a1 + a2) / 2
                off = dt + shear * abs((16 - zc if mirror else zc) - 8) if shear else dt
                T0, T1 = t0 + off, t1 + off
                if self.plane == "xy":
                    names = {"w": "west", "e": "east", "d": "down", "u": "up"}
                    thick = ["north", "south"]
                else:
                    names = {"w": "west", "e": "east", "d": "north", "u": "south"}
                    thick = ["down", "up"]
                vis = list(thick)
                if shear or any(not covered(i - 1, j + b, t0, t1) for b in range(h)):
                    vis.append(names["w"])
                if shear or any(not covered(i + w, j + b, t0, t1) for b in range(h)):
                    vis.append(names["e"])
                if shear or any(not covered(i + a, j - 1, t0, t1) for a in range(w)):
                    vis.append(names["d"])
                if shear or any(not covered(i + a, j + h, t0, t1) for a in range(w)):
                    vis.append(names["u"])
                if mirror:
                    a1, a2 = 16 - a2, 16 - a1
                    vis = [{"west": "east", "east": "west"}.get(n, n) for n in vis]
                if self.plane == "xy":
                    f, t = [a1, b1, T0], [a2, b2, T1]
                else:
                    f, t = [a1, T0, b1], [a2, T1, b2]
                out.append(dict(f=f, t=t, c=ci, tint=tint, rot=None, faces=vis))
        return out


# predykaty ksztaltow
def poly(pts):
    def p(x, y):
        ins, n = False, len(pts)
        j = n - 1
        for i in range(n):
            xi, yi, xj, yj = pts[i][0], pts[i][1], pts[j][0], pts[j][1]
            if (yi > y) != (yj > y) and x < (xj - xi) * (y - yi) / (yj - yi + 1e-12) + xi:
                ins = not ins
            j = i
        return ins
    return p


def rotpts(pts, deg, cx=0, cy=0):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return [(cx + (x - cx) * c - (y - cy) * s, cy + (x - cx) * s + (y - cy) * c) for x, y in pts]


def box2(x1, y1, x2, y2):
    return lambda x, y: x1 <= x <= x2 and y1 <= y <= y2


def disc(cx, cy, r):
    return lambda x, y: (x - cx) ** 2 + (y - cy) ** 2 <= r * r


def ring(cx, cy, r1, r2):
    return lambda x, y: r1 * r1 <= (x - cx) ** 2 + (y - cy) ** 2 <= r2 * r2


def ellipse(cx, cy, rx, ry, deg):
    c, s = math.cos(math.radians(-deg)), math.sin(math.radians(-deg))
    def p(x, y):
        dx, dy = x - cx, y - cy
        u, v = dx * c - dy * s, dx * s + dy * c
        return (u / rx) ** 2 + (v / ry) ** 2 <= 1
    return p


def seg(p, q, w):
    def f(x, y):
        dx, dy = q[0] - p[0], q[1] - p[1]
        L = dx * dx + dy * dy
        t = max(0, min(1, ((x - p[0]) * dx + (y - p[1]) * dy) / L)) if L else 0
        return (x - p[0] - t * dx) ** 2 + (y - p[1] - t * dy) ** 2 <= (w / 2) ** 2
    return f


BIG = (-16, -16, 32, 32)


# ---------------------------------------------------------------- noze
MATS = ["glass", "steel", "outline"]
STYLES = ["karambit", "butterfly"]
FRAMES = 16
PIV = (8, 1)  # miejsce chwytu


def karambit(mat, theta):
    cv = Canvas(0.5, theta, PIV)
    outline = mat == "outline"
    W = (255, 255, 255, 255)
    # pierscien
    ring_c = (W if outline else (255, 255, 255, 170) if mat == "glass" else (70, 70, 84, 255))
    cv.paint(ring(8, -4.4, 1.6, 3.1), BIG, ring_c, 7.2, 8.8, tint=outline or mat == "glass", part=3)
    # raczka
    for k in range(6):
        y0 = -1.7 + k * 0.95
        if mat == "glass":
            col, tn = (255, 255, 255, 120 if k % 2 else 165), True
        elif mat == "steel":
            col, tn = ((38, 36, 46, 255) if k % 2 else (56, 53, 66, 255)), False
        else:
            col, tn = W, True
        cv.paint(box2(6.5, y0, 9.5, y0 + 0.95), BIG, col, 6.8, 9.2, tint=tn, part=2)
    if mat != "outline":
        cv.paint(box2(6.5, 3.4, 9.5, 4.0), BIG, (255, 255, 255, 235) if mat == "glass" else W, 6.7, 9.3, tint=True, part=2)
        cv.paint(box2(6.5, -1.7, 9.5, -1.15), BIG, (255, 255, 255, 235) if mat == "glass" else W, 6.7, 9.3, tint=True, part=2)
    # ostrze
    R, Cc, PH = 8.0, (0.0, 4.0), 100.0

    def hw(t):
        return 1.7 * (1 - t ** 1.3) + 0.28

    def blade(x, y):
        dx, dy = x - Cc[0], y - Cc[1]
        ph = math.degrees(math.atan2(dy, dx))
        if ph < 0 or ph > PH:
            return False
        h = hw(ph / PH)
        r = math.hypot(dx, dy)
        return R - 1.15 * h <= r <= R + 0.85 * h

    def edge(x, y):
        if not blade(x, y):
            return False
        dx, dy = x - Cc[0], y - Cc[1]
        h = hw(math.degrees(math.atan2(dy, dx)) / PH)
        return math.hypot(dx, dy) < R - 0.2 * h

    if mat == "glass":
        cv.paint(blade, BIG, (214, 232, 255, 130), 7.3, 8.7, part=1)
        cv.paint(edge, BIG, (240, 248, 255, 110), 7.65, 8.35, part=1)
        cv.recolor_edge(1, (255, 255, 255, 225))
    elif mat == "steel":
        cv.paint(blade, BIG, (118, 127, 146, 255), 7.3, 8.7, part=1)
        cv.paint(edge, BIG, (236, 240, 248, 255), 7.65, 8.35, part=1)
    else:
        cv.paint(blade, BIG, W, 7.3, 8.7, tint=True, part=1)
    return cv.emit(boundary=outline)


def butterfly(mat, theta, u):
    cv = Canvas(0.5, theta, PIV)
    outline = mat == "outline"
    W = (255, 255, 255, 255)
    P = (8.0, 4.0)
    bl = [(6.9, 4.0), (6.9, 11.6), (8.2, 14.8), (9.2, 12.9), (9.2, 4.0)]
    inner = [(6.9, 4.0), (6.9, 11.6), (7.8, 13.6), (8.0, 4.0)]
    if mat == "glass":
        cv.paint(poly(bl), BIG, (214, 232, 255, 130), 7.3, 8.7, part=1)
        cv.paint(poly(inner), BIG, (240, 248, 255, 110), 7.65, 8.35, part=1)
        cv.recolor_edge(1, (255, 255, 255, 225))
    elif mat == "steel":
        cv.paint(poly(bl), BIG, (118, 127, 146, 255), 7.3, 8.7, part=1)
        cv.paint(poly(inner), BIG, (236, 240, 248, 255), 7.65, 8.35, part=1)
    else:
        cv.paint(poly(bl), BIG, W, 7.3, 8.7, tint=True, part=1)

    def handle(alpha, z0, z1, part):
        a = math.radians(alpha)
        ca, sa = math.cos(a), math.sin(a)
        L = 7.6

        def loc(x, y):
            dx, dy = x - P[0], y - P[1]
            return dx * ca + dy * sa, -dx * sa + dy * ca

        def body(x, y):
            lx, ly = loc(x, y)
            return -0.9 <= lx <= L and abs(ly) <= 1.2

        if mat == "glass":
            cv.paint(body, BIG, (255, 255, 255, 135), z0, z1, tint=True, part=part)
        elif mat == "steel":
            cv.paint(body, BIG, (40, 38, 48, 255), z0, z1, part=part)
        else:
            cv.paint(body, BIG, W, z0, z1, tint=True, part=part)
        if mat != "outline":
            for a0, a1 in ((2.4, 3.2), (5.2, 6.0)):
                cv.paint(lambda x, y: a0 <= loc(x, y)[0] <= a1 and abs(loc(x, y)[1]) <= 1.2, BIG,
                         (255, 255, 255, 235) if mat == "glass" else W, z0 - 0.05, z1 + 0.05, tint=True, part=part)

    handle(90 + 180 * u, 8.9, 10.5, 4)
    handle(90 - 180 * u, 5.5, 7.1, 5)
    cv.paint(disc(P[0], P[1], 0.7), BIG, (205, 208, 220, 255) if mat != "outline" else W, 5.3, 10.7, tint=outline, part=9)
    return cv.emit(boundary=outline)


def knife_display(cubes):
    xs = [c["f"][0] for c in cubes] + [c["t"][0] for c in cubes]
    ys = [c["f"][1] for c in cubes] + [c["t"][1] for c in cubes]
    cx, cy = (min(xs) + max(xs)) / 2 - 8, (min(ys) + max(ys)) / 2 - 8
    k = math.sqrt(0.5)
    rx, ry = k * cx + k * cy, -k * cx + k * cy  # obrot o -45 st.
    ext = (max(xs) - min(xs)) + (max(ys) - min(ys))
    s = min(1.0, 21.0 / max(ext * k * 1.0, 1))
    return {
        "thirdperson_righthand": {"rotation": [0, -90, 10], "translation": [0, 4, 0.5], "scale": [0.85] * 3},
        "thirdperson_lefthand": {"rotation": [0, 90, -10], "translation": [0, 4, 0.5], "scale": [0.85] * 3},
        "firstperson_righthand": {"rotation": [0, -90, -20], "translation": [1.13, 3.2, 1.13], "scale": [0.68] * 3},
        "firstperson_lefthand": {"rotation": [0, 90, 20], "translation": [1.13, 3.2, 1.13], "scale": [0.68] * 3},
        "gui": {"rotation": [0, 0, -45], "translation": [round(-s * rx, 2), round(-s * ry, 2), 0], "scale": [round(s, 3)] * 3},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.6] * 3},
        "fixed": {"rotation": [0, 180, -45], "translation": [0, 0, 0], "scale": [0.9] * 3},
    }


# ---------------------------------------------------------------- dekoracje
def crown():
    cs = []
    g, gd = (255, 255, 255), (214, 214, 214)
    cs.append(cube(2.6, 14.5, 2.6, 13.4, 16.3, 3.8, g, True))
    cs.append(cube(2.6, 14.5, 12.2, 13.4, 16.3, 13.4, g, True))
    cs.append(cube(2.6, 14.5, 3.8, 3.8, 16.3, 12.2, g, True))
    cs.append(cube(12.2, 14.5, 3.8, 13.4, 16.3, 12.2, g, True))
    for x, z in ((2.6, 2.6), (12.0, 2.6), (2.6, 12.0), (12.0, 12.0)):
        cs.append(cube(x, 16.3, z, x + 1.4, 19.0, z + 1.4, gd, True))
        cs.append(cube(x + .2, 19.0, z + .2, x + 1.2, 19.8, z + 1.2, (255, 255, 255), False))
    for x in (7.2,):
        cs.append(cube(x, 16.3, 2.6, x + 1.6, 18.2, 3.8, g, True))
        cs.append(cube(x, 16.3, 12.2, x + 1.6, 18.2, 13.4, g, True))
    for z in (7.2,):
        cs.append(cube(2.6, 16.3, z, 3.8, 18.2, z + 1.6, g, True))
        cs.append(cube(12.2, 16.3, z, 13.4, 18.2, z + 1.6, g, True))
    cs.append(cube(7.3, 14.9, 2.4, 8.7, 16.0, 2.6, (230, 40, 70)))
    cs.append(cube(2.4, 14.9, 7.3, 2.6, 16.0, 8.7, (60, 140, 255)))
    cs.append(cube(13.4, 14.9, 7.3, 13.6, 16.0, 8.7, (60, 140, 255)))
    cs.append(cube(7.3, 14.9, 13.4, 8.7, 16.0, 13.6, (80, 220, 140)))
    return cs


def halo():
    cv = Canvas(0.5, plane="xz")
    cv.paint(ring(8, 8, 3.6, 5.2), BIG, (255, 255, 255, 255), 18.2, 19.1, tint=True)
    cv.paint(ring(8, 8, 3.2, 3.6), BIG, (255, 255, 255, 140), 18.4, 18.9, tint=True)
    cv.paint(ring(8, 8, 5.2, 5.6), BIG, (255, 255, 255, 140), 18.4, 18.9, tint=True)
    return cv.emit()


def santa_hat():
    R, Wt = (214, 40, 52), (246, 246, 250)
    cs = [cube(1.1, 14.4, 1.1, 14.9, 15.9, 14.9, Wt)]
    for y0, y1, h, off in ((15.9, 17.7, 5.6, 0), (17.7, 19.5, 4.6, 0.6), (19.5, 21.0, 3.6, 1.5), (21.0, 22.3, 2.7, 2.6),
                           (20.6, 22.0, 2.0, 4.3), (19.0, 20.6, 1.6, 5.7)):
        cs.append(cube(8 - h, y0, 8 + off - h, 8 + h, y1, 8 + off + h, R))
    cs.append(cube(6.6, 17.0, 12.7, 9.4, 19.4, 15.5, Wt))
    return cs


WFLAP = [16, 0, -16, 0]


def wing_shape(style, phi):
    cv = Canvas(0.5)
    S = (9.4, 0.0)

    def T(pts):
        return [(S[0] + x, S[1] + y) for x, y in rotpts(pts, phi)]

    if style == "angel":
        angs, lens = [62, 46, 31, 17, 3, -11, -25], [10, 12.5, 14.5, 15.5, 15, 13, 10]
        for k in reversed(range(7)):
            L = lens[k]
            f = rotpts([(0, -1.1), (0.7 * L, -1.4), (L, 0), (0.7 * L, 1.4), (0, 1.1)], angs[k])
            col = (255, 255, 255, 255) if k % 2 == 0 else (230, 236, 252, 255)
            cv.paint(poly(T(f)), BIG, col, 11.6, 12.4)
        for k in range(7):
            L = lens[k] * 0.5
            f = rotpts([(0, -1.2), (0.7 * L, -1.3), (L, 0), (0.7 * L, 1.3), (0, 1.2)], angs[k])
            cv.paint(poly(T(f)), BIG, (255, 252, 240, 255), 12.4, 12.7)
    elif style == "demon":
        el, t1, t2, t3 = (6, 9.5), (17, 13.5), (18.5, 4), (12.5, -6)
        mem = [(0, -1.5), el, t1, (12.5, 7.8), t2, (13.2, 0), t3, (6.4, -2.6)]
        cv.paint(poly(T(mem)), BIG, (150, 20, 38, 255), 11.6, 12.3)
        for a, b, w in (((0, 0), el, 1.6), (el, t1, 1.1), (el, t2, 1.1), (el, t3, 1.1)):
            p, q = T([a, b])
            cv.paint(seg(p, q, w), BIG, (42, 10, 16, 255), 12.3, 12.9)
        cv.paint(poly(T([(5.4, 10.4), (6.6, 10.4), (6.2, 12.8)])), BIG, (42, 10, 16, 255), 12.3, 12.9)
    else:  # fairy
        up, lo = T([(7.2, 7.4)])[0], T([(5.4, -2.6)])[0]
        ua, la = 45 + phi, -30 + phi
        cv.paint(ellipse(up[0], up[1], 7.2, 4.4, ua), BIG, (255, 175, 232, 150), 11.7, 12.2, part=1)
        cv.paint(ellipse(lo[0], lo[1], 5.2, 2.9, la), BIG, (170, 200, 255, 150), 11.7, 12.2, part=2)
        cv.recolor_edge(1, (255, 255, 255, 215))
        cv.recolor_edge(2, (255, 255, 255, 215))
        p, q = T([(0, 0), (13.5, 11.5)])
        cv.paint(seg(p, q, 0.5), BIG, (255, 255, 255, 190), 12.2, 12.3)
        p, q = T([(0, 0), (9.5, -4.6)])
        cv.paint(seg(p, q, 0.5), BIG, (255, 255, 255, 190), 12.2, 12.3)
    return cv


def wings(style, f):
    cs = []
    for mirror in (False, True):
        cs += wing_shape(style, WFLAP[f]).emit(mirror=mirror, shear=0.13, maxw=2)
    return cs


# ---------------------------------------------------------------- pety
def B(cs, x1, y1, z1, x2, y2, z2, col, rot=None):
    cs.append(cube(x1, y1, z1, x2, y2, z2, col, rot=rot))


def mir(x1, x2):
    return 16 - x2, 16 - x1


def pair(cs, x1, y1, z1, x2, y2, z2, col, rot=None, rot2=None):
    B(cs, x1, y1, z1, x2, y2, z2, col, rot)
    a, b = mir(x1, x2)
    B(cs, a, y1, z1, b, y2, z2, col, rot2 if rot2 else rot)


S4 = [0, 1, 0, -1]
C4 = [1, 0, -1, 0]


def pet_fox(f):
    O, Wh, D, K = (236, 122, 44), (250, 244, 235), (54, 40, 38), (28, 22, 26)
    cs = []
    B(cs, 5.8, 4.6, 5.2, 10.2, 9.0, 12.2, O)
    B(cs, 6.2, 4.5, 5.6, 9.8, 5.4, 11.8, Wh)
    B(cs, 5.2, 7.2, 1.2, 10.8, 12.0, 6.4, O)
    B(cs, 6.6, 7.4, 0.0, 9.4, 9.4, 1.2, Wh)
    B(cs, 7.5, 9.0, -0.2, 8.5, 9.8, 0.5, K)
    pair(cs, 6.0, 9.8, 1.0, 6.9, 10.7, 1.3, K)
    pair(cs, 5.4, 12.0, 3.2, 7.2, 14.8, 4.8, O)
    pair(cs, 5.6, 13.7, 3.3, 7.0, 14.9, 4.7, D)
    for x in (5.9, 8.7):
        for z in (5.6, 10.4):
            B(cs, x, 2.6, z, x + 1.4, 4.7, z + 1.4, O)
            B(cs, x, 1.0, z, x + 1.4, 2.6, z + 1.4, D)
    ang = [0, 22.5, 0, -22.5][f]
    org = (8, 7.8, 12.2)
    B(cs, 6.8, 6.4, 12.2, 9.2, 9.2, 15.6, O, ("y", ang, org))
    B(cs, 7.0, 6.7, 15.6, 9.0, 8.9, 18.0, Wh, ("y", ang, org))
    return cs


def pet_dragon(f):
    P, Pl, Y, D, K = (120, 80, 255), (176, 150, 255), (255, 214, 64), (70, 40, 150), (20, 14, 30)
    cs = []
    B(cs, 6.0, 4.6, 5.2, 10.0, 9.2, 12.0, P)
    B(cs, 6.4, 4.4, 5.4, 9.6, 5.6, 11.6, Pl)
    for z in (6.4, 8.4, 10.4):
        B(cs, 7.5, 9.2, z, 8.5, 10.4, z + 1.0, D)
    B(cs, 5.4, 7.4, 0.6, 10.6, 12.2, 5.8, P)
    B(cs, 6.4, 7.8, -1.6, 9.6, 10.2, 0.6, P)
    pair(cs, 6.8, 9.4, -1.7, 7.4, 10.0, -1.5, D)
    pair(cs, 5.9, 10.2, 0.2, 7.0, 11.4, 0.6, Y)
    pair(cs, 6.2, 10.4, 0.0, 6.7, 11.2, 0.3, K)
    pair(cs, 5.9, 12.2, 1.6, 6.9, 14.0, 2.6, Y)
    for x in (6.3, 8.5):
        for z in (5.6, 10.3):
            B(cs, x, 2.0, z, x + 1.2, 4.8, z + 1.3, P)
            B(cs, x - .2, 1.4, z - .2, x + 1.4, 2.0, z + 1.5, D)
    dx = [0, .6, 0, -.6][f]
    B(cs, 6.8 + dx * .3, 5.4, 12.0, 9.2 + dx * .3, 8.4, 14.6, P)
    B(cs, 7.2 + dx * .7, 5.0, 14.6, 8.8 + dx * .7, 7.4, 16.8, P)
    B(cs, 7.5 + dx, 4.4, 16.8, 8.5 + dx, 6.4, 18.4, P)
    B(cs, 6.8 + dx, 4.0, 18.4, 9.2 + dx, 6.6, 19.4, Y)
    a = [22.5, 45, 22.5, 0][f]
    for side in (0, 1):
        def W(x1, y1, z1, x2, y2, z2, col):
            if side:
                x1, x2 = mir(x1, x2)
            B(cs, x1, y1, z1, x2, y2, z2, col, ("z", -a if side else a, (16 - 9.8 if side else 9.8, 9.2, 8.6)))
        W(10.0, 8.6, 8.2, 15.4, 9.6, 9.0, D)
        W(10.0, 8.7, 5.0, 16.6, 9.7, 5.8, D)
        W(10.0, 9.0, 5.8, 12.5, 9.5, 11.6, (176, 110, 250))
        W(12.5, 9.0, 6.4, 14.5, 9.5, 11.2, (176, 110, 250))
        W(14.5, 9.0, 7.2, 16.2, 9.5, 10.6, (176, 110, 250))
    return cs


def pet_slime(f):
    h, w = [(8.6, 10.0), (9.6, 9.4), (8.6, 10.0), (7.4, 10.8)][f]
    G, Gc, K = (110, 230, 110, 150), (60, 170, 70, 235), (22, 40, 24)
    cs = []
    B(cs, 8 - w * .3, 3.6, 8 - w * .3, 8 + w * .3, 3.6 + h * .55, 8 + w * .3, Gc)
    zf = 8 - w / 2
    ey = 3 + h * .6
    pair(cs, 8 - 2.8, ey, zf - .1, 8 - 1.5, ey + 1.5, zf + .5, K)
    B(cs, 7.2, ey - 1.5, zf - .1, 8.8, ey - .8, zf + .4, K)
    B(cs, 8 - w / 2, 3.0, 8 - w / 2, 8 + w / 2, 3.0 + h, 8 + w / 2, G)
    B(cs, 8 + w * .15, 3.0 + h - .1, 8 - w * .3, 8 + w * .32, 3.0 + h + .2, 8 - w * .1, (255, 255, 255, 220))
    return cs


def pet_spirit(f):
    Sh, Co, K, Pk = (190, 220, 255, 120), (244, 250, 255, 255), (30, 36, 60), (255, 160, 190)
    cs = []
    s = S4[f]
    B(cs, 3.2, 7.6, 3.2, 12.8, 15.6, 12.8, (150, 200, 255, 40))
    for y0, y1, h in ((6.0, 8.0, 3.0), (8.0, 11.0, 4.0), (11.0, 13.5, 3.4), (13.5, 15.0, 2.2)):
        B(cs, 8 - h, y0, 8 - h, 8 + h, y1, 8 + h, Sh)
        B(cs, 8 - h + 1.2, y0 + .3, 8 - h + 1.2, 8 + h - 1.2, y1 - .1, 8 + h - 1.2, Co)
    for k, ox in enumerate((-2.4, 0, 2.4)):
        ln = 3.0 + s * (1 if k != 1 else -1) * 0.9
        B(cs, 8 + ox - 1.0, 6.0 - ln, 7.0, 8 + ox + 1.0, 6.0, 9.0, Sh)
    pair(cs, 6.1, 9.6, 3.7, 7.1, 11.0, 4.3, K)
    B(cs, 7.4, 8.6, 3.7, 8.6, 9.4, 4.3, K)
    pair(cs, 5.2, 8.6, 3.8, 6.0, 9.2, 4.3, Pk)
    return cs


def pet_bunny(f):
    W, P, K = (248, 244, 244), (255, 168, 190), (26, 22, 30)
    cs = []
    B(cs, 5.6, 3.8, 6.0, 10.4, 8.6, 12.0, W)
    B(cs, 5.6, 8.0, 1.8, 10.4, 12.4, 6.6, W)
    a = [0, 22.5, 0, -22.5][f]
    for side in (0, 1):
        sg = -1 if side else 1
        def E(x1, y1, z1, x2, y2, z2, col):
            org = (6.7, 12.4, 4.6)
            if side:
                x1, x2 = mir(x1, x2)
                org = (16 - 6.7, 12.4, 4.6)
            B(cs, x1, y1, z1, x2, y2, z2, col, ("z", a * sg, org))
        E(6.0, 12.4, 4.0, 7.4, 17.6, 5.2, W)
        E(6.3, 12.8, 3.85, 7.1, 17.0, 4.0, P)
    pair(cs, 6.2, 10.0, 1.6, 7.0, 11.0, 2.0, K)
    B(cs, 7.5, 9.2, 1.5, 8.5, 9.9, 2.0, P)
    pair(cs, 5.9, 2.4, 5.0, 7.3, 4.0, 6.6, W)
    pair(cs, 5.4, 2.4, 9.2, 7.4, 4.4, 12.2, W)
    B(cs, 7.2, 5.2, 12.0, 8.8, 7.0, 13.6, W)
    return cs


PETS = {"fox": pet_fox, "dragon": pet_dragon, "slime": pet_slime, "spirit": pet_spirit, "bunny": pet_bunny}
WING_STYLES = ["angel", "demon", "fairy"]


# ---------------------------------------------------------------- zapis
MODELS = {}  # nazwa -> (cubes, display)


def add(name, cubes, display=None):
    for c in cubes:
        for v in c["f"] + c["t"]:
            assert -16 <= v <= 32, (name, c)
        if c["rot"]:
            assert c["rot"][1] in (-45, -22.5, 0, 22.5, 45), (name, c["rot"])
    MODELS[name] = (cubes, display)


def build_all():
    for st in STYLES:
        for mat in MATS:
            disp = None
            for k in range(FRAMES):
                th = 360.0 * k / FRAMES
                cu = karambit(mat, th) if st == "karambit" else butterfly(mat, th, 0.5 + 0.5 * math.cos(2 * math.pi * k / FRAMES))
                if disp is None:
                    disp = knife_display(cu)
                add("knife_%s_%s_f%02d" % (st, mat, k), cu, disp)
    add("crown", crown())
    add("halo", halo())
    add("santa_hat", santa_hat())
    for s in WING_STYLES:
        for f in range(4):
            add("wings_%s_f%d" % (s, f), wings(s, f))
    for n, fn in PETS.items():
        for f in range(4):
            add("pet_%s_f%d" % (n, f), fn(f))


def write_all():
    md, idr, td = [os.path.join(ROOT, p) for p in ("models/item", "items", "textures/item")]
    for d in (md, idr, td):
        os.makedirs(d, exist_ok=True)
    total = 0
    for name, (cubes, disp) in MODELS.items():
        m = {"textures": {"0": "win_client:item/palette", "particle": "win_client:item/palette"}, "elements": [elem(c) for c in cubes]}
        if disp:
            m["display"] = disp
            m["gui_light"] = "front"
        with open(os.path.join(md, name + ".json"), "w") as fh:
            json.dump(m, fh, separators=(",", ":"))
        model = {"type": "minecraft:model", "model": "win_client:item/" + name}
        if any(c["tint"] for c in cubes):
            model["tints"] = [{"type": "minecraft:custom_model_data", "index": 0, "default": 16777215}]
        with open(os.path.join(idr, name + ".json"), "w") as fh:
            json.dump({"model": model}, fh, separators=(",", ":"))
        total += len(cubes)
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    for i, c in enumerate(PAL.cols):
        x, y = (i % 16) * 16, (i // 16) * 16
        dr.rectangle([x, y, x + 15, y + 15], fill=c)
    img.save(os.path.join(td, "palette.png"))
    print("modeli: %d, szescianow: %d, kolorow: %d/256" % (len(MODELS), total, len(PAL.cols)))


# ---------------------------------------------------------------- podglad (opcjonalny)
def preview(path, names, yaw=-35, pitch=22, size=220):
    cols = 5
    rows = (len(names) + cols - 1) // cols
    img = Image.new("RGBA", (cols * size, rows * size), (24, 26, 40, 255))
    ya, pa = math.radians(yaw), math.radians(pitch)

    def rot(p, ax, ang, org):
        x, y, z = [p[i] - org[i] for i in range(3)]
        c, s = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        if ax == "y": x, z = x * c + z * s, -x * s + z * c
        elif ax == "x": y, z = y * c - z * s, y * s + z * c
        else: x, y = x * c - y * s, x * s + y * c
        return [x + org[0], y + org[1], z + org[2]]

    for n, name in enumerate(names):
        cubes = MODELS[name][0]
        tile = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        d = ImageDraw.Draw(tile, "RGBA")
        polys = []
        for c in cubes:
            f, t = c["f"], c["t"]
            V = [[x, y, z] for x in (f[0], t[0]) for y in (f[1], t[1]) for z in (f[2], t[2])]
            if c["rot"]:
                V = [rot(v, *c["rot"]) for v in V]
            def P(i): return V[i]
            quads = {"west": (0, 1, 3, 2), "east": (4, 5, 7, 6), "down": (0, 1, 5, 4), "up": (2, 3, 7, 6),
                     "north": (0, 2, 6, 4), "south": (1, 3, 7, 5)}
            col = PAL.cols[c["c"]]
            if c["tint"]:
                col = (col[0] * 176 // 255, col[1] * 107 // 255, col[2], col[3])
            for fn in (c["faces"] or FACES):
                q = [P(i) for i in quads[fn]]
                pts, dep = [], 0
                for x, y, z in q:
                    x, y, z = x - 8, y - 8, z - 8
                    x, z = x * math.cos(ya) + z * math.sin(ya), -x * math.sin(ya) + z * math.cos(ya)
                    y, z = y * math.cos(pa) - z * math.sin(pa), y * math.sin(pa) + z * math.cos(pa)
                    pts.append((size / 2 + x * 5.0, size / 2 - y * 5.0))
                    dep += z
                sh = {"up": 1.0, "south": .85, "north": .85, "east": .7, "west": .7, "down": .55}[fn]
                polys.append((dep, pts, (int(col[0] * sh), int(col[1] * sh), int(col[2] * sh), col[3])))
        polys.sort(key=lambda p: -p[0])
        for _, pts, col in polys:
            d.polygon(pts, fill=col)
        img.alpha_composite(tile, ((n % cols) * size, (n // cols) * size))
        ImageDraw.Draw(img).text(((n % cols) * size + 4, (n // cols) * size + 4), name, fill=(255, 255, 255, 255))
    img.save(path)


if __name__ == "__main__":
    build_all()
    write_all()
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        sel = ["knife_karambit_steel_f00", "knife_karambit_glass_f02", "knife_karambit_outline_f00", "knife_butterfly_steel_f00",
               "knife_butterfly_glass_f06", "knife_butterfly_steel_f08", "crown", "halo", "santa_hat", "wings_angel_f0",
               "wings_demon_f0", "wings_fairy_f0", "pet_fox_f1", "pet_dragon_f1", "pet_slime_f3", "pet_spirit_f1", "pet_bunny_f1"]
        preview(out, sel)
