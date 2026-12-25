"""메뉴의 특전·프로토콜 아이콘을 그린다 (64x64, 흰 선).   python3 tools/gen_icons.py [미리보기.png]"""
import math, pathlib, sys
from PIL import Image, ImageDraw

OUT = pathlib.Path(__file__).resolve().parent.parent / 'src/main/resources/assets/smart_arsenal/textures/gui'
S = 8; N = 64 * S; W = 4


class Pen:
    def __init__(s): s.im = Image.new('L', (N, N)); s.d = ImageDraw.Draw(s.im)
    def line(s, *p, w=W, v=255):
        q = [(x * S, y * S) for x, y in p]; s.d.line(q, fill=v, width=int(w * S), joint='curve')
        for x, y in (q[0], q[-1]): r = w * S / 2; s.d.ellipse((x - r, y - r, x + r, y + r), fill=v)
        return s
    def loop(s, *p, w=W, v=255): return s.line(*p, p[0], p[1], w=w, v=v)
    def poly(s, *p, v=255): s.d.polygon([(x * S, y * S) for x, y in p], fill=v); return s
    def arc(s, x, y, r, a=0, b=360, w=W, v=255):
        n = max(8, int(abs(b - a) / 5)); return s.line(*[(x + r * math.cos(math.radians(a + (b - a) * i / n)), y + r * math.sin(math.radians(a + (b - a) * i / n))) for i in range(n + 1)], w=w, v=v)
    def dot(s, x, y, r, v=255): s.d.ellipse(((x - r) * S, (y - r) * S, (x + r) * S, (y + r) * S), fill=v); return s
    def save(s, name):
        a = s.im.resize((64, 64), Image.LANCZOS); im = Image.new('RGBA', (64, 64), (255, 255, 255, 0)); im.putalpha(a); f = OUT / (name + '.png'); f.parent.mkdir(parents=True, exist_ok=True); im.save(f); return im


def bolt(p, x, y, k=1.0, w=W): return p.line((x + 5 * k, y - 14 * k), (x - 5 * k, y + 1 * k), (x + 5 * k, y - 1 * k), (x - 5 * k, y + 14 * k), w=w)

def art():
    a = {}
    # 특전
    p = Pen(); p.arc(32, 32, 20, 150, 390); p.line((32, 32), (45, 19)).dot(32, 32, 4); p.line((8, 50), (20, 50), w=3).line((12, 57), (28, 57), w=3); a['perk/reflex_snap'] = p
    p = Pen(); [p.line((x, 54), (x - 4, 42), (x + 4, 30), (x, 16), w=4) for x in (16, 32, 48)]; p.line((9, 10), (55, 10), w=3); a['perk/overclock_vent'] = p
    p = Pen(); p.dot(13, 46, 6).dot(51, 46, 6).dot(32, 13, 6); p.line((16, 41), (22, 33), (24, 27), (29, 18), w=3).line((35, 18), (41, 26), (42, 33), (48, 41), w=3).line((19, 47), (27, 43), (36, 50), (45, 47), w=3); a['perk/chain_arc'] = p
    p = Pen(); [p.loop((14 + i * 11, 44), (14 + i * 11, 26), (20 + i * 11, 14), (26 + i * 11, 26), (26 + i * 11, 44), w=4 if i == 2 else 2.4, v=(90, 160, 255)[i]) for i in range(3)]; p.line((10, 53), (54, 53), w=3); a['perk/phantom_echo'] = p
    p = Pen(); p.line((7, 52), (57, 52), w=3).line((10, 16), (30, 50), (52, 14)); p.poly((46, 10), (57, 7), (56, 19)); p.arc(30, 50, 15, 237, 302, w=2.6); a['perk/ricochet_math'] = p
    p = Pen(); p.arc(32, 28, 16, 180, 360, w=8).line((16, 28), (16, 42), w=8).line((48, 28), (48, 42), w=8).line((12, 50), (20, 50), w=4).line((44, 50), (52, 50), w=4); p.poly((32, 38), (37, 46), (32, 54), (27, 46)); a['perk/mag_pull'] = p
    p = Pen(); p.dot(14, 32, 5).dot(50, 32, 5); [p.arc(14, 32, r, -42, 42, w=3) for r in (12, 20)]; [p.arc(50, 32, r, 138, 222, w=3) for r in (12, 20)]; p.line((14, 40), (14, 56), w=3).line((50, 40), (50, 56), w=3); a['perk/relay_resonance'] = p
    p = Pen(); p.loop((32, 7), (54, 16), (51, 40), (32, 57), (13, 40), (10, 16), w=3.6); p.line((22, 22), (42, 42)).line((42, 22), (22, 42)); a['perk/intercept_protocol'] = p
    p = Pen(); p.line((24, 22), (54, 22), w=8).line((30, 26), (22, 46), w=8).line((38, 28), (35, 36), (27, 36), w=3); [p.line((4, y), (x, y), w=3) for y, x in ((16, 18), (26, 16), (36, 14))]; a['perk/quickdraw'] = p
    p = Pen(); p.line((6, 32), (18, 18), (32, 13), (46, 18), (58, 32), (46, 46), (32, 51), (18, 46), (6, 32), w=3.6); p.arc(32, 32, 10).poly((32, 25), (38, 36), (26, 36)); a['perk/threat_analysis'] = p
    p = Pen(); [p.line((32, 32), (32 + 24 * math.cos(math.radians(t)), 32 + 24 * math.sin(math.radians(t))), w=3.4) for t in range(-90, 270, 60)]
    for t in range(-90, 270, 60):
        c, s = math.cos(math.radians(t)), math.sin(math.radians(t)); bx, by = 32 + 15 * c, 32 + 15 * s
        for d in (-50, 50): p.line((bx, by), (bx + 8 * math.cos(math.radians(t + d)), by + 8 * math.sin(math.radians(t + d))), w=2.8)
    a['perk/coolant_loop'] = p
    p = Pen(); p.loop((16, 16), (48, 16), (48, 48), (16, 48), w=3.6); p.loop((25, 25), (39, 25), (39, 39), (25, 39), w=3); [(p.line((x, 6), (x, 15), w=3), p.line((x, 49), (x, 58), w=3), p.line((6, x), (15, x), w=3), p.line((49, x), (58, x), w=3)) for x in (24, 32, 40)]; a['perk/combat_memory'] = p
    # 프로토콜
    p = Pen(); p.arc(32, 32, 21, w=3.4); [p.line((32 + 14 * c, 32 + 14 * s), (32 + 29 * c, 32 + 29 * s), w=3.4) for c, s in ((1, 0), (-1, 0), (0, 1), (0, -1))]; p.poly((32, 22), (42, 32), (32, 42), (22, 32)); a['protocol/deadeye'] = p
    p = Pen(); p.loop((32, 6), (54, 19), (54, 45), (32, 58), (10, 45), (10, 19), w=3.4); p.dot(32, 32, 5); [p.line((32, 32), (x, y), w=3) for x, y in ((32, 17), (45, 39), (19, 39))]; [p.dot(x, y, 4) for x, y in ((32, 17), (45, 39), (19, 39))]; a['protocol/netrunner'] = p
    p = Pen(); p.arc(32, 32, 24, w=3.4); [p.arc(32 + 13.5 * math.cos(math.radians(t)), 32 + 13.5 * math.sin(math.radians(t)), 4.6, w=3) for t in range(-90, 270, 60)]; p.dot(32, 32, 3.6); a['protocol/gunslinger'] = p
    p = Pen(); p.arc(32, 32, 20, 40, 320, w=3.4).line((32, 32), (52, 32), w=3.4).dot(32, 32, 4); a['protocol/none'] = p
    return a

made = {n: p.save(n) for n, p in art().items()}
if len(sys.argv) > 1:
    sheet = Image.new('RGB', (8 * 72, 2 * 72), (14, 18, 26))
    for i, im in enumerate(made.values()): sheet.paste(Image.new('RGB', (64, 64), (255, 190, 60)), (i % 8 * 72 + 4, i // 8 * 72 + 4), im)
    sheet.resize((8 * 144, 288), Image.LANCZOS).save(sys.argv[1])
