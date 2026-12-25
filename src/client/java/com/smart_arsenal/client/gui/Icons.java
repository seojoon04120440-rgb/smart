package com.smart_arsenal.client.gui;

import com.smart_arsenal.SmartArsenal;
import com.smart_arsenal.progress.Perk;
import com.smart_arsenal.progress.Protocol;
import net.minecraft.util.Identifier;

/** 직접 그린 선 아이콘 (tools/gen_icons.py). 흰색이라 색을 입혀 쓴다. */
public final class Icons {
	private Icons() {
	}

	public static Identifier perk(Perk perk) {
		return SmartArsenal.id("textures/gui/perk/" + perk.key() + ".png");
	}

	public static Identifier protocol(Protocol protocol) {
		return SmartArsenal.id("textures/gui/protocol/" + protocol.key() + ".png");
	}
}
