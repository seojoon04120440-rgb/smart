package com.smart_arsenal.progress;

import java.util.Locale;

/** 특전 12종. 세 갈래(프로토콜 색)로 나뉘고, 갈래마다 아래에서 위로 차례대로 연다. */
public enum Perk {
	REFLEX_SNAP(0, 0, 1), OVERCLOCK_VENT(1, 3, 4), CHAIN_ARC(1, 0, 1), PHANTOM_ECHO(2, 3, 4), RICOCHET_MATH(2, 2, 3), MAG_PULL(1, 1, 2), RELAY_RESONANCE(1, 2, 3), INTERCEPT_PROTOCOL(0, 2, 3),
	QUICKDRAW(2, 0, 1), THREAT_ANALYSIS(0, 1, 2), COOLANT_LOOP(2, 1, 2), COMBAT_MEMORY(0, 3, 4);

	/** 갈래 (0 DEADEYE, 1 NETRUNNER, 2 GUNSLINGER) 와 그 안의 층, 해금에 드는 TP. */
	public final int branch, tier, cost;

	Perk(int branch, int tier, int cost) {
		this.branch = branch;
		this.tier = tier;
		this.cost = cost;
	}

	public static Perk byId(int id) {
		return id < 0 || id >= values().length ? null : values()[id];
	}

	/** 먼저 열어야 하는 특전. 맨 아래층이면 null. */
	public Perk before() {
		for (Perk p : values()) {
			if (p.branch == branch && p.tier == tier - 1) {
				return p;
			}
		}
		return null;
	}

	public Protocol protocol() {
		return Protocol.byId(branch + 1);
	}

	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}
}
