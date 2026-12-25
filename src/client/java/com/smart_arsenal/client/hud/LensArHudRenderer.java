package com.smart_arsenal.client.hud;

import com.smart_arsenal.ArsenalConfig;
import com.smart_arsenal.client.ClientConfig;
import com.smart_arsenal.client.ClientGun;
import com.smart_arsenal.client.ClientState;
import com.smart_arsenal.client.Clock;
import com.smart_arsenal.client.Keys;
import com.smart_arsenal.client.fx.WorldFx;
import com.smart_arsenal.client.render.RevolverDrawer;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.LensData;
import com.smart_arsenal.item.RevolverData;
import com.smart_arsenal.item.ScanMode;
import com.smart_arsenal.item.SmartRevolverItem;
import com.smart_arsenal.network.Net;
import com.smart_arsenal.progress.Perk;
import com.smart_arsenal.progress.Protocol;
import com.smart_arsenal.progress.Threat;
import com.smart_arsenal.registry.ModItems;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * 광학 AR HUD. 화면 가장자리의 바이저 프레임과 월드에 붙은 표시가 전부이고, 정중앙에는 점 하나만 남긴다.
 * 부팅 진행도(0~1)가 각 요소의 등장을 정한다: 주사선 → 격자 → 모서리 체결 → 로그 → 조준점과 탄창 호.
 */
public final class LensArHudRenderer {
	private static final int WHITE = 0xEAF6FF, RED = 0xFF3048, GOLD = 0xFFC53D;
	private static float swayX, swayY, lastYaw, lastPitch, lastTime;

	private LensArHudRenderer() {
	}

	private static float ramp(float p, float from, float to) {
		return MathHelper.clamp((p - from) / (to - from), 0f, 1f);
	}

	private static float out(float t) {
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	/** 처음 빠르게 나왔다가 살짝 넘치고 자리 잡는다. */
	private static float snap(float t) {
		float k = t - 1;
		return 1 + 2.4f * k * k * k + 1.4f * k * k;
	}

	public static void render(DrawContext context, float tickDelta) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (player == null || client.options.hudHidden || player.isSpectator()) {
			return;
		}
		ItemStack lens = ClientState.lens();
		boolean held = SmartRevolverItem.isHeld(player), worn = !lens.isEmpty();
		if (!worn && !held) {
			return;
		}
		float w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight(), now = Clock.now();
		sway(player, now);
		Hud2D g = new Hud2D(context);
		g.alpha = ClientConfig.INSTANCE.hudOpacity;
		float boot = worn ? ClientState.bootProgress() : 1f;
		if (worn) {
			if (ClientState.shutter > 0) {
				shutter(g, w, h, now);
			} else {
				bootLines(g, w, h, boot);
				visor(g, w, h, boot, now);
			}
		}
		boolean linked = worn && ClientState.shutter == 0;
		if (linked && ClientConfig.INSTANCE.edgeTicks) {
			edges(g, client, player, w, h, ramp(boot, 0.5f, 0.8f));
		}
		if (held) {
			targets(g, client, player, linked, w, h, linked ? ramp(boot, 0.5f, 0.75f) : 1f, now);
			reticle(g, client, player, linked, w / 2, h / 2, linked ? boot : 1f, now);
			panel(g, client, player, linked, w, h, linked ? ramp(boot, 0.7f, 1f) : 0.7f, now);
			if (linked) {
				tally(g, w, now, ramp(boot, 0.7f, 1f));
			} else if (!worn) {
				g.text(Text.translatable("hud.smart_arsenal.no_lens"), w / 2, h - 74, 0.9f, 0xFFD9A0, 0.55f + 0.35f * MathHelper.sin(now * 0.2f), 1);
			}
		}
		if (worn) {
			notices(g, w, h, lens, now);
		}
		blink(g, w, h, now);
	}

	/** 위쪽 가운데: 지금 잡고 있는 적의 수. 우클릭 중에는 무엇을 하려는지 알려 준다. */
	private static void tally(Hud2D g, float w, float now, float alpha) {
		int n = ClientState.LOCKS.size();
		if (n == 0 || ClientState.full > 0 && n == 0) {
			return;
		}
		float s = ClientConfig.INSTANCE.hudScale;
		int color = RevolverDrawer.mix(ClientState.color(0f), WHITE, 0.35f);
		boolean focus = ClientState.locking && ClientState.gaze >= ArsenalConfig.PIN_TICKS;
		Text text = ClientState.locking ? Text.translatable(focus ? "hud.smart_arsenal.focus" : "hud.smart_arsenal.barrage", ClientState.LOCKS.stream().mapToInt(l -> l.marks).sum()) : Text.literal("LOCK " + String.format("%02d", n));
		float half = (ClientState.locking ? 88 : 30) * s;
		g.begin();
		g.fill(0x06090E, 0.42f * alpha, w / 2 - half, 13, w / 2 + half, 13, w / 2 + half - 5, 13 + 14 * s, w / 2 - half + 5, 13 + 14 * s);
		g.line(w / 2 - half + 5, 13 + 14 * s, w / 2 + half - 5, 13 + 14 * s, 0.8f, focus ? WHITE : color, 0.8f * alpha);
		g.end();
		g.text(ClientState.locking ? text : Hud2D.hud(text), w / 2, 16, 1.05f * s, focus ? WHITE : color, 0.95f * alpha, 1);
	}

	private static void sway(ClientPlayerEntity player, float now) {
		float yaw = player.getYaw(Clock.delta()), pitch = player.getPitch(Clock.delta()), dt = MathHelper.clamp(now - lastTime, 0f, 4f);
		float k = (float) Math.exp(-dt * 0.35f);
		swayX = MathHelper.clamp((swayX - MathHelper.wrapDegrees(yaw - lastYaw) * 0.32f) * k, -7, 7);
		swayY = MathHelper.clamp((swayY - (pitch - lastPitch) * 0.32f) * k, -5, 5);
		lastYaw = yaw;
		lastPitch = pitch;
		lastTime = now;
	}

	// ---- 부팅 ----------------------------------------------------------------------

	private static void bootLines(Hud2D g, float w, float h, float p) {
		if (p >= 1f) {
			return;
		}
		float cx = w / 2, cy = h / 2, far = (float) Math.hypot(cx, cy);
		int color = ClientState.color(0f);
		g.begin();
		// 가운데에서 좌우로 켜지는 주사선이 위아래로 갈라져 사라진다
		float line = ramp(p, 0f, 0.14f), split = ramp(p, 0.12f, 0.30f);
		if (split < 1f) {
			float reach = cx * out(line), a = 0.95f * (1 - split);
			for (int s = -1; s <= 1; s += 2) {
				float y = cy + s * split * h * 0.22f;
				g.line(cx, y, cx - reach, y, 1.4f, color, a, 0f);
				g.line(cx, y, cx + reach, y, 1.4f, color, a, 0f);
			}
			g.fade(cx - reach, cy - 7, reach * 2, 7, color, 0f, 0.18f * a);
			g.fade(cx - reach, cy, reach * 2, 7, color, 0.18f * a, 0f);
		}
		// 전술 격자가 물결처럼 중앙에서 바깥으로 훑고 지나간다
		float front = ramp(p, 0.15f, 0.65f), left = 1 - ramp(p, 0.65f, 0.85f);
		if (p > 0.15f && left > 0) {
			float cell = 26, wave = out(front) * 1.15f;
			for (float x = cx % cell; x < w; x += cell) {
				for (float y = cy % cell - cell; y < h; y += cell) {
					float d = (float) Math.hypot(x - cx, y + cell / 2 - cy) / far, a = grid(d, wave) * left;
					if (a > 0.01f) {
						g.line(x, y, x, y + cell, 0.5f, color, a);
					}
					d = (float) Math.hypot(x + cell / 2 - cx, y - cy) / far;
					a = grid(d, wave) * left;
					if (a > 0.01f) {
						g.line(x, y, x + cell, y, 0.5f, color, a);
						g.rect(x - 0.7f, y - 0.7f, 1.4f, 1.4f, color, Math.min(1, a * 2.2f));
					}
				}
			}
		}
		g.end();
	}

	private static float grid(float d, float wave) {
		float behind = wave - d;
		return behind < 0 ? 0 : 0.42f * (float) Math.exp(-behind * 7f) + 0.05f;
	}

	private static String typed(String s, float t) {
		int n = Math.round(s.length() * MathHelper.clamp(t, 0f, 1f));
		return n >= s.length() ? s : s.substring(0, n) + (n > 0 ? "_" : "");
	}

	private static void logs(Hud2D g, float w, float h, float p, float now) {
		// 부팅이 끝나고도 잠깐 남았다가 사라진다
		if (p <= 0.25f || p >= 1f) {
			return;
		}
		Protocol protocol = ClientState.profile.protocol;
		List<String> top = new ArrayList<>(), low = new ArrayList<>();
		if (ClientState.bootKind == 2) {
			top.add("PROTO // " + protocol.log);
			low.add("CYLINDER.LED // SYNC");
		} else {
			top.add(ClientState.bootKind == 1 ? "THERMAL.SHUTTER // OPEN" : "OPTIC.LINK // OK");
			top.add("FRUSTUM.FOV // WIDE");
			if (protocol != Protocol.NONE) {
				top.add("PROTO // " + protocol.log);
			}
			low.add("SOLVER // READY");
			low.add("SMART-LINK .50 // 6CH");
		}
		int color = ClientState.color(1f);
		float s = 0.92f * ClientConfig.INSTANCE.hudScale, fade = 1 - ramp(p, 0.92f, 1f);
		for (int i = 0; i < top.size(); i++) {
			g.text(Hud2D.hud(typed(top.get(i), ramp(p, 0.25f + i * 0.13f, 0.42f + i * 0.13f))), 22, 20 + i * 8 * s, s, com.smart_arsenal.client.render.RevolverDrawer.mix(color, WHITE, 0.3f), 0.95f * fade, 0);
		}
		for (int i = 0; i < low.size(); i++) {
			g.text(Hud2D.hud(typed(low.get(i), ramp(p, 0.45f + i * 0.14f, 0.65f + i * 0.14f))), 22, h - 34 + i * 8 * s, s, com.smart_arsenal.client.render.RevolverDrawer.mix(color, WHITE, 0.3f), 0.95f * fade, 0);
		}
	}

	// ---- 바이저 프레임 ----------------------------------------------------------------

	private static void visor(Hud2D g, float w, float h, float boot, float now) {
		float in = ramp(boot, 0.30f, 0.62f);
		if (in <= 0) {
			logs(g, w, h, boot, now);
			return;
		}
		float heat = ClientState.shownHeat, hot = ramp(heat, 0.45f, 1f), pulse = 0.5f + 0.5f * MathHelper.sin(now * (0.35f + hot * 0.55f));
		int theme = ClientState.color(1f), color = RevolverDrawer.mix(theme, RED, hot * (0.55f + 0.45f * pulse));
		boolean over = LensData.overclock(ClientState.lens());
		float gap = (1 - snap(in)) * 26, a = 0.62f * in, m = 9 + gap;
		// 과열이 심해지면 프레임이 순간순간 어긋난다
		float tear = hot > 0.55f && (int) (now * 1.7f) % 5 == 0 ? (float) Math.sin(now * 91) * 4 * hot : 0;
		g.begin();
		if (hot > 0) {
			// 가장자리에서만 번지는 붉은 열. 가운데 80% 는 비워 둔다
			float e = 0.30f * hot * (0.55f + 0.45f * pulse), bx = w * 0.09f, by = h * 0.12f;
			g.quad(0, 0, 0, h, bx, h, bx, 0, RED, e, e, 0, 0);
			g.quad(w, 0, w, h, w - bx, h, w - bx, 0, RED, e, e, 0, 0);
			g.fade(0, 0, w, by, RED, e, 0);
			g.fade(0, h - by, w, by, RED, 0, e);
		}
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sy = -1; sy <= 1; sy += 2) {
				float x = sx < 0 ? m : w - m, y = sy < 0 ? m : h - m, ox = swayX * 0.5f + tear * sy, oy = swayY * 0.5f;
				x += ox;
				y += oy;
				float ix = -sx, iy = -sy, lx = Math.min(74, w * 0.15f), ly = Math.min(34, h * 0.13f), cut = 9;
				// 바깥 선과 한 칸 안쪽의 가는 선
				g.line(x + ix * cut, y, x + ix * lx, y, 1.2f, color, a, 0.08f * in);
				g.line(x, y + iy * cut, x, y + iy * ly, 1.2f, color, a, 0.08f * in);
				g.line(x + ix * cut, y, x, y + iy * cut, 1.2f, color, a);
				g.line(x + ix * (cut + 4), y + iy * 3.5f, x + ix * lx * 0.55f, y + iy * 3.5f, 0.5f, color, a * 0.55f, 0f);
				g.fill(color, a * 0.9f, x + ix * 2.2f, y + iy * 5.5f, x + ix * 5.5f, y + iy * 2.2f, x + ix * 5.5f, y + iy * 5.5f);
				for (int i = 0; i < 5; i++) {
					g.line(x + ix * (cut + 8 + i * 5), y + iy * 1.8f, x + ix * (cut + 8 + i * 5), y + iy * 3.5f, 0.5f, color, a * (0.8f - i * 0.14f));
				}
			}
		}
		// 양옆 가운데의 눈금: 시선의 위아래를 따라 흐른다
		float shift = (lastPitch * 1.6f) % 8;
		for (int s = -1; s <= 1; s += 2) {
			float x = (s < 0 ? m - 2 : w - m + 2) + swayX * 0.5f;
			for (int i = -4; i <= 4; i++) {
				float y = h / 2 + i * 8 - shift + swayY * 0.5f, k = 1 - Math.abs(i * 8 - shift) / 38f;
				if (k > 0) {
					g.line(x, y, x - s * (i % 2 == 0 ? 5 : 3), y, 0.6f, color, a * 0.7f * k);
				}
			}
		}
		if (ClientState.full > 0) {
			// 풀 싱크: 위아래로 흐르는 흰 줄
			float t = ClientState.full / (float) ArsenalConfig.FULL_SYNC_TICKS, len = w * 0.32f * t;
			g.line(w / 2, 5, w / 2 - len, 5, 1.6f, WHITE, 0.95f, 0.2f);
			g.line(w / 2, 5, w / 2 + len, 5, 1.6f, WHITE, 0.95f, 0.2f);
		}
		if (over) {
			for (int s = -1; s <= 1; s += 2) {
				for (int i = 0; i < 3; i++) {
					float x = w / 2 + s * (w * 0.36f + i * 6), k = (now * 0.12f + i * 0.33f) % 1;
					g.path(1f, 0xFF6A2B, 0.8f * (1 - k), false, x, 7, x + s * 4, 10, x, 13);
				}
			}
		}
		g.end();
		logs(g, w, h, boot, now);
	}

	/** 과열 셔터: 여덟 날이 가장자리에서 조여 온다. 가운데는 남겨 둔다. */
	private static void shutter(Hud2D g, float w, float h, float now) {
		float t = now - ClientState.shutAt, close = snap(ramp(t, 0, 4)), left = ClientState.shutter;
		if (left < 4) {
			close *= left / 4f;
		}
		float cx = w / 2, cy = h / 2, far = (float) Math.hypot(cx, cy) * 1.1f, r = MathHelper.lerp(close, far, Math.min(cx, cy) * 0.98f), twist = 14 * close;
		g.begin();
		for (int i = 0; i < 8; i++) {
			double a = Math.toRadians(i * 45 + twist), b = Math.toRadians(i * 45 + 45 + twist), c = Math.toRadians(i * 45 + 60 + twist);
			float x0 = cx + (float) Math.cos(a) * r * 1.35f, y0 = cy + (float) Math.sin(a) * r, x1 = cx + (float) Math.cos(b) * r * 1.35f, y1 = cy + (float) Math.sin(b) * r;
			float x2 = cx + (float) Math.cos(b) * far * 1.5f, y2 = cy + (float) Math.sin(b) * far * 1.5f, x3 = cx + (float) Math.cos(a) * far * 1.5f, y3 = cy + (float) Math.sin(a) * far * 1.5f;
			g.quad(x0, y0, x1, y1, x2, y2, x3, y3, 0x0A0C10, 0.80f, 0.80f, 0.96f, 0.96f);
			g.line(x0, y0, x1, y1, 1.2f, RED, 0.85f);
			g.line(x1, y1, cx + (float) Math.cos(c) * far * 1.5f, cy + (float) Math.sin(c) * far * 1.5f, 0.6f, 0x5A6270, 0.7f);
		}
		g.end();
		float blink = (int) (now / 4) % 2 == 0 ? 1f : 0.45f;
		g.text(Hud2D.hud(String.format("THERMAL SHUTTER // %.1fs", left / 20f)), cx, h - 62, 0.9f, RED, blink, 1);
	}

	private static void blink(Hud2D g, float w, float h, float now) {
		float t = now - ClientState.blinkAt;
		if (t < 0 || t > 5) {
			return;
		}
		// 눈꺼풀: 빠르게 감고 천천히 뜬다
		float close = t < 1.6f ? t / 1.6f : 1 - (t - 1.6f) / 3.4f, y = h * 0.5f * close * close * (3 - 2 * close), old = g.alpha;
		g.alpha = 1;
		g.begin();
		g.rect(0, 0, w, y * 0.86f, 0x05060A, 1f);
		g.fade(0, y * 0.86f, w, y * 0.14f + 2, 0x05060A, 1f, 0.5f);
		g.rect(0, h - y * 0.86f, w, y * 0.86f, 0x05060A, 1f);
		g.fade(0, h - y - 2, w, y * 0.14f + 2, 0x05060A, 0.5f, 1f);
		g.end();
		g.alpha = old;
	}

	// ---- 조준점 --------------------------------------------------------------------

	private static void reticle(Hud2D g, MinecraftClient client, ClientPlayerEntity player, boolean linked, float cx, float cy, float boot, float now) {
		float s = ClientConfig.INSTANCE.hudScale;
		int color = linked ? ClientState.color(0f) : 0xE8D2B0;
		ItemStack gun = player.getMainHandStack();
		ClientGun state = ClientGun.of(player);
		int ammo = state.look.ammo;
		float dot = linked ? ramp(boot, 0.65f, 0.72f) : 1, reload = state.reloadProgress(), kick = Math.max(0, 1 - (now - ClientState.hitAt) / 5f);
		g.begin();
		// 가운데 점과, 멀찍이 비켜선 네 눈금
		g.fill(WHITE, 0.95f * dot, cx - 0.9f, cy, cx, cy - 0.9f, cx + 0.9f, cy, cx, cy + 0.9f);
		float gap = (state.aiming() ? 5.5f : 7f) * s;
		for (int i = 0; i < 4; i++) {
			float dx = i == 0 ? 1 : i == 1 ? -1 : 0, dy = i == 2 ? 1 : i == 3 ? -1 : 0;
			g.line(cx + dx * gap, cy + dy * gap, cx + dx * (gap + 2.6f * s), cy + dy * (gap + 2.6f * s), 0.7f, color, 0.75f * dot);
		}
		if (!linked && ClientState.locking) {
			// 렌즈가 없으면 좁은 원뿔 안에서만 잡힌다
			g.arc(cx, cy, (float) (Math.tan(Math.toRadians(ArsenalConfig.SOLO_CONE)) / Projector.tanY()) * cy, 0.5f, 0, 360, color, 0.22f);
		}
		// 오른쪽: 약실 여섯 칸의 탄창 호. 총의 표시등과 같은 차례로 켜진다
		float r = 23 * s;
		boolean ready = ClientState.canSync && ammo < ArsenalConfig.CHAMBERS && reload < 0;
		for (int i = 0; i < 6; i++) {
			float from = -52 + i * 17.6f, on = linked ? ramp(boot, 0.68f + i * 0.045f, 0.74f + i * 0.045f) : 1;
			boolean loaded = i >= 6 - ammo, locked = i >= 6 - ammo && ClientState.locking && i < 6 - ammo + ClientState.LOCKS.size();
			if (loaded) {
				g.arc(cx, cy, r, 2.0f * s, from, from + 14.4f, locked ? WHITE : ClientState.hot > 0 ? GOLD : color, 0.92f * on);
			} else {
				g.arc(cx, cy, r, 0.5f, from, from + 14.4f, color, 0.30f * on);
			}
			if (locked) {
				g.arc(cx, cy, r + 3 * s, 0.6f, from, from + 14.4f, color, 0.9f * on);
			}
		}
		if (reload >= 0) {
			// 장전 게이지: 바깥을 한 바퀴 돈다
			g.arc(cx, cy, r + 5 * s, 0.5f, -52, 53, color, 0.25f);
			// 금색 구간에서 R 을 한 번 더 누르면 완벽한 장전
			g.arc(cx, cy, r + 5 * s, 3.4f * s, -52 + 105 * ArsenalConfig.PERFECT_FROM, -52 + 105 * ArsenalConfig.PERFECT_TO, GOLD, reload < ArsenalConfig.PERFECT_TO ? 0.9f : 0.25f);
			g.arc(cx, cy, r + 5 * s, 1.4f, -52, -52 + 105 * reload, color, 0.95f);
			g.arc(cx, cy, r + 5 * s, 5f * s, -52 + 105 * reload - 1.2f, -52 + 105 * reload + 1.2f, WHITE, 1f);
		} else if (ready) {
			g.arc(cx, cy, r + 5 * s, 1.0f, -52, 53, GOLD, 0.35f + 0.45f * MathHelper.sin(now * 0.6f) * MathHelper.sin(now * 0.6f));
		}
		if (linked) {
			// 왼쪽: 렌즈의 열
			float heat = ClientState.shownHeat, on = ramp(boot, 0.75f, 0.95f);
			g.arc(cx, cy, r, 0.5f, 142, 218, color, 0.28f * on);
			if (heat > 0.01f) {
				g.arc(cx, cy, r, 1.5f, 142, 142 + 76 * heat, RevolverDrawer.mix(color, RED, ramp(heat, 0.35f, 0.9f)), 0.9f * on);
			}
			if (ClientState.full > 0) {
				g.arc(cx, cy, r + 8 * s, 0.9f, -90, -90 + 360f * ClientState.full / ArsenalConfig.FULL_SYNC_TICKS, WHITE, 0.8f);
			}
		}
		if (kick > 0) {
			// 명중 표시
			int c = ClientState.hitKind == 2 ? RED : ClientState.hitKind == 1 ? GOLD : WHITE;
			float a = kick, o = (5 + 5 * (1 - kick)) * s, len = (ClientState.hitKind == 0 ? 3 : 4.5f) * s;
			for (int i = 0; i < 4; i++) {
				float dx = i < 2 ? 0.707f : -0.707f, dy = i % 2 == 0 ? 0.707f : -0.707f;
				g.line(cx + dx * o, cy + dy * o, cx + dx * (o + len), cy + dy * (o + len), ClientState.hitKind == 0 ? 0.8f : 1.2f, c, a);
			}
			if (ClientState.hitKind == 2) {
				g.arc(cx, cy, (10 + 12 * (1 - kick)) * s, 0.8f, 0, 360, RED, 0.7f * a);
			}
		}
		g.end();
	}

	// ---- 대상 ----------------------------------------------------------------------

	/** 몸을 감싸는 화면 상자 {왼, 위, 오른, 아래}. 등 뒤면 null. */
	private static float[] box(Entity e) {
		Vec3d p = e.getLerpedPos(Clock.delta());
		Box b = e.getBoundingBox().offset(p.subtract(e.getPos()));
		float[] out = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
		for (int i = 0; i < 8; i++) {
			Projector.Spot s = Projector.at(new Vec3d((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY, (i & 4) == 0 ? b.minZ : b.maxZ));
			if (s.depth() < 0.1f) {
				return null;
			}
			out[0] = Math.min(out[0], s.x());
			out[1] = Math.min(out[1], s.y());
			out[2] = Math.max(out[2], s.x());
			out[3] = Math.max(out[3], s.y());
		}
		// 멀리 있어도 알아볼 만큼은 키운다
		float cx = (out[0] + out[2]) / 2, cy = (out[1] + out[3]) / 2, hw = Math.max(5, (out[2] - out[0]) / 2 + 2), hh = Math.max(6, (out[3] - out[1]) / 2 + 2);
		return new float[] {cx - hw, cy - hh, cx + hw, cy + hh};
	}

	private static void targets(Hud2D g, MinecraftClient client, ClientPlayerEntity player, boolean linked, float w, float h, float alpha, float now) {
		if (alpha <= 0) {
			return;
		}
		int color = linked ? ClientState.color(0.3f) : 0xE8D2B0;
		boolean marks = linked && ClientConfig.INSTANCE.threatMarks, analysis = linked && ClientState.profile.has(Perk.THREAT_ANALYSIS);
		Map<Integer, List<Integer>> slots = new LinkedHashMap<>();
		for (int i = 0; i < ClientState.LOCKS.size(); i++) {
			slots.computeIfAbsent(ClientState.LOCKS.get(i).entity, id -> new ArrayList<>()).add(i + 1);
		}
		record Label(Text text, float x, float y, float scale, int color, float a, int align) {
		}
		List<Label> labels = new ArrayList<>();
		g.begin();
		// 아직 잡지 않은 적: 위협도 색의 작은 표시만
		if (marks) {
			for (Map.Entry<Integer, Integer> entry : ClientState.SCAN.entrySet()) {
				if (slots.containsKey(entry.getKey()) || (entry.getValue() & 4) == 0 || !(client.world.getEntityById(entry.getKey()) instanceof LivingEntity e) || !e.isAlive()) {
					continue;
				}
				float[] b = box(e);
				if (b == null || b[2] < 0 || b[0] > w || b[3] < 0 || b[1] > h) {
					continue;
				}
				Threat threat = Threat.byId(entry.getValue() & 3);
				float x = (b[0] + b[2]) / 2, y = b[1] - 5, a = (threat.ordinal() >= 2 ? 0.85f : 0.5f) * alpha;
				chevrons(g, x, y, threat, a);
				if ((entry.getValue() & 8) != 0) {
					g.arc(x, y - 5, 2.2f, 0.7f, 0, 360, 0x62B4FF, a);
				}
				if (analysis) {
					health(g, e, x - 9, b[1] - 2.2f, 18, threat.color, a);
				}
			}
		}
		for (Map.Entry<Integer, List<Integer>> entry : slots.entrySet()) {
			if (!(client.world.getEntityById(entry.getKey()) instanceof LivingEntity e)) {
				continue;
			}
			float[] b = box(e);
			if (b == null) {
				continue;
			}
			ClientState.Lock lock = ClientState.LOCKS.get(entry.getValue().get(0) - 1), newest = ClientState.LOCKS.get(entry.getValue().get(entry.getValue().size() - 1) - 1);
			boolean crit = lock.is(Net.CRIT), pinned = lock.is(Net.PINNED), hidden = lock.is(Net.HIDDEN);
			float t = ramp(now - lock.born, 0, 4), grow = (1 - snap(t)) * 22, again = Math.max(0, 1 - (now - newest.born) / 4f) * 3;
			float x0 = b[0] - grow - again, y0 = b[1] - grow - again, x1 = b[2] + grow + again, y1 = b[3] + grow + again, a = alpha * (0.35f + 0.65f * t);
			boolean aimed = linked && entry.getKey() == ClientState.next, busyView = slots.size() > 6 && !aimed && !pinned;
			int c = pinned || aimed ? WHITE : color;
			float len = Math.min(9, Math.min(x1 - x0, y1 - y0) * 0.30f);
			// 모서리를 딴 브래킷 넷
			for (int i = 0; i < 4; i++) {
				float x = i % 2 == 0 ? x0 : x1, y = i < 2 ? y0 : y1, ix = i % 2 == 0 ? 1 : -1, iy = i < 2 ? 1 : -1, cut = len * 0.35f;
				if (hidden) {
					// 벽 뒤: 끊어진 선
					g.line(x + ix * cut, y, x + ix * len, y, 0.7f, c, 0.7f * a);
					g.line(x, y + iy * cut, x, y + iy * len, 0.7f, c, 0.7f * a);
				} else {
					g.path(aimed ? 1.8f : 1.1f, c, 0.95f * a, false, x + ix * len, y, x + ix * cut, y, x, y + iy * cut, x, y + iy * len);
				}
			}
			if (aimed) {
				// 다음 탄이 꽂힐 자리: 약점을 감싸고 도는 고리와, 조준점에서 이어지는 가는 선
				Projector.Spot spot = Projector.at(e.getLerpedPos(Clock.delta()).add(lock.is(Net.CRIT) ? com.smart_arsenal.combat.WeakPoint.offset(e) : new Vec3d(0, e.getHeight() * 0.55, 0)));
				if (spot.depth() > 0.1f) {
					float pop = Math.max(0, 1 - (now - ClientState.nextAt) / 4f), r = Math.max(4.5f, (b[2] - b[0]) * 0.22f) + 10 * pop, turn = now * 5;
					for (int i = 0; i < 3; i++) {
						g.arc(spot.x(), spot.y(), r, 1.2f, turn + i * 120, turn + i * 120 + 70, lock.is(Net.CRIT) ? 0xFFB52E : WHITE, 0.95f * alpha);
					}
					float dx = spot.x() - w / 2, dy = spot.y() - h / 2, l = (float) Math.hypot(dx, dy), from = 30 * ClientConfig.INSTANCE.hudScale;
					if (l > from + r + 6) {
						g.line(w / 2 + dx / l * from, h / 2 + dy / l * from, spot.x() - dx / l * r, spot.y() - dy / l * r, 0.7f, color, 0.15f * alpha, 0.7f * alpha);
					}
				}
			}
			if (pinned) {
				float mx = (x0 + x1) / 2;
				g.fill(WHITE, a, mx - 3, y0 - 14, mx, y0 - 17, mx + 3, y0 - 14, mx, y0 - 11);
			}
			Integer seen = ClientState.SCAN.get(entry.getKey());
			Threat threat = Threat.byId(seen == null ? 0 : seen & 3);
			if (marks) {
				// 왼쪽 세로 막대: 위협도
				g.rect(x0 - 4, y0 + 1, 1.6f, (y1 - y0 - 2), threat.color, 0.25f * a);
				float part = (threat.ordinal() + 1) / 4f, tall = (y1 - y0 - 2) * part;
				g.rect(x0 - 4, y1 - 1 - tall, 1.6f, tall, threat.color, 0.95f * a);
			}
			if (analysis) {
				health(g, e, x0, y1 + 2.5f, x1 - x0, threat.color, a);
				labels.add(new Label(Hud2D.hud(String.format("%.0f/%.0f", e.getHealth(), e.getMaxHealth())), x0, y1 + 5.5f, 0.6f, threat.color, a, 0));
			}
			if (linked && lock.marks > 0) {
				// 쌓인 표식: 머리 위의 작은 마름모들. 가득 차면 희게 깜빡인다
				boolean brim = lock.marks >= ArsenalConfig.MARK_MAX;
				float gapX = 4.2f, mx = (x0 + x1) / 2 - (lock.marks - 1) * gapX / 2, my = y0 - 7;
				for (int i = 0; i < lock.marks; i++) {
					float px = mx + i * gapX, k = brim ? 0.6f + 0.4f * MathHelper.sin(now * 0.8f) : 1f;
					g.fill(brim ? WHITE : GOLD, k * a, px - 1.9f, my, px, my - 2.6f, px + 1.9f, my, px, my + 2.6f);
				}
			}
			if (busyView) {
				continue;
			}
			StringBuilder number = new StringBuilder();
			entry.getValue().forEach(i -> number.append(number.isEmpty() ? "" : "\u00B7").append(String.format("%02d", i)));
			labels.add(new Label(Hud2D.hud(number.toString()), x1 + 3, y0 - 1, 0.75f, c, a, 0));
			labels.add(new Label(Hud2D.hud(String.format("%.1fm", e.distanceTo(player))), x1 + 3, y0 + 6, 0.6f, color, 0.8f * a, 0));
			String tag = pinned ? "FOCUS" : aimed && crit ? "CRIT" : lock.is(Net.CHAIN) ? "CHAIN" : hidden ? "WALL" : null;
			if (tag != null) {
				labels.add(new Label(Hud2D.hud(tag), x1 + 3, y0 + 12, 0.7f, pinned ? WHITE : lock.is(Net.CHAIN) ? 0x62B4FF : c, a, 0));
			}
		}
		if (ClientState.gaze > 1 && ClientState.locking) {
			// 핀이 박히기까지: 조준점 바로 바깥의 가는 고리
			g.arc(w / 2, h / 2, 13 * ClientConfig.INSTANCE.hudScale, 0.9f, -90, -90 + 360f * ClientState.gaze / ArsenalConfig.PIN_TICKS, WHITE, 0.75f);
		}
		incoming(g, client, player, linked, alpha, now);
		g.end();
		for (Label l : labels) {
			g.text(l.text, l.x, l.y, l.scale, l.color, l.a, l.align);
		}
	}

	/** 위협도: 등급만큼 쌓이는 갈매기 표. */
	private static void chevrons(Hud2D g, float x, float y, Threat threat, float a) {
		for (int i = 0; i <= threat.ordinal(); i++) {
			g.path(0.8f, threat.color, a, false, x - 2.6f, y - i * 2.2f - 1.6f, x, y - i * 2.2f, x + 2.6f, y - i * 2.2f - 1.6f);
		}
	}

	private static void health(Hud2D g, LivingEntity e, float x, float y, float w, int color, float a) {
		g.rect(x, y, w, 1.1f, 0x10151C, 0.6f * a);
		g.rect(x, y, w * MathHelper.clamp(e.getHealth() / Math.max(1, e.getMaxHealth()), 0, 1), 1.1f, color, 0.95f * a);
	}

	/** 요격 가이드: 다가오는 투사체의 조금 앞, 쏘면 맞는 자리. */
	private static void incoming(Hud2D g, MinecraftClient client, ClientPlayerEntity player, boolean linked, float alpha, float now) {
		for (Entity e : WorldFx.incoming(client)) {
			Vec3d p = e.getLerpedPos(Clock.delta()).add(0, e.getHeight() * 0.5, 0), v = e.getVelocity();
			Projector.Spot at = Projector.at(p), ahead = Projector.at(p.add(v.multiply(linked ? 1.0 : 0.4)));
			if (at.depth() < 0.3f || ahead.depth() < 0.3f) {
				continue;
			}
			float distance = (float) p.distanceTo(player.getEyePos()), near = 1 - MathHelper.clamp(distance / 30f, 0, 1), r = 4 + 5 * near, x = ahead.x(), y = ahead.y();
			float turn = now * 9;
			g.line(at.x(), at.y(), x, y, 0.6f, RED, 0.7f * alpha);
			for (int i = 0; i < 3; i++) {
				g.arc(x, y, r, 1.1f, turn + i * 120, turn + i * 120 + 62, RED, 0.95f * alpha);
			}
			g.path(0.8f, WHITE, 0.9f * alpha, true, x, y - 2, x + 2, y, x, y + 2, x - 2, y);
		}
	}

	/** 화면 바깥 15% 와 등 뒤의 적: 가장자리 눈금. */
	private static void edges(Hud2D g, MinecraftClient client, ClientPlayerEntity player, float w, float h, float alpha) {
		if (alpha <= 0 || ClientState.SCAN.isEmpty()) {
			return;
		}
		g.begin();
		for (Map.Entry<Integer, Integer> entry : ClientState.SCAN.entrySet()) {
			if (!(client.world.getEntityById(entry.getKey()) instanceof LivingEntity e) || !e.isAlive()) {
				continue;
			}
			Vector3f v = Projector.eye(e.getLerpedPos(Clock.delta()).add(0, e.getHeight() * 0.6, 0));
			float depth = -v.z, x = v.x / Projector.tanX(), y = v.y / Projector.tanY();
			if (depth > 0.1f && Math.abs(x / depth) < 0.85f && Math.abs(y / depth) < 0.85f) {
				continue;
			}
			// 방향만 남겨 화면 가장자리의 네모 위로 보낸다. 등 뒤의 적은 아래쪽에 모인다
			if (depth <= 0.1f) {
				y = Math.min(y, -Math.abs(depth) * 0.5f);
			}
			float k = Math.max(Math.abs(x), Math.abs(y));
			if (k < 1.0e-4f) {
				continue;
			}
			float ex = w / 2 + x / k * (w / 2 - 20), ey = h / 2 - y / k * (h / 2 - 20), l = (float) Math.hypot(x, y), dx = x / l, dy = -y / l;
			Threat threat = Threat.byId(entry.getValue() & 3);
			float near = 1 - MathHelper.clamp(e.distanceTo(player) / 40f, 0, 1), size = 3 + 4 * near, a = alpha * (0.35f + 0.6f * near);
			g.fill(threat.color, a, ex + dx * size, ey + dy * size, ex - dx * size * 0.4f - dy * size * 0.8f, ey - dy * size * 0.4f + dx * size * 0.8f, ex - dx * size * 0.4f + dy * size * 0.8f, ey - dy * size * 0.4f - dx * size * 0.8f);
			if (threat.ordinal() >= 2) {
				g.line(ex - dy * size * 1.5f - dx * size, ey + dx * size * 1.5f - dy * size, ex + dy * size * 1.5f - dx * size, ey - dx * size * 1.5f - dy * size, 0.9f, threat.color, a);
			}
		}
		g.end();
	}

	// ---- 오른쪽 아래 정보 ---------------------------------------------------------------

	private static void panel(Hud2D g, MinecraftClient client, ClientPlayerEntity player, boolean linked, float w, float h, float alpha, float now) {
		if (alpha <= 0) {
			return;
		}
		float s = ClientConfig.INSTANCE.hudScale, x = w - 20 + swayX * 0.5f, y = h - 22 + swayY * 0.5f;
		int color = linked ? ClientState.color(1f) : 0xC8B494;
		ItemStack gun = player.getMainHandStack();
		CoreType core = RevolverData.core(gun);
		ScanMode mode = ClientState.mode();
		Protocol protocol = ClientState.profile.protocol;
		boolean hints = ClientConfig.INSTANCE.keyHints;
		// 글자가 밝은 배경에 묻히지 않게 어두운 판을 옅게 깐다
		int ink = com.smart_arsenal.client.render.RevolverDrawer.mix(color, WHITE, 0.38f);
		g.begin();
		g.fill(0x06090E, 0.34f * alpha, x - 100 * s, y - 16 * s, x + 4, y - 16 * s, x + 4, y + 10 * s, x - 2, y + 16 * s, x - 106 * s, y + 16 * s, x - 106 * s, y - 10 * s);
		g.end();
		// 잔탄 숫자
		int ammo = ClientGun.of(player).look.ammo;
		g.text(Hud2D.hud(ClientState.full > 0 ? "\u221E" : String.valueOf(ammo)), x, y - 12 * s, 2.0f * s, ammo == 0 ? RED : WHITE, 0.95f * alpha, 2);
		g.text(Hud2D.hud("/6"), x, y + 5 * s, 0.8f * s, ink, 0.8f * alpha, 2);
		float tx = x - 18 * s;
		if (linked) {
			g.text(Hud2D.hud(protocol == Protocol.NONE ? "LINK // OK" : protocol.name()), tx, y - 13 * s, 0.95f * s, ink, 0.95f * alpha, 2);
			g.text(Hud2D.hud(mode.name().replace('_', ' ')), tx, y - 4 * s, 0.85f * s, mode.bright, 0.9f * alpha, 2);
		} else {
			boolean shut = ClientState.shutter > 0;
			g.text(Hud2D.hud(shut ? "LINK // LOST" : "NO LENS"), tx, y - 13 * s, 0.95f * s, shut ? RED : ink, 0.9f * alpha, 2);
		}
		if (core != CoreType.NONE) {
			g.text(Hud2D.hud("CORE " + core.name()), tx, y + 4 * s, 0.8f * s, core.color, 0.9f * alpha, 2);
		}
		g.begin();
		g.line(x - 15 * s, y - 13 * s, x - 15 * s, y + 11 * s, 0.6f, color, 0.5f * alpha);
		if (linked) {
			// 싱크 게이지
			float len = 62 * s, by = y + 12.5f * s, bx = x - 18 * s - len;
			boolean ready = ClientState.sync >= 1f;
			g.rect(bx, by, len, 1.4f * s, 0x10151C, 0.55f * alpha);
			g.rect(bx, by, len * ClientState.shownSync, 1.4f * s, ready ? WHITE : color, (ready ? 0.7f + 0.3f * MathHelper.sin(now * 0.4f) : 0.9f) * alpha);
			for (int i = 0; i < ClientState.memory; i++) {
				g.rect(bx + i * 4 * s, by - 3.2f * s, 2.6f * s, 1.6f * s, GOLD, 0.95f * alpha);
			}
		}
		float ix = x - 90 * s;
		gear(g, player, ModItems.LINK_RELAY_BEACON, ix, y - 6 * s, s, color, alpha, true);
		gear(g, player, ModItems.PULSE_DECOY_FLARE, ix, y + 6 * s, s, color, alpha, false);
		g.end();
		if (hints) {
			hint(g, player, ModItems.LINK_RELAY_BEACON, Keys.BEACON, ix - 6 * s, y - 9 * s, s, color, alpha);
			hint(g, player, ModItems.PULSE_DECOY_FLARE, Keys.FLARE, ix - 6 * s, y + 3 * s, s, color, alpha);
			if (ClientState.sync >= 1f && linked && ClientState.full == 0) {
				g.text(Hud2D.hud(Text.translatable("hud.smart_arsenal.full_sync", Keys.SYNC.label())), x, y - 27 * s, 0.95f * s, WHITE, 0.7f + 0.3f * MathHelper.sin(now * 0.4f), 2);
			} else if (ammo < 6 && ClientState.canSync && !ClientGun.of(player).reloading()) {
				g.text(Hud2D.hud(Text.translatable("hud.smart_arsenal.sync_reload", Keys.RELOAD.label())), x, y - 27 * s, 0.95f * s, GOLD, 0.9f, 2);
			}
		}
	}

	private static boolean has(ClientPlayerEntity player, Item item) {
		return player.getInventory().contains(new ItemStack(item)) || player.isCreative();
	}

	/** 비콘과 플레어의 재사용 대기. */
	private static void gear(Hud2D g, ClientPlayerEntity player, Item item, float x, float y, float s, int color, float alpha, boolean diamond) {
		if (!has(player, item)) {
			return;
		}
		float wait = player.getItemCooldownManager().getCooldownProgress(item, Clock.delta()), r = 3.6f * s, a = (wait > 0 ? 0.35f : 0.95f) * alpha;
		if (diamond) {
			g.path(0.9f, color, a, true, x, y - r, x + r, y, x, y + r, x - r, y);
		} else {
			g.arc(x, y, r * 0.8f, 0.9f, 0, 360, color, a);
		}
		if (wait > 0) {
			g.arc(x, y, r + 1.6f * s, 0.9f, -90, -90 + 360 * (1 - wait), color, 0.9f * alpha);
		} else {
			g.fill(color, a, x, y - r * 0.45f, x + r * 0.45f, y, x, y + r * 0.45f, x - r * 0.45f, y);
		}
	}

	private static void hint(Hud2D g, ClientPlayerEntity player, Item item, Keys.Key key, float x, float y, float s, int color, float alpha) {
		if (has(player, item)) {
			g.text(Hud2D.hud(key.label()), x, y - 0.5f, 0.8f * s, com.smart_arsenal.client.render.RevolverDrawer.mix(color, WHITE, 0.38f), 0.9f * alpha, 2);
		}
	}

	/** 모드 이름, TP, 오버클럭처럼 잠깐 떴다 사라지는 글. */
	private static void notices(Hud2D g, float w, float h, ItemStack lens, float now) {
		float t = now - ClientState.modeAt;
		if (t >= 0 && t < 32 && ClientState.shutter == 0) {
			ScanMode mode = LensData.mode(lens);
			float a = Math.min(1, t / 3) * Math.min(1, (32 - t) / 8), y = h - 84;
			Text name = Text.translatable(mode.translationKey());
			g.text(Hud2D.hud(name), w / 2, y, 1f, mode.bright, a, 1);
			if (LensData.overclock(lens)) {
				g.text(Hud2D.hud("OVERCLOCK"), w / 2, y - 9, 0.7f, 0xFF6A2B, a, 1);
			}
			g.begin();
			for (int i = 0; i < 3; i++) {
				g.rect(w / 2 - 13 + i * 9, y + 10.5f, 8, 1.4f, ScanMode.byId(i).color, (i == mode.ordinal() ? 1f : 0.25f) * a);
			}
			g.end();
		}
		float tp = now - ClientState.tpAt;
		if (tp >= 0 && tp < 44) {
			float a = Math.min(1, tp / 3) * Math.min(1, (44 - tp) / 10);
			g.text(Hud2D.hud("+" + ClientState.tpGained + " TP"), w - 20, h * 0.5f + 34 - 6 * out(Math.min(1, tp / 8)), 1.1f, GOLD, a, 2);
		}
	}
}
