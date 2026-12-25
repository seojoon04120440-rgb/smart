package com.smart_arsenal.client.render;

import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 총과 기어를 깎는 공작대. x 오른쪽, y 위, z- 가 앞(총구 쪽)이다.
 * 재질은 1024 그림판의 4x4 칸에서 가져오고, 겉면마다 금속 반사 메시를 함께 만든다.
 */
public final class Forge {
	/** 재질 칸. */
	public static final int GUNMETAL = 0, STEEL = 1, POLYMER = 2, GRIP = 3, BRASS = 4, COPPER = 5, CARBON = 6, DARK = 7, PANEL = 8, GLASS = 9, CERAMIC = 10, RUBBER = 11, DECAL = 12, EDGE = 13;
	/** 빛나는 면이 갈 곳: 스캔 모드 색 / 코어 색 / 흰빛. */
	public static final int THEME = 0, CORE = 1, WHITE = 2;

	/** 겉면, 은은한 반사, 센 반사, 금빛 반사. */
	public final Mesh base = new Mesh(), satin = new Mesh(), shine = new Mesh(), gilt = new Mesh();
	public final Mesh[] light = {new Mesh(), new Mesh(), new Mesh()};
	private final Matrix4f at = new Matrix4f();
	private final java.util.ArrayDeque<Matrix4f> saved = new java.util.ArrayDeque<>();
	private float shade = 1f;
	private int lit = -1;
	/** 둥근 면을 나누는 정도. 멀리서 쓰는 가벼운 모양은 0.5 쯤. */
	private final float detail;

	public Forge(float detail) {
		this.detail = detail;
	}

	public boolean fine() {
		return detail >= 0.99f;
	}

	private int round(int sides) {
		return sides <= 6 ? sides : Math.max(6, Math.round(sides * detail / 2f) * 2);
	}

	/** 작은 것은 면을 아낀다. */
	private int round(int sides, float r) {
		return sides <= 6 ? sides : round(Math.min(sides, 10 + Math.round(r * 90)));
	}

	// ---- 자리 --------------------------------------------------------------------

	public Forge push() {
		saved.push(new Matrix4f(at));
		return this;
	}

	public Forge pop() {
		at.set(saved.pop());
		return this;
	}

	public Forge reset() {
		at.identity();
		shade = 1f;
		lit = -1;
		return this;
	}

	public Forge move(float x, float y, float z) {
		at.translate(x, y, z);
		return this;
	}

	public Forge turn(float x, float y, float z) {
		at.rotateY(rad(y)).rotateX(rad(x)).rotateZ(rad(z));
		return this;
	}

	public Forge scale(float x, float y, float z) {
		at.scale(x, y, z);
		return this;
	}

	public Forge dark(float value) {
		shade = value;
		return this;
	}

	/** 지금부터 빚는 면은 빛난다. -1 이면 다시 보통 면. */
	public Forge lit(int channel) {
		lit = channel;
		return this;
	}

	public Forge done() {
		for (Mesh m : new Mesh[] {base, satin, shine, gilt, light[0], light[1], light[2]}) {
			m.trim();
		}
		return this;
	}

	private static float rad(float d) {
		return (float) Math.toRadians(d);
	}

	// ---- 그리기 -------------------------------------------------------------------

	/** @param theme 스캔 모드 색, core 코어 색, power 빛의 세기 0~1, gloss 반사의 세기 */
	public void draw(Painter painter, Matrix4f m, int theme, int core, float power, float gloss) {
		painter.draw(base, m, Painter.Texture.GEAR, 0xFFFFFF, 0f);
		if (gloss > 0f) {
			painter.draw(satin, m, Painter.Texture.STEEL, 0xDCE4F0, 0.16f * gloss);
			painter.draw(shine, m, Painter.Texture.STEEL, 0xEAF1FF, 0.55f * gloss);
			painter.draw(gilt, m, Painter.Texture.STEEL, 0xFFCF85, 0.70f * gloss);
		}
		if (power > 0.004f) {
			painter.draw(light[THEME], m, Painter.Texture.LIGHT, theme, power);
			painter.draw(light[CORE], m, Painter.Texture.LIGHT, core, power);
			painter.draw(light[WHITE], m, Painter.Texture.LIGHT, 0xFFFFFF, power);
		}
	}

	// ---- 정점 --------------------------------------------------------------------

	private static float fold(float t) {
		t = Math.abs(t) % 2f;
		return 0.015f + 0.97f * (t > 1f ? 2f - t : t);
	}

	private static float grain(int cell) {
		return cell == GRIP ? 1 / 2.0f : cell == CARBON ? 1 / 1.6f : cell == POLYMER || cell == RUBBER ? 1 / 2.5f : 1 / 4.2f;
	}

	/** uv 가 null 이면 법선이 향한 축으로 비추어 정한다. */
	private void put(int cell, Vector3f p, Vector3f n, Vector3f face, float[] uv) {
		Vector3f q = at.transformPosition(new Vector3f(p)), d = at.transformDirection(new Vector3f(n)).normalize();
		if (lit >= 0) {
			light[lit].vertex(q.x, q.y, q.z, d.x, d.y, d.z, 0.5f, 0.5f, shade);
			return;
		}
		float g = grain(cell), u, v;
		if (uv != null) {
			u = uv[0] * g;
			v = uv[1] * g;
		} else {
			float ax = Math.abs(face.x), ay = Math.abs(face.y), az = Math.abs(face.z);
			u = (az > ax && az > ay ? p.x + 0.7f : p.z) * g;
			v = (ay >= ax && ay >= az ? p.x + 0.7f : p.y + 1.3f) * g;
			if (cell == GRIP) {
				// 무늬 판 하나가 칸 하나에 통째로 들어가야 무늬가 접히지 않는다
				u = (p.z - 0.40f) * g;
				v = (-0.70f - p.y) * g;
			}
		}
		float s = shade, tu = (cell % 4 + fold(u)) / 4f, tv = (cell / 4 + fold(v)) / 4f;
		base.vertex(q.x, q.y, q.z, d.x, d.y, d.z, tu, tv, s);
		Mesh over = switch (cell) {
			case GUNMETAL, PANEL, CARBON, CERAMIC, EDGE -> satin;
			case STEEL, GLASS -> shine;
			case BRASS, COPPER -> gilt;
			default -> null;
		};
		if (over != null) {
			over.vertex(q.x, q.y, q.z, d.x, d.y, d.z, 0, 0, s);
		}
	}

	/** 바깥에서 볼 때 반시계 방향으로 a b c d. 거울로 뒤집힌 자리면 순서를 바꾼다. */
	private void quad(int cell, Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f na, Vector3f nb, Vector3f nc, Vector3f nd, float[][] uv) {
		Vector3f face = new Vector3f(na).add(nb).add(nc).add(nd);
		Vector3f[] p = {a, b, c, d}, n = {na, nb, nc, nd};
		Vector3f wind = new Vector3f(c).sub(a).cross(new Vector3f(d).sub(b));
		boolean flip = wind.dot(face) < 0 ^ at.determinant3x3() < 0;
		for (int i = 0; i < 4; i++) {
			int k = flip ? 3 - i : i;
			put(cell, p[k], n[k], face, uv == null ? null : uv[k]);
		}
	}

	private void flat(int cell, Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f n) {
		quad(cell, a, b, c, d, n, n, n, n, null);
	}

	/** 총몸의 깎인 모서리는 칠이 닳아 쇠가 드러난다. */
	private int worn(int cell) {
		return fine() && (cell == GUNMETAL || cell == PANEL) ? EDGE : cell;
	}

	private static Vector3f v(float x, float y, float z) {
		return new Vector3f(x, y, z);
	}

	// ---- 상자 --------------------------------------------------------------------

	public Forge box(int cell, float hx, float hy, float hz, float bevel) {
		return box(cell, hx, hy, hz, hx, hy, bevel);
	}

	/** 앞(z-) 단면이 hx hy, 뒤(z+) 단면이 bx by 인 상자. 모서리를 bevel 만큼 깎는다. */
	public Forge box(int cell, float hx, float hy, float hz, float bx, float by, float bevel) {
		float b = Math.min(bevel, 0.9f * Math.min(Math.min(Math.min(hx, hy), hz), Math.min(bx, by)));
		if (detail < 0.6f && bevel < 0.03f) {
			b = 0.0001f;
		}
		// 모서리마다 세 면 쪽으로 물러난 점 셋
		Vector3f[][] k = new Vector3f[8][3];
		for (int i = 0; i < 8; i++) {
			float sx = (i & 1) == 0 ? -1 : 1, sy = (i & 2) == 0 ? -1 : 1, sz = (i & 4) == 0 ? -1 : 1, x = sz < 0 ? hx : bx, y = sz < 0 ? hy : by;
			k[i][0] = v(sx * x, sy * (y - b), sz * (hz - b));
			k[i][1] = v(sx * (x - b), sy * y, sz * (hz - b));
			k[i][2] = v(sx * (x - b), sy * (y - b), sz * hz);
		}
		int[][] faces = {{0, 0, 2, 6, 4}, {0, 1, 3, 7, 5}, {1, 0, 1, 5, 4}, {1, 2, 3, 7, 6}, {2, 0, 1, 3, 2}, {2, 4, 5, 7, 6}};
		for (int[] f : faces) {
			Vector3f p = k[f[1]][f[0]], q = k[f[2]][f[0]], r = k[f[3]][f[0]], s = k[f[4]][f[0]];
			Vector3f n = new Vector3f(r).sub(p).cross(new Vector3f(s).sub(q)).normalize(), out = new Vector3f(p).add(q).add(r).add(s);
			if (n.get(f[0]) * out.get(f[0]) < 0) {
				n.negate();
			}
			flat(cell, p, q, r, s, n);
		}
		if (b < 0.001f) {
			return this;
		}
		for (int i = 0; i < 8; i++) {
			for (int axis = 0; axis < 3; axis++) {
				int j = i ^ 1 << axis, a1 = (axis + 1) % 3, a2 = (axis + 2) % 3;
				if (i < j) {
					Vector3f n = new Vector3f();
					n.setComponent(a1, (i >> a1 & 1) * 2 - 1);
					n.setComponent(a2, (i >> a2 & 1) * 2 - 1);
					flat(worn(cell), k[i][a1], k[j][a1], k[j][a2], k[i][a2], n.normalize());
				}
			}
			Vector3f n = v((i & 1) * 2 - 1, (i >> 1 & 1) * 2 - 1, (i >> 2 & 1) * 2 - 1).normalize();
			flat(worn(cell), k[i][0], k[i][1], k[i][2], k[i][2], n);
		}
		return this;
	}

	// ---- 판 ----------------------------------------------------------------------

	/**
	 * 옆모습(z, y)을 x 방향으로 밀어낸 판. 점의 셋째 값은 그 모서리를 둥글리는 반지름이다.
	 *
	 * @param half  두께의 반
	 * @param bevel 양 옆면 가장자리를 깎는 폭
	 */
	public Forge plate(int cell, float half, float bevel, float[]... outline) {
		List<float[]> p = rounded(outline);
		if (area(p) < 0) {
			java.util.Collections.reverse(p);
		}
		int n = p.size();
		if (detail < 0.6f && bevel < 0.03f) {
			bevel = 0;
		}
		List<float[]> in = bevel > 0 ? inset(p, bevel) : p;
		float wall = half - bevel;
		for (int i = 0; i < n; i++) {
			int j = (i + 1) % n;
			float[] a = p.get(i), b = p.get(j);
			Vector3f na = corner(p, i, j), nb = corner(p, j, i);
			quad(cell, v(wall, a[1], a[0]), v(-wall, a[1], a[0]), v(-wall, b[1], b[0]), v(wall, b[1], b[0]), na, na, nb, nb, null);
			if (bevel > 0) {
				float[] c = in.get(i), d = in.get(j);
				for (int s = -1; s <= 1; s += 2) {
					Vector3f ma = new Vector3f(na).add(s, 0, 0).normalize(), mb = new Vector3f(nb).add(s, 0, 0).normalize();
					quad(worn(cell), v(s * wall, a[1], a[0]), v(s * half, c[1], c[0]), v(s * half, d[1], d[0]), v(s * wall, b[1], b[0]), ma, ma, mb, mb, null);
				}
			}
		}
		for (int[] t : triangles(in)) {
			for (int s = -1; s <= 1; s += 2) {
				float[] a = in.get(t[0]), b = in.get(t[1]), c = in.get(t[2]);
				Vector3f x = v(s * half, c[1], c[0]);
				flat(cell, v(s * half, a[1], a[0]), v(s * half, b[1], b[0]), x, x, v(s, 0, 0));
			}
		}
		return this;
	}

	/** 꺾인 모서리는 각지게, 둥글린 모서리는 매끈하게 보이도록 법선을 고른다. */
	private static Vector3f corner(List<float[]> p, int i, int toward) {
		int n = p.size();
		boolean next = (i + 1) % n == toward;
		float[] here = p.get(i), a = p.get((i + n - 1) % n), b = p.get((i + 1) % n);
		float[] own = next ? normal(here, b) : normal(a, here), other = next ? normal(a, here) : normal(here, b);
		Vector3f out = v(0, own[1], own[0]);
		if (own[0] * other[0] + own[1] * other[1] > 0.80f) {
			out.add(0, other[1], other[0]).normalize();
		}
		return out;
	}

	/** 반시계(z 오른쪽, y 위)로 돈 윤곽의 바깥 법선 {z, y}. */
	private static float[] normal(float[] a, float[] b) {
		float dz = b[0] - a[0], dy = b[1] - a[1], l = (float) Math.sqrt(dz * dz + dy * dy);
		return l < 1.0e-6f ? new float[] {0, 1} : new float[] {dy / l, -dz / l};
	}

	private List<float[]> rounded(float[][] o) {
		List<float[]> out = new ArrayList<>();
		int n = o.length;
		for (int i = 0; i < n; i++) {
			float[] p = o[i], a = o[(i + n - 1) % n], b = o[(i + 1) % n];
			if (p.length < 3 || p[2] <= 0) {
				out.add(new float[] {p[0], p[1]});
				continue;
			}
			float la = dist(p, a), lb = dist(p, b), r = Math.min(p[2], 0.49f * Math.min(la, lb));
			int steps = Math.max(1, Math.round((r < 0.04f ? 2 : r < 0.09f ? 3 : 5) * detail));
			for (int k = 0; k <= steps; k++) {
				float t = k / (float) steps;
				float ax = p[0] + (a[0] - p[0]) / la * r, ay = p[1] + (a[1] - p[1]) / la * r, bx = p[0] + (b[0] - p[0]) / lb * r, by = p[1] + (b[1] - p[1]) / lb * r;
				out.add(new float[] {(1 - t) * (1 - t) * ax + 2 * t * (1 - t) * p[0] + t * t * bx, (1 - t) * (1 - t) * ay + 2 * t * (1 - t) * p[1] + t * t * by});
			}
		}
		return out;
	}

	private static float dist(float[] a, float[] b) {
		return (float) Math.max(1.0e-6, Math.hypot(a[0] - b[0], a[1] - b[1]));
	}

	private static float area(List<float[]> p) {
		float s = 0;
		for (int i = 0; i < p.size(); i++) {
			float[] a = p.get(i), b = p.get((i + 1) % p.size());
			s += a[0] * b[1] - b[0] * a[1];
		}
		return s / 2;
	}

	private static List<float[]> inset(List<float[]> p, float d) {
		List<float[]> out = new ArrayList<>();
		int n = p.size();
		for (int i = 0; i < n; i++) {
			float[] a = normal(p.get((i + n - 1) % n), p.get(i)), b = normal(p.get(i), p.get((i + 1) % n));
			float k = d / Math.max(0.45f, 1 + a[0] * b[0] + a[1] * b[1]);
			out.add(new float[] {p.get(i)[0] - (a[0] + b[0]) * k, p.get(i)[1] - (a[1] + b[1]) * k});
		}
		return out;
	}

	/** 귀 자르기. 오목한 윤곽도 된다. */
	private static List<int[]> triangles(List<float[]> p) {
		List<Integer> left = new ArrayList<>();
		for (int i = 0; i < p.size(); i++) {
			left.add(i);
		}
		List<int[]> out = new ArrayList<>();
		int guard = 0;
		while (left.size() > 2 && guard++ < 4000) {
			boolean cut = false;
			for (int i = 0; i < left.size(); i++) {
				int a = left.get((i + left.size() - 1) % left.size()), b = left.get(i), c = left.get((i + 1) % left.size());
				if (cross(p.get(a), p.get(b), p.get(c)) <= 1.0e-9f) {
					if (Math.abs(cross(p.get(a), p.get(b), p.get(c))) <= 1.0e-9f) {
						left.remove(i);
						cut = true;
						break;
					}
					continue;
				}
				boolean ear = true;
				for (int k : left) {
					if (k != a && k != b && k != c && cross(p.get(a), p.get(b), p.get(k)) > 0 && cross(p.get(b), p.get(c), p.get(k)) > 0 && cross(p.get(c), p.get(a), p.get(k)) > 0) {
						ear = false;
						break;
					}
				}
				if (ear) {
					out.add(new int[] {a, b, c});
					left.remove(i);
					cut = true;
					break;
				}
			}
			if (!cut) {
				break;
			}
		}
		return out;
	}

	private static float cross(float[] a, float[] b, float[] c) {
		return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
	}

	// ---- 돌려 깎기 -----------------------------------------------------------------

	/** z 축 둘레로 돌린 모양. profile = {z, 반지름} 을 앞에서 뒤로. 반지름이 0 이면 막힌 끝이다. */
	public Forge lathe(int cell, int sides, float[]... profile) {
		return lathe(cell, sides, 0, 360, profile);
	}

	/** 도는 범위를 정한 판. 각도는 오른쪽(x+)에서 시작해 위쪽으로 돈다. */
	public Forge lathe(int cell, int sides, float from, float to, float[]... profile) {
		float wide = 0;
		for (float[] r : profile) {
			wide = Math.max(wide, r[1]);
		}
		int n = to - from >= 360 ? round(sides, wide) : Math.max(2, Math.round(sides * detail));
		for (int k = 0; k + 1 < profile.length; k++) {
			float[] a = profile[k], b = profile[k + 1];
			float dz = b[0] - a[0], dr = b[1] - a[1], l = (float) Math.hypot(dz, dr);
			if (l < 1.0e-5f) {
				continue;
			}
			float[] own = {-dr / l, dz / l}, na = blend(own, k > 0 ? slope(profile[k - 1], a) : null), nb = blend(own, k + 2 < profile.length ? slope(b, profile[k + 2]) : null);
			for (int i = 0; i < n; i++) {
				double t0 = Math.toRadians(from + (to - from) * i / n), t1 = Math.toRadians(from + (to - from) * (i + 1) / n);
				float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
				float r = Math.max(a[1], b[1]), u0 = (float) (t0 * r), u1 = (float) (t1 * r);
				boolean cap = Math.abs(dr) > Math.abs(dz) * 2;
				float[][] uv = cap ? new float[][] {{c0 * a[1] + 1, s0 * a[1] + 1}, {c0 * b[1] + 1, s0 * b[1] + 1}, {c1 * b[1] + 1, s1 * b[1] + 1}, {c1 * a[1] + 1, s1 * a[1] + 1}} : new float[][] {{a[0], u0}, {b[0], u0}, {b[0], u1}, {a[0], u1}};
				quad(cell, v(c0 * a[1], s0 * a[1], a[0]), v(c0 * b[1], s0 * b[1], b[0]), v(c1 * b[1], s1 * b[1], b[0]), v(c1 * a[1], s1 * a[1], a[0]), v(c0 * na[1], s0 * na[1], na[0]), v(c0 * nb[1], s0 * nb[1], nb[0]),
						v(c1 * nb[1], s1 * nb[1], nb[0]), v(c1 * na[1], s1 * na[1], na[0]), uv);
			}
		}
		return this;
	}

	private static float[] slope(float[] a, float[] b) {
		float dz = b[0] - a[0], dr = b[1] - a[1], l = (float) Math.hypot(dz, dr);
		return l < 1.0e-5f ? null : new float[] {-dr / l, dz / l};
	}

	private static float[] blend(float[] own, float[] other) {
		if (other == null || own[0] * other[0] + own[1] * other[1] < 0.80f) {
			return own;
		}
		float x = own[0] + other[0], y = own[1] + other[1], l = (float) Math.hypot(x, y);
		return new float[] {x / l, y / l};
	}

	/** 홈이 파인 원통 (실린더 몸통). flutes 개의 홈이 z0~z1 사이에 depth 만큼 파인다. */
	public Forge fluted(int cell, int sides, float radius, float z0, float z1, int flutes, float depth, float wide, float phase) {
		int n = fine() ? sides : flutes * 6, rows = fine() ? 9 : 5;
		Vector3f[][] p = new Vector3f[n + 1][rows + 1];
		for (int i = 0; i <= n; i++) {
			double a = Math.PI * 2 * i / n;
			double off = Math.abs(((a * flutes / (Math.PI * 2) - phase) % 1 + 1.5) % 1 - 0.5) * 2;
			float dip = off < wide ? (float) Math.sqrt(1 - off * off / (wide * wide)) : 0;
			for (int j = 0; j <= rows; j++) {
				// 홈의 뒤쪽 끝은 숟가락처럼 둥글게 올라온다
				float t = j / (float) rows, deep = dip * depth * Math.min(1f, (float) Math.sqrt(Math.max(0, 1 - Math.pow(t, 5))));
				float r = radius - deep;
				p[i][j] = v((float) Math.cos(a) * r, (float) Math.sin(a) * r, z0 + (z1 - z0) * t);
			}
		}
		grid(cell, p, true, radius);
		// 앞면 테두리: 홈의 모양을 따라 안쪽 원까지 막는다
		float inner = radius - depth - 0.01f;
		Vector3f ahead = v(0, 0, -1);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
			flat(cell, p[i][0], p[i + 1][0], v((float) Math.cos(b) * inner, (float) Math.sin(b) * inner, z0), v((float) Math.cos(a) * inner, (float) Math.sin(a) * inner, z0), ahead);
		}
		return this;
	}

	/** 격자를 매끈한 면으로. 바깥은 축에서 먼 쪽이다. */
	private void grid(int cell, Vector3f[][] p, boolean wrap, float radius) {
		int n = p.length - 1, m = p[0].length - 1;
		Vector3f[][] nn = new Vector3f[n + 1][m + 1];
		for (int i = 0; i <= n; i++) {
			for (int j = 0; j <= m; j++) {
				Vector3f du = new Vector3f(p[i < n ? i + 1 : wrap ? 1 : n][j]).sub(p[i > 0 ? i - 1 : wrap ? n - 1 : 0][j]), dv = new Vector3f(p[i][Math.min(m, j + 1)]).sub(p[i][Math.max(0, j - 1)]);
				Vector3f out = du.cross(dv);
				nn[i][j] = out.lengthSquared() < 1.0e-14f ? v(0, 1, 0) : out.normalize();
			}
		}
		// 뒤집혀 있으면 바깥을 보게 한다
		Vector3f mid = new Vector3f();
		for (Vector3f[] row : p) {
			mid.add(row[m / 2]);
		}
		mid.div(n + 1);
		boolean flip = nn[0][m / 2].dot(new Vector3f(p[0][m / 2]).sub(mid)) < 0;
		if (flip) {
			for (Vector3f[] row : nn) {
				for (Vector3f q : row) {
					q.negate();
				}
			}
		}
		float around = (float) Math.PI * 2 * radius / n;
		for (int i = 0; i < n; i++) {
			float run = 0;
			for (int j = 0; j < m; j++) {
				float step = p[i][j].distance(p[i][j + 1]);
				quad(cell, p[i][j], p[i + 1][j], p[i + 1][j + 1], p[i][j + 1], nn[i][j], nn[i + 1][j], nn[i + 1][j + 1], nn[i][j + 1], new float[][] {{run, i * around}, {run, (i + 1) * around}, {run + step, (i + 1) * around}, {run + step, i * around}});
				run += step;
			}
		}
	}

	/**
	 * 단면을 이어 만든 몸통 (손잡이). sections = {x, y, z, 반폭, 반깊이, 기울기(도)}. 단면은 기울기만큼 x 축으로 누운 평면 위에 있다.
	 *
	 * @param square 2 = 타원, 클수록 네모
	 */
	public Forge hull(int cell, int sides, float square, boolean caps, float[]... sections) {
		int n = round(sides), m = sections.length - 1;
		Vector3f[][] p = new Vector3f[n + 1][m + 1];
		for (int j = 0; j <= m; j++) {
			float[] s = sections[j];
			float tilt = rad(s[5]), c = (float) Math.cos(tilt), d = (float) Math.sin(tilt);
			for (int i = 0; i <= n; i++) {
				double a = Math.PI * 2 * i / n;
				float ca = (float) Math.cos(a), sa = (float) Math.sin(a), k = (float) Math.pow(Math.pow(Math.abs(ca), square) + Math.pow(Math.abs(sa), square), -1.0 / square);
				float x = ca * k * s[3], z = sa * k * s[4];
				p[i][j] = v(s[0] + x, s[1] - z * d, s[2] + z * c);
			}
		}
		grid(cell, p, true, (sections[m / 2][3] + sections[m / 2][4]) / 2);
		if (caps) {
			for (int j = 0; j <= m; j += m) {
				Vector3f mid = v(sections[j][0], sections[j][1], sections[j][2]), out = new Vector3f(mid).sub(sections[j == 0 ? 1 : m - 1][0], sections[j == 0 ? 1 : m - 1][1], sections[j == 0 ? 1 : m - 1][2]).normalize();
				for (int i = 0; i < n; i++) {
					flat(cell, mid, p[i][j], p[i + 1][j], p[i + 1][j], out);
				}
			}
		}
		return this;
	}

	/** 굽은 관. 점들을 부드럽게 지난다. flat < 1 이면 x 방향 말고 두께를 눌러 띠처럼 만든다. */
	public Forge tube(int cell, int sides, float rx, float ry, float[]... points) {
		int n = round(sides), steps = (points.length - 1) * Math.max(1, Math.round(5 * detail));
		Vector3f[][] p = new Vector3f[n + 1][steps + 1];
		Vector3f last = null;
		for (int j = 0; j <= steps; j++) {
			float t = j / (float) steps * (points.length - 1);
			Vector3f c = along(points, t), d = along(points, Math.min(points.length - 1, t + 0.05f)).sub(along(points, Math.max(0, t - 0.05f))).normalize();
			Vector3f u = last == null ? Math.abs(d.x) > 0.9f ? v(0, 1, 0) : v(1, 0, 0) : new Vector3f(last);
			u.fma(-u.dot(d), d).normalize();
			last = u;
			Vector3f w = new Vector3f(d).cross(u);
			for (int i = 0; i <= n; i++) {
				double a = Math.PI * 2 * i / n;
				p[i][j] = new Vector3f(c).fma((float) Math.cos(a) * rx, u).fma((float) Math.sin(a) * ry, w);
			}
		}
		// 닫힌 끝
		grid(cell, p, true, Math.max(rx, ry));
		for (int j = 0; j <= steps; j += steps) {
			Vector3f mid = along(points, j == 0 ? 0 : points.length - 1), out = new Vector3f(mid).sub(along(points, j == 0 ? 0.1f : points.length - 1.1f)).normalize();
			for (int i = 0; i < n; i++) {
				flat(cell, mid, p[i][j], p[i + 1][j], p[i + 1][j], out);
			}
		}
		return this;
	}

	private static Vector3f along(float[][] p, float t) {
		int i = Math.min(p.length - 2, (int) t);
		float f = t - i;
		Vector3f out = new Vector3f();
		for (int k = 0; k < 3; k++) {
			float a = p[Math.max(0, i - 1)][k], b = p[i][k], c = p[i + 1][k], d = p[Math.min(p.length - 1, i + 2)][k];
			out.setComponent(k, 0.5f * (2 * b + (c - a) * f + (2 * a - 5 * b + 4 * c - d) * f * f + (3 * b - a - 3 * c + d) * f * f * f));
		}
		return out;
	}

	// ---- 평면 조각 ------------------------------------------------------------------

	/** 앞(z-)을 보는 얇은 네모. 뒤에서도 보이게 하려면 back 을 준다. */
	public Forge card(int cell, float hx, float hy, boolean back) {
		flat(cell, v(-hx, -hy, 0), v(hx, -hy, 0), v(hx, hy, 0), v(-hx, hy, 0), v(0, 0, back ? 1 : -1));
		return this;
	}

	/** 그림판의 글자 칸을 그대로 붙인다. u v 는 DECAL 칸 안의 0~1. x+ 를 보는 면이다. */
	public Forge decal(float hz, float hy, float u0, float v0, float u1, float v1) {
		// x+ 에서 볼 때 z- 가 오른쪽이다
		float[][] uv = {{u0, v1}, {u1, v1}, {u1, v0}, {u0, v0}};
		Vector3f[] p = {v(0, -hy, hz), v(0, -hy, -hz), v(0, hy, -hz), v(0, hy, hz)};
		boolean mirrored = at.determinant3x3() < 0;
		for (int i = 0; i < 4; i++) {
			int k = mirrored ? 3 - i : i;
			Vector3f q = at.transformPosition(new Vector3f(p[k])), d = at.transformDirection(v(1, 0, 0)).normalize();
			base.vertex(q.x, q.y, q.z, d.x, d.y, d.z, (DECAL % 4 + uv[k][0]) / 4f, (DECAL / 4 + uv[k][1]) / 4f, 1f);
		}
		return this;
	}
}
