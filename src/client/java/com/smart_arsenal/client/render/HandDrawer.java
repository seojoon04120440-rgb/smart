package com.smart_arsenal.client.render;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 플레이어 스킨으로 만든 1인칭 팔과 손가락. 단위 1 = 손 너비의 1/1.6. begin → forearm, finger → end 순서로 부른다. */
public final class HandDrawer {
	public static final int INDEX = 0, MIDDLE = 1, RING = 2, PINKY = 3, THUMB = 4;
	/** 스킨 1픽셀의 크기. */
	public static final float PX = 0.40f;
	private static final int SIDES = 8;
	private final Mesh mesh = new Mesh();

	public void begin() {
		mesh.vertices = 0;
	}

	public void end(Painter painter, Matrix4f base) {
		painter.draw(mesh, base, Painter.Texture.SKIN, 0xFFFFFF, 0f);
	}

	/** 손목에서 화면 밖까지. sleeve 는 스킨의 바깥 겹이다. */
	public void forearm(Vector3f end, Vector3f away, Vector3f across, Vector3f up, float width, int hand, boolean slim, boolean sleeve) {
		float w = width / 2 + (sleeve ? 0.09f : 0f), d = 2 * PX + (sleeve ? 0.09f : 0f), front = sleeve ? -0.09f : 0f;
		int px = slim ? 3 : 4, u0 = hand == 0 ? 40 : sleeve ? 48 : 32, v0 = hand == 0 ? (sleeve ? 32 : 16) : 48;
		// 몸쪽으로 두 번째 토막을 거꾸로 이어 화면 끝까지 닿게 한다
		for (int part = 0; part < 2; part++) {
			float from = part == 0 ? front : 12 * PX, to = part == 0 ? 12 * PX : 24 * PX;
			float va = v0 + (part == 0 ? 16 : 4), vb = v0 + (part == 0 ? 4 : 12);
			Vector3f[] ring = {corner(end, across, up, w, d), corner(end, across, up, -w, d), corner(end, across, up, -w, -d), corner(end, across, up, w, -d)};
			// 스킨 상자의 옆면 네 장: 오른쪽 4, 앞 px, 왼쪽 4, 뒤 px
			float[] us = {u0 + 4, u0 + 4 + px, u0 + 8 + px, u0 + 8 + 2 * px};
			float[] ends = {us[1], us[2], us[3], u0 + 4};
			Vector3f[] normals = {new Vector3f(up), new Vector3f(across).negate(), new Vector3f(up).negate(), new Vector3f(across)};
			for (int i = 0; i < 4; i++) {
				float ua = i == 3 ? u0 : us[i], ub = i == 3 ? u0 + 4 : ends[i];
				Vector3f a = ring[i], b = ring[(i + 1) % 4];
				quad(at(a, away, from), at(a, away, to), at(b, away, to), at(b, away, from), normals[i], ua, va, ub, vb);
			}
			if (part == 0) {
				quad(at(ring[0], away, from), at(ring[1], away, from), at(ring[2], away, from), at(ring[3], away, from), new Vector3f(away).negate(), u0 + 4 + px, v0, u0 + 4 + 2 * px, v0 + 4);
			}
		}
	}

	private static Vector3f corner(Vector3f c, Vector3f a, Vector3f b, float x, float y) {
		return new Vector3f(c).fma(x, a).fma(y, b);
	}

	private static Vector3f at(Vector3f p, Vector3f dir, float t) {
		return new Vector3f(p).fma(t, dir);
	}

	private void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f n, float u0, float v0, float u1, float v1) {
		// 바깥에서 볼 때 반시계가 되게 감는 방향을 맞춘다
		Vector3f face = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a));
		if (face.dot(n) >= 0) {
			put(a, n, u0, v0);
			put(b, n, u0, v1);
			put(c, n, u1, v1);
			put(d, n, u1, v0);
		} else {
			put(d, n, u1, v0);
			put(c, n, u1, v1);
			put(b, n, u0, v1);
			put(a, n, u0, v0);
		}
	}

	private void put(Vector3f p, Vector3f n, float u, float v) {
		mesh.vertex(p.x, p.y, p.z, n.x, n.y, n.z, u / 64f, v / 64f, 1f);
	}

	/** 두 마디 손가락. 뿌리와 끝이 정해지면 가운데 관절을 pole 쪽으로 굽힌다. */
	public void finger(Vector3f root, Vector3f tip, Vector3f pole, float l1, float l2, float r, int index, int hand, boolean slim) {
		Vector3f line = new Vector3f(tip).sub(root);
		float dist = Math.max(0.2f, line.length());
		line.div(dist);
		float reach = Math.min(dist, (l1 + l2) * 0.995f);
		float stretch = dist / reach;
		float along = (l1 * l1 - l2 * l2 + reach * reach) / (2 * reach);
		float bend = (float) Math.sqrt(Math.max(0f, l1 * l1 - along * along));
		Vector3f out = new Vector3f(pole).fma(-pole.dot(line), line);
		if (out.lengthSquared() < 1.0e-4f) {
			out.set(line.y, line.z, line.x);
		}
		out.normalize();
		Vector3f joint = new Vector3f(root).fma(along * stretch, line).fma(bend, out);
		float u = (hand == 0 ? 44 : 36) + Math.min(index, slim ? 2 : 3) + 0.5f, v = (hand == 0 ? 16 : 48) + 14.1f;
		if (index == THUMB) {
			u = (hand == 0 ? 44 : 36) + 1.5f;
			v += 0.6f;
		}
		segment(root, joint, r * 1.12f, r * 1.02f, u, v - 1.5f, v, true);
		segment(joint, tip, r * 1.02f, r * 0.86f, u, v, v + 1.0f, true);
	}

	private void segment(Vector3f a, Vector3f b, float ra, float rb, float u, float va, float vb, boolean cap) {
		Vector3f d = new Vector3f(b).sub(a).normalize();
		Vector3f x = Math.abs(d.y) < 0.9f ? new Vector3f(0, 1, 0).cross(d).normalize() : new Vector3f(1, 0, 0).cross(d).normalize();
		Vector3f y = new Vector3f(d).cross(x);
		int rings = cap ? 4 : 2;
		for (int k = 0; k < rings; k++) {
			float[] r0 = profile(k, rings, ra, rb, cap), r1 = profile(k + 1, rings, ra, rb, cap);
			for (int i = 0; i < SIDES; i++) {
				double t0 = Math.PI * 2 * i / SIDES, t1 = Math.PI * 2 * (i + 1) / SIDES;
				Vector3f n0 = new Vector3f(x).mul((float) Math.cos(t0)).fma((float) Math.sin(t0), y), n1 = new Vector3f(x).mul((float) Math.cos(t1)).fma((float) Math.sin(t1), y);
				float shade0 = va + (vb - va) * r0[2], shade1 = va + (vb - va) * r1[2];
				float du = 0.42f * (float) Math.cos(t0), dv = 0.42f * (float) Math.cos(t1);
				ringVertex(a, b, d, n0, r0, u + du, shade0);
				ringVertex(a, b, d, n1, r0, u + dv, shade0);
				ringVertex(a, b, d, n1, r1, u + dv, shade1);
				ringVertex(a, b, d, n0, r1, u + du, shade1);
			}
		}
	}

	/** 반지름, 끝으로 갈수록 눕는 법선, 길이 비율. 마지막 두 고리가 둥근 손끝이다. */
	private static float[] profile(int k, int rings, float ra, float rb, boolean cap) {
		if (!cap) {
			float t = k / (float) rings;
			return new float[] {ra + (rb - ra) * t + 0.02f * (float) Math.sin(t * Math.PI), 0f, t, 0f};
		}
		return switch (k) {
			case 0 -> new float[] {ra, 0f, 0f, 0f};
			case 1 -> new float[] {ra + (rb - ra) * 0.5f, 0f, 0.5f, 0f};
			case 2 -> new float[] {rb, 0.15f, 1f, -rb * 0.35f};
			case 3 -> new float[] {rb * 0.72f, 0.75f, 1f, rb * 0.30f};
			default -> new float[] {0f, 1.5f, 1f, rb * 0.55f};
		};
	}

	private void ringVertex(Vector3f a, Vector3f b, Vector3f d, Vector3f n, float[] r, float u, float v) {
		Vector3f p = new Vector3f(a).lerp(b, r[2]).fma(r[3], d).fma(r[0], n);
		Vector3f normal = new Vector3f(n).fma(r[1] * 1.6f, d).normalize();
		mesh.vertex(p.x, p.y, p.z, normal.x, normal.y, normal.z, u / 64f, v / 64f, 1f);
	}
}
