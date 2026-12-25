package com.smart_arsenal.client.anim;

/** (시간, 값) 키프레임을 단조 3차 곡선으로 잇는다. 키마다 멈칫하지 않고, 값이 키를 넘어 튀지도 않는다. */
public final class Curve {
	private final float[] t, v, m;

	private Curve(float[] t, float[] v) {
		this.t = t;
		this.v = v;
		int n = t.length;
		m = new float[n];
		float[] d = new float[Math.max(1, n - 1)];
		for (int i = 0; i < n - 1; i++) {
			d[i] = (v[i + 1] - v[i]) / Math.max(1.0e-5f, t[i + 1] - t[i]);
		}
		for (int i = 1; i < n - 1; i++) {
			m[i] = d[i - 1] * d[i] <= 0 ? 0 : 2 * d[i - 1] * d[i] / (d[i - 1] + d[i]);
		}
	}

	public static Curve of(float... keys) {
		int n = keys.length / 2;
		float[] t = new float[n], v = new float[n];
		for (int i = 0; i < n; i++) {
			t[i] = keys[i * 2];
			v[i] = keys[i * 2 + 1];
		}
		return new Curve(t, v);
	}

	public float at(float x) {
		int n = t.length;
		if (x <= t[0]) {
			return v[0];
		}
		for (int i = 1; i < n; i++) {
			if (x <= t[i]) {
				float h = t[i] - t[i - 1], s = (x - t[i - 1]) / h, s2 = s * s, s3 = s2 * s;
				return (2 * s3 - 3 * s2 + 1) * v[i - 1] + (s3 - 2 * s2 + s) * h * m[i - 1] + (-2 * s3 + 3 * s2) * v[i] + (s3 - s2) * h * m[i];
			}
		}
		return v[n - 1];
	}
}
