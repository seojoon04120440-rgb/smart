package com.smart_arsenal.client.fx;

import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 빛 도형 그리기 도구. 좌표는 카메라 기준(카메라 = 원점)이다. */
public final class Glow {
	final VertexConsumer out;
	final Matrix4f view;
	/** true = 색 밑칠, false = 더하기 빛. 효과마다 두 번 불리고 각자 자기 몫만 그린다. */
	public final boolean base;
	/** true 면 하늘을 배경으로 해도 색이 남도록 밑칠을 진하게 한다. */
	public boolean rich;

	public Glow(VertexConsumer out, Matrix4f view, boolean base) {
		this.out = out;
		this.view = view;
		this.base = base;
	}

	void put(Vector3f p, int color, float alpha) {
		out.vertex(view, p.x, p.y, p.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, Math.max(0, Math.min(255, Math.round(alpha * 255)))).next();
	}

	/** 더하기 빛. 밝은 배경에서 하얗게 날아가지 않도록 같은 모양의 밑칠을 조금 깐다. */
	public void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int color, float aa, float ab, float ac, float ad) {
		float k = rich ? base ? 0.92f : 0.24f : base ? 0.45f : 0.80f;
		emit(a, b, c, d, color, aa * k, ab * k, ac * k, ad * k);
	}

	/** 색이 중요한 면. 밑칠이 주가 되고 빛은 거든다. */
	public void flat(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int color, float aa, float ab, float ac, float ad) {
		float k = base ? 0.92f : 0.34f;
		emit(a, b, c, d, color, aa * k, ab * k, ac * k, ad * k);
	}

	private void emit(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int color, float aa, float ab, float ac, float ad) {
		put(a, color, aa);
		put(b, color, ab);
		put(c, color, ac);
		put(d, color, ad);
	}

	/** 카메라를 보는 띠. 가운데가 밝고 양옆이 스러진다. */
	public void ribbon(Vector3f a, Vector3f b, float width, int color, float alphaA, float alphaB) {
		Vector3f dir = new Vector3f(b).sub(a), side = dir.cross(new Vector3f(a).add(b), new Vector3f());
		if (side.lengthSquared() < 1.0e-9f) {
			return;
		}
		side.normalize(width);
		Vector3f a1 = new Vector3f(a).add(side), b1 = new Vector3f(b).add(side), a2 = new Vector3f(a).sub(side), b2 = new Vector3f(b).sub(side);
		quad(a1, b1, b, a, color, 0f, 0f, alphaB, alphaA);
		quad(a, b, b2, a2, color, alphaA, alphaB, 0f, 0f);
	}

	/** u, v 평면 위의 고리. inner·outer 의 밝기를 따로 준다. */
	public void ring(Vector3f c, Vector3f u, Vector3f v, float inner, float outer, int color, float alphaIn, float alphaOut, int steps) {
		for (int i = 0; i < steps; i++) {
			double t0 = Math.PI * 2 * i / steps, t1 = Math.PI * 2 * (i + 1) / steps;
			quad(polar(c, u, v, t0, inner), polar(c, u, v, t0, outer), polar(c, u, v, t1, outer), polar(c, u, v, t1, inner), color, alphaIn, alphaOut, alphaOut, alphaIn);
		}
	}

	public static Vector3f polar(Vector3f c, Vector3f u, Vector3f v, double t, float r) {
		return new Vector3f(c).fma((float) Math.cos(t) * r, u).fma((float) Math.sin(t) * r, v);
	}
}
