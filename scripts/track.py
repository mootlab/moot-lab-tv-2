"""🏟 Pista: riconosce l'ovale da 400 m dal GPS e conta i giri con l'angolo attorno al centro.
Un giro è un giro: l'errore del GPS non si accumula. Un anello più largo attorno alla pista (riscaldamento) resta fuori dal conto."""
import math

A, R = 84.39, 36.8  # rettilineo e raggio della corsia 1 (pista standard)


def pct(v, p):
    v = sorted(v)
    return v[min(len(v) - 1, max(0, int(p * (len(v) - 1))))]


def arc(x, y):
    """Distanza dall'asse della pista e posizione lungo la corsia 1, in giri da 0 a 1 (in senso antiorario)."""
    dx = x - max(-A / 2, min(A / 2, x))
    d = math.hypot(dx, y)
    if dx > 0:
        s = A + R * (math.atan2(y, dx) + math.pi / 2)
    elif dx < 0:
        s = 2 * A + math.pi * R + R * (math.atan2(-y, -dx) + math.pi / 2)
    else:
        s = x + A / 2 if y < 0 else A + math.pi * R + (A / 2 - x)
    return d, s / (2 * A + 2 * math.pi * R) % 1


def track(pts, laps=(), known=()):
    """pts = [(secondi, lat, lon)], laps = durate dei lap. None se non è una pista."""
    P = [p for p in pts if None not in p]
    if len(P) < 40:
        return None
    la0, lo0 = pct([p[1] for p in P], 0.5), pct([p[2] for p in P], 0.5)
    k = math.cos(math.radians(la0)) * 111320
    Q = [(t, (lo - lo0) * k, (la - la0) * 111320) for t, la, lo in P]
    near = [q for q in Q if math.hypot(q[1], q[2]) < 170]
    if len(near) < len(Q) * 0.4:
        return None
    S = near[::max(1, len(near) // 200)]
    cx, cy = [(pct([q[i] for q in near], 0.03) + pct([q[i] for q in near], 0.97)) / 2 for i in (1, 2)]

    def score(x0, y0, th, w=6):
        c, s, n = math.cos(th), math.sin(th), 0.0
        for _, x, y in S:
            u, v = (x - x0) * c + (y - y0) * s, -(x - x0) * s + (y - y0) * c
            e = abs(math.hypot(u - max(-A / 2, min(A / 2, u)), v) - R - 1.5)
            n += max(0, 1 - e / w)
        return n
    top = sorted(((score(cx + i, cy + j, math.radians(a)), cx + i, cy + j, a) for i in range(-25, 26, 5) for j in range(-25, 26, 5) for a in range(0, 180, 9)), reverse=True)[:40:4]
    # piste già viste: stesso centro e stesso orientamento, così basta anche una seduta corta
    for la, lo, a in known:
        x1, y1 = (lo - lo0) * k, (la - la0) * 111320
        if math.hypot(x1, y1) < 120:
            top = [(score(x1, y1, math.radians(a)), x1, y1, a)]
            break
    fin = []
    for best in top:
        for st, da in ((5, 4), (3, 3), (2, 2), (1, 1), (1, 1)):
            _, x0, y0, a0 = best
            best = max((score(x0 + i * st, y0 + j * st, math.radians(a0 + b * da)), x0 + i * st, y0 + j * st, a0 + b * da) for i in (-1, 0, 1) for j in (-1, 0, 1) for b in (-1, 0, 1))
        fin.append(best)
    best = max(fin)
    sc, x0, y0, a0 = best
    seeded = len(top) == 1
    c, s = math.cos(math.radians(a0)), math.sin(math.radians(a0))
    acc, T, prev, on, seen = 0.0, [], None, [], set()
    for t, x, y in Q:
        d, w = arc((x - x0) * c + (y - y0) * s, -(x - x0) * s + (y - y0) * c)
        ok = abs(d - R - 3) < 12
        on.append((t, ok))
        if not ok:
            prev = None
            continue
        if prev is not None:
            acc += (w - prev + 0.5) % 1 - 0.5
        prev = w
        seen.add(int(w * 12))
        T.append((t, acc))
    n, share = abs(acc), sum(o for _, o in on) / len(on)
    if n < (1.5 if seeded else 3) or share < 0.3 or len(seen) < (9 if seeded else 12) or sc / max(1, sum(o for _, o in on) * len(S) / len(Q)) < 0.3:
        return None
    sg = 1 if acc > 0 else -1

    def at(z):
        for (ta, xa), (tb, xb) in zip(T, T[1:]):
            if ta <= z <= tb:
                return xa + (xb - xa) * (z - ta) / (tb - ta) if tb > ta else xa
        return T[0][1] if z < T[0][0] else T[-1][1]
    t, L = P[0][0], []
    for d in laps:
        v = [o for q, o in on if t <= q < t + d]
        L.append(round(abs(at(t + d) - at(t)), 2) if v and sum(v) >= 0.85 * len(v) else None)
        t += d
    # tempo vero di ogni giro intero nei tratti continui
    rounds, base, last = [], None, None
    for (ta, xa), (tb, xb) in zip(T, T[1:]):
        if base is None or tb - ta > 40:
            base, last = xa, ta
            continue
        while sg * (xb - base) >= 1 and sg * (xb - xa) > 0:
            z = ta + (1 - sg * (xa - base)) / (sg * (xb - xa)) * (tb - ta)
            rounds.append(round(z - last, 1))
            base, last = base + sg, z
    return {"n": round(n, 2), "share": round(share, 2), "dir": "antiorario" if sg > 0 else "orario", "c": [round(la0 + y0 / 111320, 5), round(lo0 + x0 / k, 5), a0 % 180], "laps": L, "rounds": rounds[:80]}
