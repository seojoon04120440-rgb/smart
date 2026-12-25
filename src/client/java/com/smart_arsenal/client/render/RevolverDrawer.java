package com.smart_arsenal.client.render;

import org.joml.Matrix4f;

/** 리볼버의 부품을 지금 상태대로 짜 맞춰 그린다. */
public final class RevolverDrawer {
	/** 화면에 보이는 총의 상태. */
	public static final class Look {
		/** 장전된 약실 수. 0번부터 비어 간다. */
		public int ammo = 6;
		/** 빛이 켜진 약실 수 (부팅 때 하나씩). */
		public float leds = 6;
		/** 0~1: 실린더 열림, 공이치기 젖힘, 방아쇠, 배출봉. */
		public float crane, hammer, trigger, eject;
		/** 실린더가 돌아간 각도. 60 = 약실 하나. */
		public float spin;
		/** 약실 뒤에서 보이는 탄: 0 없음 1 탄피 2 새 탄. */
		public int rounds = 2;
		/** 스피드로더가 실린더 뒤로 떨어진 거리. 음수면 그리지 않는다. */
		public float loader = -1;
		public int theme = 0x00F0FF, core = 0xC8D6E0;
		/** 장비의 빛 0~1, 열 0~1, 락온 수, 풀 싱크 정도. */
		public float power = 1, heat, gloss = 1;
		public int locks, coreType;
		/** 갈아 끼운 부품: 조준기, 냉각, 유도, 총구. 0~2. */
		public final int[] parts = new int[4];
		public float full, time;
		/** 뒤 화면을 그릴지. */
		public boolean screen = true;
	}

	private static final Mesh DIGIT = new Mesh();

	private RevolverDrawer() {
	}

	public static void draw(Painter painter, Matrix4f m, Look k, boolean fine) {
		RevolverMesh r = fine ? RevolverMesh.fine() : RevolverMesh.far();
		int theme = k.full > 0 ? mix(k.theme, 0xFFFFFF, 0.55f * k.full) : k.theme;
		r.body.draw(painter, m, theme, k.core, k.power, k.gloss);
		r.optics[k.parts[0]].draw(painter, m, theme, k.core, k.power, k.gloss);
		r.coolers[k.parts[1]].draw(painter, m, theme, k.core, k.power, k.gloss);
		r.guides[k.parts[2]].draw(painter, m, theme, k.core, k.power, k.gloss);
		r.muzzles[k.parts[3]].draw(painter, m, theme, k.core, k.power, k.gloss);
		r.vents.draw(painter, m, mix(theme, 0xFF3A18, Math.min(1, k.heat * 1.4f)), 0, Math.max(k.power * 0.55f, k.heat), 0);
		r.hammer.draw(painter, new Matrix4f(m).translate(0, -0.12f, 0.42f).rotateX((float) Math.toRadians(2 + 34 * k.hammer)), theme, k.core, 0, k.gloss);
		r.trigger.draw(painter, new Matrix4f(m).translate(0, -1.08f, -0.24f).rotateX((float) Math.toRadians(-22 * k.trigger)), theme, k.core, 0, k.gloss);

		Matrix4f crane = new Matrix4f(m).translate(RevolverMesh.CRANE_X, RevolverMesh.CRANE_Y, 0).rotateZ((float) Math.toRadians(96 * k.crane));
		r.crane.draw(painter, crane, theme, k.core, 0, k.gloss);
		Matrix4f cylinder = cylinder(m, k);
		r.cylinder.draw(painter, cylinder, theme, k.core, Math.max(0.12f, k.power), k.gloss);
		for (int i = 0; i < 6; i++) {
			Matrix4f chamber = new Matrix4f(cylinder).rotateZ((float) Math.toRadians(-60 * i));
			boolean loaded = i >= 6 - k.ammo;
			// 표시등: 장전된 약실만 켜진다. 부팅 중에는 하나씩 켜진다
			float on = loaded ? Math.max(0, Math.min(1, k.leds - i)) : 0;
			if (k.power > 0.02f) {
				r.led.draw(painter, chamber, theme, 0, on * k.power, 0);
			}
			if (k.crane > 0.02f || k.loader >= 0) {
				Matrix4f shell = new Matrix4f(chamber).translate(0, RevolverMesh.CIRCLE, 0);
				if (k.rounds > 0) {
					(k.rounds == 2 && loaded ? r.round : r.casing).draw(painter, shell.translate(0, 0, 0.42f * k.eject), theme, k.core, 0.9f, k.gloss);
				}
			}
		}
		r.star.draw(painter, new Matrix4f(cylinder).translate(0, 0, 0.42f * k.eject), theme, k.core, 0, k.gloss);
		if (k.loader >= 0) {
			loader(painter, new Matrix4f(cylinder).translate(0, 0, k.loader), k, r, k.loader > 0.03f);
		}
		if (k.power > 0.02f) {
			boolean window = k.parts[0] < 2;
			if (window) {
				r.glass.draw(painter, new Matrix4f(m).translate(0, RevolverMesh.SIGHT_Y, RevolverMesh.SIGHT_Z), theme, 0, 0.10f * k.power, 0);
			}
			if (fine) {
				if (window) {
					reticle(painter, new Matrix4f(m).translate(0, RevolverMesh.SIGHT_Y, RevolverMesh.SIGHT_Z + 0.004f), theme, k);
				}
				if (k.screen) {
					screen(painter, m, theme, k);
				}
			}
		}
	}

	/** 실린더의 자리. 탄피가 튀어나올 곳을 정할 때도 쓴다. */
	public static Matrix4f cylinder(Matrix4f m, Look k) {
		return new Matrix4f(m).translate(RevolverMesh.CRANE_X, RevolverMesh.CRANE_Y, 0).rotateZ((float) Math.toRadians(96 * k.crane)).translate(-RevolverMesh.CRANE_X, RevolverMesh.AXIS - RevolverMesh.CRANE_Y, 0).rotateZ((float) Math.toRadians(-k.spin));
	}

	/** 손에 든 스피드로더. */
	public static void loader(Painter painter, Matrix4f m, Look k, RevolverMesh r, boolean rounds) {
		r.loader.draw(painter, m, k.theme, k.core, 0.9f, k.gloss);
		if (rounds) {
			for (int i = 0; i < 6; i++) {
				r.round.draw(painter, new Matrix4f(m).rotateZ((float) Math.toRadians(-60 * i)).translate(0, RevolverMesh.CIRCLE, 0.02f), k.theme, k.core, 0.9f, k.gloss);
			}
		}
	}

	// ---- 빛으로 그리는 화면 -----------------------------------------------------------

	private static void bar(float x0, float y0, float x1, float y1, float w) {
		float dx = x1 - x0, dy = y1 - y0, l = (float) Math.max(1.0e-5, Math.hypot(dx, dy)), nx = -dy / l * w / 2, ny = dx / l * w / 2;
		DIGIT.vertex(x0 - nx, y0 - ny, 0, 0, 0, 1, 0.5f, 0.5f, 1).vertex(x1 - nx, y1 - ny, 0, 0, 0, 1, 0.5f, 0.5f, 1).vertex(x1 + nx, y1 + ny, 0, 0, 0, 1, 0.5f, 0.5f, 1).vertex(x0 + nx, y0 + ny, 0, 0, 0, 1, 0.5f, 0.5f, 1);
	}

	private static void arc(float r, float w, float from, float to) {
		int n = Math.max(2, (int) (Math.abs(to - from) / 14));
		for (int i = 0; i < n; i++) {
			double a = Math.toRadians(from + (to - from) * i / n), b = Math.toRadians(from + (to - from) * (i + 1) / n);
			bar((float) Math.cos(a) * r, (float) Math.sin(a) * r, (float) Math.cos(b) * r, (float) Math.sin(b) * r, w);
		}
	}

	private static void reticle(Painter painter, Matrix4f m, int theme, Look k) {
		DIGIT.vertices = 0;
		arc(0.085f, 0.008f, 20, 160);
		arc(0.085f, 0.008f, 200, 340);
		arc(0.012f, 0.012f, 0, 360);
		for (int i = 0; i < Math.min(6, k.locks); i++) {
			bar(-0.115f + i * 0.046f, -0.130f, -0.085f + i * 0.046f, -0.130f, 0.014f);
		}
		painter.draw(DIGIT, m, Painter.Texture.LIGHT, theme, 0.95f * k.power);
	}

	/** 일곱 획 숫자. 위, 오른위, 오른아래, 아래, 왼아래, 왼위, 가운데. */
	private static final int[] SEGMENTS = {0b0111111, 0b0000110, 0b1011011, 0b1001111, 0b1100110, 0b1101101, 0b1111101, 0b0000111, 0b1111111, 0b1101111};

	private static void digit(int n, float x, float y, float w, float h, float t) {
		int s = SEGMENTS[n];
		float g = t * 0.6f;
		float[][] seg = {{-w + g, h, w - g, h}, {w, h - g, w, g}, {w, -g, w, -h + g}, {-w + g, -h, w - g, -h}, {-w, -g, -w, -h + g}, {-w, h - g, -w, g}, {-w + g, 0, w - g, 0}};
		for (int i = 0; i < 7; i++) {
			if ((s >> i & 1) == 1) {
				bar(x + seg[i][0], y + seg[i][1], x + seg[i][2], y + seg[i][3], t);
			}
		}
	}

	/** 사수를 보는 작은 화면: 잔탄 숫자, 약실 여섯 칸, 열 막대. */
	private static void screen(Painter painter, Matrix4f m, int theme, Look k) {
		Matrix4f s = new Matrix4f(m).translate(0, RevolverMesh.SCREEN_Y, RevolverMesh.SCREEN_Z).rotateX((float) Math.toRadians(-34)).translate(-0.01f, 0, 0.0245f).scale(1.32f);
		DIGIT.vertices = 0;
		digit(k.ammo, -0.085f, 0.005f, 0.032f, 0.052f, 0.015f);
		for (int i = 0; i < 6; i++) {
			if (i < k.ammo) {
				bar(-0.018f + i * 0.026f, 0.020f, -0.018f + i * 0.026f, 0.058f, 0.014f);
			}
		}
		bar(-0.024f, -0.012f, 0.118f, -0.012f, 0.004f);
		painter.draw(DIGIT, s, Painter.Texture.LIGHT, mix(theme, 0xFFFFFF, 0.25f), k.power);
		DIGIT.vertices = 0;
		bar(-0.024f, -0.040f, -0.024f + 0.142f * Math.max(0.02f, k.heat), -0.040f, 0.022f);
		painter.draw(DIGIT, s, Painter.Texture.LIGHT, mix(theme, 0xFF3A18, Math.min(1, k.heat * 1.3f)), k.power);
	}

	public static int mix(int a, int b, float t) {
		t = Math.max(0, Math.min(1, t));
		int r = Math.round((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t), g = Math.round((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t), l = Math.round((a & 255) * (1 - t) + (b & 255) * t);
		return r << 16 | g << 8 | l;
	}
}
