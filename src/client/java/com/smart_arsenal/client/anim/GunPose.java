package com.smart_arsenal.client.anim;

/**
 * 자세 한 장. 1인칭과 3인칭이 같은 채널을 쓴다.
 * 1인칭은 화면 기준 블록, 3인칭은 목 기준 픽셀이고 둘 다 x 오른쪽, y 위, z- 가 앞이다. 각도는 도, 몸통 각도만 라디안이다.
 * 오른손은 언제나 손잡이를 쥐고 있어서 총의 자리만 정하면 되고, 왼손은 자유로운 자리(L)와 총에 붙은 자리(H)를 ATTACH 로 섞는다.
 */
public final class GunPose {
	public static final int GX = 0, GY = 1, GZ = 2, GPITCH = 3, GYAW = 4, GROLL = 5, LX = 6, LY = 7, LZ = 8, LPITCH = 9, LYAW = 10, LROLL = 11, HX = 12, HY = 13, HZ = 14, HPITCH = 15, HYAW = 16, HROLL = 17,
			LEFT_OUT = 18, ATTACH = 19, PINCH = 20, OPEN = 21, CUP = 22, POINT = 23, CRANE = 24, SPIN = 25, HAMMER = 26, TRIGGER = 27, EJECT = 28, LOADER = 29, HOLD = 30, LENS = 31, TWIRL = 32, RELAX = 33, GLOW = 34,
			TORSO_YAW = 35, TORSO_PITCH = 36, TORSO_ROLL = 37, HEAD_PITCH = 38, LIFT = 39, LEAN = 40, STEP = 41, STANCE = 42, FOLLOW = 43, CORE = 44, COUNT = 45;

	public final float[] v = new float[COUNT];

	/** 1인칭 기본: 오른쪽 아래에 비스듬히. 총구가 화면 중앙 아래를 향하고, 조준점은 가리지 않는다. */
	public static GunPose hands() {
		return new GunPose().gun(0.335f, -0.325f, -0.60f, 5, 7, 2).left(-0.42f, -0.62f, -0.42f, 40, -20, 20).on(-0.62f, -1.55f, -0.30f, 28, -62, 78).set(LEFT_OUT, 1).set(LOADER, -1).set(FOLLOW, 1);
	}

	/** 1인칭 조준: 가운데 아래로 모으고 총을 세운다. */
	public static GunPose aim() {
		return hands().gun(0.205f, -0.290f, -0.56f, 1.5f, 3.4f, -3).set(LEFT_OUT, 0);
	}

	/** 3인칭 기본: 총을 허리 앞에 낮게. 왼팔은 바닐라에 맡긴다. */
	public static GunPose body() {
		return new GunPose().gun(4.6f, -8.2f, -7.4f, -26, 14, 0).left(-5f, -9f, -2f, 0, 0, 0).on(-0.62f, -1.55f, -0.30f, 28, -62, 78).set(LEFT_OUT, 1).set(LOADER, -1).torso(-0.10f, 0.02f, 0).set(FOLLOW, 0.35f);
	}

	/** 3인칭 조준: 옆으로 서서 팔을 곧게 뻗는다. */
	public static GunPose bodyAim() {
		return body().gun(2.6f, -1.6f, -12.2f, 0, 2, 0).torso(0.36f, 0.02f, 0).set(LEFT_OUT, 0).set(FOLLOW, 1).set(STEP, 0.35f);
	}

	public GunPose gun(float x, float y, float z, float pitch, float yaw, float roll) {
		return set(GX, x).set(GY, y).set(GZ, z).set(GPITCH, pitch).set(GYAW, yaw).set(GROLL, roll);
	}

	public GunPose left(float x, float y, float z, float pitch, float yaw, float roll) {
		return set(LX, x).set(LY, y).set(LZ, z).set(LPITCH, pitch).set(LYAW, yaw).set(LROLL, roll);
	}

	/** 총에 붙은 왼손의 자리 (총 단위). */
	public GunPose on(float x, float y, float z, float pitch, float yaw, float roll) {
		return set(HX, x).set(HY, y).set(HZ, z).set(HPITCH, pitch).set(HYAW, yaw).set(HROLL, roll);
	}

	/** 왼손 모양 하나를 고른다. 모두 0 이면 느슨한 주먹이다. */
	public GunPose grip(int style) {
		for (int i = PINCH; i <= POINT; i++) {
			v[i] = i == style ? 1 : 0;
		}
		return this;
	}

	public GunPose torso(float yaw, float pitch, float roll) {
		return set(TORSO_YAW, yaw).set(TORSO_PITCH, pitch).set(TORSO_ROLL, roll);
	}

	public GunPose set(int channel, float value) {
		v[channel] = value;
		return this;
	}

	public GunPose add(int channel, float value) {
		v[channel] += value;
		return this;
	}

	public float get(int channel) {
		return v[channel];
	}

	public GunPose copy() {
		GunPose p = new GunPose();
		System.arraycopy(v, 0, p.v, 0, COUNT);
		return p;
	}

	public GunPose mix(GunPose to, float w) {
		for (int i = 0; i < COUNT; i++) {
			v[i] += (to.v[i] - v[i]) * w;
		}
		return this;
	}
}
