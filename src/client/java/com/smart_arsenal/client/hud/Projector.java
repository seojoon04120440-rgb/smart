package com.smart_arsenal.client.hud;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** 월드 좌표 → 화면 좌표. 이번 프레임을 그린 행렬을 그대로 써서 흔들림까지 맞는다. */
public final class Projector {
	private static final Matrix4f VIEW = new Matrix4f(), PROJECTION = new Matrix4f();
	private static Vec3d camera = Vec3d.ZERO;
	private static float tanX = 1.24f, tanY = 0.70f;

	/** 화면 위의 한 점. depth 가 0 보다 작으면 등 뒤다. */
	public record Spot(float x, float y, float depth) {
	}

	private Projector() {
	}

	public static void capture(WorldRenderContext context) {
		VIEW.set(context.matrixStack().peek().getPositionMatrix());
		PROJECTION.set(context.projectionMatrix());
		camera = context.camera().getPos();
		tanX = 1f / Math.max(0.05f, Math.abs(PROJECTION.m00()));
		tanY = 1f / Math.max(0.05f, Math.abs(PROJECTION.m11()));
	}

	public static float tanX() {
		return tanX;
	}

	public static float tanY() {
		return tanY;
	}

	/** 카메라 좌표계: x 오른쪽, y 위, z- 앞. */
	public static Vector3f eye(Vec3d p) {
		return VIEW.transformPosition(new Vector3f((float) (p.x - camera.x), (float) (p.y - camera.y), (float) (p.z - camera.z)));
	}

	public static Spot at(Vec3d p) {
		Vector3f v = eye(p);
		Vector4f c = PROJECTION.transform(new Vector4f(v, 1f));
		var window = MinecraftClient.getInstance().getWindow();
		float w = Math.abs(c.w) < 1.0e-4f ? 1.0e-4f : c.w;
		return new Spot((c.x / w * 0.5f + 0.5f) * window.getScaledWidth(), (0.5f - c.y / w * 0.5f) * window.getScaledHeight(), -v.z);
	}
}
