package com.smart_arsenal.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.smart_arsenal.client.ClientConfig;
import com.smart_arsenal.client.ClientState;
import com.smart_arsenal.client.Keys;
import com.smart_arsenal.client.SmartArsenalClient;
import com.smart_arsenal.client.hud.Hud2D;
import com.smart_arsenal.client.render.GamePainter;
import com.smart_arsenal.client.render.ItemRenderers;
import com.smart_arsenal.client.render.RevolverDrawer;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.RevolverData;
import com.smart_arsenal.item.SmartRevolverItem;
import com.smart_arsenal.progress.PartSlot;
import com.smart_arsenal.progress.Perk;
import com.smart_arsenal.progress.Profile;
import com.smart_arsenal.progress.Progress.Action;
import com.smart_arsenal.progress.Protocol;
import com.smart_arsenal.registry.ModItems;
import com.smart_arsenal.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.item.ItemStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/** 전술 메뉴: 프로토콜, 특전 회로, 무기고, 프리셋, 기록, 설정. 바꾸는 일은 모두 서버에 부탁하고, 화면은 받은 값만 보여 준다. */
public class TacticalMenuScreen extends Screen {
	private enum Tab {
		PROTOCOL, PERKS, ARMORY, PRESETS, RECORDS, SETTINGS
	}

	/** 누를 수 있는 자리. 매 프레임 새로 만든다. */
	private record Zone(float x, float y, float w, float h, Consumer<Float> click, boolean drag) {
		boolean has(float px, float py) {
			return px >= x && px < x + w && py >= y && py < y + h;
		}
	}

	private static final float W = 480, H = 270;
	private static final int INK = 0xDCE8F2, DIM = 0x7F90A2, BACK = 0x070A10, GOLD = 0xFFC53D;
	private static Tab tab = Tab.PROTOCOL;
	private static Perk chosen = Perk.REFLEX_SNAP;
	private static int slot, option;
	private final List<Zone> zones = new ArrayList<>();
	private Zone held;
	private float scale = 1, left, top, mx, my, open, tabAt, spinYaw = -58, spinPitch = 12, time;
	private boolean turning;
	private Hud2D g;

	public TacticalMenuScreen() {
		super(Text.translatable("screen.smart_arsenal.menu"));
	}

	/** 화면 캡처와 시험용. */
	public static void open(int index) {
		tab = Tab.values()[Math.floorMod(index, Tab.values().length)];
	}

	@Override
	protected void init() {
		// 무기고는 지금 끼운 부품을 고른 채로 연다
		option = profile().fitted[slot];
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	private static Profile profile() {
		return ClientState.profile;
	}

	private static Text tr(String key, Object... args) {
		return Text.translatable("menu.smart_arsenal." + key, args);
	}

	/** 테마 색을 글자로 쓸 때: 보라색도 어두운 바탕에서 읽힌다. */
	private static int ink(int color) {
		return RevolverDrawer.mix(color, 0xFFFFFF, 0.42f);
	}

	private static float ease(float t) {
		t = MathHelper.clamp(t, 0, 1);
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	// ---- 틀 ----------------------------------------------------------------------

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		open = Math.min(1, open + delta * 0.14f);
		tabAt = Math.min(1, tabAt + delta * 0.16f);
		time += delta;
		scale = Math.min(width / W, height / H);
		left = (width - W * scale) / 2;
		top = (height - H * scale) / 2;
		mx = (mouseX - left) / scale;
		my = (mouseY - top) / scale;
		zones.clear();
		int color = profile().protocol == Protocol.NONE ? ClientState.lens().isEmpty() ? 0x9FB4C4 : ClientState.mode().color : profile().protocol.color, bright = profile().protocol.bright;
		Hud2D full = new Hud2D(context);
		background(full, color);
		context.getMatrices().push();
		context.getMatrices().translate(left, top, 0);
		context.getMatrices().scale(scale, scale, 1);
		g = new Hud2D(context);
		g.alpha = ease(open);
		header(color);
		g.alpha = ease(open) * ease(tabAt);
		context.getMatrices().push();
		context.getMatrices().translate((1 - ease(tabAt)) * 10, 0, 0);
		g = copy(context, g.alpha);
		switch (tab) {
			case PROTOCOL -> protocols();
			case PERKS -> perks();
			case ARMORY -> armory(context, color);
			case PRESETS -> presets(color);
			case RECORDS -> records(color);
			case SETTINGS -> settings(color);
		}
		context.getMatrices().pop();
		context.getMatrices().pop();
	}

	private static Hud2D copy(DrawContext context, float alpha) {
		Hud2D out = new Hud2D(context);
		out.alpha = alpha;
		return out;
	}

	private void background(Hud2D b, int color) {
		float a = ease(open);
		b.begin();
		b.fade(0, 0, width, height, BACK, 0.93f * a, 0.97f * a);
		// 아래에서 번지는 프로토콜 색과, 천천히 흐르는 격자
		b.fade(0, height * 0.55f, width, height * 0.45f, color, 0f, 0.10f * a);
		b.fade(0, 0, width, height * 0.18f, color, 0.07f * a, 0f);
		float cell = 22, shift = (time * 0.12f) % cell;
		for (float x = shift; x < width; x += cell) {
			b.line(x, 0, x, height, 0.4f, color, 0.045f * a);
		}
		for (float y = shift; y < height; y += cell) {
			b.line(0, y, width, y, 0.4f, color, 0.045f * a);
		}
		float scan = (time * 1.4f) % (height + 80) - 40;
		b.fade(0, scan, width, 26, color, 0f, 0.045f * a);
		b.end();
	}

	private void header(int color) {
		g.text(Hud2D.title(Text.literal("SMART ARSENAL")), 14, 9, 1.25f, INK, 1, 0);
		g.text(Hud2D.hud("TACTICAL LINK // " + (profile().protocol == Protocol.NONE ? "STANDBY" : profile().protocol.name())), 14, 24, 0.65f, ink(color), 0.9f, 0);
		// TP 와 다음 TP 까지의 점수
		g.text(Hud2D.title(Text.literal(profile().tp + " TP")), W - 14, 9, 1.25f, GOLD, 1, 2);
		float bar = 70, part = profile().points / 12f;
		g.begin();
		g.rect(W - 14 - bar, 25, bar, 2, 0x1A222D, 1);
		g.rect(W - 14 - bar, 25, bar * Math.min(1, part), 2, GOLD, 0.95f);
		g.line(14, 36, W - 14, 36, 0.6f, color, 0.45f);
		float w = 66, x0 = (W - w * Tab.values().length) / 2;
		for (Tab t : Tab.values()) {
			float x = x0 + t.ordinal() * w;
			boolean on = t == tab, over = hover(x, 38, w - 4, 15);
			g.fill(color, on ? 0.22f : over ? 0.12f : 0.04f, x + 4, 38, x + w - 4, 38, x + w - 8, 53, x, 53);
			g.line(x, 53, x + w - 8, 53, on ? 1.4f : 0.5f, color, on ? 1f : 0.35f);
			zone(x, 38, w - 4, 15, v -> {
				if (tab != t) {
					tab = t;
					tabAt = 0;
					click(1f);
				}
			});
		}
		g.end();
		for (Tab t : Tab.values()) {
			g.text(tr("tab." + t.name().toLowerCase(java.util.Locale.ROOT)), x0 + t.ordinal() * w + (w - 6) / 2, 42, 0.8f, t == tab ? 0xFFFFFF : DIM, 1, 1);
		}
	}

	private boolean hover(float x, float y, float w, float h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private void zone(float x, float y, float w, float h, Consumer<Float> click) {
		zones.add(new Zone(x, y, w, h, click, false));
	}

	private void click(float pitch) {
		client.player.playSound(ModSounds.REVOLVER_LOCK_BEEP, 0.3f, pitch);
	}

	/** 모서리를 딴 판. */
	private void panel(float x, float y, float w, float h, int color, float fill, float edge) {
		float[] p = Hud2D.cut(x, y, w, h, 6);
		g.fill(0x0C1119, 0.82f, p);
		g.fill(color, fill, p);
		g.path(0.8f, color, edge, true, p);
	}

	/** 누르는 단추. 글자는 나중에 그리도록 목록에 넣는다. */
	private void button(float x, float y, float w, float h, int color, boolean enabled, Text text, List<Runnable> later, Runnable run) {
		boolean over = enabled && hover(x, y, w, h);
		float[] p = Hud2D.cut(x, y, w, h, 3.5f);
		g.fill(color, enabled ? over ? 0.45f : 0.20f : 0.05f, p);
		g.path(0.8f, color, enabled ? 1f : 0.3f, true, p);
		later.add(() -> g.text(text, x + w / 2, y + h / 2 - 3.4f, 0.8f, enabled ? 0xFFFFFF : DIM, 1, 1));
		if (enabled) {
			zone(x, y, w, h, v -> run.run());
		}
	}

	private void paragraph(Text text, float x, float y, float w, float s, int color, float a) {
		int alpha = Math.round(255 * a * g.alpha);
		if (alpha < 6) {
			return;
		}
		var stack = g.context().getMatrices();
		stack.push();
		stack.translate(x, y, 0);
		stack.scale(s, s, 1);
		int row = 0;
		for (OrderedText line : textRenderer.wrapLines(g.fit(text, s), Math.round(w / s))) {
			g.context().drawText(textRenderer, line, 0, row++ * 12, alpha << 24 | color, false);
		}
		stack.pop();
	}

	// ---- 프로토콜 -------------------------------------------------------------------

	private void protocols() {
		List<Runnable> later = new ArrayList<>();
		float w = 142, h = 168, gap = 9, x0 = (W - w * 3 - gap * 2) / 2, y = 64;
		g.begin();
		for (int i = 1; i <= 3; i++) {
			Protocol p = Protocol.byId(i);
			float x = x0 + (i - 1) * (w + gap);
			boolean on = profile().protocol == p, over = hover(x, y, w, h);
			panel(x, y, w, h, p.color, on ? 0.16f : over ? 0.09f : 0.03f, on ? 1f : over ? 0.8f : 0.4f);
			if (on) {
				// 고른 카드: 테두리를 도는 빛
				float t = (time * 0.012f) % 1;
				g.line(x + 8 + (w - 40) * t, y, x + 32 + (w - 40) * t, y, 2f, 0xFFFFFF, 0f, 0.9f);
				g.line(x + w - 8 - (w - 40) * t, y + h, x + w - 32 - (w - 40) * t, y + h, 2f, 0xFFFFFF, 0f, 0.9f);
			}
			g.arc(x + w / 2, y + 38, 25, 0.8f, time * 1.2f, time * 1.2f + 250, p.color, on ? 0.9f : 0.35f);
			g.line(x + 14, y + 86, x + w - 14, y + 86, 0.5f, p.color, 0.5f);
			for (int k = 0; k < 3; k++) {
				float ly = y + 111 + k * 18;
				g.fill(p.color, 0.95f, x + 11, ly + 1, x + 14, ly + 3, x + 11, ly + 5);
			}
			zone(x, y, w, h, v -> {
				if (profile().protocol != p) {
					SmartArsenalClient.progress(Action.PROTOCOL, p.ordinal(), 0);
				}
			});
			later.add(() -> {
				g.image(Icons.protocol(p), x + w / 2 - 17, y + 21, 34, p.bright, on || over ? 1f : 0.75f);
				g.text(Hud2D.title(Text.literal(p.name())), x + w / 2, y + 68, 1.2f, p.bright, 1, 1);
				paragraph(tr("protocol." + p.key() + ".role"), x + 12, y + 91, w - 24, 0.75f, INK, 0.95f);
				for (int k = 0; k < 3; k++) {
					paragraph(tr("protocol." + p.key() + "." + (k + 1)), x + 17, y + 110 + k * 18, w - 26, 0.7f, 0xB9C7D4, 0.95f);
				}
			});
		}
		boolean none = profile().protocol == Protocol.NONE;
		button(W / 2 - 60, 240, 120, 15, Protocol.NONE.color, !none, tr(none ? "protocol.none" : "protocol.clear"), later, () -> SmartArsenalClient.progress(Action.PROTOCOL, 0, 0));
		g.end();
		later.forEach(Runnable::run);
		g.text(tr("protocol.key", Keys.PROTOCOL.label()), W - 14, 246, 0.7f, DIM, 1, 2);
	}

	// ---- 특전 회로 ------------------------------------------------------------------

	private static float nodeX(Perk p) {
		return 62 + p.branch * 92 + (p.tier % 2 == 0 ? 0 : p.branch == 1 ? 0 : p.branch == 0 ? 10 : -10);
	}

	private static float nodeY(Perk p) {
		return 203 - p.tier * 40;
	}

	private void perks() {
		Profile profile = profile();
		List<Runnable> later = new ArrayList<>();
		g.begin();
		// 갈래마다 바닥의 단자에서 위로 올라가는 두 줄 배선
		for (Perk p : Perk.values()) {
			Protocol branch = p.protocol();
			Perk before = p.before();
			boolean live = before == null || profile.unlocked(before), lit = profile.unlocked(p);
			float x1 = nodeX(p), y1 = nodeY(p) + 14, x0 = before == null ? 62 + p.branch * 92 : nodeX(before), y0 = before == null ? 221 : nodeY(before) - 14, mid = (y0 + y1) / 2;
			for (int k = -1; k <= 1; k++) {
				float o = k * 2.2f, a = lit ? 0.95f : live ? 0.45f : 0.14f;
				g.path(0.7f, branch.color, a, false, x0 + o, y0, x0 + o, mid + (x1 > x0 ? o : -o), x1 + o, mid + (x1 > x0 ? o : -o), x1 + o, y1);
			}
			if (lit) {
				// 전류가 흐른다
				float t = (time * 0.03f + p.ordinal() * 0.37f) % 1, y = MathHelper.lerp(t, y0, y1), x = y > mid ? x0 : x1;
				g.fill(0xFFFFFF, 0.9f, x - 1.4f, y, x, y - 3, x + 1.4f, y, x, y + 3);
			}
		}
		for (int b = 0; b < 3; b++) {
			Protocol p = Protocol.byId(b + 1);
			float x = 62 + b * 92;
			panel(x - 34, 221, 68, 13, p.color, profile.protocol == p ? 0.35f : 0.08f, profile.protocol == p ? 1f : 0.5f);
			later.add(() -> g.text(Hud2D.title(Text.literal(p.name())), x, 223.5f, 0.75f, p.bright, 1, 1));
		}
		for (Perk p : Perk.values()) {
			Protocol branch = p.protocol();
			float x = nodeX(p), y = nodeY(p), r = p.tier == 3 ? 15 : 13;
			boolean open = profile.unlocked(p), on = profile.has(p), over = hover(x - r, y - r, r * 2, r * 2), can = !open && profile.tp >= p.cost && (p.before() == null || profile.unlocked(p.before()));
			int color = branch.color;
			float edge = open ? 1f : can ? 0.75f + 0.25f * MathHelper.sin(time * 0.25f) : 0.32f;
			// 맨 위층은 마름모, 나머지는 모서리를 딴 네모
			float[] shape = p.tier == 3 ? new float[] {x, y - r * 1.25f, x + r * 1.25f, y, x, y + r * 1.25f, x - r * 1.25f, y} : Hud2D.cut(x - r, y - r, r * 2, r * 2, 5);
			g.fill(0x0C1119, 0.96f, shape);
			g.fill(color, on ? 0.55f : open ? 0.20f : over ? 0.12f : 0.04f, shape);
			if (on) {
				g.sector(x, y, r * 0.8f, r * 1.9f, 0, 360, color, 0.20f, 0f);
			}
			g.path(p == chosen ? 1.8f : 1f, p == chosen ? 0xFFFFFF : color, edge, true, shape);
			zone(x - r, y - r, r * 2, r * 2, v -> {
				if (chosen == p && profile().unlocked(p)) {
					SmartArsenalClient.progress(profile().has(p) ? Action.REMOVE_PERK : Action.EQUIP_PERK, p.ordinal(), 0);
				} else {
					chosen = p;
				}
				click(1.15f);
			});
			later.add(() -> {
				g.image(Icons.perk(p), x - 9, y - 9, 18, open ? 0xFFFFFF : color, open ? 1f : can ? 0.8f : 0.4f);
				if (!open) {
					g.text(Hud2D.hud(p.cost + " TP"), x + r + 3, y - 3, 0.6f, can ? GOLD : DIM, 1, 0);
				}
			});
		}
		// 장착 칸
		for (int i = 0; i < Profile.MAX_SLOTS; i++) {
			float x = 40 + i * 26, y = 239;
			boolean have = i < profile.slots;
			Perk p = i < profile.equipped.size() ? profile.equipped.get(i) : null;
			int color = p == null ? DIM : p.protocol().color;
			float[] shape = Hud2D.cut(x, y, 22, 22, 4);
			g.fill(0x0C1119, 0.9f, shape);
			g.fill(color, p == null ? 0.04f : 0.35f, shape);
			g.path(0.8f, color, have ? 0.9f : 0.3f, true, shape);
			int index = i;
			if (p != null) {
				later.add(() -> g.image(Icons.perk(p), x + 3, y + 3, 16, 0xFFFFFF, 1));
				zone(x, y, 22, 22, v -> {
					chosen = p;
					SmartArsenalClient.progress(Action.REMOVE_PERK, p.ordinal(), 0);
				});
			} else if (!have) {
				int cost = Profile.SLOT_COST[index - Profile.BASE_SLOTS];
				boolean can = index == profile.slots && profile.tp >= cost;
				later.add(() -> g.text(Hud2D.hud(cost + "TP"), x + 11, y + 8, 0.6f, can ? GOLD : DIM, 1, 1));
				if (can) {
					zone(x, y, 22, 22, v -> SmartArsenalClient.progress(Action.UNLOCK_SLOT, 0, 0));
				}
			}
		}
		// 오른쪽: 고른 특전의 설명
		float x = 316, y = 62, w = 150, h = 198;
		Protocol branch = chosen.protocol();
		panel(x, y, w, h, branch.color, 0.05f, 0.6f);
		g.line(x + 10, y + 50, x + w - 10, y + 50, 0.5f, branch.color, 0.5f);
		boolean open = profile.unlocked(chosen), on = profile.has(chosen), ready = chosen.before() == null || profile.unlocked(chosen.before());
		if (open) {
			boolean room = on || profile.equipped.size() < profile.slots;
			button(x + 12, y + h - 24, w - 24, 16, branch.color, room, tr(on ? "perk.remove" : room ? "perk.equip" : "perk.full"), later, () -> SmartArsenalClient.progress(profile().has(chosen) ? Action.REMOVE_PERK : Action.EQUIP_PERK, chosen.ordinal(), 0));
		} else {
			button(x + 12, y + h - 24, w - 24, 16, GOLD, ready && profile.tp >= chosen.cost, ready ? tr("perk.unlock", chosen.cost) : tr("perk.locked"), later, () -> SmartArsenalClient.progress(Action.UNLOCK_PERK, chosen.ordinal(), 0));
		}
		later.add(() -> {
			g.image(Icons.perk(chosen), x + 10, y + 9, 32, branch.bright, 1);
			g.text(Hud2D.title(Text.literal(chosen.name().replace('_', ' '))), x + 48, y + 12, 0.9f, branch.bright, 1, 0);
			g.text(tr("perk." + chosen.key() + ".name"), x + 48, y + 26, 0.8f, INK, 1, 0);
			paragraph(tr("perk." + chosen.key() + ".text"), x + 11, y + 57, w - 22, 0.78f, 0xC8D4E0, 1);
			g.text(tr("perk.synergy"), x + 11, y + 118, 0.7f, GOLD, 1, 0);
			paragraph(tr("perk." + chosen.key() + ".synergy"), x + 11, y + 128, w - 22, 0.74f, 0xB9C7D4, 1);
		});
		g.end();
		later.forEach(Runnable::run);
		g.text(tr("perk.slots", profile.equipped.size(), profile.slots), 14, 246, 0.65f, DIM, 1, 0);
	}

	// ---- 무기고 --------------------------------------------------------------------

	private void armory(DrawContext context, int color) {
		Profile profile = profile();
		ItemStack gun = SmartRevolverItem.isHeld(client.player) ? client.player.getMainHandStack() : ItemStack.EMPTY;
		CoreType core = gun.isEmpty() ? CoreType.NONE : RevolverData.core(gun);
		List<Runnable> later = new ArrayList<>();
		g.begin();
		for (PartSlot s : PartSlot.values()) {
			float y = 62 + s.ordinal() * 40;
			later.add(() -> g.text(tr("part." + s.key()), 14, y, 0.75f, ink(color), 1, 0));
			for (int i = 0; i < PartSlot.OPTIONS; i++) {
				float x = 14 + i * 41, by = y + 9;
				boolean owns = profile.owns(s, i), on = profile.fitted(s, i), sel = slot == s.ordinal() && option == i, over = hover(x, by, 38, 25);
				float[] shape = Hud2D.cut(x, by, 38, 25, 4);
				g.fill(0x0C1119, 0.9f, shape);
				g.fill(color, on ? 0.40f : over ? 0.15f : 0.04f, shape);
				g.path(sel ? 1.6f : 0.8f, sel ? 0xFFFFFF : color, owns ? 0.9f : 0.35f, true, shape);
				if (!owns) {
					// 자물쇠
					g.rect(x + 16, by + 16, 6, 4.4f, GOLD, 0.8f);
					g.arc(x + 19, by + 16, 2, 0.8f, 180, 360, GOLD, 0.8f);
				}
				int option = i;
				later.add(() -> g.text(tr("part." + s.key() + "." + s.options[option]), x + 19, by + (owns ? 9 : 5), 0.6f, owns ? INK : DIM, 1, 1));
				zone(x, by, 38, 25, v -> {
					slot = s.ordinal();
					TacticalMenuScreen.option = option;
					if (profile().owns(s, option)) {
						SmartArsenalClient.progress(Action.FIT_PART, s.ordinal(), option);
					}
					click(1.1f);
				});
			}
		}
		// 가운데: 돌려 볼 수 있는 총
		float px = 144, pw = 200, py = 60, ph = 150;
		panel(px, py, pw, ph, color, 0.02f, 0.35f);
		for (int i = 0; i < 6; i++) {
			g.arc(px + pw / 2, py + ph - 22, 24 + i * 13, 0.5f, 200, 340, color, 0.18f - i * 0.025f);
		}
		zones.add(new Zone(px, py, pw, ph, v -> turning = true, true));
		// 코어: 가지고 있는 것만 끼울 수 있다
		later.add(() -> g.text(tr("part.core"), 144, 216, 0.75f, ink(color), 1, 0));
		for (int i = 0; i < 6; i++) {
			CoreType type = CoreType.byId(i);
			float x = 144 + i * 33.6f, y = 226;
			boolean has = !gun.isEmpty() && (type == core || type == CoreType.NONE || client.player.isCreative() || client.player.getInventory().contains(new ItemStack(type.item())));
			float[] shape = Hud2D.cut(x, y, 31, 30, 4);
			g.fill(0x0C1119, 0.9f, shape);
			g.fill(type.color, type == core && !gun.isEmpty() ? 0.35f : hover(x, y, 31, 30) ? 0.15f : 0.03f, shape);
			g.path(0.9f, type.color, has ? 0.95f : 0.25f, true, shape);
			later.add(() -> {
				if (type == CoreType.NONE) {
					g.text(Hud2D.hud("\u2715"), x + 15.5f, y + 7, 1f, type.color, has ? 0.9f : 0.3f, 1);
				} else if (has) {
					context.drawItem(new ItemStack(type.item()), Math.round(x + 7.5f), Math.round(y + 3));
				}
				g.text(Hud2D.hud(type.name()), x + 15.5f, y + 21.5f, 0.55f, has ? type.color : DIM, 1, 1);
			});
			if (has) {
				int id = i;
				zone(x, y, 31, 30, v -> {
					SmartArsenalClient.core(id);
					click(1.2f);
				});
			}
		}
		// 오른쪽: 고른 부품의 효과
		PartSlot s = PartSlot.byId(slot);
		float x = 354, y = 60, w = 112, h = 196;
		panel(x, y, w, h, color, 0.05f, 0.6f);
		boolean owns = profile.owns(s, option);
		if (!owns) {
			button(x + 10, y + h - 24, w - 20, 16, GOLD, profile.tp >= PartSlot.COST, tr("perk.unlock", PartSlot.COST), later, () -> SmartArsenalClient.progress(Action.UNLOCK_PART, slot, option));
		} else if (!profile.fitted(s, option)) {
			button(x + 10, y + h - 24, w - 20, 16, color, true, tr("part.fit"), later, () -> SmartArsenalClient.progress(Action.FIT_PART, slot, option));
		}
		g.end();
		later.forEach(Runnable::run);
		g.text(tr("part." + s.key()), x + 10, y + 10, 0.7f, ink(color), 1, 0);
		g.text(tr("part." + s.key() + "." + s.options[option]), x + 10, y + 21, 1f, INK, 1, 0);
		paragraph(tr("part." + s.key() + "." + s.options[option] + ".text"), x + 10, y + 38, w - 20, 0.78f, 0xC8D4E0, 1);
		if (profile.fitted(s, option)) {
			g.text(tr("part.fitted"), x + w / 2, y + h - 18, 0.75f, ink(color), 1, 1);
		}
		if (gun.isEmpty()) {
			g.text(tr("part.need_gun"), px + pw / 2, py + ph - 12, 0.7f, DIM, 1, 1);
		}
		model(context, gun.isEmpty() ? ModItems.SMART_REVOLVER.getDefaultStack() : gun, px + pw / 2, py + ph / 2 - 4, owns);
	}

	/** 3D 미리보기. 고른 부품은 아직 열지 않았어도 끼운 모습을 보여 준다. */
	private void model(DrawContext context, ItemStack gun, float x, float y, boolean owns) {
		if (!turning) {
			spinYaw += 0.10f;
		}
		RevolverDrawer.Look look = ItemRenderers.look(gun);
		Protocol p = profile().protocol;
		look.theme = p == Protocol.NONE ? ClientState.lens().isEmpty() ? 0x00F0FF : ClientState.mode().color : p.color;
		if (RevolverData.core(gun) == CoreType.NONE) {
			look.core = look.theme;
		}
		System.arraycopy(profile().fitted, 0, look.parts, 0, 4);
		if (!owns) {
			look.parts[slot] = option;
		}
		look.screen = true;
		look.power = 0.95f;
		context.draw();
		var stack = context.getMatrices();
		stack.push();
		stack.translate(x, y, 150);
		stack.scale(25, -25, 25);
		RenderSystem.enableDepthTest();
		DiffuseLighting.enableGuiDepthLighting();
		Matrix4f m = new Matrix4f(stack.peek().getPositionMatrix()).rotateX((float) Math.toRadians(spinPitch)).rotateY((float) Math.toRadians(spinYaw)).translate(0, 0.75f, 1.55f);
		RevolverDrawer.draw(new GamePainter(context.getVertexConsumers(), LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, null, true), m, look, true);
		context.draw();
		stack.pop();
	}

	// ---- 프리셋 --------------------------------------------------------------------

	private void presets(int color) {
		List<Runnable> later = new ArrayList<>();
		g.begin();
		for (int i = 0; i < Profile.PRESETS; i++) {
			Profile.Preset p = profile().presets[i];
			float y = 62 + i * 38, x = 14, w = W - 28;
			int c = p.protocol.color, index = i;
			panel(x, y, w, 34, c, hover(x, y, w, 34) ? 0.10f : 0.04f, 0.6f);
			g.rect(x + 1, y + 7, 2, 20, c, 1f);
			for (int k = 0; k < p.perks.size(); k++) {
				Perk perk = p.perks.get(k);
				float px = x + 128 + k * 20;
				boolean have = profile().unlocked(perk);
				g.path(0.7f, perk.protocol().color, have ? 0.8f : 0.25f, true, Hud2D.cut(px, y + 8, 18, 18, 3));
				later.add(() -> g.image(Icons.perk(perk), px + 2, y + 10, 14, have ? 0xFFFFFF : DIM, have ? 1f : 0.4f));
			}
			button(x + w - 112, y + 9, 50, 16, c, true, tr("preset.load"), later, () -> {
				SmartArsenalClient.progress(Action.LOAD_PRESET, index, 0);
				click(1.3f);
			});
			button(x + w - 58, y + 9, 50, 16, DIM, true, tr("preset.save"), later, () -> {
				SmartArsenalClient.progress(Action.SAVE_PRESET, index, 0);
				click(0.9f);
			});
			later.add(() -> {
				g.image(Icons.protocol(p.protocol), x + 8, y + 7, 20, p.protocol.bright, 1);
				g.text(Hud2D.title(Text.literal(i(index))), x + 34, y + 7, 0.85f, p.protocol.bright, 1, 0);
				CoreType core = CoreType.byId(p.core);
				Text line = p.core < 0 ? tr("preset.core_any") : Text.translatable("core.smart_arsenal." + core.key());
				g.text(line, x + 34, y + 20, 0.7f, p.core < 0 ? DIM : core.color, 1, 0);
				StringBuilder parts = new StringBuilder();
				for (PartSlot s : PartSlot.values()) {
					parts.append(parts.isEmpty() ? "" : " / ").append(tr("part." + s.key() + "." + s.options[p.parts[s.ordinal()]]).getString());
				}
				paragraph(Text.literal(parts.toString()), x + 236, y + 9, 92, 0.62f, 0xB9C7D4, 1);
			});
		}
		g.end();
		later.forEach(Runnable::run);
		g.text(tr("preset.note"), W / 2, 256, 0.68f, DIM, 1, 1);
	}

	private static String i(int index) {
		return switch (index) {
			case 0 -> "DEADEYE_PRESET";
			case 1 -> "NETRUNNER_PRESET";
			case 2 -> "GUNSLINGER_PRESET";
			default -> "CUSTOM_" + (index - 2);
		};
	}

	// ---- 기록 ---------------------------------------------------------------------

	private void records(int color) {
		Profile p = profile();
		List<Runnable> later = new ArrayList<>();
		g.begin();
		String[] keys = {"kills", "crits", "accuracy", "sync", "intercepts", "earned"};
		String[] values = {String.valueOf(p.kills), String.valueOf(p.crits), Math.round(p.accuracy() * 100) + "%", String.valueOf(p.syncReloads), String.valueOf(p.intercepts), p.earned + " TP"};
		for (int i = 0; i < 6; i++) {
			float x = 14 + i % 3 * 76, y = 62 + i / 3 * 50;
			panel(x, y, 72, 45, color, 0.04f, 0.45f);
			int k = i;
			later.add(() -> {
				g.text(tr("record." + keys[k]), x + 8, y + 7, 0.68f, DIM, 1, 0);
				g.text(Hud2D.title(Text.literal(values[k])), x + 8, y + 19, 1.6f, INK, 1, 0);
			});
		}
		// 약점 명중률 고리
		float cx = 126, cy = 212, r = 34;
		g.arc(cx, cy, r, 5, 0, 360, 0x1A222D, 1);
		g.arc(cx, cy, r, 5, -90, -90 + 359.9f * p.accuracy(), GOLD, 1);
		later.add(() -> {
			g.text(Hud2D.title(Text.literal(Math.round(p.accuracy() * 100) + "%")), cx, cy - 8, 1.3f, GOLD, 1, 1);
			g.text(tr("record.accuracy"), cx, cy + 7, 0.6f, DIM, 1, 1);
			g.text(Hud2D.hud(p.crits + " / " + p.hits), cx + 46, cy - 4, 0.8f, DIM, 1, 0);
		});
		panel(250, 62, 216, 84, color, 0.03f, 0.45f);
		later.add(() -> g.text(tr("record.by_protocol"), 260, 69, 0.75f, ink(color), 1, 0));
		int most = 1;
		for (int n : p.protocolKills) {
			most = Math.max(most, n);
		}
		for (int i = 0; i < 4; i++) {
			Protocol q = Protocol.byId(i);
			bar(260, 83 + i * 15, 196, i == 0 ? tr("protocol.none").getString() : q.name(), p.protocolKills[i], most, q.color, later);
		}
		panel(250, 152, 216, 106, color, 0.03f, 0.45f);
		later.add(() -> g.text(tr("record.by_core"), 260, 158, 0.75f, ink(color), 1, 0));
		most = 1;
		for (int n : p.coreShots) {
			most = Math.max(most, n);
		}
		for (int i = 0; i < 6; i++) {
			bar(260, 171 + i * 14, 196, CoreType.byId(i).name(), p.coreShots[i], most, CoreType.byId(i).color, later);
		}
		g.end();
		later.forEach(Runnable::run);
	}

	private void bar(float x, float y, float w, String name, int value, int most, int color, List<Runnable> later) {
		float bx = x + 62, bw = w - 92;
		g.rect(bx, y + 1, bw, 5, 0x141B25, 1);
		g.rect(bx, y + 1, bw * value / most * ease(tabAt), 5, color, 0.95f);
		later.add(() -> {
			g.text(Hud2D.hud(name), x, y, 0.68f, ink(color), 1, 0);
			g.text(Hud2D.hud(String.valueOf(value)), x + w, y, 0.75f, INK, 1, 2);
		});
	}

	// ---- 설정 ---------------------------------------------------------------------

	private void settings(int color) {
		ClientConfig c = ClientConfig.INSTANCE;
		List<Runnable> later = new ArrayList<>();
		g.begin();
		slider(14, 66, "opacity", () -> (c.hudOpacity - 0.2) / 0.8, v -> c.hudOpacity = (float) (0.2 + v * 0.8), Math.round(c.hudOpacity * 100) + "%", color, later);
		slider(14, 92, "scale", () -> (c.hudScale - 0.6) / 0.9, v -> c.hudScale = (float) (0.6 + v * 0.9), Math.round(c.hudScale * 100) + "%", color, later);
		slider(14, 118, "shake", () -> c.shake / 1.5, v -> c.shake = (float) (v * 1.5), Math.round(c.shake * 100) + "%", color, later);
		slider(14, 144, "effects", () -> (c.effects - 0.2) / 0.8, v -> c.effects = (float) (0.2 + v * 0.8), Math.round(c.effects * 100) + "%", color, later);
		toggle(244, 66, "boot", () -> c.bootIntro, () -> c.bootIntro = !c.bootIntro, color, later);
		toggle(244, 86, "auto_reload", () -> c.autoReload, () -> c.autoReload = !c.autoReload, color, later);
		toggle(244, 106, "hold_fire", () -> c.holdToFire, () -> c.holdToFire = !c.holdToFire, color, later);
		toggle(244, 126, "toggle_lock", () -> c.toggleLock, () -> c.toggleLock = !c.toggleLock, color, later);
		toggle(244, 146, "edge", () -> c.edgeTicks, () -> c.edgeTicks = !c.edgeTicks, color, later);
		toggle(244, 166, "threat", () -> c.threatMarks, () -> c.threatMarks = !c.threatMarks, color, later);
		toggle(244, 186, "path", () -> c.pathPreview, () -> c.pathPreview = !c.pathPreview, color, later);
		toggle(244, 206, "hints", () -> c.keyHints, () -> c.keyHints = !c.keyHints, color, later);
		panel(14, 172, 210, 86, color, 0.03f, 0.4f);
		later.add(() -> {
			g.text(tr("setting.keys"), 24, 178, 0.75f, ink(color), 1, 0);
			Object[][] keys = {{Keys.RELOAD, "reload"}, {Keys.MODE, "scan_mode"}, {Keys.CORE, "core_wheel"}, {Keys.PROTOCOL, "protocol"}, {Keys.BEACON, "throw_beacon"}, {Keys.FLARE, "throw_flare"}, {Keys.SYNC, "full_sync"}, {Keys.MENU, "menu"}};
			for (int i = 0; i < keys.length; i++) {
				float x = 24 + i % 2 * 100, y = 191 + i / 2 * 14;
				g.text(Hud2D.hud(((Keys.Key) keys[i][0]).label()), x, y, 0.8f, GOLD, 1, 0);
				g.text(tr("key." + keys[i][1]), x + 20, y, 0.68f, 0xB9C7D4, 1, 0);
			}
		});
		g.end();
		later.forEach(Runnable::run);
	}

	private void toggle(float x, float y, String key, BooleanSupplier value, Runnable flip, int color, List<Runnable> later) {
		boolean on = value.getAsBoolean(), over = hover(x, y, 222, 16);
		g.fill(color, over ? 0.10f : 0.03f, Hud2D.cut(x, y, 222, 16, 3));
		float bx = x + 192;
		g.path(0.8f, color, 0.9f, true, Hud2D.cut(bx, y + 3.5f, 22, 9, 3));
		g.fill(on ? color : DIM, on ? 1f : 0.5f, Hud2D.cut(on ? bx + 12 : bx + 2, y + 5.5f, 8, 5, 1.5f));
		later.add(() -> g.text(tr("setting." + key), x + 7, y + 4.5f, 0.78f, on ? INK : DIM, 1, 0));
		zone(x, y, 222, 16, v -> {
			flip.run();
			ClientConfig.INSTANCE.save();
			click(on ? 0.85f : 1.2f);
		});
	}

	private void slider(float x, float y, String key, DoubleSupplier value, DoubleConsumer set, String shown, int color, List<Runnable> later) {
		float w = 210, t = (float) MathHelper.clamp(value.getAsDouble(), 0, 1), by = y + 14;
		g.rect(x, by, w, 2, 0x1A222D, 1);
		g.rect(x, by, w * t, 2, color, 1);
		g.fill(0xFFFFFF, 1, x + w * t - 3, by + 1, x + w * t, by - 3, x + w * t + 3, by + 1, x + w * t, by + 5);
		later.add(() -> {
			g.text(tr("setting." + key), x, y, 0.78f, INK, 1, 0);
			g.text(Hud2D.hud(shown), x + w, y, 0.8f, ink(color), 1, 2);
		});
		zones.add(new Zone(x, y + 6, w, 16, v -> set.accept(v), true));
	}

	// ---- 입력 ---------------------------------------------------------------------

	private void press(Zone z) {
		z.click.accept(MathHelper.clamp((mx - z.x) / z.w, 0, 1));
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		mx = (float) (x - left) / scale;
		my = (float) (y - top) / scale;
		for (int i = zones.size() - 1; i >= 0; i--) {
			Zone z = zones.get(i);
			if (z.has(mx, my)) {
				held = z.drag ? z : null;
				press(z);
				return true;
			}
		}
		return super.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		if (turning) {
			spinYaw += (float) dx * 0.8f;
			spinPitch = MathHelper.clamp(spinPitch + (float) dy * 0.6f, -70, 70);
			return true;
		}
		if (held != null) {
			mx = (float) (x - left) / scale;
			press(held);
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		if (held != null && tab == Tab.SETTINGS) {
			ClientConfig.INSTANCE.save();
		}
		held = null;
		turning = false;
		return super.mouseReleased(x, y, button);
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (Keys.MENU.binding.matchesKey(key, scan)) {
			close();
			return true;
		}
		if (key >= org.lwjgl.glfw.GLFW.GLFW_KEY_1 && key <= org.lwjgl.glfw.GLFW.GLFW_KEY_6) {
			tab = Tab.values()[key - org.lwjgl.glfw.GLFW.GLFW_KEY_1];
			tabAt = 0;
			click(1f);
			return true;
		}
		return super.keyPressed(key, scan, modifiers);
	}
}
