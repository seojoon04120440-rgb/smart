package com.smart_arsenal.client.render;

import com.smart_arsenal.SmartArsenal;
import com.smart_arsenal.client.fx.FxLayers;
import java.util.Map;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

/** 메시를 게임 버퍼로 보낸다. 정점이 많아서 행렬 곱을 직접 풀어 쓴다. */
public final class GamePainter implements Painter {
	private static final Identifier GEAR = SmartArsenal.id("textures/entity/gear.png"), STEEL = SmartArsenal.id("textures/entity/steel.png"), LIGHT = SmartArsenal.id("textures/entity/light.png");
	private final VertexConsumerProvider consumers;
	private final int light, overlay;
	private final Identifier skin;
	private final float shine;
	/** 화면 좌표는 y 가 아래로 자란다. 바닐라처럼 조명 계산에서는 뒤집지 않은 법선을 쓴다. */
	private final float normalY;

	public GamePainter(VertexConsumerProvider consumers, int light, int overlay, Identifier skin, boolean gui) {
		this.normalY = gui ? -1f : 1f;
		this.consumers = consumers;
		this.light = light;
		this.overlay = overlay;
		this.skin = skin;
		// 어두운 곳에서는 반사광도 약해진다
		float level = Math.max(LightmapTextureManager.getBlockLightCoordinates(light), LightmapTextureManager.getSkyLightCoordinates(light)) / 15f;
		this.shine = 0.12f + 0.88f * level * level;
	}

	/** 우리 층마다 버퍼를 따로 준다. 없으면 층이 바뀔 때마다 게임이 그때까지 모은 것을 그려 버려서 그리기 명령이 수십 배로 는다. */
	public static void batch(Map<RenderLayer, BufferBuilder> buffers) {
		for (RenderLayer layer : new RenderLayer[] {RenderLayer.getEntityCutout(GEAR), RenderLayer.getEyes(STEEL), RenderLayer.getEyes(LIGHT), FxLayers.COLOR, FxLayers.GLOW, FxLayers.COLOR_XRAY, FxLayers.GLOW_XRAY}) {
			buffers.computeIfAbsent(layer, key -> new BufferBuilder(65536));
		}
	}

	private RenderLayer layer(Texture texture) {
		return switch (texture) {
			case GEAR -> RenderLayer.getEntityCutout(GEAR);
			case SKIN -> RenderLayer.getEntityCutoutNoCull(skin);
			case STEEL -> RenderLayer.getEyes(STEEL);
			case LIGHT -> RenderLayer.getEyes(LIGHT);
		};
	}

	@Override
	public void draw(Mesh mesh, Matrix4f m, Texture texture, int tint, float power) {
		float scale = Mesh.scale(m);
		if (mesh.isEmpty() || scale < 1.0e-6f) {
			return;
		}
		boolean steel = texture == Texture.STEEL, add = steel || texture == Texture.LIGHT;
		VertexConsumer out = consumers.getBuffer(layer(texture));
		float inv = 1f / scale;
		float a00 = m.m00(), a01 = m.m01(), a02 = m.m02(), a10 = m.m10(), a11 = m.m11(), a12 = m.m12(), a20 = m.m20(), a21 = m.m21(), a22 = m.m22(), a30 = m.m30(), a31 = m.m31(), a32 = m.m32();
		// 거울로 뒤집힌 자리(왼손잡이)는 도는 순서도 뒤집어야 겉면이 보인다. GUI 는 화면 행렬이 한 번 더 뒤집는다
		boolean mirrored = m.determinant3x3() < 0 ^ normalY < 0;
		float strength = steel ? power * shine : add ? power : 1f;
		float r = Math.min(1f, (tint >> 16 & 255) / 255f * strength), g = Math.min(1f, (tint >> 8 & 255) / 255f * strength), b = Math.min(1f, (tint & 255) / 255f * strength);
		float[] d = mesh.data;
		for (int i = 0; i < mesh.vertices; i++) {
			int k = (mirrored ? (i & ~3) + 3 - (i & 3) : i) * Mesh.STRIDE;
			float x = d[k], y = d[k + 1], z = d[k + 2], nx = d[k + 3], ny = d[k + 4], nz = d[k + 5], s = d[k + 8];
			float vx = (a00 * nx + a10 * ny + a20 * nz) * inv, vy = (a01 * nx + a11 * ny + a21 * nz) * inv * normalY, vz = (a02 * nx + a12 * ny + a22 * nz) * inv;
			out.vertex(a00 * x + a10 * y + a20 * z + a30, a01 * x + a11 * y + a21 * z + a31, a02 * x + a12 * y + a22 * z + a32, r * s, g * s, b * s, 1f, steel ? 0.5f + 0.49f * vx : d[k + 6], steel ? 0.5f - 0.49f * vy : d[k + 7], overlay, light, vx, vy, vz);
		}
	}
}
