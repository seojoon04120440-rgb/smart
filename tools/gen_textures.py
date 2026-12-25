"""재질 그림판(1024, 4x4 칸), 금속 반사 그림, 아이콘을 만든다.   python3 tools/gen_textures.py"""
import pathlib
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = pathlib.Path(__file__).resolve().parent.parent / 'src/main/resources/assets/smart_arsenal/textures'
C = 256
rng = np.random.default_rng(66)
yy, xx = np.mgrid[0:C, 0:C] / C


def blur(a, sx, sy=None):
    """이어 붙여도 티가 안 나게 감싸며 흐린다"""
    sy = sx if sy is None else sy
    f = np.fft.fft2(a); ky = np.fft.fftfreq(C)[:, None]; kx = np.fft.fftfreq(C)[None]
    return np.real(np.fft.ifft2(f * np.exp(-2 * np.pi ** 2 * ((kx * sx) ** 2 + (ky * sy) ** 2))))


def noise(sx, sy=None):
    n = blur(rng.normal(size=(C, C)), sx, sy); return n / (np.abs(n).max() + 1e-9)


def paint(color, field):
    c = np.array(color, float)[None, None] * (1 + field[..., None]); return np.clip(c, 0, 255)


def scratches(count, strength, long=60):
    im = Image.new('L', (C, C)); d = ImageDraw.Draw(im)
    for _ in range(count):
        x, y = rng.uniform(0, C, 2); l = rng.uniform(8, long); a = rng.normal(0, .25)
        d.line((x, y, x + l * np.cos(a), y + l * np.sin(a)), fill=int(rng.uniform(60, 255)))
    return np.asarray(im, float) / 255 * strength


def gunmetal():
    return paint((47, 50, 57), .05 * noise(9, .8) + .10 * noise(30) + .12 * noise(.8) + scratches(40, .5, 30))

def steel():
    return paint((118, 124, 134), .10 * noise(14, .5) + .07 * noise(26) + scratches(30, .12))

def polymer():
    return paint((31, 33, 37), .30 * noise(1.0) + .08 * noise(24))

def grip():
    # 네모뿔 돌기: 위를 보는 면은 밝고 아래를 보는 면은 어둡다. 줄마다 반 칸씩 어긋난다
    n = 26; row = np.floor(yy * n); a = (xx * n + (row % 2) * .5) % 1 - .5; b = yy * n % 1 - .5
    top = np.abs(b) > np.abs(a); face = np.where(top, np.where(b < 0, .75, -.45), np.where(a < 0, .28, -.10))
    edge = np.maximum(np.abs(a), np.abs(b)); return paint((40, 41, 46), np.where(edge > .43, -.62, face) + .05 * noise(20))

def brass():
    return paint((196, 146, 62), .10 * noise(16, .6) + .10 * noise(22) + scratches(14, .15))

def copper():
    return paint((190, 104, 66), .12 * noise(12, .6) + .10 * noise(22))

def carbon():
    n = 20; i = np.floor(xx * n * 2).astype(int); j = np.floor(yy * n * 2).astype(int)
    over = ((i + j) // 2) % 2 == 0; fx = xx * n * 2 % 1; fy = yy * n * 2 % 1
    return paint((38, 40, 45), np.where(over, .42 * np.sin(np.pi * fy), -.28 + .25 * np.sin(np.pi * fx)) - .1 + .05 * noise(.7))

def dark():
    return paint((13, 14, 17), .2 * noise(2))

def panel():
    base = .06 * noise(12, .6) + .08 * noise(28)
    return paint((70, 75, 84), base + scratches(16, .14))

def glass():
    return paint((20, 28, 36), .10 * noise(30) + .5 * np.clip(1 - np.abs(xx + yy - 1) * 5, 0, 1))

def ceramic():
    return paint((206, 210, 214), .03 * noise(20) + .02 * noise(.8))

def rubber():
    return paint((24, 25, 27), .2 * noise(.9) + .1 * noise(16))

def edge():
    # 닳은 모서리: 쇠가 드러난 곳과 아직 칠이 남은 곳이 얼룩진다
    k = np.clip((noise(9) * .5 + noise(1.3) * .9 + .22) * 2.6, 0, 1)[..., None]
    return np.clip(np.array((64, 68, 76.))[None, None] * (1 - k) + np.array((128, 133, 142.))[None, None] * k + noise(.8)[..., None] * 14, 0, 255)

FONT = None
def font(size, bold=True):
    for p in ['/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf', '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf']:
        if pathlib.Path(p).exists(): return ImageFont.truetype(p, size)
    return ImageFont.load_default(size)

def decal():
    """총 옆면의 새김 글자. 투명한 바탕에 옅은 회색"""
    s = 4; im = Image.new('RGBA', (C * s, C * s)); d = ImageDraw.Draw(im); ink = (178, 186, 196, 255)
    d.text((10 * s, 8 * s), 'SMART-LINK .50', font=font(26 * s), fill=ink)
    d.text((10 * s, 44 * s), 'SA-06  //  SER. 0451', font=font(15 * s), fill=ink)
    d.text((10 * s, 76 * s), 'CAUTION  THERMAL VENT', font=font(15 * s), fill=(224, 150, 60, 255))
    for i in range(9): d.polygon([(10 * s + i * 26 * s, 116 * s), (24 * s + i * 26 * s, 116 * s), (14 * s + i * 26 * s, 132 * s), (0 * s + i * 26 * s, 132 * s)], fill=(224, 150, 60, 255))
    d.text((10 * s, 150 * s), 'OPTIC', font=font(30 * s), fill=ink); d.text((120 * s, 150 * s), 'AI-01', font=font(30 * s), fill=ink)
    d.text((10 * s, 200 * s), 'RELAY', font=font(24 * s), fill=ink); d.text((110 * s, 200 * s), 'DECOY', font=font(24 * s), fill=ink)
    a = np.asarray(im.resize((C, C), Image.LANCZOS)).copy(); a[..., 3] = np.where(a[..., 3] > 96, 255, 0); return a

cells = [gunmetal, steel, polymer, grip, brass, copper, carbon, dark, panel, glass, ceramic, rubber, decal, edge]
sheet = np.zeros((C * 4, C * 4, 4), np.uint8)
for i, f in enumerate(cells):
    a = f(); y, x = i // 4 * C, i % 4 * C
    if a.shape[2] == 3: a = np.dstack([a, np.full((C, C), 255.)])
    sheet[y:y + C, x:x + C] = a.astype(np.uint8)
# 그림 크기를 줄이려고 색을 살짝 뭉친다
sheet[..., :3] = sheet[..., :3] // 2 * 2
(OUT / 'entity').mkdir(parents=True, exist_ok=True)
Image.fromarray(sheet).save(OUT / 'entity/gear.png', optimize=True)

# 금속 반사: 위쪽의 넓은 하늘빛, 지평선의 어두운 띠, 아래의 바닥 반사, 왼쪽 위의 창문 하나
n = 128; v, u = np.mgrid[0:n, 0:n] / (n - 1) * 2 - 1; r = np.sqrt(u * u + v * v)
up = -v
m = .10 + .55 * np.exp(-((up - .62) / .22) ** 2) + .30 * np.exp(-((up + .55) / .16) ** 2) + .16 * np.exp(-((up - .05) / .05) ** 2)
m += .95 * np.exp(-(((u + .42) / .13) ** 2 + ((up - .60) / .20) ** 2)) + .35 * np.exp(-((u - .80) / .07) ** 2) * (np.abs(up) < .7)
m *= np.clip(1.25 - r * .35, 0, 1)
tint = np.stack([m * .96, m * .99, m * 1.04], -1)
Image.fromarray((np.clip(tint, 0, 1) * 255).astype(np.uint8)).convert('RGBA').save(OUT / 'entity/steel.png')
Image.new('RGBA', (4, 4), (255, 255, 255, 255)).save(OUT / 'entity/light.png')
print('gear.png', (OUT / 'entity/gear.png').stat().st_size // 1024, 'KB')
