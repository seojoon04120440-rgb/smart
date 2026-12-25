package com.smart_arsenal.client.anim;

import static com.smart_arsenal.client.anim.GunPose.*;

/** 리볼버의 동작표. 발사 반동은 여기 없고, 연사해도 겹치도록 ClientGun 의 용수철이 맡는다. */
public final class GunMotions {
	/** 장전 안의 일들 (진행도). 서버의 LOAD_AT 과 맞춰져 있다. */
	public static final float OPENED = 0.10f, EJECTED = 0.30f, INSERTED = 0.62f, SNAPPED = 0.83f;

	private GunMotions() {
	}

	/** 꺼내기 (9틱): 아래에서 한 바퀴 돌리며 손에 감긴다. */
	public static final GunMotion DRAW = new GunMotion(10)
			.from(p -> p.gun(0.46f, -0.78f, -0.42f, -60, 26, 24).set(TWIRL, -360).set(RELAX, 1), p -> p.gun(6.2f, -11.5f, -1.5f, -80, 6, 0).set(TWIRL, -360))
			.hand(0.45f, p -> p.gun(0.36f, -0.34f, -0.56f, 26, 12, 8).set(TWIRL, -60)).hand(0.66f, p -> p.gun(0.33f, -0.300f, -0.61f, 10, 7, 0).set(TWIRL, 0).set(RELAX, 0))
			.body(0.45f, p -> p.gun(5.2f, -6.8f, -7.6f, 14, 12, 0).set(TWIRL, -60)).body(0.66f, p -> p.set(TWIRL, 0)).done();

	/** 장전: 실린더를 열고 → 총구를 들어 탄피를 털고 → 내려 스피드로더를 꽂고 → 손목으로 채 닫는다. */
	public static final GunMotion RELOAD = new GunMotion(34)
			.hand(0.05f, p -> p.gun(0.27f, -0.30f, -0.60f, 14, 12, 22).left(-0.10f, -0.42f, -0.62f, 40, -34, 40).on(-1.30f, -0.70f, -0.85f, 6, -64, 60).set(LEFT_OUT, 0.35f).set(ATTACH, 0.7f).set(OPEN, 1))
			.hand(OPENED, p -> p.gun(0.215f, -0.265f, -0.60f, 24, 16, 34).set(LEFT_OUT, 0).set(ATTACH, 1).on(-0.98f, -0.62f, -0.62f, 4, -58, 58).set(CRANE, 1))
			.hand(0.20f, p -> p.gun(0.200f, -0.300f, -0.62f, 64, 18, 20).on(-0.95f, -0.62f, -1.85f, 62, -30, 8).set(OPEN, 1))
			.hand(0.26f, p -> p.gun(0.195f, -0.280f, -0.62f, 72, 18, 18).on(-0.95f, -0.50f, -2.25f, 66, -26, 6))
			.hand(EJECTED, p -> p.gun(0.195f, -0.315f, -0.62f, 70, 18, 18).on(-0.85f, -0.62f, -1.60f, 62, -26, 6).set(EJECT, 1))
			.hand(0.35f, p -> p.gun(0.200f, -0.300f, -0.63f, 58, 18, 20).left(-0.34f, -0.34f, -0.50f, 50, -30, 10).set(ATTACH, 0.3f).set(EJECT, 0.6f))
			.hand(0.42f, p -> p.gun(0.215f, -0.250f, -0.66f, -10, 20, 26).left(-0.38f, -0.62f, -0.46f, 34, -26, 10).set(ATTACH, 0).set(EJECT, 0).set(OPEN, 0).set(PINCH, 1).set(HOLD, 1))
			.hand(0.52f, p -> p.gun(0.225f, -0.225f, -0.68f, -34, 20, 24).set(ATTACH, 1).on(-2.40f, -2.40f, 2.05f, 44, -84, -90))
			.hand(0.575f, p -> p.gun(0.225f, -0.225f, -0.68f, -38, 20, 24).on(-2.19f, -2.16f, 1.45f, 50, -90, -90))
			.hand(INSERTED, p -> p.gun(0.225f, -0.250f, -0.69f, -42, 20, 24).on(-2.19f, -2.16f, 0.65f, 50, -90, -90))
			.hand(0.67f, p -> p.gun(0.225f, -0.240f, -0.69f, -38, 20, 24).on(-2.19f, -2.16f, 0.68f, 50, -90, -90))
			.hand(0.73f, p -> p.gun(0.230f, -0.245f, -0.66f, -16, 18, 34).on(-2.6f, -2.7f, 1.6f, 50, -80, -90).set(ATTACH, 0.4f).left(-0.46f, -0.50f, -0.44f, 30, 0, 0))
			.hand(0.785f, p -> p.gun(0.250f, -0.265f, -0.62f, 4, 18, 46).set(ATTACH, 0).set(LEFT_OUT, 1).left(-0.60f, -0.70f, -0.30f, 30, 0, 0))
			.hand(SNAPPED, p -> p.gun(0.325f, -0.260f, -0.60f, 12, 0, -24).set(CRANE, 0).set(HOLD, 0).set(PINCH, 0).set(GLOW, 1))
			.hand(0.89f, p -> p.gun(0.350f, -0.300f, -0.59f, 9, 4, -12).set(GLOW, 0.5f))
			// 3인칭: 총을 가슴 앞으로 당겨 왼손으로 다룬다
			.body(0.08f, p -> p.gun(2.2f, -5.4f, -8.6f, 20, 24, 26).set(LEFT_OUT, 0).left(-0.5f, -6.4f, -9.6f, 0, 0, 0).torso(-0.18f, 0.06f, 0).set(HEAD_PITCH, 0.16f).set(FOLLOW, 0.1f))
			.body(0.22f, p -> p.gun(1.8f, -4.2f, -8.4f, 62, 24, 16).left(0.0f, 0.2f, -9.8f, 0, 0, 0)).body(EJECTED, p -> p.gun(1.8f, -4.8f, -8.4f, 64, 24, 16).left(0.2f, -1.8f, -9.6f, 0, 0, 0))
			.body(0.42f, p -> p.gun(2.2f, -5.0f, -9.2f, 0, 26, 24).left(-5.2f, -9.6f, -2.2f, 0, 0, 0).torso(-0.10f, 0.08f, 0))
			.body(0.53f, p -> p.gun(2.2f, -4.8f, -9.6f, -30, 28, 28).left(-1.4f, -4.4f, -5.6f, 0, 0, 0).torso(-0.22f, 0.10f, 0))
			.body(INSERTED, p -> p.left(-0.6f, -4.9f, -7.4f, 0, 0, 0)).body(0.72f, p -> p.gun(2.6f, -5.0f, -9.0f, -12, 24, 34).left(-3.6f, -6.6f, -5.6f, 0, 0, 0))
			.body(0.79f, p -> p.gun(3.0f, -4.6f, -8.6f, 4, 22, 40).left(-5.6f, -8.6f, -2.0f, 0, 0, 0).set(LEFT_OUT, 0.5f))
			.body(SNAPPED, p -> p.gun(5.2f, -4.4f, -9.4f, 14, -4, -30).torso(0.10f, 0.02f, 0).set(LEFT_OUT, 1).set(HEAD_PITCH, 0)).done();

	/** 렌즈 링크 (15틱): 검지 끝에 올린 콘택트렌즈를 눈에 붙인다. LENS_ON 순간 화면이 깜빡이고, 총이 응답하듯 들린다. */
	public static final float LENS_ON = 0.40f;
	public static final GunMotion LINK = new GunMotion(17)
			.from(p -> p.left(-0.34f, -0.52f, -0.50f, 56, -34, 6).set(LEFT_OUT, 0.4f).set(POINT, 1).set(LENS, 1), p -> p.set(LEFT_OUT, 0).left(-4.5f, -7f, -6f, 0, 0, 0).set(LENS, 1))
			.hand(0.16f, p -> p.set(LEFT_OUT, 0).left(-0.215f, -0.285f, -0.52f, 66, -30, 2)).hand(0.28f, p -> p.left(-0.165f, -0.235f, -0.44f, 72, -26, 0)).hand(LENS_ON, p -> p.left(-0.105f, -0.170f, -0.20f, 86, -20, 0))
			.hand(0.42f, p -> p.set(LENS, 0)).hand(0.50f, p -> p.left(-0.26f, -0.26f, -0.32f, 70, -26, 8).gun(0.33f, -0.305f, -0.60f, 9, 9, 8).set(GLOW, 1))
			.hand(0.64f, p -> p.left(-0.44f, -0.44f, -0.36f, 56, -26, 12).set(LEFT_OUT, 0.6f).gun(0.32f, -0.290f, -0.60f, 14, 12, 16).set(GLOW, 0.7f)).hand(0.78f, p -> p.set(LEFT_OUT, 1))
			.body(0.18f, p -> p.left(-3.2f, -0.5f, -8.6f, 0, 0, 0)).body(LENS_ON, p -> p.left(-0.6f, 3.4f, -6.6f, 0, 0, 0).set(HEAD_PITCH, 0.08f)).body(0.44f, p -> p.set(LENS, 0)).body(0.52f, p -> p.left(-2.6f, 1.6f, -7.4f, 0, 0, 0))
			.body(0.68f, p -> p.left(-4.8f, -2.4f, -4.6f, 0, 0, 0).gun(4.4f, -6.0f, -9.0f, 8, 12, 14).set(HEAD_PITCH, -0.05f)).body(0.84f, p -> p.left(-5.4f, -7f, -2f, 0, 0, 0).set(LEFT_OUT, 0.8f)).done();

	/** 모드 바꾸기 (9틱): 왼손 두 손가락이 관자놀이를 톡 친다. */
	public static final GunMotion TAP = new GunMotion(9)
			.from(p -> p.left(-0.66f, -0.30f, -0.50f, 70, -18, 14).set(POINT, 1).set(LEFT_OUT, 0.5f), p -> p.set(LEFT_OUT, 0.6f).left(-5.6f, -4f, -4f, 0, 0, 0))
			.hand(0.25f, p -> p.set(LEFT_OUT, 0).left(-0.43f, 0.015f, -0.40f, 78, -12, 6)).hand(0.42f, p -> p.left(-0.585f, -0.06f, -0.48f, 76, -20, 12).set(GLOW, 1).gun(0.335f, -0.318f, -0.60f, 7, 8, 5)).hand(0.60f, p -> p.left(-0.63f, -0.12f, -0.50f, 72, -20, 14).set(GLOW, 0.4f)).hand(0.85f, p -> p.set(LEFT_OUT, 1).left(-0.55f, -0.35f, -0.36f, 60, -14, 10))
			.body(0.25f, p -> p.set(LEFT_OUT, 0).left(-6.0f, 2.8f, -3.6f, 0, 0, 0)).body(0.42f, p -> p.left(-5.2f, 3.6f, -2.8f, 0, 0, 0)).body(0.62f, p -> p.left(-6.0f, 2.6f, -3.8f, 0, 0, 0)).done();

	/** 던지기 (10틱): 왼손으로 비콘이나 플레어를 앞으로 던진다. */
	public static final GunMotion THROW = new GunMotion(10)
			.from(p -> p.left(-0.46f, -0.42f, -0.30f, 60, -10, 30).set(LEFT_OUT, 0.5f).set(PINCH, 1), p -> p.set(LEFT_OUT, 0.4f).left(-7f, -4f, 1f, 0, 0, 0))
			.hand(0.20f, p -> p.set(LEFT_OUT, 0).left(-0.36f, -0.12f, -0.32f, 76, -4, 20)).hand(0.36f, p -> p.left(-0.26f, -0.12f, -0.66f, 26, -12, 6).set(PINCH, 0).set(OPEN, 1).gun(0.35f, -0.345f, -0.58f, 3, 4, 0)).hand(0.55f, p -> p.left(-0.22f, -0.24f, -0.64f, 6, -8, 0)).hand(0.80f, p -> p.set(LEFT_OUT, 1).left(-0.40f, -0.50f, -0.44f, 30, -10, 10))
			.body(0.20f, p -> p.set(LEFT_OUT, 0).left(-6.5f, 3.5f, 1.5f, 0, 0, 0).torso(-0.42f, -0.04f, 0)).body(0.38f, p -> p.left(-3.4f, 0.5f, -11.4f, 0, 0, 0).torso(0.30f, 0.10f, 0).set(STEP, -0.6f)).body(0.58f, p -> p.left(-2.6f, -4.5f, -10f, 0, 0, 0)).done();

	/** 코어 교체 (16틱): 실린더를 반쯤 열어 코어를 밀어 넣고 손목으로 닫는다. */
	public static final GunMotion CORE_SWAP = new GunMotion(17)
			.from(p -> p.set(LEFT_OUT, 0.6f).left(-0.24f, -0.52f, -0.50f, 40, -30, 20).set(PINCH, 1).set(GunPose.CORE, 1), p -> p.set(LEFT_OUT, 0.4f).left(-3f, -8f, -7f, 0, 0, 0))
			.hand(0.18f, p -> p.gun(0.225f, -0.255f, -0.60f, 14, 26, 30).set(CRANE, 0.8f).set(LEFT_OUT, 0).left(-0.21f, -0.34f, -0.56f, 34, -36, 30))
			.hand(0.42f, p -> p.gun(0.215f, -0.250f, -0.60f, 12, 30, 34).set(ATTACH, 1).on(-2.19f, -2.16f, 1.10f, 50, -90, -90).set(CRANE, 1)).hand(0.52f, p -> p.on(-2.19f, -2.16f, 0.42f, 50, -90, -90).set(GLOW, 0.4f))
			.hand(0.58f, p -> p.set(GunPose.CORE, 0).set(GLOW, 1).set(OPEN, 1).set(PINCH, 0)).hand(0.70f, p -> p.set(ATTACH, 0).left(-0.40f, -0.50f, -0.42f, 30, -10, 10).set(LEFT_OUT, 0.8f)).hand(0.80f, p -> p.gun(0.330f, -0.265f, -0.60f, 12, 1, -20).set(CRANE, 0).set(LEFT_OUT, 1).set(GLOW, 0.8f))
			.body(0.2f, p -> p.gun(2.2f, -5.2f, -8.8f, 12, 28, 26).set(LEFT_OUT, 0).left(-2.4f, -5.6f, -7.2f, 0, 0, 0).set(HEAD_PITCH, 0.14f)).body(0.52f, p -> p.left(-0.6f, -5.2f, -7.8f, 0, 0, 0)).body(0.70f, p -> p.left(-4.6f, -7.6f, -4f, 0, 0, 0).set(LEFT_OUT, 0.6f)).body(0.80f, p -> p.gun(5.0f, -4.8f, -9.2f, 12, -2, -26).set(HEAD_PITCH, 0).set(LEFT_OUT, 1)).done();

	/** 건스핀 (24틱): 방아쇠에 건 손가락으로 두 바퀴 반을 돌려 멈추고 총구를 툭 세운다. */
	public static final GunMotion FLOURISH = new GunMotion(26)
			.hand(0.10f, p -> p.gun(0.30f, -0.285f, -0.60f, 16, 10, 6).set(RELAX, 1).set(TWIRL, 20)).hand(0.62f, p -> p.gun(0.285f, -0.245f, -0.62f, 12, 12, 10).set(TWIRL, -720)).hand(0.70f, p -> p.gun(0.29f, -0.270f, -0.60f, 40, 14, 4).set(TWIRL, -720).set(RELAX, 0).set(GLOW, 1)).hand(0.84f, p -> p.gun(0.30f, -0.255f, -0.60f, 46, 14, 2).set(GLOW, 0.4f))
			.body(0.10f, p -> p.gun(4.4f, -5.0f, -9.4f, 10, 10, 0)).body(0.62f, p -> p.set(TWIRL, -720).gun(4.4f, -4.0f, -9.6f, 6, 10, 0)).body(0.70f, p -> p.gun(4.8f, -2.4f, -8.4f, 62, 10, 0)).body(0.84f, p -> p.gun(4.8f, -2.0f, -8.2f, 68, 10, 0)).done();

	/** 풀 싱크 (15틱): 총을 세워 얼굴 앞으로 가져오고, 왼손은 렌즈에 얹는다. */
	public static final GunMotion SURGE = new GunMotion(17)
			.from(p -> p.left(-0.66f, -0.30f, -0.50f, 70, -18, 14).set(POINT, 1).set(LEFT_OUT, 0.5f), p -> p.set(LEFT_OUT, 0.6f).left(-5.6f, -4f, -4f, 0, 0, 0))
			.hand(0.22f, p -> p.gun(0.235f, -0.300f, -0.56f, 68, 14, 4).set(LEFT_OUT, 0).left(-0.585f, -0.06f, -0.48f, 76, -20, 12)).hand(0.34f, p -> p.gun(0.225f, -0.285f, -0.56f, 78, 14, 2).set(GLOW, 1).set(SPIN, 60)).hand(0.62f, p -> p.gun(0.225f, -0.280f, -0.56f, 80, 14, 2).set(SPIN, 720)).hand(0.80f, p -> p.gun(0.32f, -0.315f, -0.64f, -4, 5, 0).set(LEFT_OUT, 1).left(-0.56f, -0.30f, -0.36f, 60, -14, 10))
			.body(0.24f, p -> p.gun(3.0f, -2.6f, -7.0f, 80, 6, 0).set(LEFT_OUT, 0).left(-5.2f, 3.6f, -2.8f, 0, 0, 0).torso(0.10f, -0.06f, 0)).body(0.62f, p -> p.gun(3.0f, -2.2f, -7.0f, 84, 6, 0).set(LIFT, 0.03f)).body(0.80f, p -> p.gun(3.4f, -3.2f, -11.4f, -4, 6, 0).set(LEFT_OUT, 0.8f).torso(0.22f, 0.10f, 0).set(LIFT, 0).set(STEP, 0.6f)).done();
}
