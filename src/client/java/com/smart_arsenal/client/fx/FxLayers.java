package com.smart_arsenal.client.fx;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

/** 빛 효과 전용 층: 양면, 깊이는 읽기만 한다. XRAY 는 벽 뒤에서도 보인다. */
public final class FxLayers extends RenderLayer {
	public static final RenderLayer GLOW = of("smart_arsenal_glow", MultiPhaseParameters.builder().program(LIGHTNING_PROGRAM).transparency(LIGHTNING_TRANSPARENCY).cull(DISABLE_CULLING).writeMaskState(COLOR_MASK).build(false));
	/** 밝은 하늘 앞에서도 색이 살아 있게 하는 반투명 밑칠. */
	public static final RenderLayer COLOR = of("smart_arsenal_color", MultiPhaseParameters.builder().program(LIGHTNING_PROGRAM).transparency(TRANSLUCENT_TRANSPARENCY).cull(DISABLE_CULLING).writeMaskState(COLOR_MASK).build(false));
	public static final RenderLayer GLOW_XRAY = of("smart_arsenal_glow_xray", MultiPhaseParameters.builder().program(LIGHTNING_PROGRAM).transparency(LIGHTNING_TRANSPARENCY).cull(DISABLE_CULLING).depthTest(ALWAYS_DEPTH_TEST).writeMaskState(COLOR_MASK).build(false));
	public static final RenderLayer COLOR_XRAY = of("smart_arsenal_color_xray", MultiPhaseParameters.builder().program(LIGHTNING_PROGRAM).transparency(TRANSLUCENT_TRANSPARENCY).cull(DISABLE_CULLING).depthTest(ALWAYS_DEPTH_TEST).writeMaskState(COLOR_MASK).build(false));

	/** 부드럽게 줄어드는 글자. */
	public static RenderLayer text(Identifier texture) {
		return RenderLayer.of("smart_arsenal_text", VertexFormats.POSITION_COLOR_TEXTURE_LIGHT, VertexFormat.DrawMode.QUADS, 256, false, true,
				MultiPhaseParameters.builder().program(TEXT_INTENSITY_PROGRAM).texture(new Texture(texture, true, false)).transparency(TRANSLUCENT_TRANSPARENCY).lightmap(ENABLE_LIGHTMAP).build(false));
	}

	private static RenderLayer of(String name, MultiPhaseParameters phases) {
		return RenderLayer.of(name, VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS, 131072, false, false, phases);
	}

	private FxLayers(String name, VertexFormat format, VertexFormat.DrawMode mode, int size, boolean crumbling, boolean translucent, Runnable begin, Runnable end) {
		super(name, format, mode, size, crumbling, translucent, begin, end);
	}
}
