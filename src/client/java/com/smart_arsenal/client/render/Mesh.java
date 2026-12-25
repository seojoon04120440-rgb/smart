package com.smart_arsenal.client.render;

import java.util.Arrays;
import org.joml.Matrix4f;

/** 사각형 메시. 정점 하나 = x y z nx ny nz u v 밝기 (9개). */
public final class Mesh {
	public static final int STRIDE = 9;
	public float[] data = new float[STRIDE * 64];
	public int vertices;

	public static float scale(Matrix4f m) {
		return (float) Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02());
	}

	public int quads() {
		return vertices / 4;
	}

	public Mesh vertex(float x, float y, float z, float nx, float ny, float nz, float u, float v, float shade) {
		int at = vertices * STRIDE;
		if (at + STRIDE > data.length) {
			data = Arrays.copyOf(data, data.length * 2);
		}
		data[at] = x;
		data[at + 1] = y;
		data[at + 2] = z;
		data[at + 3] = nx;
		data[at + 4] = ny;
		data[at + 5] = nz;
		data[at + 6] = u;
		data[at + 7] = v;
		data[at + 8] = shade;
		vertices++;
		return this;
	}

	/** 뒤집은 면을 덧붙여 양쪽에서 보이게 한다. */
	public Mesh both() {
		int n = vertices;
		for (int q = 0; q < n; q += 4) {
			for (int k = 3; k >= 0; k--) {
				int i = (q + k) * STRIDE;
				vertex(data[i], data[i + 1], data[i + 2], -data[i + 3], -data[i + 4], -data[i + 5], data[i + 6], data[i + 7], data[i + 8]);
			}
		}
		return this;
	}

	public Mesh trim() {
		data = Arrays.copyOf(data, vertices * STRIDE);
		return this;
	}

	public boolean isEmpty() {
		return vertices == 0;
	}
}
