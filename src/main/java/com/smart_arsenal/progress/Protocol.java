package com.smart_arsenal.progress;

import java.util.Locale;

/** 전술 프로토콜. 고르면 렌즈 화면과 리볼버의 빛이 그 색으로 바뀐다. NONE 이면 스캔 모드의 색을 쓴다. */
public enum Protocol {
	NONE(0x9FB4C4, 0xDCE8F2, "STANDBY"), DEADEYE(0xFF9E00, 0xFFD48A, "DEADEYE_SOLVER"), NETRUNNER(0x00F0FF, 0x8CF9FF, "NETRUNNER_LINK"), GUNSLINGER(0xB5179E, 0xF08CE4, "GUNSLINGER_SYNC");

	public final int color, bright;
	/** 부팅 로그에 찍히는 이름. */
	public final String log;

	Protocol(int color, int bright, String log) {
		this.color = color;
		this.bright = bright;
		this.log = log;
	}

	public static Protocol byId(int id) {
		return id < 0 || id >= values().length ? NONE : values()[id];
	}

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}
}
