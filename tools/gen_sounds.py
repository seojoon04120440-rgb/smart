"""스마트 리볼버와 AI 렌즈의 소리를 만든다.

원본은 모두 CC0(퍼블릭 도메인)이고 tools/foley/ 에 들어 있다. 출처는 SOUNDS.md 참고.
여기서 하는 일은 자르기·음높이·겹치기·공간감뿐이고, 새로 합성하는 파형은 없다.

    python3 tools/gen_sounds.py [--import 라이브러리 폴더]
"""
import functools, pathlib, shutil, subprocess, sys, tempfile
import numpy as np
from scipy.io import wavfile
from scipy.ndimage import maximum_filter1d, uniform_filter1d
from scipy.signal import butter, sosfiltfilt

SR = 44100
ROOT = pathlib.Path(__file__).resolve().parent
FOLEY = ROOT / 'foley'
ASSETS = ROOT.parent / 'src/main/resources/assets'
PACK = dict(B='cc0_bang', W='warfork', K='kenney_scifi', I='kenney_interface', M='smol_mechanisms', S='cc0_scifi_60', F='cc0_scifi_50', P='kenney_impact')
SOURCE = dict(B='25-CC0-bang-sfx', W='warfork-cc0/sounds/weapons', K='sci-fi-sounds/Audio', I='kenney_interfacesounds/Audio', M='bb - Smol Mechanisms (May 2021)', S='60-sci-fi-sfx', F='50-cc0-sci-fi-sfx', P='kenney_impactsounds/Audio')
LIB = pathlib.Path(sys.argv[sys.argv.index('--import') + 1]) if '--import' in sys.argv else None
rng = np.random.default_rng(77)


# ------------------------------------------------------------------ 도구

@functools.lru_cache(None)
def load(name):
    pack, file = name.split(':')
    own = FOLEY / PACK[pack]; path = next(own.glob(file + '.*'), None)
    if path is None:
        path = next((LIB / SOURCE[pack]).glob(file + '.*')); own.mkdir(parents=True, exist_ok=True); path = pathlib.Path(shutil.copy(path, own))
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(path), '-ac', '1', '-ar', str(SR), '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).astype(float)

def filt(x, kind, f): return sosfiltfilt(butter(2, f, kind, fs=SR, output='sos'), x, padlen=min(len(x) - 1, 200))

def quiet(x, floor=-34):
    """녹음실 잡음을 눌러 준다: 기준보다 작은 부분만 더 작게"""
    e = np.sqrt(np.maximum(0, uniform_filter1d(maximum_filter1d(x * x, 260), 500))); t = e.max() * 10 ** (floor / 20)
    return x * np.minimum(1, e / (t + 1e-12)) ** 1.6

def clip(name, at=0., d=.2, rate=1., hp=70, lp=None, tail=.45, soft=0., gate=True):
    """녹음 한 토막. at/d 는 원본 시각(초), rate 는 재생 속도(음높이), tail 은 끝에서 사라지는 비율, soft 는 앞을 부드럽게 여는 시간"""
    x = load(name); a = max(0, int((at - .002) * SR)); x = x[a:a + int(d * SR)].copy()
    if gate: x = quiet(x)
    if hp: x = filt(x, 'high', hp)
    if lp: x = filt(x, 'low', min(lp, SR * .45))
    n = max(8, int(len(x) / rate)); x = np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x)
    k = max(2, int(max(.0008, soft) * SR)); x[:k] *= np.linspace(0, 1, k) ** (1 if soft else .5)
    k = max(2, int(n * tail)); x[-k:] *= np.cos(np.linspace(0, np.pi / 2, k)) ** 2
    return x / (np.abs(x).max() + 1e-9)

def mix(*parts):
    n = max(int(at * SR) + len(x) for at, g, x in parts); out = np.zeros(n)
    for at, g, x in parts: i = int(at * SR); out[i:i + len(x)] += g * x
    return out

def room(x, sec=.12, wet=.10):
    """작은 방의 반사. 소리가 마른 스튜디오가 아니라 옆에서 나는 것처럼 들린다"""
    n = int(SR * sec); ir = rng.normal(0, 1, n) * np.exp(-np.arange(n) / (n * .19)); ir = filt(filt(ir, 'high', 300), 'low', 6000); ir[:int(SR * .004)] = 0
    ir /= np.sqrt((ir ** 2).sum()); y = np.concatenate([x, np.zeros(n)]); m = len(x) + n - 1
    size = 1 << (m - 1).bit_length(); y[:m] += wet * np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(ir, size), size)[:m]; return y

def loudness(x): w = min(len(x), int(SR * .035)); return np.sqrt(uniform_filter1d(x * x, w).max())

rows = []
def save(ns, name, x, loud=-13., peak=.93, loop=False):
    """loud: 가장 큰 35ms 구간의 크기(dB). 넘치는 봉우리는 부드럽게 눌러 찢어지지 않게 한다"""
    x = np.asarray(x, float)
    if not loop: x = filt(np.concatenate([x, np.zeros(200)]), 'high', 38)
    g = 10 ** (loud / 20) / loudness(x); g = min(g, 2.4 * peak / np.abs(x).max()); x = x * g
    over = np.abs(x) > peak * .7; x[over] = np.sign(x[over]) * peak * (.7 + .3 * np.tanh((np.abs(x[over]) / peak - .7) / .3))
    if not loop:
        live = np.nonzero(np.abs(x) > .0012)[0]; x = x[:live[-1] + 1]; k = min(len(x), 500); x[-k:] *= np.linspace(1, 0, k)
    out = ASSETS / ns / 'sounds' / f'{name}.ogg'; out.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix='.wav') as w:
        wavfile.write(w.name, SR, (np.clip(x, -1, 1) * 32767).astype(np.int16))
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', w.name, '-ac', '1', '-c:a', 'libvorbis', '-q:a', '6', str(out)], check=True)
    rows.append((ns, name, len(x) / SR, 20 * np.log10(loudness(x)), np.abs(x).max()))


for old in (ASSETS / 'smart_arsenal/sounds').glob('*.ogg'): old.unlink()
def out(name, x, loud=-13., **k): save('smart_arsenal', name, x, loud, **k)
def many(name, n, make, loud=-13.):
    for i in range(n): out(f'{name}_{i + 1}', make(i), loud)
def j(a, b): return rng.uniform(a, b)
def pick(names, i): return names[i % len(names)]

# ---- 기계: 진짜 스프링과 걸쇠
def blade(i, d=.12, rate=1., **k):
    n, at = (('M:Spring Loaded Blade 1', .026), ('M:Spring Loaded Blade 2', .012), ('M:Spring Loaded Blade 3', .002), ('M:Spring Loaded Blade 5', .004))[i % 4]; return clip(n, at, d, rate, hp=k.pop('hp', 140), **k)
def button(i, d=.07, rate=1.): return clip(f'M:Click Button {i % 3 + 1}', 0, d, rate, hp=300)
def ratchet(d=.3, rate=1., at=.0): return clip('M:Ratchet Muted 3', at, d, rate, hp=300)
def metal(i, kind='light', d=.16, rate=1., **k): return clip(f'P:impactMetal_{kind}_00{i % 5}', 0, d, rate, **k)
def glass(i, kind='light', d=.25, rate=1., **k): return clip(f'P:impactGlass_{kind}_00{i % 5}', 0, d, rate, **k)
def beep(name, rate=1., d=.3, at=0., **k): return clip(name, at, d, rate, hp=k.pop('hp', 200), gate=False, **k)

# ---- 발사: 앞의 파열음, 몸통의 저음, 총몸의 쇳소리, 뒤에 남는 전기 울림
def fire(i):
    crack = clip(pick(['B:shot_02', 'B:shot_01', 'B:shot_03', 'B:shot_02'], i), .0, .20, j(.92, 1.02), hp=300)
    body = clip(pick(['B:cannon_02', 'B:bang_04', 'B:cannon_02', 'B:bang_09'], i), 0, .60, j(.86, .94), hp=45, lp=5200, tail=.7)
    low = clip('K:lowFrequency_explosion_001', .02, .35, j(1.0, 1.1), hp=38, lp=260, tail=.8, gate=False)
    coil = clip('W:instagun_strong', .02, .30, j(1.15, 1.3), hp=900, lp=9000, tail=.9)
    return room(mix((0, 1., crack), (.002, 1.05, body), (0, .75, low), (.012, .30, coil), (.055, .22, blade(i, .09, 1.1))), .30, .16)
many('revolver_fire', 4, fire, -9.5)

# 유도탄: 가볍고 전기적이며, 앞으로 빨려 나간다
def launch(i):
    return room(mix((0, .8, clip(pick(['B:shot_03', 'B:shot_01', 'B:shot_02'], i), 0, .12, j(1.1, 1.2), hp=350)), (0, .7, clip('W:plasmagun_strong1', .03, .28, j(1.05, 1.2), hp=120, tail=.7)),
                    (.01, .5, clip('K:laserSmall_002', 0, .22, j(1.0, 1.15), hp=500, lp=7500, tail=.9)), (0, .5, clip('K:lowFrequency_explosion_001', .03, .18, 1.35, hp=50, lp=320, gate=False))), .22, .14)
many('revolver_launch', 3, launch, -12)
many('bullet_impact', 4, lambda i: room(mix((0, .8, metal(i, 'medium', .14, j(.95, 1.1), hp=200)), (0, .8, clip(f'P:impactMining_00{i}', 0, .14, j(1., 1.15))), (.01, .2, clip(pick(['W:laser_hit0', 'W:laser_hit1', 'W:laser_hit2'], i), .03, .07, 1.2, hp=900))), .14, .12), -15)
many('bullet_ricochet', 3, lambda i: room(mix((0, .5, metal(i + 1, 'light', .12, 1.2, hp=600)), (.0, 1., clip(pick(['W:ric1', 'W:ric2'], i), .03, .4, (1., 1.05, 1.18)[i], hp=400, tail=.7))), .2, .14), -15)
# 약점 명중: 유리와 종이 함께 울리는 맑은 한 음
many('revolver_crit_ping', 2, lambda i: room(mix((0, 1., clip('I:glass_004', 0, .5, (.42, .45)[i], hp=700, tail=.8, gate=False)), (0, .55, clip('P:impactBell_heavy_004', 0, .5, (2.6, 2.75)[i], hp=700, tail=.9)), (0, .4, button(i, .04, 1.4))), .3, .16), -14)
many('target_down', 1, lambda i: room(mix((0, .8, beep('I:confirmation_002', .75, .5)), (0, .5, clip('K:lowFrequency_explosion_001', .02, .3, 1.2, hp=45, lp=300, gate=False)), (.0, .25, glass(2, 'medium', .3, .8, hp=500))), .3, .18), -15)

# ---- 장전
many('revolver_cylinder_open', 2, lambda i: room(mix((0, .6, button(i, .06, .9)), (.028, 1., blade(i, .16, .86)), (.06, .5, metal(i, 'medium', .22, .92, hp=250)), (.09, .35, ratchet(.22, 1.25))), .12, .10), -14)
def rounds(i): return room(mix(*[(k * .012 + j(0, .004), .5 + .1 * k, metal(i + k, 'light', .07, j(1.15, 1.4), hp=700)) for k in range(6)], (.075, 1., blade(i + 2, .10, .95)), (.08, .5, clip('P:impactPlate_medium_002', 0, .1, 1.1))), .1, .10)
many('revolver_load', 2, rounds, -15)
many('revolver_cylinder_snap', 2, lambda i: room(mix((0, .4, ratchet(.16, 1.5)), (.05, 1., blade(i + 1, .15, .80, hp=90)), (.05, .9, clip(f'P:impactPlate_heavy_00{i + 1}', 0, .18, 1.0, hp=70)), (.053, .4, metal(i, 'heavy', .25, 1.1, hp=300)), (.10, .30, beep('I:confirmation_001', 1.4, .25))), .16, .12), -12)
out('revolver_dry', room(mix((0, 1., button(0, .06, .85)), (.012, .6, blade(3, .05, 1.2))), .08, .08), -18)
out('gun_spin', mix(*[(t, g, clip('W:blade_strike1', .06, .22, r, hp=300, tail=.6, soft=.03)) for t, g, r in ((0, .7, 1.0), (.20, .85, 1.12), (.38, 1., 1.25))], (.52, .8, blade(1, .1, 1.05)), (.53, .4, metal(1, 'light', .12, 1.1))), -18)
out('core_swap', room(mix((0, .8, blade(0, .1, 1.1)), (.06, .5, beep('I:minimize_006', 1.3, .3)), (.24, 1., clip('P:impactPlate_heavy_003', 0, .15, 1.15)), (.24, .7, button(1, .06, .9)), (.27, .7, beep('I:maximize_006', 1.25, .35)), (.27, .25, clip('S:sfx_16a', 1.0, .4, 1.4, hp=300, tail=.8, soft=.02))), .2, .12), -15)

# ---- 렌즈
def boot():
    sweep = clip('S:sfx_16a', .25, 1.0, 1.25, hp=160, tail=.5, soft=.15, gate=False)
    return room(mix((0, .5, beep('I:maximize_008', .9, .23)), (0, .30, sweep), (.10, .30, clip('F:terminal_07', .05, .2, 1.)), (.22, .32, clip('F:terminal_08', .03, .2, 1.05)), (.34, .36, clip('F:terminal_09', .03, .2, 1.1)),
                    (.52, .8, beep('I:confirmation_001', .95, .29)), (.60, .8, beep('I:confirmation_004', 1.1, .48)), (.60, .25, clip('I:glass_004', 0, .5, .6, hp=500, tail=.9, gate=False))), .35, .2)
out('lens_link_boot', boot(), -14)
many('lens_mode_switch', 1, lambda i: room(mix((0, .6, button(2, .05, 1.2)), (.01, 1., beep('I:maximize_009', 1.1, .22)), (.09, .5, beep('I:toggle_002', .8, .14))), .14, .12), -17)
out('lens_overheat_shut', room(mix((0, .9, beep('I:minimize_006', .85, .38)), (0, .6, clip('K:doorClose_001', .05, .45, 1.0, hp=300, lp=6500, soft=.05)), (.30, 1., clip('P:impactPlate_heavy_004', 0, .2, .9)), (.32, .6, beep('F:beep_02', .55, .4)), (.62, .6, beep('F:beep_02', .55, .4))), .25, .15), -13)
# 락온음은 게임이 슬롯마다 음을 올려 낸다. 그래서 짧고 깨끗한 한 음이어야 한다
out('revolver_lock_beep', mix((0, 1., beep('I:toggle_001', 1., .12, lp=9000)), (0, .35, beep('I:select_002', 1.5, .04))), -19)
out('lock_pin', room(mix((0, .7, beep('I:toggle_001', 1.26, .11)), (.06, .9, beep('I:toggle_001', 1.68, .12)), (.06, .5, button(1, .05, 1.1))), .1, .10), -17)
out('scan_ping', room(mix((0, 1., beep('I:confirmation_002', .5, .54, lp=5000)), (0, .5, clip('F:teleport_01', .1, .3, .8, hp=150, tail=.8, soft=.02)), (.02, .25, clip('I:glass_004', 0, .6, .45, hp=400, tail=.95, gate=False))), .55, .35), -15)
many('shock_arc', 2, lambda i: room(mix((0, 1., clip('W:electrobolt_strong', 0, .42, (1.05, 1.2)[i], hp=300, tail=.7)), (.0, .5, clip(f'S:sfx_15{"bc"[i]}', .07, .2, 1.1, hp=200))), .2, .12), -15)
out('sync_ready', room(mix((0, .8, beep('I:confirmation_004', 1.0, .49)), (.0, .3, clip('S:sfx_16b', .9, .5, 1.5, hp=300, tail=.8, soft=.05))), .3, .18), -17)
out('full_sync', room(mix((0, .9, beep('I:maximize_006', .8, .38)), (0, .5, clip('S:sfx_16b', .1, 1.1, 1.1, hp=90, tail=.4, soft=.2, gate=False)), (.42, 1., clip('B:cannon_01', .06, .7, .8, hp=40, lp=2600, tail=.8)), (.42, .7, clip('K:lowFrequency_explosion_000', .15, .8, 1., hp=36, lp=260, gate=False)),
                          (.44, .8, beep('I:confirmation_004', 1.33, .49)), (.44, .4, clip('W:electrobolt_strong', 0, .6, .8, hp=400, tail=.9)), (.44, .3, clip('I:glass_004', 0, .6, .5, hp=500, tail=.9, gate=False))), .5, .22), -11)
out('protocol_shift', room(mix((0, .8, blade(2, .1, .9)), (.05, .5, ratchet(.25, 1.35)), (.06, .5, clip('S:sfx_16b', .5, .5, 1.6, hp=200, tail=.5, soft=.12)), (.34, 1., clip('P:impactPlate_heavy_002', 0, .2, .95)), (.34, .8, beep('I:confirmation_001', .8, .29)), (.40, .7, beep('I:confirmation_001', 1.2, .29))), .3, .18), -14)
out('perk_unlock', room(mix((0, .6, ratchet(.3, 1.1)), (.22, .8, button(0, .06, .8)), (.24, .9, beep('I:confirmation_002', 1., .54)), (.24, .5, beep('I:confirmation_004', .9, .49)), (.24, .35, clip('P:impactBell_heavy_004', 0, .7, 1.9, hp=400, tail=.9))), .45, .24), -14)

# ---- 보조 기어
out('beacon_deploy', room(mix((0, .8, clip('P:impactPlate_medium_001', 0, .12, 1.1)), (.05, .9, blade(0, .14, .95)), (.12, .8, blade(1, .14, 1.05)), (.16, .9, beep('I:maximize_006', 1.15, .38)), (.30, .3, clip('S:sfx_16a', 1.0, .6, 1.3, hp=200, tail=.8, soft=.05))), .3, .18), -14)
out('flare_pulse', room(mix((0, .9, clip('K:forceField_001', .06, .6, 1., hp=60, tail=.6, gate=False)), (.0, .5, clip('K:lowFrequency_explosion_001', .02, .35, 1., hp=45, lp=300, gate=False)), (.02, .25, clip('W:electrobolt_strong', 0, .35, .9, hp=600, tail=.9))), .35, .2), -15)

for _, name, sec, loud, top in rows: print(f'{name:28s} {sec:5.2f}s  {loud:6.1f} dB  peak {top:.2f}')
print(sum(f.stat().st_size for f in FOLEY.rglob('*') if f.is_file()) // 1024, 'KB of sources')
