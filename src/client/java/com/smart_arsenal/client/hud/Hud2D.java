package com.smart_arsenal.client.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import com.smart_arsenal.SmartArsenal;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

/** 가는 선과 호를 매끈하게 그리는 붓. 좌표는 GUI 좌표이고 소수도 된다. begin 과 end 사이의 도형은 한 번에 그려진다. */
public final class Hud2D {
	private static final Style HUD = Style.EMPTY.withFont(SmartArsenal.id("hud")), TITLE = Style.EMPTY.withFont(SmartArsenal.id("title")), UI = Style.EMPTY.withFont(SmartArsenal.id("ui"));
	/** 글꼴마다 크기별로 다섯 벌이 있다 (tools/gen_fonts.py). 화면에 찍히는 크기에 가장 가까운 것을 쓴다. */
	private static final float[] STEPS = {1.5f, 2f, 3f, 4f, 6f};
	private static final java.util.Map<Style, Style[]> SIZED = java.util.Map.of(HUD, sized("hud"), TITLE, sized("title"), UI, sized("ui"));

	private static Style[] sized(String name) {
		Style[] out = new Style[STEPS.length];
		for (int i = 0; i < out.length; i++) {
			out[i] = Style.EMPTY.withFont(SmartArsenal.id(name + "_" + i));
		}
		return out;
	}
	private final DrawContext context;
	private final Matrix4f matrix;
	/** 가장자리를 흐리는 폭: 화면 한 점. */
	private final float soft;
	/** 전체 투명도. */
	public float alpha = 1f;
	private BufferBuilder buffer;

	public Hud2D(DrawContext context) {
		this.context = context;
		this.matrix = context.getMatrices().peek().getPositionMatrix();
		this.soft = (float) (1.0 / Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor()));
	}

	public DrawContext context() {
		return context;
	}

	public Hud2D begin() {
		// 먼저 쌓인 글자와 아이템을 내보내야 순서가 지켜진다
		context.draw();
		buffer = Tessellator.getInstance().getBuffer();
		buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
		return this;
	}

	public void end() {
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();
		RenderSystem.disableDepthTest();
		RenderSystem.setShader(GameRenderer::getPositionColorProgram);
		BufferRenderer.drawWithGlobalProgram(buffer.end());
		RenderSystem.enableCull();
		RenderSystem.enableDepthTest();
		buffer = null;
	}

	private void put(float x, float y, int color, float a) {
		buffer.vertex(matrix, x, y, 0).color(color >> 16 & 255, color >> 8 & 255, color & 255, Math.max(0, Math.min(255, Math.round(a * alpha * 255)))).next();
	}

	/** 네 점마다 투명도가 다른 면. */
	public void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int color, float a0, float a1, float a2, float a3) {
		put(x0, y0, color, a0);
		put(x1, y1, color, a1);
		put(x2, y2, color, a2);
		put(x3, y3, color, a3);
	}

	public void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int color, float a) {
		quad(x0, y0, x1, y1, x2, y2, x3, y3, color, a, a, a, a);
	}

	public void rect(float x, float y, float w, float h, int color, float a) {
		quad(x, y, x, y + h, x + w, y + h, x + w, y, color, a);
	}

	/** 위아래로 색이 스러지는 네모. */
	public void fade(float x, float y, float w, float h, int color, float top, float bottom) {
		quad(x, y, x, y + h, x + w, y + h, x + w, y, color, top, bottom, bottom, top);
	}

	public void line(float x0, float y0, float x1, float y1, float width, int color, float a) {
		line(x0, y0, x1, y1, width, color, a, a);
	}

	/** 양옆이 한 점 폭으로 스러지는 선. */
	public void line(float x0, float y0, float x1, float y1, float width, int color, float a0, float a1) {
		float dx = x1 - x0, dy = y1 - y0, l = (float) Math.sqrt(dx * dx + dy * dy);
		if (l < 1.0e-4f) {
			return;
		}
		float nx = -dy / l, ny = dx / l, in = Math.max(0, width / 2 - soft / 2), out = width / 2 + soft / 2;
		if (in > 0) {
			quad(x0 - nx * in, y0 - ny * in, x1 - nx * in, y1 - ny * in, x1 + nx * in, y1 + ny * in, x0 + nx * in, y0 + ny * in, color, a0, a1, a1, a0);
		}
		for (int s = -1; s <= 1; s += 2) {
			quad(x0 + nx * in * s, y0 + ny * in * s, x1 + nx * in * s, y1 + ny * in * s, x1 + nx * out * s, y1 + ny * out * s, x0 + nx * out * s, y0 + ny * out * s, color, a0, a1, 0, 0);
		}
	}

	/** 각도는 도, 0 = 오른쪽, 시계 방향. */
	public void arc(float cx, float cy, float r, float width, float from, float to, int color, float a) {
		int n = Math.max(2, (int) Math.ceil(Math.abs(to - from) / 360f * Math.max(16, r * 2.2f)));
		float in = r - width / 2, out = r + width / 2;
		for (int i = 0; i < n; i++) {
			double t0 = Math.toRadians(from + (to - from) * i / n), t1 = Math.toRadians(from + (to - from) * (i + 1) / n);
			float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
			quad(cx + c0 * in, cy + s0 * in, cx + c0 * out, cy + s0 * out, cx + c1 * out, cy + s1 * out, cx + c1 * in, cy + s1 * in, color, a);
			quad(cx + c0 * out, cy + s0 * out, cx + c0 * (out + soft), cy + s0 * (out + soft), cx + c1 * (out + soft), cy + s1 * (out + soft), cx + c1 * out, cy + s1 * out, color, a, 0, 0, a);
			quad(cx + c0 * in, cy + s0 * in, cx + c0 * (in - soft), cy + s0 * (in - soft), cx + c1 * (in - soft), cy + s1 * (in - soft), cx + c1 * in, cy + s1 * in, color, a, 0, 0, a);
		}
	}

	/** 부채꼴 면. */
	public void sector(float cx, float cy, float in, float out, float from, float to, int color, float aIn, float aOut) {
		int n = Math.max(3, (int) Math.ceil(Math.abs(to - from) / 8f));
		for (int i = 0; i < n; i++) {
			double t0 = Math.toRadians(from + (to - from) * i / n), t1 = Math.toRadians(from + (to - from) * (i + 1) / n);
			float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
			quad(cx + c0 * in, cy + s0 * in, cx + c0 * out, cy + s0 * out, cx + c1 * out, cy + s1 * out, cx + c1 * in, cy + s1 * in, color, aIn, aOut, aOut, aIn);
		}
	}

	/** 이어진 선. close 면 처음으로 돌아온다. */
	public void path(float width, int color, float a, boolean close, float... p) {
		int n = p.length / 2;
		for (int i = 0; i < (close ? n : n - 1); i++) {
			int j = (i + 1) % n;
			line(p[i * 2], p[i * 2 + 1], p[j * 2], p[j * 2 + 1], width, color, a);
		}
	}

	/** 볼록한 다각형을 채운다. */
	public void fill(int color, float a, float... p) {
		int n = p.length / 2;
		for (int i = 1; i + 1 < n; i++) {
			quad(p[0], p[1], p[i * 2], p[i * 2 + 1], p[i * 2 + 2], p[i * 2 + 3], p[i * 2 + 2], p[i * 2 + 3], color, a);
		}
	}

	/** 네 모서리를 딴 판의 꼭짓점. */
	public static float[] cut(float x, float y, float w, float h, float c) {
		return new float[] {x + c, y, x + w - c, y, x + w, y + c, x + w, y + h - c, x + w - c, y + h, x + c, y + h, x, y + h - c, x, y + c};
	}

	// ---- 글자 --------------------------------------------------------------------

	public static MutableText hud(String s) {
		return Text.literal(s).setStyle(HUD);
	}

	public static MutableText hud(Text t) {
		return t.copy().setStyle(HUD);
	}

	public static MutableText title(Text t) {
		return t.copy().setStyle(TITLE);
	}

	/** @param align 0 왼쪽 1 가운데 2 오른쪽 */
	public void text(Text text, float x, float y, float scale, int color, float a, int align) {
		int alphaByte = Math.round(Math.max(0, Math.min(1, a * alpha)) * 255);
		if (alphaByte < 5) {
			return;
		}
		text = fit(text, scale);
		var renderer = MinecraftClient.getInstance().textRenderer;
		float w = renderer.getWidth(text) * scale;
		var stack = context.getMatrices();
		stack.push();
		stack.translate(x - w * align / 2f, y, 0);
		stack.scale(scale, scale, 1);
		context.drawText(renderer, text, 0, 0, alphaByte << 24 | color, false);
		stack.pop();
	}

	/** 이 크기로 찍을 때 가장 또렷한 글꼴로 바꾼다. 글꼴을 정하지 않은 글은 화면용 한글 글꼴을 쓴다. */
	public Text fit(Text text, float scale) {
		Style[] styles = SIZED.getOrDefault(text.getStyle(), SIZED.get(UI));
		float need = scale / soft * context.getMatrices().peek().getPositionMatrix().getScale(new org.joml.Vector3f()).x * 0.9f;
		int i = 0;
		while (i < STEPS.length - 1 && STEPS[i] < need) {
			i++;
		}
		return text.copy().setStyle(styles[i]);
	}

	public static float width(Text text, float scale) {
		return MinecraftClient.getInstance().textRenderer.getWidth(text.copy().setStyle(SIZED.getOrDefault(text.getStyle(), SIZED.get(UI))[2])) * scale;
	}

	/** 폰트 파일의 아이콘 대신 쓰는 그림. */
	public void image(Identifier texture, float x, float y, float size, int color, float a) {
		var stack = context.getMatrices();
		context.draw();
		RenderSystem.enableBlend();
		RenderSystem.setShaderColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, Math.max(0, Math.min(1, a * alpha)));
		stack.push();
		stack.translate(x, y, 0);
		stack.scale(size / 64f, size / 64f, 1);
		context.drawTexture(texture, 0, 0, 0, 0, 64, 64, 64, 64);
		stack.pop();
		RenderSystem.setShaderColor(1, 1, 1, 1);
	}
}
