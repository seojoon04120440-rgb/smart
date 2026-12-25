"""번역, 아이템 모델, 조합법, 태그를 만든다.   python3 tools/gen_data.py"""
import json, pathlib
R = pathlib.Path(__file__).resolve().parent.parent / 'src/main/resources'; A = R / 'assets/smart_arsenal'; D = R / 'data/smart_arsenal'

def put(path, data): path.parent.mkdir(parents=True, exist_ok=True); path.write_text(json.dumps(data, ensure_ascii=False, indent='\t') + '\n')

CORES = ['shock', 'pierce', 'ricochet', 'magnet', 'echo']
ITEMS = ['smart_revolver', 'ai_lens'] + ['smart_cylinder_core_' + c for c in CORES] + ['link_relay_beacon', 'pulse_decoy_flare']

# ---- 번역: 이름 → (한국어, 영어)
T = {}
def t(key, ko, en): T[key] = (ko, en)
def group(head, rows):
    for k, (ko, en) in rows.items(): t(head + k, ko, en)

t('itemGroup.smart_arsenal.main', '스마트 아스널', 'Smart Arsenal')
group('item.smart_arsenal.', {
    'smart_revolver': ('스마트 리볼버', 'Smart Revolver'), 'ai_lens': ('AI 콘택트렌즈', 'AI Contact Lens'),
    'smart_cylinder_core_shock': ('실린더 코어: 쇼크', 'Cylinder Core: Shock'), 'smart_cylinder_core_pierce': ('실린더 코어: 피어스', 'Cylinder Core: Pierce'),
    'smart_cylinder_core_ricochet': ('실린더 코어: 리코셰', 'Cylinder Core: Ricochet'), 'smart_cylinder_core_magnet': ('실린더 코어: 마그넷', 'Cylinder Core: Magnet'),
    'smart_cylinder_core_echo': ('실린더 코어: 에코', 'Cylinder Core: Echo'), 'link_relay_beacon': ('링크 릴레이 비콘', 'Link Relay Beacon'), 'pulse_decoy_flare': ('펄스 디코이 플레어', 'Pulse Decoy Flare')})
group('entity.smart_arsenal.', {'homing_bullet': ('스마트 탄', 'Smart Bullet'), 'link_relay_beacon': ('링크 릴레이 비콘', 'Link Relay Beacon'), 'pulse_decoy_flare': ('펄스 디코이 플레어', 'Pulse Decoy Flare')})
group('core.smart_arsenal.', {'none': ('없음', 'None'), 'shock': ('쇼크', 'Shock'), 'pierce': ('피어스', 'Pierce'), 'ricochet': ('리코셰', 'Ricochet'), 'magnet': ('마그넷', 'Magnet'), 'echo': ('에코', 'Echo')})
group('scan.smart_arsenal.', {'wide_lock': ('광역 락온', 'Wide Lock'), 'weakpoint_crit': ('약점 분석', 'Weak-point Crit'), 'wall_pierce': ('벽 투시', 'Wall Pierce')})
group('tooltip.smart_arsenal.', {
    'revolver.ammo': ('장전 %s / 6', 'Loaded %s / 6'), 'revolver.core': ('코어: %s', 'Core: %s'),
    'revolver.how1': ('좌클릭: 총알이 알아서 휘어 약점을 맞힙니다 · 우클릭: 화면의 적 모두에게 일제 사격 (길게 누르면 하나에 집중)', 'Left click: rounds curve into weak points on their own · Right click: salvo at every foe on screen (hold to focus one)'),
    'revolver.how2': ('AI 렌즈가 있으면 조준하지 않아도 됩니다', 'With the AI lens you do not need to aim'),
    'lens.mode': ('스캔 모드: %s', 'Scan mode: %s'), 'lens.heat': ('열 %s%%', 'Heat %s%%'), 'lens.overclock': ('오버클럭 켜짐', 'Overclock on'),
    'lens.how': ('우클릭으로 눈에 낍니다. 지니고만 있어도 연결됩니다', 'Right click to put it in. Just carrying it is enough to link'), 'lens.keys': ('V 모드 전환 · 웅크리고 V 오버클럭', 'V to change mode · sneak + V to overclock'),
    'core.none': ('코어를 뺍니다', 'Take the core out'), 'core.shock': ('약점에 맞으면 감전이 최대 3명에게 번지고, 감전된 적은 락온이 오래 갑니다', 'Weak-point hits arc to up to 3 foes; shocked foes stay locked longer'),
    'core.pierce': ('벽과 적을 3번까지 더 꿰뚫습니다', 'Goes through walls and foes 3 more times'), 'core.ricochet': ('벽과 적에게 튕겨 다음 적을 2번까지 쫓습니다', 'Bounces off walls and foes, chasing the next target up to twice'),
    'core.magnet': ('갑옷을 입은 적에게 25% 더 아프고 끝까지 따라갑니다. 드랍도 끌어옵니다', '+25% damage and perfect tracking on armoured foes. Pulls drops in'),
    'core.echo': ('일제 사격 뒤에 잔상탄이 한두 발 더 나갑니다', 'One or two phantom rounds follow every salvo'), 'core.how': ('인벤토리에서 리볼버에 겹쳐 우클릭하거나 C 키로 끼웁니다', 'Right click it onto the revolver in the inventory, or press C'),
    'beacon.1': ('6초 동안 서 있는 중계기. 곁에서 장전하면 싱크 리로드', 'A relay that stands for 6 seconds. Reload beside it for a sync reload'), 'beacon.2': ('두 개 이상이면 사이에 공명 레인이 생겨 탄이 빨라집니다', 'Two or more link into resonance lanes that speed bullets up'), 'beacon.how': ('우클릭 또는 G · 닳지 않습니다', 'Right click or G · never runs out'),
    'flare.1': ('5초 동안 몹의 시선을 끌고 투사체를 속입니다', 'Draws mobs and decoys projectiles for 5 seconds'), 'flare.2': ('던지는 순간 렌즈의 열이 35% 내려갑니다', 'Drops lens heat by 35% the moment you throw it'), 'flare.how': ('우클릭 또는 H · 재사용 10초', 'Right click or H · 10 second cooldown')})
t('key.categories.smart_arsenal', '스마트 아스널', 'Smart Arsenal')
group('key.smart_arsenal.', {'scan_mode': ('스캔 모드 (웅크리면 오버클럭)', 'Scan mode (sneak: overclock)'), 'reload': ('장전 (가득 차면 건스핀)', 'Reload (gun spin when full)'), 'core_wheel': ('코어 휠', 'Core wheel'), 'throw_beacon': ('비콘 던지기', 'Throw beacon'),
    'throw_flare': ('플레어 던지기', 'Throw flare'), 'full_sync': ('풀 싱크', 'Full sync'), 'protocol': ('프로토콜 전환', 'Next protocol'), 'menu': ('전술 메뉴', 'Tactical menu')})
group('menu.smart_arsenal.key.', {'scan_mode': ('스캔 모드', 'Scan mode'), 'reload': ('장전', 'Reload'), 'core_wheel': ('코어 휠', 'Core wheel'), 'throw_beacon': ('비콘', 'Beacon'), 'throw_flare': ('플레어', 'Flare'), 'full_sync': ('풀 싱크', 'Full sync'), 'protocol': ('프로토콜', 'Protocol'), 'menu': ('메뉴', 'Menu')})
group('hud.smart_arsenal.', {'full_sync': ('[%s] 풀 싱크', '[%s] FULL SYNC'), 'sync_reload': ('[%s] 싱크 리로드', '[%s] SYNC RELOAD'), 'no_lens': ('AI 렌즈가 있으면 자동으로 조준합니다', 'Carry the AI lens to aim automatically'), 'barrage': ('떼면 %s명에게 일제 사격 · 누르고 있으면 집중', 'Release: salvo at %s · Hold: focus one'), 'focus': ('집중 사격 준비', 'FOCUS FIRE READY')})
group('screen.smart_arsenal.', {'core_wheel': ('코어 휠', 'Core Wheel'), 'core_missing': ('가지고 있지 않은 코어입니다', 'You do not have this core'), 'menu': ('전술 메뉴', 'Tactical Menu')})
t('command.smart_arsenal.kit', '스마트 아스널 한 벌을 받았습니다', 'Received the full Smart Arsenal kit')
t('death.attack.smart_arsenal.smart_bullet', '%1$s이(가) %2$s의 스마트 탄에 맞았습니다', "%1$s was solved by %2$s's smart bullet")
t('death.attack.smart_arsenal.smart_bullet.player', '%1$s이(가) %2$s의 스마트 탄에 맞았습니다', "%1$s was solved by %2$s's smart bullet")
t('death.attack.smart_arsenal.smart_bullet.item', '%1$s이(가) %2$s의 %3$s에 맞았습니다', "%1$s was solved by %2$s's %3$s")

M = 'menu.smart_arsenal.'
group(M + 'tab.', {'protocol': ('프로토콜', 'PROTOCOL'), 'perks': ('특전', 'PERKS'), 'armory': ('무기고', 'ARMORY'), 'presets': ('프리셋', 'PRESETS'), 'records': ('기록', 'RECORDS'), 'settings': ('설정', 'SETTINGS')})
group(M + 'protocol.', {
    'none': ('대기 상태', 'Standby'), 'clear': ('프로토콜 끄기', 'Turn protocol off'), 'key': ('[%s] 로 바로 전환', '[%s] to switch anywhere'),
    'deadeye.role': ('약점 하나를 끝까지', 'One weak point, all rounds'), 'deadeye.1': ('일제 사격이 두 명의 약점에 몰림', 'Salvos pour into two weak points'), 'deadeye.2': ('약점 피해 25% 증가', '+25% weak-point damage'), 'deadeye.3': ('약점으로 처치하면 탄 1발 회수', 'Weak-point kills refund a round'),
    'netrunner.role': ('벽 너머를 먼저 읽는다', 'Read them through walls'), 'netrunner.1': ('벽 투시 핑의 재사용 대기 60% 감소', 'Wall ping recharges 60% faster'), 'netrunner.2': ('벽을 뚫은 탄이 감전과 둔화를 심음', 'Rounds through walls shock and slow'), 'netrunner.3': ('곁의 적 2명까지 함께 표시', 'Also marks two foes nearby'),
    'gunslinger.role': ('쉬지 않고 쏜다', 'Never stop shooting'), 'gunslinger.1': ('연사가 빨라지고 단발의 열 30% 감소', 'Faster fire, 30% less hip heat'), 'gunslinger.2': ('장전 18%, 싱크 장전 28% 단축', 'Reload 18% faster, sync 28%'), 'gunslinger.3': ('벽에 튄 탄이 약점으로 꺾임', 'Wall bounces bend to weak points')})
PERKS = {
    'reflex_snap': (('반사 신경', '맞거나 투사체를 격추한 뒤 2초 동안 화면의 적이 한꺼번에 락온됩니다.', '요격 프로토콜과 함께면 화살을 떨어뜨릴 때마다 깨어납니다.'), ('Reflex Snap', 'For 2 seconds after being hit or shooting a projectile down, everything on screen locks at once.', 'With Intercept Protocol, every arrow you drop wakes it.')),
    'overclock_vent': (('오버클럭 배기', '오버클럭 중에 적을 처치하면 렌즈의 열이 12% 빠집니다.', '터빈 냉각기와 함께면 오버클럭을 오래 유지합니다.'), ('Overclock Vent', 'Kills while overclocked vent 12% lens heat.', 'Pairs with the turbine cooler for long overclocks.')),
    'chain_arc': (('연쇄 전류', '유도탄이 약점에 맞으면 5블록 안의 적 한 명에게 전류가 튑니다.', '쇼크 코어를 끼우면 감전이 한 명 더 번집니다.'), ('Chain Arc', 'Homing weak-point hits arc to one foe within 5 blocks.', 'With the Shock core, the chain reaches one more foe.')),
    'phantom_echo': (('유령 잔상', '3발 이상 일제 사격을 세 번 할 때마다 잔상탄이 한 발 더 나갑니다.', '에코 코어와 겹치면 잔상탄이 최대 3발입니다.'), ('Phantom Echo', 'Every third salvo of 3+ rounds is followed by a phantom round.', 'Stacks with the Echo core, up to 3 phantoms.')),
    'ricochet_math': (('도탄 계산', '튕기는 탄이 한 번 더 튕기고, 튄 뒤의 피해와 추적 거리가 늘어납니다.', '리코셰 코어나 GUNSLINGER가 있어야 힘을 냅니다.'), ('Ricochet Math', 'Bouncing rounds bounce once more, keep more damage and reach further.', 'Needs the Ricochet core or GUNSLINGER.')),
    'mag_pull': (('자기 견인', '처치한 자리의 드랍과 경험치가 끌려옵니다.', '마그넷 코어와 함께면 끌어오는 거리가 늘어납니다.'), ('Mag Pull', 'Drops and experience from your kills drift to you.', 'Reaches further together with the Magnet core.')),
    'relay_resonance': (('중계 공명', '공명 레인을 지난 탄의 피해가 25% 늘고, 비콘이 더 오래 서 있습니다.', '비콘의 싱크 리로드 범위도 3블록 넓어집니다.'), ('Relay Resonance', 'Rounds through a resonance lane deal 25% more, and beacons last longer.', 'Beacon sync reload range grows by 3 blocks.')),
    'intercept_protocol': (('요격 프로토콜', '투사체 격추 판정이 35% 넓어지고, 격추하면 탄 1발이 돌아옵니다.', '격추는 반사 신경도 깨웁니다.'), ('Intercept Protocol', 'Shooting projectiles down is 35% more forgiving and refunds a round.', 'Interceptions also trigger Reflex Snap.')),
    'quickdraw': (('속사', '꺼낸 뒤 2초 안의 첫 단발은 20% 더 아프고, 화면의 적이 즉시 락온됩니다.', '다른 무기에서 바꿔 들며 이어 쓰기 좋습니다.'), ('Quickdraw', 'Within 2 seconds of drawing, the first shot hits 20% harder and locks are instant.', 'Made for swapping in from another weapon.')),
    'threat_analysis': (('위협 분석', '위험한 적을 먼저 락온하고, 주황·빨강 등급에게 8% 더 아픕니다. 약점 판정도 넓어집니다.', '렌즈를 끼고 있어야 합니다.'), ('Threat Analysis', 'Locks dangerous foes first and deals 8% more to orange and red. Weak points are easier to hit.', 'Requires the lens.')),
    'coolant_loop': (('냉각 순환', '렌즈에 쌓이는 열이 18% 줄어듭니다.', '터빈 냉각기와 겹칩니다.'), ('Coolant Loop', 'The lens gains 18% less heat.', 'Stacks with the turbine cooler.')),
    'combat_memory': (('전투 기억', '약점 명중과 처치가 이어지면 피해가 3%씩, 최대 15%까지 쌓입니다. 5초가 지나면 사라집니다.', 'GUNSLINGER는 7초 동안 유지합니다.'), ('Combat Memory', 'Weak-point hits and kills add 3% damage each, up to 15%. Fades after 5 seconds.', 'GUNSLINGER keeps it for 7 seconds.'))}
for k, (ko, en) in PERKS.items():
    for part, a, b in zip(('name', 'text', 'synergy'), ko, en): t(f'{M}perk.{k}.{part}', a, b)
group(M + 'perk.', {'equip': ('장착', 'EQUIP'), 'remove': ('해제', 'UNEQUIP'), 'full': ('빈 칸 없음', 'NO FREE SLOT'), 'unlock': ('해금 · %s TP', 'UNLOCK · %s TP'), 'locked': ('아래 특전을 먼저 여세요', 'UNLOCK THE ONE BELOW'), 'synergy': ('시너지', 'SYNERGY'), 'slots': ('%s/%s', '%s/%s')})
P = {'optic': (('조준기', 'Optic'), {'holo': (('홀로', '기본 홀로 조준기입니다.'), ('Holo', 'The standard holo sight.')), 'reflex': (('리플렉스', '화면의 적을 한꺼번에 락온하고 약점 판정이 12% 넓어집니다.'), ('Reflex', 'Locks everything on screen at once and weak points are 12% wider.')), 'prism': (('프리즘', '락온 거리 8블록, 유도탄 약점 피해 8% 증가. 대신 열이 8% 더 쌓입니다.'), ('Prism', '+8 blocks lock range and +8% homing weak-point damage, but 8% more heat.'))}),
     'cooler': (('냉각기', 'Cooler'), {'fin': (('방열핀', '기본 방열핀입니다.'), ('Fins', 'Standard heat fins.')), 'cryo': (('크라이오', '렌즈가 40% 빨리 식습니다.'), ('Cryo', 'The lens cools 40% faster.')), 'turbine': (('터빈', '열이 8% 덜 쌓이고, 쏘기를 멈추면 바로 식기 시작합니다.'), ('Turbine', '8% less heat, and cooling starts almost at once.'))}),
     'guide': (('유도 장치', 'Guidance'), {'single': (('싱글', '기본 유도 장치입니다.'), ('Single', 'Standard guidance.')), 'quad': (('쿼드', '스마트 탄이 20%, 일제 사격이 12% 빨라집니다.'), ('Quad', 'Smart rounds fly 20% faster, salvos 12%.')), 'array': (('어레이', '락온이 60% 오래 유지되고, 대상을 잃은 탄이 더 멀리서 새 적을 찾습니다.'), ('Array', 'Locks hold 60% longer and stray rounds look further for a new target.'))}),
     'stabilizer': (('안정기', 'Stabilizer'), {'bare': (('순정', '기본 총구입니다.'), ('Bare', 'The plain muzzle.')), 'compensator': (('보정기', '단발 피해 10% 증가, 반동이 절반으로 줄어듭니다.'), ('Compensator', '+10% hip-fire damage and about half the recoil.')), 'gyro': (('자이로', '연사와 일제 사격의 간격이 한 틱씩 짧아집니다.'), ('Gyro', 'One tick less between shots, both hip and salvo.'))})}
for s, (names, options) in P.items():
    t(f'{M}part.{s}', *names)
    for o, (ko, en) in options.items(): t(f'{M}part.{s}.{o}', ko[0], en[0]); t(f'{M}part.{s}.{o}.text', ko[1], en[1])
group(M + 'part.', {'core': ('실린더 코어', 'Cylinder Core'), 'fit': ('끼우기', 'FIT'), 'fitted': ('장착됨', 'FITTED'), 'need_gun': ('리볼버를 손에 들면 코어를 바꿀 수 있습니다', 'Hold the revolver to swap cores')})
group(M + 'preset.', {'load': ('불러오기', 'LOAD'), 'save': ('저장', 'SAVE'), 'core_any': ('코어 그대로', 'Keep core'), 'note': ('저장하면 지금의 프로토콜 · 특전 · 부품 · 코어가 덮어쓰입니다. 아직 열지 않은 것은 건너뜁니다.', 'Saving overwrites with your current protocol, perks, parts and core. Locked ones are skipped on load.')})
group(M + 'record.', {'kills': ('처치', 'Kills'), 'crits': ('약점 명중', 'Weak-point hits'), 'accuracy': ('약점 명중률', 'Weak-point rate'), 'sync': ('싱크 리로드', 'Sync reloads'), 'intercepts': ('요격', 'Intercepts'), 'earned': ('모은 TP', 'TP earned'), 'by_protocol': ('프로토콜별 처치', 'KILLS BY PROTOCOL'), 'by_core': ('코어별 발사 수', 'SHOTS BY CORE')})
group(M + 'setting.', {'opacity': ('화면 표시 투명도', 'HUD opacity'), 'scale': ('화면 표시 크기', 'HUD size'), 'shake': ('화면 흔들림', 'Screen shake'), 'effects': ('효과의 양', 'Effect amount'), 'boot': ('부팅 연출', 'Boot intro'), 'auto_reload': ('자동 장전', 'Auto reload'), 'hold_fire': ('누르고 있으면 연사', 'Hold to keep firing'), 'toggle_lock': ('락온을 눌러서 켜고 끄기', 'Toggle lock-on'),
    'edge': ('화면 밖 적 눈금', 'Off-screen ticks'), 'threat': ('위협 등급 표시', 'Threat grades'), 'path': ('탄도 미리보기', 'Path preview'), 'hints': ('키 안내', 'Key hints'), 'keys': ('조작', 'CONTROLS')})
SUBS = {'lens_link_boot': ('렌즈가 연결됨', 'Lens links up'), 'lens_mode_switch': ('렌즈가 바뀜', 'Lens switches mode'), 'lens_overheat_shut': ('렌즈가 과열됨', 'Lens overheats'), 'revolver_lock_beep': ('락온 신호음', 'Lock-on beep'), 'revolver_fire': ('스마트 리볼버 발사', 'Smart revolver fires'), 'revolver_crit_ping': ('약점 명중', 'Weak point hit'),
    'revolver_cylinder_open': ('실린더가 열림', 'Cylinder opens'), 'revolver_cylinder_snap': ('실린더가 닫힘', 'Cylinder snaps shut'), 'beacon_deploy': ('비콘이 펼쳐짐', 'Beacon deploys'), 'flare_pulse': ('플레어가 맥동함', 'Flare pulses'), 'revolver_launch': ('유도탄 발사', 'Homing round launches'), 'bullet_impact': ('탄이 박힘', 'Bullet impacts'), 'revolver_load': ('탄이 들어감', 'Rounds slide in'),
    'revolver_dry': ('빈 총', 'Revolver clicks'), 'bullet_ricochet': ('탄이 튕김', 'Bullet ricochets'), 'shock_arc': ('전류가 튐', 'Electricity arcs'), 'lock_pin': ('대상 고정', 'Target pinned'), 'scan_ping': ('스캔 핑', 'Scan ping'), 'target_down': ('대상 처리', 'Target down'), 'core_swap': ('코어 교체', 'Core swapped'), 'full_sync': ('풀 싱크', 'Full sync'), 'gun_spin': ('총이 돌아감', 'Revolver spins'), 'sync_ready': ('싱크 준비됨', 'Sync ready'),
    'protocol_shift': ('프로토콜 전환', 'Protocol shifts'), 'perk_unlock': ('특전 해금', 'Perk unlocked')}
group('subtitles.smart_arsenal.', SUBS)
A_ = 'advancements.smart_arsenal.'
group(A_, {'root.title': ('링크 시작', 'Link Start'), 'root.text': ('스마트 리볼버를 손에 넣으세요', 'Get a smart revolver'), 'lens.title': ('눈에 넣은 AI', 'AI in Your Eye'), 'lens.text': ('AI 콘택트렌즈를 만드세요', 'Craft the AI contact lens'), 'core.title': ('여섯 발의 성격', 'Six Tempers'), 'core.text': ('실린더 코어를 하나 만드세요', 'Craft any cylinder core')})
put(A / 'lang/ko_kr.json', {k: v[0] for k, v in T.items()}); put(A / 'lang/en_us.json', {k: v[1] for k, v in T.items()})

# ---- 모델: 모두 코드로 그린다. 놓이는 자세도 렌더러가 정한다
for i in ITEMS: put(A / f'models/item/{i}.json', {'parent': 'minecraft:builtin/entity', 'gui_light': 'front'})

# ---- 소리 목록: 파일이 여럿이면 번갈아 난다
sounds = {}
for name, _ in SUBS.items():
    files = sorted((A / 'sounds').glob(name + '*.ogg')); files = [f for f in files if f.stem == name or f.stem[len(name):].lstrip('_').isdigit()]
    sounds[name] = {'subtitle': 'subtitles.smart_arsenal.' + name, 'sounds': ['smart_arsenal:' + f.stem for f in files]}
put(A / 'sounds.json', sounds)

# ---- 데이터
put(D / 'damage_type/smart_bullet.json', {'message_id': 'smart_arsenal.smart_bullet', 'exhaustion': 0.0, 'scaling': 'when_caused_by_living_non_player'})
# 투사체 피해 태그는 달지 않는다. 달면 엔더맨과 위더가 스마트 탄을 무시한다
put(D / 'tags/entity_types/metallic.json', {'values': ['minecraft:iron_golem', 'minecraft:vex', 'minecraft:vindicator', 'minecraft:piglin_brute']})
put(D / 'tags/entity_types/flare_immune.json', {'values': ['minecraft:ender_dragon', 'minecraft:wither', 'minecraft:warden', 'minecraft:elder_guardian']})
put(R / 'data/trinkets/tags/items/head/face.json', {'values': ['smart_arsenal:ai_lens']})
put(R / 'data/accessories/tags/item/face.json', {'values': ['smart_arsenal:ai_lens']}); put(R / 'data/accessories/tags/items/face.json', {'values': ['smart_arsenal:ai_lens']})
put(R / 'data/trinkets/entities/smart_arsenal.json', {'entities': ['player'], 'slots': ['head/face']})
def shaped(name, rows, key): put(D / f'recipes/{name}.json', {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'pattern': rows, 'key': {k: {'item': 'minecraft:' + v} for k, v in key.items()}, 'result': {'item': 'smart_arsenal:' + name}})
shaped('smart_revolver', ['III', 'ARC', ' BL'], dict(I='iron_ingot', A='amethyst_shard', R='redstone_block', C='comparator', B='iron_block', L='leather'))
shaped('ai_lens', [' G ', 'AEA', ' R '], dict(G='glass_pane', A='amethyst_shard', E='ender_eye', R='redstone'))
for c, m in dict(shock='lightning_rod', pierce='flint', ricochet='slime_ball', magnet='lodestone', echo='echo_shard').items(): shaped('smart_cylinder_core_' + c, ['ICI', 'CXC', 'ICI'], dict(I='iron_ingot', C='copper_ingot', X=m))
shaped('link_relay_beacon', [' L ', 'IEI', 'IRI'], dict(L='lightning_rod', I='iron_ingot', E='ender_pearl', R='redstone'))
shaped('pulse_decoy_flare', [' R ', 'GFG', ' I '], dict(R='redstone', G='glowstone_dust', F='fire_charge', I='iron_ingot'))
for i in ITEMS: put(D / f'advancements/recipes/{i}.json', {'parent': 'minecraft:recipes/root', 'criteria': {'has': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': ['minecraft:redstone']}]}}, 'known': {'trigger': 'minecraft:recipe_unlocked', 'conditions': {'recipe': 'smart_arsenal:' + i}}}, 'requirements': [['has', 'known']], 'rewards': {'recipes': ['smart_arsenal:' + i]}})
def adv(name, icon, items, parent=None):
    d = {'display': {'icon': {'item': 'smart_arsenal:' + icon}, 'title': {'translate': A_ + name + '.title'}, 'description': {'translate': A_ + name + '.text'}}, 'criteria': {'get': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': ['smart_arsenal:' + i for i in items]}]}}}}
    if parent: d = {'parent': 'smart_arsenal:' + parent, **d}
    else: d['display']['background'] = 'minecraft:textures/block/polished_blackstone.png'
    put(D / f'advancements/{name}.json', d)
adv('root', 'smart_revolver', ['smart_revolver']); adv('lens', 'ai_lens', ['ai_lens'], 'root'); adv('core', 'smart_cylinder_core_shock', ['smart_cylinder_core_' + c for c in CORES], 'root')
print(len(T), 'strings')
