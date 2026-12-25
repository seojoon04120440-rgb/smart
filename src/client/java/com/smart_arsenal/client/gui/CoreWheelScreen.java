package com.smart_arsenal.client.gui;

import com.smart_arsenal.client.ClientState;
import com.smart_arsenal.client.Keys;
import com.smart_arsenal.client.SmartArsenalClient;
import com.smart_arsenal.client.hud.Hud2D;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.RevolverData;
import com.smart_arsenal.item.SmartRevolverItem;
import com.smart_arsenal.registry.ModSounds;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

/** 코어 휠: 키를 누르고 있는 동안만 떠 있고, 떼는 순간 가리키던 코어로 갈아 끼운다. */
public class CoreWheelScreen extends Screen {
	/** 화면 캡처용: 키를 떼도 닫히지 않는다. */
	public static boolean stay;
	private int hover = -1;
	private float open;

	public CoreWheelScreen() {
		super(Text.translatable("screen.smart_arsenal.core_wheel"));
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	private boolean has(CoreType type) {
		return type == CoreType.NONE || client.player.isCreative() || client.player.getInventory().contains(new ItemStack(type.item())) || type == RevolverData.core(client.player.getMainHandStack());
	}

	@Override
	public void tick() {
		InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(Keys.CORE.binding);
		if (!SmartRevolverItem.isHeld(client.player)) {
			close();
		} else if (!stay && key.getCategory() == InputUtil.Type.KEYSYM && !InputUtil.isKeyPressed(client.getWindow().getHandle(), key.getCode())) {
			choose();
		}
	}

	private void choose() {
		if (hover >= 0) {
			CoreType type = CoreType.byId(hover);
			if (has(type) && type != RevolverData.core(client.player.getMainHandStack())) {
				SmartArsenalClient.core(hover);
			}
		}
		close();
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		choose();
		return true;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		open = Math.min(1, open + delta * 0.28f);
		float cx = width / 2f, cy = height / 2f, ease = 1 - (1 - open) * (1 - open) * (1 - open), in = 34 * ease, out = 72 * ease;
		double dx = mouseX - cx, dy = mouseY - cy;
		int before = hover;
		hover = Math.hypot(dx, dy) < 14 ? -1 : Math.floorMod((int) Math.round((Math.toDegrees(Math.atan2(dy, dx)) + 90) / 60), 6);
		if (hover != before && hover >= 0) {
			client.player.playSound(ModSounds.REVOLVER_LOCK_BEEP, 0.25f, 1f + hover * 0.08f);
		}
		CoreType now = RevolverData.core(client.player.getMainHandStack());
		Hud2D g = new Hud2D(context);
		g.begin();
		// 실린더처럼 여섯 칸으로 나뉜 고리
		for (int i = 0; i < 6; i++) {
			CoreType type = CoreType.byId(i);
			float mid = i * 60 - 90, push = i == hover ? 5 : 0, a = (float) Math.toRadians(mid), px = cx + (float) Math.cos(a) * push, py = cy + (float) Math.sin(a) * push;
			boolean has = has(type);
			g.sector(px, py, in, out, mid - 28, mid + 28, 0x0B0F16, 0.82f * ease, 0.68f * ease);
			if (i == hover && has) {
				g.sector(px, py, in, out, mid - 28, mid + 28, type.color, 0.10f, 0.42f);
			}
			g.arc(px, py, out, 1.2f, mid - 28, mid + 28, type.color, (has ? i == hover ? 1f : 0.65f : 0.18f) * ease);
			g.arc(px, py, in, 0.7f, mid - 28, mid + 28, type.color, (has ? 0.6f : 0.15f) * ease);
			if (type == now) {
				g.arc(px, py, in - 4, 2f, mid - 20, mid + 20, type.color, ease);
			}
		}
		g.arc(cx, cy, in - 9, 0.6f, 0, 360, ClientState.color(), 0.5f * ease);
		g.end();
		for (int i = 0; i < 6; i++) {
			CoreType type = CoreType.byId(i);
			double a = Math.toRadians(i * 60 - 90);
			float r = (in + out) / 2 + (i == hover ? 5 : 0), x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
			if (type == CoreType.NONE) {
				g.text(Hud2D.hud("\u2715"), x, y - 4, 1f, type.color, 0.8f * ease, 1);
			} else if (has(type)) {
				context.drawItem(new ItemStack(type.item()), Math.round(x - 8), Math.round(y - 8));
			} else {
				g.text(Hud2D.hud("--"), x, y - 4, 1f, type.color, 0.35f * ease, 1);
			}
		}
		if (hover >= 0) {
			CoreType type = CoreType.byId(hover);
			g.text(Hud2D.title(Text.translatable("core.smart_arsenal." + type.key())), cx, cy + out + 12, 1f, type.color, ease, 1);
			Text line = has(type) ? Text.translatable("tooltip.smart_arsenal.core." + type.key()) : Text.translatable("screen.smart_arsenal.core_missing");
			g.text(line, cx, cy + out + 25, 0.8f, 0xC8D4E0, 0.9f * ease, 1);
		}
	}
}
