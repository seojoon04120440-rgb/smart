package com.smart_arsenal.item;

/** AI 렌즈의 스캔 모드. 색은 렌즈 화면과 리볼버의 빛에 똑같이 쓰인다. */
public enum ScanMode {
	WIDE_LOCK("wide_lock", 0x00F0FF, 0x8CF9FF), WEAKPOINT_CRIT("weakpoint_crit", 0xFF9E00, 0xFFD48A), WALL_PIERCE("wall_pierce", 0xB5179E, 0xF08CE4);

	public final String key;
	/** 테마 색과, 어두운 배경에서도 읽히는 밝은 색. */
	public final int color, bright;

	ScanMode(String key, int color, int bright) {
		this.key = key;
		this.color = color;
		this.bright = bright;
	}

	public static ScanMode byId(int id) {
		return values()[Math.floorMod(id, values().length)];
	}

	public ScanMode next(int step) {
		return byId(ordinal() + step);
	}

	public String translationKey() {
		return "scan.smart_arsenal." + key;
	}
}
