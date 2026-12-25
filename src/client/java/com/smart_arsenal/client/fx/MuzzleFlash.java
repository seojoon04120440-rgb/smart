package com.smart_arsenal.client.fx;

import com.smart_arsenal.client.render.RevolverMesh;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.render.VertexConsumerProvider;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 총구 화염: 별 모양 불꽃과 앞으로 뻗는 혀, 짧은 충격 고리. 총에 붙어 함께 움직인다. */
public final class MuzzleFlash {
	private record Flash(float at, int color, float size, int seed) {
	}

	private static final Map<Integer, Flash> ALL = new HashMap<>();
	private static final float LIFE = 3.4f;

	private MuzzleFlash() {
	}

	public static void add(int player, float now, int color, float size) {
		ALL.put(player, new Flash(now, color, size, (int) (Math.random() * 1000)));
	}

	public static void clear() {
		ALL.clear();
	}

	public static void draw(int player, Matrix4f gun, VertexConsumerProvider consumers, float now) {
		Flash f = ALL.get(player);
		if (f == null) {
			return;
		}
		float t = (now - f.at) / LIFE;
		if (t < 0 || t >= 1) {
			ALL.remove(player);
			return;
		}
		float a = (1 - t) * (1 - t), grow = 0.55f + 0.75f * (float) Math.sqrt(t);
		for (boolean base : new boolean[] {true, false}) {
			Glow g = new Glow(consumers.getBuffer(base ? FxLayers.COLOR : FxLayers.GLOW), new Matrix4f(), base);
			Vector3f tip = at(gun, 0, 0, RevolverMesh.MUZZLE - 0.05f);
			for (int i = 0; i < 7; i++) {
				double angle = Math.PI * 2 * (i + (f.seed % 7) * 0.13) / 7;
				float len = f.size * grow * (1.0f + 0.7f * ((f.seed * (i + 3) * 31) % 10) / 10f);
				g.ribbon(tip, at(gun, (float) Math.cos(angle) * len, (float) Math.sin(angle) * len, RevolverMesh.MUZZLE - 0.3f - 0.5f * len), 0.030f * f.size * (1 - t * 0.6f), f.color, 0.95f * a, 0f);
			}
			// 앞으로 뻗는 혀와 흰 심
			Vector3f end = at(gun, 0, 0, RevolverMesh.MUZZLE - 2.6f * f.size * grow);
			g.ribbon(tip, end, 0.055f * f.size * (1 - t * 0.5f), f.color, a, 0f);
			g.ribbon(tip, at(gun, 0, 0, RevolverMesh.MUZZLE - 1.5f * f.size * grow), 0.030f * f.size * (1 - t), 0xFFFFFF, a, 0f);
			// 충격 고리
			Vector3f c = at(gun, 0, 0, RevolverMesh.MUZZLE - 0.5f), u = at(gun, 1, 0, RevolverMesh.MUZZLE - 0.5f).sub(c), v = at(gun, 0, 1, RevolverMesh.MUZZLE - 0.5f).sub(c);
			float r = (0.35f + 1.3f * (float) Math.sqrt(t)) * f.size;
			g.ring(c, u, v, r * 0.86f, r, f.color, 0f, 0.55f * a, 20);
			g.ring(c, u, v, 0f, 0.45f * f.size * (1 - t), 0xFFFFFF, 0.9f * a, 0f, 12);
		}
	}

	private static Vector3f at(Matrix4f m, float x, float y, float z) {
		return m.transformPosition(new Vector3f(x, y, z));
	}
}
