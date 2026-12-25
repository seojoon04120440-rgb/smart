package com.smart_arsenal.item;

import com.smart_arsenal.registry.ModItems;
import java.util.Locale;
import net.minecraft.item.Item;

/** 실린더 코어. 색은 실린더의 코어 고리와 탄 궤적에 쓰인다. */
public enum CoreType {
	NONE(0xC8D6E0), SHOCK(0x62B4FF), PIERCE(0xC46BFF), RICOCHET(0x7CFF6B), MAGNET(0xFF5C5C), ECHO(0xE9F4FF);

	public final int color;

	CoreType(int color) {
		this.color = color;
	}

	public static CoreType byName(String name) {
		for (CoreType type : values()) {
			if (type.name().equals(name)) {
				return type;
			}
		}
		return NONE;
	}

	public static CoreType byId(int id) {
		return id < 0 || id >= values().length ? NONE : values()[id];
	}

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** 이 코어의 아이템. NONE 이면 null. */
	public Item item() {
		return this == NONE ? null : ModItems.CORES.get(this);
	}
}
