package com.smart_arsenal.client;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** 조작 키. 다른 모드와 같은 키를 써도 함께 눌리도록 키보드를 직접 읽는다. 설정의 조작 화면에서 바꿀 수 있다. */
public final class Keys {
	private static final List<Key> ALL = new ArrayList<>();
	public static final Key MODE = new Key("scan_mode", GLFW.GLFW_KEY_V), RELOAD = new Key("reload", GLFW.GLFW_KEY_R), CORE = new Key("core_wheel", GLFW.GLFW_KEY_C), BEACON = new Key("throw_beacon", GLFW.GLFW_KEY_G),
			FLARE = new Key("throw_flare", GLFW.GLFW_KEY_H), SYNC = new Key("full_sync", GLFW.GLFW_KEY_X), PROTOCOL = new Key("protocol", GLFW.GLFW_KEY_J), MENU = new Key("menu", GLFW.GLFW_KEY_N);

	public static final class Key {
		public final KeyBinding binding;
		private boolean down, pressed;

		private Key(String name, int code) {
			binding = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.smart_arsenal." + name, InputUtil.Type.KEYSYM, code, "key.categories.smart_arsenal"));
			ALL.add(this);
		}

		/** 이번 틱에 새로 눌렸는가. */
		public boolean pressed() {
			return pressed;
		}

		public boolean down() {
			return down;
		}

		public Text label() {
			return binding.getBoundKeyLocalizedText();
		}
	}

	private Keys() {
	}

	public static void register() {
		// 클래스가 읽히는 순간 위의 키가 등록된다
	}

	public static void tick(MinecraftClient client) {
		for (Key key : ALL) {
			boolean now = client.currentScreen == null && held(client, key.binding);
			key.pressed = now && !key.down;
			key.down = now;
		}
	}

	private static boolean held(MinecraftClient client, KeyBinding binding) {
		InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(binding);
		long window = client.getWindow().getHandle();
		if (key.getCode() < 0) {
			return false;
		}
		return key.getCategory() == InputUtil.Type.MOUSE ? GLFW.glfwGetMouseButton(window, key.getCode()) == GLFW.GLFW_PRESS : key.getCategory() == InputUtil.Type.KEYSYM && InputUtil.isKeyPressed(window, key.getCode());
	}
}
