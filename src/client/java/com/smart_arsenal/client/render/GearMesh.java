package com.smart_arsenal.client.render;

import static com.smart_arsenal.client.render.Forge.*;

import org.joml.Matrix4f;

/** AI 렌즈, 실린더 코어 5종, 비콘, 플레어의 모델. */
public final class GearMesh {
	private static Forge beaconBody, beaconBlade, beaconCore, flareBody, flareTip;
	private static final Forge[] CORES = new Forge[6];

	private GearMesh() {
	}

	// ---- AI 렌즈 (콘택트렌즈) ---------------------------------------------------------

	/** 볼록한 면 위의 높이. 반지름 1 인 렌즈가 z- 쪽으로 부푼다. */
	private static float dome(float r) {
		return -0.46f * (float) Math.sqrt(Math.max(0, 1 - r * r * 0.86f)) + 0.17f;
	}

	/** 면을 따라 휜 부채꼴 조각. r0~r1, 각도 from~to. */
	private static void sector(Forge f, float r0, float r1, float from, float to, float lift) {
		int rows = Math.max(1, Math.round((r1 - r0) / 0.10f));
		float[][] p = new float[rows + 1][];
		for (int i = 0; i <= rows; i++) {
			float r = r0 + (r1 - r0) * i / rows;
			p[i] = new float[] {dome(r) - lift, r};
		}
		f.lathe(DARK, Math.max(2, Math.round((to - from) / 8f)), from, to, p);
	}

	/** 투명한 몸: 가장자리로 갈수록 빛이 모이는 얇은 막. */
	private static Forge shell(Forge f) {
		f.lit(WHITE);
		sector(f, 0f, 0.42f, 0, 360, 0);
		sector(f, 0.42f, 0.80f, 0, 360, 0);
		sector(f, 0.80f, 0.93f, 0, 360, 0);
		return f;
	}

	private static Forge rim(Forge f) {
		f.lit(WHITE);
		sector(f, 0.93f, 0.965f, 0, 360, 0.002f);
		f.lathe(DARK, 72, new float[] {dome(0.965f), 0.965f}, new float[] {dome(1f) + 0.01f, 1f}, new float[] {dome(1f) + 0.03f, 0.985f}, new float[] {dome(0.93f) + 0.02f, 0.93f});
		return f;
	}

	/** 홍채에 새긴 AI 회로: 도는 눈금 고리, 기판 배선, 여섯 칸(= 약실 여섯) 표시, 가운데의 조리개. */
	private static Forge[] circuits() {
		Forge a = new Forge(1f).lit(THEME), c = new Forge(1f).lit(THEME), d = new Forge(1f).lit(THEME);
		// 바깥 고리: 눈금 48 개와 끊어진 호 셋
		for (int i = 0; i < 48; i++) {
			sector(a, i % 4 == 0 ? 0.80f : 0.845f, 0.885f, i * 7.5f, i * 7.5f + 1.7f, 0.004f);
		}
		for (int i = 0; i < 3; i++) {
			sector(a, 0.755f, 0.772f, i * 120 + 8, i * 120 + 92, 0.004f);
		}
		// 가운데 고리: 약실 여섯 칸
		for (int i = 0; i < 6; i++) {
			sector(c, 0.60f, 0.70f, 90 - i * 60 - 23, 90 - i * 60 + 23, 0.004f);
		}
		// 배선: 안쪽에서 나와 한 번 꺾여 바깥으로. 끝에 점
		for (int i = 0; i < 18; i++) {
			float at = i * 20 + 4, bend = i % 2 == 0 ? 6f : -6f, mid = 0.40f + 0.05f * (i % 3);
			sector(d, 0.315f, mid, at, at + 2.0f, 0.004f);
			sector(d, mid - 0.012f, mid + 0.012f, Math.min(at, at + bend), Math.max(at, at + bend) + 2f, 0.004f);
			sector(d, mid, 0.545f, at + bend, at + bend + 1.6f, 0.004f);
			sector(d, 0.545f, 0.580f, at + bend - 1.4f, at + bend + 3f, 0.004f);
		}
		sector(d, 0.290f, 0.312f, 0, 360, 0.004f);
		// 조리개: 여섯 날
		for (int i = 0; i < 6; i++) {
			sector(d, 0.135f, 0.255f, i * 60 + 6, i * 60 + 40, 0.004f);
		}
		sector(d, 0f, 0.045f, 0, 360, 0.004f);
		return new Forge[] {a.done(), c.done(), d.done()};
	}

	private static Forge lensShell, lensRim, chip;
	private static Forge[] lensLines;

	/**
	 * 콘택트렌즈 한 장. 반지름 1, 볼록한 쪽이 z- 다.
	 *
	 * @param time 고리가 도는 시계 (틱), power 켜진 정도
	 */
	public static void drawLens(Painter painter, Matrix4f m, int theme, float power, float heat, float time) {
		if (lensShell == null) {
			lensShell = shell(new Forge(1f)).done();
			lensRim = rim(new Forge(1f)).done();
			lensLines = circuits();
			lensShell.light[WHITE].both();
			for (Forge f : lensLines) {
				f.light[THEME].both();
			}
			Forge f = new Forge(1f);
			// 배선 사이에 박힌 아주 작은 칩 셋
			for (int i = 0; i < 3; i++) {
				f.push().turn(0, 0, 120 * i + 34).move(0, 0.455f, dome(0.455f) - 0.008f).box(DARK, 0.050f, 0.036f, 0.008f, 0.004f).move(0, 0, -0.009f).box(BRASS, 0.030f, 0.018f, 0.002f, 0.001f).pop();
			}
			chip = f.done();
		}
		int hot = RevolverDrawer.mix(theme, 0xFF3A18, Math.max(0, heat * 1.5f - 0.5f));
		painter.draw(lensShell.light[WHITE], m, Painter.Texture.LIGHT, RevolverDrawer.mix(hot, 0xBFE8FF, 0.45f), 0.08f);
		painter.draw(lensShell.light[WHITE], m, Painter.Texture.STEEL, 0xE8F6FF, 0.35f);
		painter.draw(lensRim.light[WHITE], m, Painter.Texture.LIGHT, RevolverDrawer.mix(hot, 0xFFFFFF, 0.45f), 0.30f + 0.45f * power);
		chip.draw(painter, m, hot, 0, 0, 0.8f);
		painter.draw(lensLines[0].light[THEME], new Matrix4f(m).rotateZ(time * 0.020f), Painter.Texture.LIGHT, hot, 0.18f + 0.80f * power);
		painter.draw(lensLines[1].light[THEME], m, Painter.Texture.LIGHT, RevolverDrawer.mix(hot, 0xFFFFFF, 0.35f), 0.15f + 0.85f * power);
		painter.draw(lensLines[2].light[THEME], new Matrix4f(m).rotateZ(-time * 0.008f), Painter.Texture.LIGHT, hot, 0.18f + 0.75f * power);
	}

	private static Forge caseBody;

	/** 아이콘과 바닥에서 쓰는 보관함: 렌즈가 떠 있는 작은 받침. 렌즈와 같은 단위다. */
	public static void drawCase(Painter painter, Matrix4f m, int theme, float power) {
		if (caseBody == null) {
			Forge f = new Forge(1f).turn(-90, 0, 0);
			f.lathe(GUNMETAL, 48, new float[] {-0.20f, 0f}, new float[] {-0.20f, 0.86f}, new float[] {-0.14f, 0.92f}, new float[] {0.02f, 0.92f}).lathe(EDGE, 48, new float[] {0.02f, 0.92f}, new float[] {0.06f, 0.88f}).lathe(CARBON, 48, new float[] {0.06f, 0.88f}, new float[] {0.06f, 0.62f}).lathe(DARK, 40, new float[] {0.06f, 0.62f}, new float[] {-0.05f, 0.50f}, new float[] {-0.05f, 0f});
			f.lit(THEME).lathe(DARK, 48, new float[] {-0.085f, 0.925f}, new float[] {-0.045f, 0.925f}).lathe(DARK, 40, new float[] {0.066f, 0.66f}, new float[] {0.066f, 0.63f}).lathe(DARK, 20, new float[] {-0.04f, 0.14f}, new float[] {-0.04f, 0f}).lit(-1);
			for (int i = 0; i < 6; i++) {
				f.push().turn(0, 0, 60 * i).move(0, 0.90f, -0.04f).box(PANEL, 0.12f, 0.05f, 0.11f, 0.03f).pop();
			}
			caseBody = f.done();
		}
		caseBody.draw(painter, m, theme, theme, power, 1);
	}

	private static Forge eye;

	/**
	 * 렌즈를 낀 눈: 눈동자 위에 얹히는 빛 고리와 눈금. 머리 픽셀 단위이고 x+ 가 낀 사람의 오른쪽, y 위, 얼굴이 z- 다.
	 *
	 * @param power 켜진 정도, blink 0 = 뜬 눈, 1 = 감은 눈
	 */
	public static void drawEyes(Painter painter, Matrix4f m, int theme, float power, float heat, float time, float blink) {
		if (eye == null) {
			Forge f = new Forge(1f).lit(THEME);
			f.lathe(DARK, 28, new float[] {0, 0.60f}, new float[] {0, 0.74f}).lathe(DARK, 12, new float[] {0, 0f}, new float[] {0, 0.20f});
			for (int i = 0; i < 6; i++) {
				f.lathe(DARK, 4, i * 60 + 12, i * 60 + 48, new float[] {0, 0.38f}, new float[] {0, 0.50f});
			}
			eye = f.done();
		}
		int hot = RevolverDrawer.mix(theme, 0xFF3A18, Math.max(0, heat * 1.5f - 0.5f));
		for (int s = -1; s <= 1; s += 2) {
			Matrix4f at = new Matrix4f(m).translate(s * 2f, 3.5f, -4.54f).scale(1, Math.max(0.05f, 1 - blink), 1).rotateZ(s * time * 0.03f);
			painter.draw(eye.light[THEME], at, Painter.Texture.LIGHT, hot, power);
		}
	}

	// ---- 실린더 코어 ----------------------------------------------------------------

	private static Forge core(int type) {
		Forge f = new Forge(1f);
		// 여섯 홈이 파인 강철 고리와 바닥. 축은 z, 지름은 2
		f.lathe(STEEL, 60, new float[] {-0.30f, 0.80f}, new float[] {-0.34f, 0.84f}, new float[] {-0.34f, 0.93f}, new float[] {-0.28f, 1.0f}, new float[] {0.28f, 1.0f}, new float[] {0.34f, 0.93f}, new float[] {0.34f, 0.84f}, new float[] {0.30f, 0.80f});
		f.lathe(DARK, 48, new float[] {-0.10f, 0f}, new float[] {-0.10f, 0.78f}, new float[] {-0.30f, 0.80f}).lathe(DARK, 48, new float[] {0.30f, 0.80f}, new float[] {0.10f, 0.78f}, new float[] {0.10f, 0f});
		f.lit(CORE).lathe(DARK, 60, new float[] {-0.05f, 1.004f}, new float[] {0.05f, 1.004f}).lit(-1);
		for (int i = 0; i < 6; i++) {
			f.push().turn(0, 0, 60 * i).move(0, 0.99f, 0).box(GUNMETAL, 0.13f, 0.05f, 0.24f, 0.03f).move(0, 0.045f, 0).lit(CORE).box(DARK, 0.05f, 0.012f, 0.12f, 0.004f).lit(-1).pop();
		}
		for (int side = -1; side <= 1; side += 2) {
			f.push().turn(0, side < 0 ? 0 : 180, 0).move(0, 0, -0.14f);
			switch (type) {
				case 1 -> { // SHOCK: 번개
					f.lit(CORE).turn(0, 0, 8).push().move(0.10f, 0.30f, 0).turn(0, 0, -28).box(DARK, 0.085f, 0.34f, 0.05f, 0.02f).pop().push().move(0, 0, 0).turn(0, 0, 62).box(DARK, 0.075f, 0.26f, 0.05f, 0.02f).pop().push().move(-0.10f, -0.30f, 0).turn(0, 0, -28).box(DARK, 0.085f, 0.34f, 0.05f, 0.02f).pop().lit(-1);
				}
				case 2 -> { // PIERCE: 겹친 화살촉
					for (int k = 0; k < 3; k++) {
						for (int s = -1; s <= 1; s += 2) {
							f.lit(CORE).push().move(s * 0.17f, 0.36f - k * 0.34f, 0).turn(0, 0, s * 45).box(DARK, 0.26f, 0.055f, 0.05f, 0.02f).pop().lit(-1);
						}
					}
				}
				case 3 -> { // RICOCHET: 튕겨 꺾이는 선
					f.push().move(0, -0.42f, 0).box(STEEL, 0.52f, 0.05f, 0.05f, 0.02f).pop();
					for (int s = -1; s <= 1; s += 2) {
						f.lit(CORE).push().move(s * 0.24f, -0.02f, 0).turn(0, 0, s * -32).box(DARK, 0.055f, 0.40f, 0.05f, 0.02f).pop().lit(-1);
					}
					f.lit(CORE).push().move(0.44f, 0.40f, 0).turn(0, 0, -32).box(DARK, 0.17f, 0.045f, 0.05f, 0.02f).pop().lit(-1);
				}
				case 4 -> { // MAGNET: 말굽
					f.push().move(0, 0.10f, 0).lit(CORE);
					for (int k = 0; k < 9; k++) {
						f.push().turn(0, 0, -90 + k * 22.5f).move(0, 0.34f, 0).box(DARK, 0.075f, 0.09f, 0.05f, 0.01f).pop();
					}
					f.lit(-1).pop();
					for (int s = -1; s <= 1; s += 2) {
						f.lit(CORE).push().move(s * 0.34f, -0.07f, 0).box(DARK, 0.09f, 0.16f, 0.05f, 0.01f).pop().lit(-1);
						f.push().move(s * 0.34f, -0.33f, 0).box(STEEL, 0.10f, 0.09f, 0.06f, 0.02f).pop();
					}
				}
				default -> { // ECHO: 번져 가는 고리
					for (int k = 0; k < 3; k++) {
						float r = 0.16f + k * 0.21f;
						f.lit(CORE).lathe(DARK, 40, new float[] {-0.03f, r - 0.03f}, new float[] {-0.03f, r + 0.05f - k * 0.012f}).lit(-1);
					}
					f.lit(CORE).lathe(DARK, 20, new float[] {-0.03f, 0f}, new float[] {-0.03f, 0.05f}).lit(-1);
				}
			}
			f.pop();
		}
		return f.done();
	}

	/** @param type 1~5 (CoreType 의 번호) */
	public static void drawCore(Painter painter, Matrix4f m, int type, int color, float power) {
		if (CORES[type] == null) {
			CORES[type] = core(type);
		}
		CORES[type].draw(painter, m, color, color, power, 1);
	}

	// ---- 비콘 -------------------------------------------------------------------

	/** 축이 y 인 물건. 높이 약 2, 가운데가 원점. */
	private static void beacon() {
		Forge f = new Forge(1f);
		f.turn(-90, 0, 0);
		f.lathe(GUNMETAL, 36, new float[] {-1.02f, 0f}, new float[] {-1.02f, 0.10f}, new float[] {-0.80f, 0.20f}, new float[] {-0.62f, 0.34f}, new float[] {-0.52f, 0.36f}, new float[] {-0.46f, 0.30f});
		f.lathe(STEEL, 36, new float[] {-0.47f, 0.24f}, new float[] {-0.47f, 0.40f}, new float[] {-0.40f, 0.43f}, new float[] {-0.34f, 0.40f}, new float[] {-0.34f, 0.20f});
		f.lathe(STEEL, 36, new float[] {0.34f, 0.20f}, new float[] {0.34f, 0.40f}, new float[] {0.40f, 0.43f}, new float[] {0.47f, 0.40f}, new float[] {0.47f, 0.24f});
		f.lathe(GUNMETAL, 36, new float[] {0.46f, 0.30f}, new float[] {0.52f, 0.36f}, new float[] {0.70f, 0.30f}, new float[] {0.80f, 0.16f}, new float[] {1.05f, 0.05f}, new float[] {1.05f, 0f});
		f.lit(THEME).lathe(DARK, 36, new float[] {-0.42f, 0.434f}, new float[] {-0.385f, 0.434f}).lathe(DARK, 36, new float[] {0.385f, 0.434f}, new float[] {0.42f, 0.434f}).lit(-1);
		for (int i = 0; i < 3; i++) {
			f.push().turn(0, 0, 120 * i).move(0, 0.34f, 0).box(PANEL, 0.05f, 0.035f, 0.40f, 0.02f).pop();
		}
		beaconBody = f.done();
		// 펼쳐지는 날개 한 장. 원점은 경첩
		f = new Forge(1f);
		f.plate(CARBON, 0.035f, 0.012f, new float[][] {{0, -0.08f}, {0, 0.10f}, {-0.30f, 0.16f, 0.05f}, {-0.78f, 0.05f}, {-0.86f, -0.03f}, {-0.60f, -0.08f}});
		f.lit(THEME);
		for (int s = -1; s <= 1; s += 2) {
			f.push().move(s * 0.037f, 0.03f, -0.40f).box(DARK, 0.002f, 0.014f, 0.28f, 0.001f).pop();
		}
		beaconBlade = f.lit(-1).done();
		f = new Forge(1f).turn(-90, 0, 0);
		f.lit(THEME).lathe(DARK, 6, new float[] {-0.30f, 0f}, new float[] {0f, 0.17f}, new float[] {0.30f, 0f});
		beaconCore = f.lit(-1).done();
	}

	/** @param open 날개가 펼쳐진 정도 0~1, spin 도(도) */
	public static void drawBeacon(Painter painter, Matrix4f m, int theme, float open, float spin, float power) {
		if (beaconBody == null) {
			beacon();
		}
		beaconBody.draw(painter, m, theme, theme, power, 1);
		beaconCore.draw(painter, new Matrix4f(m).rotateY((float) Math.toRadians(spin * 3)).scale(0.85f + 0.15f * open), theme, theme, power, 0);
		for (int i = 0; i < 3; i++) {
			Matrix4f b = new Matrix4f(m).rotateY((float) Math.toRadians(120 * i + spin)).translate(0, 0.44f, -0.36f).rotateX((float) Math.toRadians(-82 * (1 - open) + 14 * open));
			beaconBlade.draw(painter, b, theme, theme, power, 1);
		}
	}

	// ---- 플레어 ------------------------------------------------------------------

	private static void flare() {
		Forge f = new Forge(1f).turn(-90, 0, 0);
		f.lathe(POLYMER, 36, new float[] {-0.95f, 0f}, new float[] {-0.95f, 0.30f}, new float[] {-0.90f, 0.35f}, new float[] {-0.62f, 0.35f}, new float[] {-0.60f, 0.31f}, new float[] {0.30f, 0.31f}, new float[] {0.32f, 0.35f}, new float[] {0.42f, 0.35f}, new float[] {0.46f, 0.30f});
		f.lathe(BRASS, 36, new float[] {-0.50f, 0.318f}, new float[] {-0.38f, 0.318f}).lathe(BRASS, 36, new float[] {0.14f, 0.318f}, new float[] {0.20f, 0.318f});
		for (int i = 0; i < 6; i++) {
			f.push().turn(0, 0, 60 * i).move(0, 0.325f, -0.12f).box(GUNMETAL, 0.045f, 0.028f, 0.22f, 0.012f).pop();
		}
		f.lathe(STEEL, 28, new float[] {0.44f, 0.27f}, new float[] {0.55f, 0.25f}, new float[] {0.55f, 0.19f});
		for (int i = 0; i < 4; i++) {
			f.push().turn(0, 0, 90 * i).move(0, 0.24f, 0.72f).box(STEEL, 0.03f, 0.025f, 0.19f, 0.01f).pop();
		}
		f.lathe(STEEL, 28, new float[] {0.88f, 0.20f}, new float[] {0.88f, 0.27f}, new float[] {0.96f, 0.25f}, new float[] {0.98f, 0f});
		// 안전핀
		f.push().move(0.30f, 0, 0.62f).turn(0, 90, 0).lathe(STEEL, 20, new float[] {-0.02f, 0.13f}, new float[] {0.02f, 0.13f}, new float[] {0.02f, 0.10f}, new float[] {-0.02f, 0.10f}, new float[] {-0.02f, 0.13f}).pop();
		flareBody = f.done();
		f = new Forge(1f).turn(-90, 0, 0);
		f.lit(THEME).lathe(DARK, 20, new float[] {0.56f, 0f}, new float[] {0.58f, 0.15f}, new float[] {0.84f, 0.15f}, new float[] {0.86f, 0f}).lathe(DARK, 36, new float[] {-0.76f, 0.354f}, new float[] {-0.72f, 0.354f});
		flareTip = f.lit(-1).done();
	}

	public static void drawFlare(Painter painter, Matrix4f m, int color, float power) {
		if (flareBody == null) {
			flare();
		}
		flareBody.draw(painter, m, color, color, power, 1);
		flareTip.draw(painter, m, color, color, power, 0);
	}
}
