# Smart Arsenal

스마트 리볼버와 AI 콘택트렌즈가 하나로 이어지는 전투 모드. Minecraft 1.20.1 · Fabric · Java 17.

받기: [Releases](https://github.com/seojoon04120440-rgb/smart/releases/latest)

## 조작

| 키 | 하는 일 |
|---|---|
| 좌클릭 | 렌즈가 있으면 조준점 둘레의 적에게 휜다. 맞히면 표식 +1, 약점은 +2 |
| 우클릭 짧게 | 쌓은 표식만큼 유도탄이 나가 터진다. 표식이 없으면 남은 탄을 약하게 나눠 쏜다 |
| 우클릭 길게 | 조준점에 가까운 하나의 표식만 터뜨린다 |
| R | 장전. 맞은 지 2초 안이거나 비콘 곁이면 싱크 리로드, 가득 차 있으면 건스핀 |
| V / 웅크리고 V | 스캔 모드 (광역 · 약점 · 벽 투시) / 오버클럭 |
| C | 코어 휠 (누르고 고른 뒤 떼기) |
| J / 웅크리고 J | 다음 / 이전 프로토콜 |
| N | 전술 메뉴 |
| G, H | 비콘, 플레어 |
| X | 풀 싱크 |

락온은 저절로 된다. 화면에 보이는 64블록 안의 적을 최대 32명까지 잡아 둔다. 렌즈는 우클릭으로 끼지만, 인벤토리에 지니고만 있어도 연결된다.

## 구조

```
src/main/java/com/smart_arsenal
  item/       리볼버, 렌즈, 코어, 보조 기어와 그 NBT
  combat/     Arsenal(열·락온·장전·일제 사격), Targets(편·시야·우선순위), BezierPath, WeakPoint
  entity/     유도탄, 비콘, 플레어
  progress/   Protocol, Perk, PartSlot, Profile(저장·이전), Progress(서버 검사·TP), Threat
  network/    Net: 모든 C2S·S2C 패킷
src/client/java/com/smart_arsenal/client
  render/     코드로 깎은 3D 모델과 손, 1인칭·3인칭
  anim/       동작 곡선, 두 손 자세 계산, playerAnimator 연결
  hud/        AR 화면   fx/  탄 궤적·화염·연기   gui/  전술 메뉴, 코어 휠
src/gametest  서버 자동 시험    src/shots  실제 게임 화면 캡처
tools/        텍스처·아이콘·글꼴·소리·데이터 생성기, 모델 미리보기
```

## 설정 파일

- `config/smart_arsenal.json`: 피해, 열, 락온, 프로토콜, 특전, TP 등 모든 수치 (서버)
- `config/smart_arsenal_client.json`: 화면 표시 (메뉴의 설정 탭에서도 바꾼다)

플레이어의 TP·특전·프리셋·기록은 월드의 `data/smart_arsenal_profiles.dat` 에 저장된다.

## 빌드

`./gradlew build` → `build/libs/smart_arsenal-*.jar`. 소리와 글꼴의 출처는 [SOUNDS.md](SOUNDS.md).
