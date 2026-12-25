"""화면 글꼴을 준비한다: 한글 글꼴을 필요한 글자만 남겨 줄이고, 크기별 글꼴 목록을 적는다.
   python3 tools/gen_fonts.py Pretendard-Medium.ttf     (gen_data.py 뒤에 돌린다)"""
import json, pathlib, sys
from fontTools import subset
from fontTools.ttLib import TTFont
F = pathlib.Path(__file__).resolve().parent.parent / 'src/main/resources/assets/smart_arsenal/font'
if len(sys.argv) > 1:
    text = set((F.parent / 'lang/ko_kr.json').read_text()) | set(map(chr, range(32, 127))) | set('·…%×→←↑↓∞✕✓')
    # 자주 쓰는 한글 2350자. 키 이름처럼 바깥에서 오는 글자도 같은 모양으로 나온다
    for a in range(0xB0, 0xC9):
        for b in range(0xA1, 0xFF): text.add(bytes([a, b]).decode('euc-kr'))
    font = TTFont(sys.argv[1]); o = subset.Options(); o.layout_features = ['kern']; o.hinting = False; o.name_IDs = [0, 1, 2, 3, 4, 5, 6, 13, 14]
    s = subset.Subsetter(o); s.populate(text=''.join(text - {'\n', '\t'})); s.subset(font)
    # OFL: 고친 글꼴은 원래 이름을 쓰지 않는다
    for r in font['name'].names:
        if r.nameID in (1, 4): r.string = 'Smart Arsenal UI'
        elif r.nameID in (3, 6): r.string = 'SmartArsenalUI-Medium'
    font.save(F / 'ui.ttf'); print('ui.ttf', (F / 'ui.ttf').stat().st_size // 1024, 'KB')
STEPS = [1.5, 2, 3, 4, 6]
base = {'hud': [('hud', 8, 0), ('ui', 8.5, 0.8)], 'title': [('title', 11, 0), ('ui', 9.5, 0.8)], 'ui': [('ui', 9, 1)]}
for old in F.glob('*.json'): old.unlink()
for name, parts in base.items():
    for i, step in enumerate(STEPS):
        p = [{'type': 'ttf', 'file': f'smart_arsenal:{f}.ttf', 'shift': [0, y], 'size': size, 'oversample': step} for f, size, y in parts]
        p += [{'type': 'reference', 'id': 'minecraft:include/' + r} for r in ('space', 'default', 'unifont')]
        (F / f'{name}_{i}.json').write_text(json.dumps({'providers': p}, indent='\t') + '\n')
