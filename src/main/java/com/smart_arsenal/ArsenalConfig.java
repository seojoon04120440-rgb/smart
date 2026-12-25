package com.smart_arsenal;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * 수치는 전부 여기 있다. 시간은 틱(20 = 1초), 거리는 블록이다.
 * 서버를 켤 때 config/smart_arsenal.json 의 값이 덮어쓴다. 파일이 없으면 기본값으로 만들어진다.
 */
public final class ArsenalConfig {
	private ArsenalConfig() {
	}

	// ---- 리볼버 ----------------------------------------------------------------
	public static final int CHAMBERS = 6;
	/** 단발 간격과 사거리. */
	public static int FIRE_INTERVAL = 5;
	public static double HIP_RANGE = 72;
	public static float HIP_DAMAGE = 8f, HOMING_DAMAGE = 5f, CRIT_MULTIPLIER = 1.75f;
	/** 렌즈 없이 쏜 단발, 다른 플레이어를 맞혔을 때의 배율. */
	public static float SOLO_DAMAGE = 0.85f, PLAYER_DAMAGE = 0.5f;
	/** 약점(머리)으로 쳐 주는 반지름. 렌즈가 있으면 조금 너그럽다. */
	public static double WEAK_RADIUS = 0.30, WEAK_RADIUS_LINKED = 0.42;
	/** 장전: 보통과 싱크. LOAD_AT 은 새 탄이 들어가는 진행도. */
	public static int RELOAD_TICKS = 34, SYNC_RELOAD_TICKS = 19;
	public static float LOAD_AT = 0.62f;
	/** 피격 뒤 이만큼, 또는 비콘에서 이 거리 안이면 싱크 리로드. */
	public static int SYNC_HIT_WINDOW = 40;
	public static double SYNC_BEACON_RANGE = 6;

	// ---- 락온 -------------------------------------------------------------------
	public static double LINK_RANGE = 64, SOLO_RANGE = 28, PING_RANGE = 40;
	/** 렌즈가 없을 때의 원뿔 (중심에서 잰 각도). */
	public static double SOLO_CONE = 24;
	/** 슬롯 하나를 확정하는 데 걸리는 틱: 렌즈, 렌즈 없음, 오버클럭, 풀 싱크. 약점 모드는 PRECISE 를 더한다. */
	public static int LOCK_LINKED = 3, LOCK_SOLO = 7, LOCK_OVERCLOCK = 2, LOCK_FULL_SYNC = 1, LOCK_PRECISE = 1;
	/** 가려지거나 화면 밖으로 나간 대상을 놓치기까지: 보통, 핀, 감전 배율. */
	public static int LOCK_GRACE = 10, PIN_GRACE = 46;
	public static float SHOCK_GRACE = 2.2f;
	/** 이 각도 안을 이만큼 바라보면 핀으로 고정된다. */
	public static double PIN_ANGLE = 3.2;
	public static int PIN_TICKS = 12;
	/**
	 * 렌즈를 끼면 락온은 저절로 된다: 이 간격마다 화면 전체를 훑어, 한 번에 이만큼씩, 최대 이만큼까지 잡는다.
	 */
	public static int AUTO_LOCK_SCAN = 2, AUTO_LOCK_BATCH = 4, AUTO_LOCK_MAX = 32;
	/** 우클릭을 이만큼 누르고 있으면 집중 사격. 조준점에서 이 각도 안의 가장 가까운 대상 하나를 고른다. */
	public static int FOCUS_TICKS = 7;
	public static double FOCUS_ANGLE = 30;
	/** 스마트 탄은 조준점에서 이 각도 안의 적에게만 휜다. 약점은 그 근처를 겨눠야 맞는다 (블록, 약점 모드의 덤). */
	public static double CURVE_ANGLE = 11, WEAK_AIM = 0.25, WEAK_AIM_PRECISE = 0.30;
	/** 표식: 단발을 맞히면 쌓이고 우클릭으로 터진다. 최대 수, 몸통·약점·DEADEYE 약점이 쌓는 수, 사라지기까지의 틱. */
	public static int MARK_MAX = 12, MARK_BODY = 1, MARK_CRIT = 2, MARK_DEADEYE = 3, MARK_TICKS = 200;
	/** 표식 하나의 유도탄 피해, 가득 쌓았을 때의 배율, 표식 없이 쏜 일제 사격의 피해. */
	public static float MARK_DAMAGE = 3f, MARK_FULL = 1.5f, WEAK_SALVO = 4f;
	/** 완벽한 장전: 이 구간에 R 을 한 번 더. 성공하면 바로 끝나고 다음 여섯 발이 세진다. */
	public static float PERFECT_FROM = 0.40f, PERFECT_TO = 0.58f, PERFECT_DAMAGE = 1.25f;
	/** 풀 싱크 중의 일제 사격: 한 번의 탄 수와 간격. */
	public static int FULL_BARRAGE = 12, FULL_BARRAGE_GAP = 26;
	/** 적이 아닌 상대(가축, 중립 몹)는 조준점 바로 곁에 있을 때만 단발이 휘어 간다. */
	public static double ASSIST_ANGLE = 5;
	/** 일제 사격: 탄약 한 발이 갈라지는 수 (광역 / 그 밖의 모드), 한 번에 날릴 수 있는 탄. */
	public static int SPLIT_WIDE = 3, SPLIT = 2, BARRAGE_MAX = 36;
	/** 약점 모드의 피해, DEADEYE 의 약점 피해, 광역 모드 단발에 딸려 나가는 작은 탄의 피해. */
	public static float PRECISE_DAMAGE = 1.15f, DEADEYE_DAMAGE = 1.25f, WIDE_SIDE_DAMAGE = 0.5f;
	/** 일제 사격에서 탄과 탄 사이. */
	public static int SALVO_GAP = 2;

	// ---- 유도탄 -----------------------------------------------------------------
	public static int FLIGHT_MIN = 5, FLIGHT_MAX = 17;
	public static double FLIGHT_BASE = 3.5, FLIGHT_PER_BLOCK = 0.34;
	/** 좌클릭 스마트 탄이 닿기까지 걸리는 틱. */
	public static int SMART_FLIGHT_MIN = 2, SMART_FLIGHT_MAX = 10;
	public static double SMART_BASE = 1.4, SMART_PER_BLOCK = 0.15;
	public static float STEER = 0.92f;
	/** 벽 관통 모드의 기본 관통 수, PIERCE 코어가 더하는 수, 한 번 뚫을 때마다 남는 조향. */
	public static int WALL_PIERCES = 1, CORE_PIERCES = 3;
	public static float PIERCE_STEER = 0.72f, PIERCE_DAMAGE = 0.88f;
	public static int RICOCHETS = 2;
	public static double RETARGET_RANGE = 18, RELAY_RANGE = 24;

	// ---- 렌즈 열 -----------------------------------------------------------------
	public static float HEAT_HIP = 0.018f, HEAT_BULLET = 0.045f;
	public static float HEAT_CRIT = 1.20f, HEAT_WALL = 1.30f, HEAT_OVERCLOCK = 1.75f;
	/** 마지막으로 달아오른 뒤 이만큼 지나면 식기 시작한다. */
	public static int COOL_DELAY = 16;
	public static float COOL_RATE = 0.0125f;
	public static float RELOAD_COOL = 0.10f, SYNC_RELOAD_COOL = 0.30f, INTERCEPT_COOL = 0.06f, FLARE_COOL = 0.35f;
	/** 과열 셔터 1.5초, 열린 뒤 남는 열. */
	public static int SHUTTER_TICKS = 30;
	public static float HEAT_AFTER_SHUTTER = 0.30f;
	public static float OVERCLOCK_DAMAGE = 1.25f;

	// ---- 코어 -------------------------------------------------------------------
	public static int SHOCK_TICKS = 50, SHOCK_STUN = 9;
	public static double SHOCK_CHAIN = 7;
	public static int SHOCK_CHAIN_COUNT = 3;
	public static float SHOCK_ARC_DAMAGE = 2.5f;
	public static float MAGNET_DAMAGE = 1.25f;
	public static double MAGNET_PULL = 6;
	public static int ECHO_DELAY = 7;
	public static float ECHO_DAMAGE = 0.55f;

	// ---- 싱크 게이지 (추가 기능) ----------------------------------------------------
	/** 두 장비를 함께 써서 맞힐 때마다 오른다. 100% 면 X 로 풀 싱크. */
	public static float SYNC_HIT = 0.022f, SYNC_CRIT = 0.038f, SYNC_KILL = 0.055f, SYNC_INTERCEPT = 0.05f;
	public static int FULL_SYNC_TICKS = 130;
	/** 풀 싱크 동안 한 번에 쏠 수 있는 탄. */
	public static int FULL_SYNC_SLOTS = 12;

	// ---- 보조 기어 ----------------------------------------------------------------
	public static int BEACON_LIFE = 120, BEACON_COOLDOWN = 24, BEACON_MAX = 3;
	public static double BEACON_LINK = 26, BEACON_LANE = 1.8;
	public static int FLARE_LIFE = 100, FLARE_COOLDOWN = 200;
	public static double FLARE_RANGE = 16;
	/** 접근 투사체를 단발로 격추할 때의 너그러움. */
	public static double INTERCEPT_LINKED = 0.95, INTERCEPT_SOLO = 0.45, INTERCEPT_RANGE = 34;
	/** 렌즈가 있으면 단발마다 다가오는 투사체 하나를 덤으로 격추한다. 그 간격. */
	public static int AUTO_INTERCEPT = 10;

	// ---- 프로토콜 ------------------------------------------------------------------
	/** DEADEYE: 한 번에 잡는 서로 다른 대상 수, 락온 간격 배율, 약점 처치 때 돌아오는 탄. */
	public static int DEADEYE_TARGETS = 2, DEADEYE_REFUND = 1;
	public static float DEADEYE_LOCK = 0.5f;
	/** 벽 핑 재사용 대기: 보통, NETRUNNER. */
	public static int PING_COOLDOWN = 90, NETRUNNER_PING_COOLDOWN = 36;
	public static int NETRUNNER_SLOW = 40, NETRUNNER_MARKS = 2;
	public static double NETRUNNER_MARK_RANGE = 5;
	/** GUNSLINGER: 연사 간격, 단발 열, 장전 시간, 싱크 장전 시간 배율, 단발 도탄. */
	public static int GUNSLINGER_FIRE_INTERVAL = 3;
	public static float GUNSLINGER_HEAT = 0.70f, GUNSLINGER_RELOAD = 0.82f, GUNSLINGER_SYNC_RELOAD = 0.72f, GUNSLINGER_BOUNCE_DAMAGE = 0.60f;
	public static double GUNSLINGER_BOUNCE_RANGE = 12;

	// ---- 특전 --------------------------------------------------------------------
	public static int REFLEX_WINDOW = 40, QUICKDRAW_WINDOW = 40, MEMORY_WINDOW = 100, MEMORY_WINDOW_GUNSLINGER = 140, MEMORY_STACKS = 5;
	public static float VENT_COOL = 0.12f, ARC_DAMAGE = 2.0f, QUICKDRAW_DAMAGE = 1.20f, THREAT_DAMAGE = 1.08f, COOLANT_HEAT = 0.82f, MEMORY_DAMAGE = 0.03f, MATH_BOUNCE = 0.85f, RESONANCE_DAMAGE = 1.25f, INTERCEPT_WIDER = 1.35f;
	public static double ARC_RANGE = 5, MAG_PULL_BONUS = 3, RESONANCE_RANGE = 3;
	public static int ARC_COOLDOWN = 10, VENT_COOLDOWN = 10, INTERCEPT_COOLDOWN = 20, RESONANCE_LIFE = 60, PHANTOM_EVERY = 3;
	/** 겹쳐도 이 배율을 넘지 않는다: 피해(약점 배율 제외), 가장 적게 오르는 열, 잔상탄, 도탄 횟수. */
	public static float DAMAGE_CAP = 1.8f, HEAT_FLOOR = 0.55f;
	public static int ECHO_CAP = 3, RICOCHET_CAP = 4;

	// ---- 전술 포인트 -----------------------------------------------------------------
	/** 점수 이만큼이 TP 1. 처치 점수는 위협도(초록~빨강)마다 다르다. */
	public static int TP_POINTS = 12;
	public static int POINTS_GREEN = 2, POINTS_YELLOW = 4, POINTS_ORANGE = 8, POINTS_RED = 40, POINTS_CRIT = 1, POINTS_SYNC = 2;
	/** 반복 파밍 방지: 같은 종류를 이만큼 잡으면 점수가 없어진다. 1분에 이만큼씩 회복된다. */
	public static int FARM_LIMIT = 24, FARM_RECOVER = 4;
	/** 싱크 리로드 점수의 간격. */
	public static int SYNC_POINT_COOLDOWN = 600;

	private static final int FILE_VERSION = 3;

	/** 설정 파일을 읽는다. 모르는 이름은 건너뛰고, 빠진 이름은 기본값으로 채워 다시 적는다. */
	public static void load() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("smart_arsenal.json");
		JsonObject values = new JsonObject();
		try {
			if (Files.exists(file)) {
				JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
				if (!root.has("version") || root.get("version").getAsInt() < FILE_VERSION) {
					// 전투 방식이 바뀌면 옛 수치는 맞지 않는다. 따로 남겨 두고 새 기본값으로 시작한다
					Files.copy(file, file.resolveSibling("smart_arsenal.old.json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				} else if (root.has("values")) {
					values = root.getAsJsonObject("values");
				}
			}
		} catch (IOException | RuntimeException e) {
			SmartArsenal.LOGGER.warn("smart_arsenal.json could not be read, using defaults", e);
			return;
		}
		JsonObject out = new JsonObject();
		for (Field f : ArsenalConfig.class.getFields()) {
			if (Modifier.isFinal(f.getModifiers())) {
				continue;
			}
			try {
				if (values.has(f.getName())) {
					double v = values.get(f.getName()).getAsDouble();
					if (Double.isFinite(v)) {
						if (f.getType() == int.class) {
							f.setInt(null, (int) Math.round(v));
						} else if (f.getType() == float.class) {
							f.setFloat(null, (float) v);
						} else {
							f.setDouble(null, v);
						}
					}
				}
				out.addProperty(f.getName(), f.getType() == int.class ? (Number) f.getInt(null) : f.getType() == float.class ? (Number) Double.valueOf(Float.toString(f.getFloat(null))) : (Number) f.getDouble(null));
			} catch (IllegalAccessException | RuntimeException e) {
				SmartArsenal.LOGGER.warn("bad value for {}", f.getName(), e);
			}
		}
		JsonObject root = new JsonObject();
		root.addProperty("version", FILE_VERSION);
		root.add("values", out);
		try {
			Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root));
		} catch (IOException e) {
			SmartArsenal.LOGGER.warn("smart_arsenal.json could not be written", e);
		}
	}
}
