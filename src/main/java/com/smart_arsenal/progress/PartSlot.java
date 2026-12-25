package com.smart_arsenal.progress;

import java.util.Locale;

/** 리볼버의 부품 자리. 자리마다 세 가지가 있고, 0번은 처음부터 끼워져 있다. 실린더 코어는 아이템이라 여기 없다. */
public enum PartSlot {
	OPTIC("holo", "reflex", "prism"), COOLER("fin", "cryo", "turbine"), GUIDE("single", "quad", "array"), STABILIZER("bare", "compensator", "gyro");

	public static final int OPTIONS = 3, COST = 3;
	public final String[] options;

	PartSlot(String... options) {
		this.options = options;
	}

	public static PartSlot byId(int id) {
		return id < 0 || id >= values().length ? null : values()[id];
	}

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** 해금 비트의 자리. */
	public int bit(int option) {
		return 1 << ordinal() * OPTIONS + option;
	}
}
