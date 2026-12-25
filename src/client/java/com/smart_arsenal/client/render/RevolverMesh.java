package com.smart_arsenal.client.render;

import static com.smart_arsenal.client.render.Forge.*;

/**
 * 스마트 리볼버 모델. 묵직한 .50 매그넘 뼈대에 렌즈와 연결되는 전자 장비를 얹었다.
 * 단위는 손 단위(손 너비 = 1.6), 총열 중심이 y = 0, 실린더 뒷면이 z = 0, 총구가 z- 이다. 움직이는 부품은 저마다 따로 있다.
 */
public final class RevolverMesh {
	/** 실린더 축의 높이, 약실이 놓인 원, 총구 끝. */
	public static final float AXIS = -0.29f, CIRCLE = 0.29f, MUZZLE = -4.74f;
	/** 실린더가 열리는 축. */
	public static final float CRANE_X = -0.12f, CRANE_Y = -0.86f;
	/** 총열 홀로 표시창, 뒤 화면, 공이치기 축, 방아쇠 축 (y, z). */
	public static final float SIGHT_Y = 0.86f, SIGHT_Z = -0.30f, SCREEN_Y = 0.60f, SCREEN_Z = 0.27f;

	/** 부품 자리마다 세 가지. */
	public final Forge[] optics = new Forge[3], coolers = new Forge[3], guides = new Forge[3], muzzles = new Forge[3];
	public final Forge body, vents, cylinder, led, crane, hammer, trigger, star, round, casing, loader, glass;

	private static RevolverMesh fine, far;

	public static RevolverMesh fine() {
		return fine == null ? fine = new RevolverMesh(1f) : fine;
	}

	public static RevolverMesh far() {
		return far == null ? far = new RevolverMesh(0.5f) : far;
	}

	private RevolverMesh(float detail) {
		body = body(new Forge(detail)).done();
		vents = vents(new Forge(detail)).done();
		for (int i = 0; i < 3; i++) {
			optics[i] = optic(new Forge(detail), i).done();
			coolers[i] = cooler(new Forge(detail), i).done();
			guides[i] = guide(new Forge(detail), i).done();
			muzzles[i] = muzzle(new Forge(detail), i).done();
		}
		cylinder = cylinder(new Forge(detail)).done();
		led = new Forge(detail).move(0, 0.5035f, -0.17f).turn(0, 0, 90).lit(THEME).plate(DARK, 0.002f, 0f, pill(0.052f, 0.040f, 0.022f)).lit(WHITE).move(0.003f, 0, 0).plate(DARK, 0.001f, 0f, pill(0.030f, 0.020f, 0.012f)).done();
		crane = crane(new Forge(detail)).done();
		hammer = hammer(new Forge(detail)).done();
		trigger = new Forge(detail).tube(STEEL, 10, 0.075f, 0.040f, new float[] {0, 0.08f, 0.02f}, new float[] {0, -0.14f, -0.07f}, new float[] {0, -0.30f, -0.05f}, new float[] {0, -0.42f, 0.05f}).done();
		star = star(new Forge(detail)).done();
		round = shell(new Forge(detail), true).done();
		casing = shell(new Forge(detail), false).done();
		loader = loader(new Forge(detail)).done();
		glass = new Forge(detail).lit(THEME).card(GLASS, 0.20f, 0.165f, true).done();
	}

	// ---- 몸통 -------------------------------------------------------------------

	private static Forge body(Forge f) {
		// 뒤 프레임: 실린더를 감싸는 둥근 어깨가 손잡이로 흘러내린다
		f.reset().plate(GUNMETAL, 0.225f, 0.050f, new float[][] {{0.16f, 0.30f}, {0.34f, 0.24f, 0.08f}, {0.58f, 0.04f, 0.16f}, {0.80f, -0.30f, 0.20f}, {1.02f, -0.62f, 0.12f}, {1.16f, -0.74f, 0.05f}, {0.98f, -0.92f}, {0.60f, -1.12f}, {0.16f, -1.16f}, {0.02f, -1.06f}, {0.02f, 0.30f}});
		// 방아쇠 쪽 덧판. 한 겹 솟아 있다
		for (int s = -1; s <= 1; s += 2) {
			f.reset().move(s * 0.222f, 0, 0).plate(GUNMETAL, 0.022f, 0.012f, new float[][] {{0.60f, -0.50f}, {0.74f, -0.56f, 0.05f}, {0.62f, -1.06f}, {-1.02f, -0.98f}, {-1.02f, -0.82f}, {0.16f, -0.82f}, {0.30f, -0.72f, 0.06f}, {0.44f, -0.50f}});
			screw(f, s, 0.244f, -0.72f, 0.52f, 0.062f, 20);
			screw(f, s, 0.244f, -0.88f, 0.18f, 0.034f, 70);
			screw(f, s, 0.244f, -0.92f, 0.04f, 0.034f, -30);
			screw(f, s, 0.244f, -0.80f, 0.08f, 0.030f, 10);
		}
		// 아래 띠와 앞 블록
		f.reset().plate(GUNMETAL, 0.205f, 0.035f, new float[][] {{0.10f, -0.83f}, {-1.20f, -0.83f}, {-1.20f, -1.02f, 0.05f}, {0.10f, -1.10f}});
		// 위 띠: 밝게 닳은 쇠막대
		f.reset().move(0, 0.335f, -0.62f).box(STEEL, 0.135f, 0.080f, 0.62f, 0.025f);
		f.reset().move(0, 0.255f, -0.52f).box(GUNMETAL, 0.170f, 0.022f, 0.60f, 0.008f);
		// 실린더 뒤를 받치는 방패. 오른쪽은 장전구처럼 우묵하게 파였다
		f.reset().move(0, AXIS, 0).lathe(GUNMETAL, 56, new float[] {0.015f, 0.12f}, new float[] {0.015f, 0.475f}, new float[] {0.040f, 0.505f}, new float[] {0.115f, 0.505f}, new float[] {0.150f, 0.480f}, new float[] {0.27f, 0.36f}, new float[] {0.34f, 0.20f}, new float[] {0.34f, 0f});
		for (int s = -1; s <= 1; s += 2) {
			for (int i = 0; i < 4; i++) {
				f.reset().move(0, AXIS, 0.075f).turn(0, 0, s * (62 + i * 19)).move(0, 0.507f, 0).box(DARK, 0.050f, 0.010f, 0.028f, 0.004f);
			}
		}
		barrel(f);
		grip(f);
		// 방아쇠울: 앞이 각지고 두툼하다
		f.reset().tube(GUNMETAL, 14, 0.120f, 0.052f, new float[] {0, -1.02f, -1.10f}, new float[] {0, -1.20f, -1.08f}, new float[] {0, -1.34f, -0.86f}, new float[] {0, -1.62f, -0.76f}, new float[] {0, -1.80f, -0.52f}, new float[] {0, -1.84f, -0.14f}, new float[] {0, -1.72f, 0.18f}, new float[] {0, -1.44f, 0.34f}, new float[] {0, -1.06f, 0.36f});
		f.reset().move(0, -1.09f, -1.02f).box(GUNMETAL, 0.150f, 0.065f, 0.14f, 0.025f);
		for (int i = 0; i < 5; i++) {
			f.reset().move(0, -1.42f - i * 0.055f, -0.855f + i * 0.018f).box(DARK, 0.085f, 0.008f, 0.012f, 0.003f);
		}
		// 실린더 멈치
		f.reset().move(-0.262f, -0.30f, 0.44f).box(STEEL, 0.030f, 0.060f, 0.10f, 0.016f);
		for (int i = -2; i <= 2; i++) {
			f.reset().move(-0.294f, -0.30f, 0.44f + i * 0.034f).box(DARK, 0.004f, 0.046f, 0.007f, 0.002f);
		}
		return f;
	}

	/** 옆면의 일자 나사. */
	private static void screw(Forge f, int s, float x, float y, float z, float r, float turn) {
		f.reset().move(s * x, y, z).turn(0, s * 90, 0).lathe(DARK, 20, new float[] {0.001f, r * 1.22f}, new float[] {0.001f, r}).lathe(STEEL, 20, new float[] {-0.012f, r}, new float[] {0.010f, r}, new float[] {0.018f, r * 0.80f}, new float[] {0.020f, 0f});
		f.reset().move(s * (x + 0.0195f), y, z).turn(turn, 0, 0).box(DARK, 0.002f, r * 0.15f, r * 0.82f, 0.001f);
	}

	private static void barrel(Forge f) {
		// 가운데 띠: 한 단 들어간 밝은 쇠. 여기로 빛줄기가 지나간다
		f.reset().move(0, -0.02f, -2.85f).box(STEEL, 0.215f, 0.30f, 1.77f, 0.02f);
		// 위 장갑: 뒤가 두껍고, 가운데부터 앞까지 윗면이 한 단 파였다
		f.reset().plate(GUNMETAL, 0.285f, 0.050f, new float[][] {{-1.08f, 0.55f, 0.06f}, {-1.08f, 0.24f}, {-1.60f, 0.24f, 0.05f}, {-1.86f, 0.12f, 0.05f}, {-4.16f, 0.12f, 0.05f}, {-4.40f, 0.30f, 0.05f}, {-4.62f, 0.34f}, {-4.62f, 0.50f, 0.05f}, {-4.52f, 0.60f, 0.05f}, {-1.16f, 0.60f, 0.04f}});
		// 아래 장갑: 뒤에서 솟아 방열 홈을 품고, 앞은 창문 자리를 비우며 내려간다. 뒤쪽 배가 불룩하다
		f.reset().plate(GUNMETAL, 0.285f, 0.050f, new float[][] {{-1.08f, -0.40f}, {-1.54f, -0.40f, 0.05f}, {-1.76f, -0.24f, 0.05f}, {-2.70f, -0.24f, 0.05f}, {-2.90f, -0.53f, 0.05f}, {-4.62f, -0.53f}, {-4.62f, -0.84f, 0.05f}, {-4.54f, -0.88f}, {-2.14f, -0.88f}, {-1.98f, -1.04f, 0.05f}, {-1.34f, -1.04f, 0.06f}, {-1.08f, -0.82f}});
		// 창문이 앉은 안쪽 판
		f.reset().move(0, -0.42f, -3.66f).box(PANEL, 0.235f, 0.20f, 0.94f, 0.02f);
		for (int s = -1; s <= 1; s += 2) {
			// 고리와 거기서 총구까지 뻗는 빛줄기
			f.reset().move(s * 0.216f, -0.04f, -1.40f).turn(0, s * 90, 0).lathe(EDGE, 48, new float[] {0f, 0.225f}, new float[] {0.022f, 0.218f}, new float[] {0.022f, 0.200f}, new float[] {0.004f, 0.196f}).lathe(DARK, 48, new float[] {0.003f, 0.198f}, new float[] {0.003f, 0.125f}).lathe(STEEL, 40, new float[] {0f, 0.128f}, new float[] {0.026f, 0.122f}, new float[] {0.030f, 0.108f}, new float[] {0.030f, 0f});
			f.reset().move(s * 0.216f, -0.04f, -1.40f).turn(0, s * 90, 0).lit(THEME).lathe(DARK, 48, new float[] {0.007f, 0.188f}, new float[] {0.007f, 0.138f}).lit(-1);
			f.reset().move(s * 0.216f, -0.04f, -3.12f).box(DARK, 0.004f, 0.040f, 1.50f, 0.001f);
			f.reset().move(s * 0.221f, -0.04f, -3.12f).lit(THEME).box(DARK, 0.003f, 0.017f, 1.505f, 0.001f).lit(-1);
			// 빛나는 창 일곱: 둥근 테 안의 네모
			for (int i = 0; i < 7; i++) {
				float z = -2.99f - i * 0.243f;
				f.reset().move(s * 0.236f, -0.385f, z).plate(EDGE, 0.016f, 0.008f, pill(0.078f, 0.135f, 0.045f)).move(s * 0.0165f, 0, 0).plate(DARK, 0.002f, 0f, pill(0.060f, 0.116f, 0.038f));
				f.reset().move(s * 0.256f, -0.385f, z).lit(THEME).plate(DARK, 0.002f, 0f, pill(0.047f, 0.102f, 0.032f)).lit(WHITE).move(s * 0.003f, 0, 0).plate(DARK, 0.001f, 0f, pill(0.022f, 0.070f, 0.018f)).lit(-1);
			}
			// 위 장갑의 파인 덧판과 길쭉한 등
			f.reset().move(s * 0.286f, 0, 0).plate(PANEL, 0.010f, 0.006f, new float[][] {{-2.74f, 0.585f}, {-2.86f, 0.43f, 0.04f}, {-4.10f, 0.43f, 0.04f}, {-4.34f, 0.585f}});
			f.reset().move(s * 0.294f, 0.475f, -3.52f).plate(EDGE, 0.010f, 0.005f, pill(0.36f, 0.050f, 0.048f)).move(s * 0.0105f, 0, 0).plate(DARK, 0.002f, 0f, pill(0.345f, 0.036f, 0.035f));
			f.reset().move(s * 0.3065f, 0.475f, -3.52f).lit(THEME).plate(DARK, 0.002f, 0f, pill(0.33f, 0.026f, 0.025f)).lit(-1);
			// 방열 홈 아홉
			for (int i = 0; i < 9; i++) {
				f.reset().move(s * 0.286f, -0.315f, -1.84f - i * 0.098f).turn(-24, 0, 0).box(DARK, 0.005f, 0.072f, 0.024f, 0.004f);
			}
			screw(f, s, 0.286f, 0.33f, -1.74f, 0.075f, 40);
			screw(f, s, 0.286f, 0.33f, -3.10f, 0.042f, 10);
			screw(f, s, 0.286f, 0.33f, -3.94f, 0.042f, -50);
			screw(f, s, 0.286f, -0.58f, -1.52f, 0.050f, 20);
			f.reset().move(s * 0.2868f, -0.715f, -2.50f).scale(s, 1, 1).decal(0.33f, 0.056f, 0.02f, 0.02f, 0.98f, 0.16f);
			f.reset().move(s * 0.2868f, -0.715f, -3.30f).scale(s, 1, 1).decal(0.25f, 0.030f, 0.02f, 0.165f, 0.86f, 0.25f);
		}
		// 앞면의 세로 홈과 앞 가늠쇠
		f.reset().move(0, -0.56f, -4.625f).box(DARK, 0.050f, 0.20f, 0.012f, 0.004f);
		f.reset().move(0, 0.46f, -4.625f).box(DARK, 0.050f, 0.07f, 0.012f, 0.004f);
		f.reset().plate(GUNMETAL, 0.070f, 0.022f, new float[][] {{-3.98f, 0.59f}, {-3.98f, 0.82f, 0.03f}, {-4.06f, 0.88f, 0.03f}, {-4.42f, 0.88f, 0.09f}, {-4.50f, 0.59f}});
		f.reset().move(0, 0.79f, -3.977f).lit(THEME).box(DARK, 0.026f, 0.045f, 0.003f, 0.002f).lit(-1);
		// 총열
		f.reset().lathe(STEEL, 40, new float[] {-4.36f, 0.118f}, new float[] {-4.68f, 0.124f}, new float[] {-4.72f, 0.146f}, new float[] {-4.72f, 0.190f}, new float[] {-4.69f, 0.206f}, new float[] {-4.55f, 0.206f});
		f.reset().lathe(DARK, 24, new float[] {-4.40f, 0f}, new float[] {-4.40f, 0.122f});
	}

	/** 모서리가 둥근 네모의 윤곽 (z, y). */
	private static float[][] pill(float hz, float hy, float r) {
		return new float[][] {{-hz, -hy, r}, {hz, -hy, r}, {hz, hy, r}, {-hz, hy, r}};
	}

	/** 손잡이의 등뼈: {z, y, 반깊이, 반폭, 기울기}. 위에서 아래로. */
	private static final float[][] SPINE = {{0.62f, -0.64f, 0.44f, 0.20f, -28}, {0.76f, -0.92f, 0.47f, 0.235f, -31}, {0.93f, -1.22f, 0.46f, 0.265f, -34}, {1.12f, -1.52f, 0.43f, 0.285f, -34}, {1.31f, -1.82f, 0.425f, 0.300f, -32}, {1.47f, -2.12f, 0.44f, 0.305f, -26}, {1.57f, -2.40f, 0.43f, 0.295f, -16}, {1.60f, -2.62f, 0.36f, 0.260f, -8}, {1.60f, -2.74f, 0.24f, 0.190f, 0}, {1.60f, -2.78f, 0.10f, 0.080f, 0}};

	private static float[] spine(float t) {
		float x = Math.max(0, Math.min(0.9999f, t)) * (SPINE.length - 1);
		int i = (int) x;
		float f = x - i;
		float[] out = new float[5];
		for (int k = 0; k < 5; k++) {
			float a = SPINE[Math.max(0, i - 1)][k], b = SPINE[i][k], c = SPINE[i + 1][k], d = SPINE[Math.min(SPINE.length - 1, i + 2)][k];
			out[k] = 0.5f * (2 * b + (c - a) * f + (2 * a - 5 * b + 4 * c - d) * f * f + (3 * b - a - 3 * c + d) * f * f * f);
		}
		return out;
	}

	private static void grip(Forge f) {
		// 새 머리처럼 뒤로 휜 손잡이. 앞쪽에 손가락 자리 셋
		int n = 30;
		float[][] s = new float[n + 1][];
		for (int i = 0; i <= n; i++) {
			float t = i / (float) n, g = groove(t);
			float[] p = spine(t);
			s[i] = new float[] {0, p[1], p[0] - g * 0.5f, p[3], p[2] + g * 0.5f, p[4]};
		}
		f.reset().hull(POLYMER, 48, 2.5f, true, s);
		// 양옆의 무늬 판: 손잡이의 윤곽을 따라 안쪽으로 들어간 모양, 가장자리에 턱
		int m = 9;
		float[][] outline = new float[m * 2][], rim = new float[m * 2][];
		for (int i = 0; i < m; i++) {
			float t = 0.10f + 0.66f * i / (m - 1);
			float[] p = spine(t);
			double tilt = Math.toRadians(p[4]);
			float cos = (float) Math.cos(tilt), sin = (float) Math.sin(tilt), g = groove(t);
			float back = p[2] - 0.13f, front = p[2] - 0.15f + g;
			outline[i] = new float[] {p[0] + back * cos, p[1] - back * sin};
			outline[m * 2 - 1 - i] = new float[] {p[0] - front * cos, p[1] + front * sin};
			rim[i] = new float[] {p[0] + (back + 0.030f) * cos, p[1] - (back + 0.030f) * sin};
			rim[m * 2 - 1 - i] = new float[] {p[0] - (front + 0.030f) * cos, p[1] + (front + 0.030f) * sin};
		}
		for (int k = -1; k <= 1; k += 2) {
			f.reset().move(k * 0.245f, 0, 0).plate(RUBBER, 0.050f, 0.020f, rim);
			f.reset().move(k * 0.245f, 0, 0).plate(GRIP, 0.066f, 0.022f, outline);
			f.reset().move(k * 0.311f, -1.26f, 0.93f).turn(0, k * 90, 0).lathe(RUBBER, 32, new float[] {-0.03f, 0.125f}, new float[] {0.004f, 0.120f}, new float[] {0.008f, 0.105f}, new float[] {-0.004f, 0.095f});
			screw(f, k, 0.306f, -1.26f, 0.93f, 0.085f, 35);
			// 링크가 살아 있으면 빛나는 표시등
			f.reset().move(k * 0.2445f, -0.60f, 0.66f).lit(THEME).plate(DARK, 0.003f, 0f, pill(0.055f, 0.014f, 0.013f)).lit(-1);
		}
	}

	private static float groove(float t) {
		return t < 0.10f || t > 0.80f ? 0 : 0.062f * (float) Math.cos((t - 0.10f) / 0.70f * Math.PI * 2 * 3) * Math.min(1, Math.min((t - 0.10f) * 10, (0.80f - t) * 10));
	}

	/** 방열 홈 안쪽의 빛. 식었을 때는 모드 색, 달아오르면 붉은색이다. */
	private static Forge vents(Forge f) {
		f.lit(THEME);
		for (int s = -1; s <= 1; s += 2) {
			for (int i = 0; i < 9; i++) {
				f.push().move(s * 0.292f, -0.315f, -1.84f - i * 0.098f).turn(-24, 0, 0).box(DARK, 0.001f, 0.058f, 0.010f, 0.0005f).pop();
			}
		}
		return f;
	}

	// ---- 갈아 끼우는 부품 ------------------------------------------------------------

	/** 조준기 셋: 홀로 창 / 낮은 리플렉스 / 짧은 프리즘 스코프. */
	private static Forge optic(Forge f, int kind) {
		// 위 띠를 물고 앉은 두툼한 받침과 사수를 보는 화면
		f.reset().plate(GUNMETAL, 0.250f, 0.050f, new float[][] {{0.20f, 0.20f, 0.04f}, {0.22f, 0.50f, 0.08f}, {0.14f, 0.57f, 0.06f}, {-0.44f, 0.57f, 0.10f}, {-0.54f, 0.44f, 0.08f}, {-0.54f, 0.24f, 0.04f}, {-0.30f, 0.20f}});
		for (int s = -1; s <= 1; s += 2) {
			f.reset().move(s * 0.252f, 0.36f, 0.06f).plate(DARK, 0.004f, 0f, pill(0.045f, 0.095f, 0.035f));
			f.reset().move(s * 0.257f, 0.36f, 0.06f).lit(THEME).plate(DARK, 0.001f, 0f, pill(0.020f, 0.066f, 0.018f)).lit(-1);
		}
		f.reset().move(0, SCREEN_Y, SCREEN_Z).turn(-34, 0, 0).box(PANEL, 0.205f, 0.122f, 0.020f, 0.014f).move(0, 0, 0.016f).box(DARK, 0.185f, 0.102f, 0.006f, 0.004f);
		switch (kind) {
			case 0 -> {
				// 홈이 파인 뒤 가늠자. 홈 사이로 홀로그램 조준점이 떠오른다
				for (int s = -1; s <= 1; s += 2) {
					f.reset().move(s * 0.135f, 0, 0).plate(GUNMETAL, 0.062f, 0.022f, new float[][] {{0.10f, 0.56f}, {0.02f, 0.86f, 0.03f}, {-0.36f, 0.88f, 0.03f}, {-0.44f, 0.80f, 0.03f}, {-0.44f, 0.56f}});
					f.reset().move(s * 0.198f, 0.625f, -0.02f).turn(0, s * 90, 0).lathe(DARK, 16, new float[] {0.001f, 0.026f}, new float[] {0.001f, 0f});
				}
				f.reset().move(0, 0.615f, -0.17f).box(GUNMETAL, 0.090f, 0.050f, 0.26f, 0.012f);
				f.reset().move(0, 0.668f, SIGHT_Z + 0.02f).lit(THEME).box(DARK, 0.055f, 0.004f, 0.020f, 0.002f).lit(-1);
			}
			case 1 -> {
				// 창틀만 남긴 가벼운 조준기. 양쪽 끝에 측정 센서
				for (int s = -1; s <= 1; s += 2) {
					f.reset().move(s * 0.205f, 0.80f, SIGHT_Z).turn(0, 0, -s * 6).box(STEEL, 0.016f, 0.20f, 0.035f, 0.010f);
					f.reset().move(s * 0.255f, 0.64f, -0.34f).lathe(GUNMETAL, 20, new float[] {-0.16f, 0.036f}, new float[] {-0.16f, 0.062f}, new float[] {0.14f, 0.062f}, new float[] {0.16f, 0.045f}, new float[] {0.16f, 0f});
					f.reset().move(s * 0.255f, 0.64f, -0.34f).lit(THEME).lathe(DARK, 16, new float[] {-0.15f, 0f}, new float[] {-0.15f, 0.036f}).lit(-1);
				}
				f.reset().move(0, 1.00f, SIGHT_Z).box(STEEL, 0.185f, 0.016f, 0.035f, 0.010f);
			}
			default -> {
				f.reset().move(0, 0.86f, 0).lathe(GUNMETAL, 40, new float[] {-0.96f, 0.200f}, new float[] {-0.98f, 0.215f}, new float[] {-0.98f, 0.245f}, new float[] {-0.94f, 0.262f}, new float[] {-0.72f, 0.262f}, new float[] {-0.66f, 0.205f}, new float[] {-0.24f, 0.205f}, new float[] {-0.20f, 0.232f}, new float[] {-0.02f, 0.232f}, new float[] {0.00f, 0.215f}, new float[] {0.00f, 0.185f}, new float[] {-0.03f, 0.180f});
				f.reset().move(0, 0.86f, 0).lathe(GLASS, 32, new float[] {-0.90f, 0f}, new float[] {-0.92f, 0.10f}, new float[] {-0.95f, 0.202f}).lathe(DARK, 28, new float[] {-0.05f, 0.186f}, new float[] {-0.05f, 0f});
				f.reset().move(0, 0.86f, 0).lit(THEME).lathe(DARK, 40, new float[] {-0.84f, 0.266f}, new float[] {-0.80f, 0.266f}).lathe(DARK, 32, new float[] {-0.045f, 0.160f}, new float[] {-0.045f, 0.140f}).lathe(DARK, 12, new float[] {-0.045f, 0.022f}, new float[] {-0.045f, 0f}).lit(-1);
				f.reset().move(0, 1.095f, -0.45f).turn(90, 0, 0).lathe(PANEL, 20, new float[] {-0.05f, 0f}, new float[] {-0.05f, 0.075f}, new float[] {0.05f, 0.085f});
				f.reset().move(0, 0.62f, -0.36f).box(PANEL, 0.11f, 0.08f, 0.17f, 0.02f);
			}
		}
		return f;
	}

	/** 냉각 셋: 기본 핀 / 냉매통 / 회전 팬. */
	private static Forge cooler(Forge f, int kind) {
		switch (kind) {
			case 0 -> {
				// 배 아래의 얇은 방열 핀
				for (int i = 0; i < 6; i++) {
					f.reset().move(0, -1.045f, -1.42f - i * 0.10f).box(STEEL, 0.17f, 0.026f, 0.022f, 0.008f);
				}
			}
			case 1 -> {
				// 총열 밑에 매단 냉매 캡슐. 유리 안의 띠가 빛난다
				f.reset().move(0, -1.10f, 0).lathe(STEEL, 40, new float[] {-3.78f, 0f}, new float[] {-3.78f, 0.12f}, new float[] {-3.74f, 0.190f}, new float[] {-3.42f, 0.190f}, new float[] {-3.40f, 0.165f}).lathe(STEEL, 40, new float[] {-2.62f, 0.165f}, new float[] {-2.60f, 0.190f}, new float[] {-2.36f, 0.190f}, new float[] {-2.30f, 0.15f}, new float[] {-2.30f, 0f}).lathe(GLASS, 40, new float[] {-3.40f, 0.160f}, new float[] {-2.62f, 0.160f});
				for (int i = 0; i < 3; i++) {
					f.reset().move(0, -1.10f, 0).lit(THEME).lathe(DARK, 40, new float[] {-3.34f + i * 0.245f, 0.163f}, new float[] {-3.18f + i * 0.245f, 0.163f}).lit(-1);
				}
				for (int i = 0; i < 2; i++) {
					f.reset().move(0, -0.95f, -3.58f + i * 1.12f).box(GUNMETAL, 0.12f, 0.12f, 0.085f, 0.025f);
				}
				f.reset().tube(COPPER, 8, 0.030f, 0.030f, new float[] {0, -1.10f, -2.32f}, new float[] {0.02f, -1.14f, -2.14f}, new float[] {0.08f, -1.10f, -1.98f}, new float[] {0.10f, -1.00f, -1.90f});
			}
			default -> {
				// 아래 무게추 양옆의 팬
				for (int s = -1; s <= 1; s += 2) {
					f.reset().move(s * 0.285f, -0.74f, -1.72f).turn(0, s * 90, 0).lathe(GUNMETAL, 40, new float[] {-0.02f, 0.24f}, new float[] {0.05f, 0.24f}, new float[] {0.07f, 0.22f}, new float[] {0.07f, 0.19f}, new float[] {0.03f, 0.18f}).lathe(DARK, 32, new float[] {0.025f, 0.185f}, new float[] {0.025f, 0f});
					for (int i = 0; i < 7; i++) {
						f.reset().move(s * 0.325f, -0.74f, -1.72f).turn(i * 51.4f, 0, 0).move(0, 0.105f, 0).turn(0, 24, 0).box(STEEL, 0.006f, 0.075f, 0.036f, 0.003f);
					}
					f.reset().move(s * 0.330f, -0.74f, -1.72f).turn(0, s * 90, 0).lathe(BRASS, 20, new float[] {-0.02f, 0.045f}, new float[] {0.02f, 0.040f}, new float[] {0.02f, 0f});
					f.reset().move(s * 0.357f, -0.74f, -1.72f).turn(0, s * 90, 0).lit(THEME).lathe(DARK, 40, new float[] {0f, 0.212f}, new float[] {0f, 0.200f}).lit(-1);
				}
			}
		}
		return f;
	}

	/** 유도 셋: 센서 눈 하나 / 넷 배열 / 접힌 안테나 날개. */
	private static Forge guide(Forge f, int kind) {
		if (kind == 0) {
			// 앞면 홈 아래에 박힌 센서 하나
			f.reset().move(0, -0.74f, 0).lathe(EDGE, 28, new float[] {-4.655f, 0.056f}, new float[] {-4.655f, 0.075f}, new float[] {-4.60f, 0.080f}).lathe(GLASS, 20, new float[] {-4.635f, 0f}, new float[] {-4.632f, 0.058f}).lit(THEME).lathe(DARK, 16, new float[] {-4.638f, 0f}, new float[] {-4.637f, 0.022f}).lit(-1);
			return f;
		}
		float y = -1.00f;
		f.reset().move(0, y, -4.24f).box(PANEL, 0.175f, 0.125f, 0.30f, 0.185f, 0.135f, 0.040f);
		for (int s = -1; s <= 1; s += 2) {
			f.reset().move(s * 0.184f, y + 0.02f, -4.22f).lit(THEME).box(DARK, 0.004f, 0.010f, 0.20f, 0.002f).lit(-1);
		}
		if (kind == 1) {
			for (int i = 0; i < 4; i++) {
				f.reset().move((i % 2 * 2 - 1) * 0.088f, y + (i / 2 * 2 - 1) * 0.062f, 0).lathe(STEEL, 20, new float[] {-4.61f, 0.036f}, new float[] {-4.63f, 0.052f}, new float[] {-4.61f, 0.062f}, new float[] {-4.50f, 0.062f}).lathe(GLASS, 16, new float[] {-4.60f, 0f}, new float[] {-4.59f, 0.040f}).lit(THEME).lathe(DARK, 12, new float[] {-4.606f, 0f}, new float[] {-4.605f, 0.018f}).lit(-1);
			}
			return f;
		}
		f.reset().move(0, y, 0).lathe(GLASS, 24, new float[] {-4.56f, 0f}, new float[] {-4.55f, 0.080f}).lit(THEME).lathe(DARK, 28, new float[] {-4.563f, 0.070f}, new float[] {-4.563f, 0.090f}).lit(-1);
		for (int s = -1; s <= 1; s += 2) {
			f.reset().move(s * 0.19f, y - 0.02f, -4.02f).turn(180, 0, s * 30).turn(0, s * 14, 0).plate(CARBON, 0.014f, 0.006f, new float[][] {{0, -0.05f}, {0, 0.05f}, {-0.62f, 0.13f}, {-0.78f, 0.09f}, {-0.70f, -0.03f}});
			f.lit(THEME).move(s * 0.016f, 0.05f, -0.36f).box(DARK, 0.002f, 0.008f, 0.26f, 0.001f).move(-s * 0.032f, 0, 0).box(DARK, 0.002f, 0.008f, 0.26f, 0.001f).lit(-1);
		}
		return f;
	}

	/** 총구 셋: 맨 총열 / 무거운 보정기 / 자이로 고리. */
	private static Forge muzzle(Forge f, int kind) {
		if (kind == 2) {
			f.reset().move(0, -0.02f, -0.62f).lathe(GUNMETAL, 48, new float[] {-4.30f, 0.24f}, new float[] {-4.34f, 0.28f}, new float[] {-4.34f, 0.35f}, new float[] {-4.28f, 0.38f}, new float[] {-4.12f, 0.38f}, new float[] {-4.06f, 0.35f}, new float[] {-4.06f, 0.24f});
			f.lit(THEME).lathe(DARK, 48, new float[] {-4.22f, 0.384f}, new float[] {-4.18f, 0.384f}).lathe(DARK, 48, new float[] {-4.343f, 0.300f}, new float[] {-4.343f, 0.325f}).lit(-1);
			for (int i = 0; i < 4; i++) {
				f.push().turn(0, 0, 45 + 90 * i).move(0, 0.225f, -4.16f).box(STEEL, 0.028f, 0.05f, 0.10f, 0.012f).pop();
			}
			f.move(0, 0.02f, 0).lathe(STEEL, 32, new float[] {-4.20f, 0.124f}, new float[] {-4.40f, 0.140f}, new float[] {-4.40f, 0.185f}, new float[] {-4.36f, 0.20f}, new float[] {-4.00f, 0.20f});
		} else if (kind == 1) {
			f.reset().plate(GUNMETAL, 0.275f, 0.060f, new float[][] {{-4.64f, 0.34f, 0.04f}, {-4.64f, -0.36f, 0.04f}, {-5.12f, -0.36f, 0.08f}, {-5.22f, -0.24f}, {-5.22f, 0.24f}, {-5.12f, 0.34f, 0.08f}});
			for (int s = -1; s <= 1; s += 2) {
				for (int i = 0; i < 3; i++) {
					f.reset().move(s * 0.276f, -0.01f, -4.78f - i * 0.140f).turn(-18, 0, 0).box(DARK, 0.006f, 0.20f, 0.034f, 0.004f);
				}
			}
			for (int i = 0; i < 2; i++) {
				f.reset().move(0, 0.341f, -4.80f - i * 0.18f).box(DARK, 0.15f, 0.006f, 0.040f, 0.003f);
			}
			f.reset().lathe(STEEL, 40, new float[] {-4.95f, 0.122f}, new float[] {-5.235f, 0.130f}, new float[] {-5.26f, 0.150f}, new float[] {-5.26f, 0.195f}, new float[] {-5.22f, 0.212f}).lathe(DARK, 24, new float[] {-4.98f, 0f}, new float[] {-4.98f, 0.124f});
		}
		return f;
	}

	// ---- 움직이는 부품 --------------------------------------------------------------

	/** 실린더: 원점이 축, z = 0 이 뒷면. 0번 약실이 위(y+)에 있다. */
	private static Forge cylinder(Forge f) {
		f.fluted(GUNMETAL, 96, 0.50f, -1.02f, -0.40f, 6, 0.090f, 0.60f, 0f);
		f.lathe(GUNMETAL, 60, new float[] {-0.40f, 0.50f}, new float[] {-0.335f, 0.50f}, new float[] {-0.335f, 0.478f}, new float[] {-0.265f, 0.478f}, new float[] {-0.265f, 0.50f}, new float[] {-0.045f, 0.50f}, new float[] {-0.015f, 0.472f}, new float[] {-0.015f, 0f});
		f.lit(CORE).lathe(DARK, 60, new float[] {-0.325f, 0.484f}, new float[] {-0.275f, 0.484f}).lit(-1);
		f.lathe(GUNMETAL, 40, new float[] {-1.022f, 0f}, new float[] {-1.022f, 0.41f}, new float[] {-1.018f, 0.418f});
		f.lathe(STEEL, 20, new float[] {-1.10f, 0f}, new float[] {-1.10f, 0.075f}, new float[] {-1.02f, 0.085f});
		for (int i = 0; i < 6; i++) {
			f.push().turn(0, 0, -60 * i);
			// 앞 구멍
			f.push().move(0, CIRCLE, 0).lathe(DARK, 20, new float[] {-1.026f, 0f}, new float[] {-1.026f, 0.112f}).lit(CORE).lathe(DARK, 24, new float[] {-1.028f, 0.078f}, new float[] {-1.028f, 0.094f}).lathe(DARK, 20, new float[] {-1.028f, 0.040f}, new float[] {-1.028f, 0.054f}).lathe(DARK, 12, new float[] {-1.028f, 0f}, new float[] {-1.028f, 0.018f}).lit(-1);
			f.lathe(STEEL, 20, new float[] {-1.026f, 0.110f}, new float[] {-1.040f, 0.116f}, new float[] {-1.022f, 0.132f}).pop();
			// 뒤 구멍: 빈 약실이 들여다보인다
			f.push().move(0, CIRCLE, 0).lathe(DARK, 20, new float[] {-0.012f, 0.128f}, new float[] {-0.012f, 0f});
			f.lathe(GUNMETAL, 20, new float[] {-0.014f, 0.146f}, new float[] {-0.004f, 0.140f}, new float[] {-0.010f, 0.128f}).pop();
			// 홈 바닥의 창: 코어의 빛이 새어 나온다
			f.push().turn(0, 0, 30).move(0, 0.414f, -0.72f).turn(0, 0, 90).plate(EDGE, 0.012f, 0.006f, pill(0.225f, 0.078f, 0.075f)).lit(CORE).move(0.0135f, 0, 0).plate(DARK, 0.002f, 0f, pill(0.185f, 0.046f, 0.045f)).lit(WHITE).move(0.003f, 0, 0).plate(DARK, 0.001f, 0f, pill(0.145f, 0.018f, 0.018f)).lit(-1).pop();
			// 멈춤 홈과 표시등 자리
			f.push().move(0, 0.492f, -0.17f).turn(0, 0, 90).plate(EDGE, 0.010f, 0.005f, pill(0.078f, 0.064f, 0.034f)).move(0.0095f, 0, 0).plate(DARK, 0.001f, 0f, pill(0.062f, 0.050f, 0.028f)).pop();
			f.push().turn(0, 0, 30).move(0, 0.492f, -0.12f).box(DARK, 0.034f, 0.010f, 0.050f, 0.005f).pop();
			f.pop();
		}
		return f;
	}

	/** 실린더를 매단 팔. 원점은 여는 축이다. */
	private static Forge crane(Forge f) {
		float dx = -CRANE_X, dy = AXIS - CRANE_Y;
		f.tube(GUNMETAL, 14, 0.075f, 0.075f, new float[] {0, 0, -1.05f}, new float[] {0, 0, -1.30f});
		f.tube(GUNMETAL, 14, 0.055f, 0.105f, new float[] {0, 0, -1.10f}, new float[] {dx * 0.5f, dy * 0.5f, -1.10f}, new float[] {dx, dy, -1.10f});
		return f;
	}

	private static Forge hammer(Forge f) {
		// 원점 = 공이치기 축. 엄지 자리가 뒤로 길게 휘어 나온다
		f.plate(GUNMETAL, 0.075f, 0.022f, new float[][] {{-0.12f, -0.10f}, {-0.16f, 0.26f, 0.05f}, {-0.06f, 0.42f, 0.06f}, {0.12f, 0.50f, 0.10f}, {0.34f, 0.66f, 0.14f}, {0.60f, 0.70f, 0.05f}, {0.70f, 0.60f, 0.03f}, {0.66f, 0.56f, 0.03f}, {0.46f, 0.55f, 0.10f}, {0.26f, 0.38f, 0.12f}, {0.16f, 0.16f}, {0.12f, -0.10f}});
		for (int i = 0; i < 5; i++) {
			f.push().move(0, 0.690f - 0.012f * Math.abs(i - 2), 0.42f + i * 0.045f).box(DARK, 0.068f, 0.012f, 0.010f, 0.003f).pop();
		}
		return f;
	}

	/** 탄피를 미는 별 모양 판. */
	private static Forge star(Forge f) {
		f.lathe(STEEL, 24, new float[] {-0.02f, 0f}, new float[] {-0.02f, 0.13f}, new float[] {0.004f, 0.13f}, new float[] {0.008f, 0.10f}, new float[] {0.008f, 0f});
		f.tube(STEEL, 10, 0.035f, 0.035f, new float[] {0, 0, -0.02f}, new float[] {0, 0, -0.70f});
		for (int i = 0; i < 6; i++) {
			f.push().turn(0, 0, -60 * i + 30).move(0, 0.17f, -0.006f).box(STEEL, 0.026f, 0.075f, 0.010f, 0.004f).pop();
		}
		return f;
	}

	/** 탄 하나: 황동 탄피, 코어 색으로 빛나는 유도 탄두. 원점은 뇌관 쪽 바닥. */
	private static Forge shell(Forge f, boolean live) {
		f.lathe(BRASS, 24, new float[] {-0.56f, 0.108f}, new float[] {-0.05f, 0.118f}, new float[] {-0.045f, 0.104f}, new float[] {-0.025f, 0.104f}, new float[] {-0.022f, 0.140f}, new float[] {0.008f, 0.140f}, new float[] {0.014f, 0.132f}, new float[] {0.014f, 0f});
		f.lathe(COPPER, 16, new float[] {0.018f, 0.048f}, new float[] {0.018f, 0f});
		if (live) {
			f.lathe(STEEL, 24, new float[] {-0.86f, 0f}, new float[] {-0.85f, 0.030f}, new float[] {-0.78f, 0.070f}, new float[] {-0.68f, 0.098f}, new float[] {-0.56f, 0.106f});
			f.lit(CORE).lathe(DARK, 24, new float[] {-0.665f, 0.1035f}, new float[] {-0.625f, 0.1065f}).lathe(DARK, 12, new float[] {-0.868f, 0f}, new float[] {-0.852f, 0.030f}).lit(-1);
		} else {
			f.lathe(DARK, 20, new float[] {-0.555f, 0f}, new float[] {-0.555f, 0.104f});
		}
		return f;
	}

	/** 스피드로더: 탄 여섯 발을 문 고리. 원점과 방향은 실린더와 같다 (탄은 따로 그린다). */
	private static Forge loader(Forge f) {
		f.lathe(POLYMER, 48, new float[] {0.03f, 0f}, new float[] {0.03f, 0.44f}, new float[] {0.05f, 0.46f}, new float[] {0.17f, 0.46f}, new float[] {0.20f, 0.42f}, new float[] {0.20f, 0f});
		f.lit(CORE).lathe(DARK, 48, new float[] {0.085f, 0.464f}, new float[] {0.130f, 0.464f}).lathe(DARK, 40, new float[] {0.203f, 0.34f}, new float[] {0.203f, 0.30f}).lit(-1);
		f.lathe(PANEL, 24, new float[] {0.20f, 0.20f}, new float[] {0.50f, 0.185f}, new float[] {0.54f, 0.16f}, new float[] {0.54f, 0f});
		for (int i = 0; i < 12; i++) {
			f.push().turn(0, 0, 30 * i).move(0, 0.192f, 0.36f).box(RUBBER, 0.020f, 0.014f, 0.12f, 0.006f).pop();
		}
		return f;
	}
}
