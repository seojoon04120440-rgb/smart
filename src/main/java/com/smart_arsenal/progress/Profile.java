package com.smart_arsenal.progress;

import com.smart_arsenal.item.CoreType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;

/** 플레이어 한 사람의 성장과 설정. 서버에 저장되고, 본인에게만 통째로 보낸다. */
public final class Profile {
	/** 저장 형식의 번호. 바꾸면 migrate 에 옮기는 법을 적는다. */
	public static final int VERSION = 2;
	public static final int BASE_SLOTS = 3, MAX_SLOTS = 5, PRESETS = 5;
	/** 넷째, 다섯째 칸을 여는 값. */
	public static final int[] SLOT_COST = {5, 9};

	/** 프리셋 한 장. core 는 CoreType 번호, -1 이면 건드리지 않는다. */
	public static final class Preset {
		public Protocol protocol = Protocol.NONE;
		public int core = -1;
		public final List<Perk> perks = new ArrayList<>();
		public final int[] parts = new int[PartSlot.values().length];
	}

	public int tp, points, earned;
	public Protocol protocol = Protocol.NONE;
	public int slots = BASE_SLOTS;
	/** 연 특전과 부품의 비트. */
	public int perks, parts;
	public final List<Perk> equipped = new ArrayList<>();
	public final int[] fitted = new int[PartSlot.values().length];
	public final Preset[] presets = new Preset[PRESETS];

	/** 전술 기록. */
	public int kills, hits, crits, syncReloads, intercepts;
	public final int[] protocolKills = new int[Protocol.values().length], coreShots = new int[CoreType.values().length];

	public Profile() {
		Protocol[] first = {Protocol.DEADEYE, Protocol.NETRUNNER, Protocol.GUNSLINGER, Protocol.NONE, Protocol.NONE};
		Perk[][] ideas = {{Perk.REFLEX_SNAP, Perk.THREAT_ANALYSIS, Perk.COMBAT_MEMORY}, {Perk.CHAIN_ARC, Perk.MAG_PULL, Perk.RELAY_RESONANCE}, {Perk.QUICKDRAW, Perk.COOLANT_LOOP, Perk.RICOCHET_MATH}, {}, {}};
		int[][] parts = {{2, 0, 1, 0}, {0, 1, 2, 0}, {1, 2, 0, 2}, {}, {}};
		for (int i = 0; i < PRESETS; i++) {
			presets[i] = new Preset();
			presets[i].protocol = first[i];
			presets[i].perks.addAll(List.of(ideas[i]));
			System.arraycopy(parts[i], 0, presets[i].parts, 0, parts[i].length);
		}
	}

	public boolean unlocked(Perk perk) {
		return (perks & 1 << perk.ordinal()) != 0;
	}

	public boolean has(Perk perk) {
		return equipped.contains(perk);
	}

	public boolean owns(PartSlot slot, int option) {
		return option == 0 || option > 0 && option < PartSlot.OPTIONS && (parts & slot.bit(option)) != 0;
	}

	public boolean fitted(PartSlot slot, int option) {
		return fitted[slot.ordinal()] == option;
	}

	/** 약점 명중률 0~1. */
	public float accuracy() {
		return hits == 0 ? 0 : crits / (float) hits;
	}

	// ---- 저장 ------------------------------------------------------------------

	public NbtCompound write() {
		NbtCompound n = new NbtCompound();
		n.putInt("version", VERSION);
		n.putInt("tp", tp);
		n.putInt("points", points);
		n.putInt("earned", earned);
		n.putInt("slots", slots);
		n.putInt("perks", perks);
		n.putInt("parts", parts);
		n.put("loadout", loadout(protocol, -1, equipped, fitted));
		NbtList list = new NbtList();
		for (Preset p : presets) {
			list.add(loadout(p.protocol, p.core, p.perks, p.parts));
		}
		n.put("presets", list);
		NbtCompound r = new NbtCompound();
		r.putInt("kills", kills);
		r.putInt("hits", hits);
		r.putInt("crits", crits);
		r.putInt("syncReloads", syncReloads);
		r.putInt("intercepts", intercepts);
		r.putIntArray("protocolKills", protocolKills);
		r.putIntArray("coreShots", coreShots);
		n.put("records", r);
		return n;
	}

	/** 이름으로 적어서, 나중에 순서가 바뀌거나 늘어나도 읽을 수 있게 한다. */
	private static NbtCompound loadout(Protocol protocol, int core, List<Perk> perks, int[] parts) {
		NbtCompound n = new NbtCompound();
		n.putString("protocol", protocol.name());
		n.putString("core", core < 0 ? "" : CoreType.byId(core).name());
		n.putString("perks", String.join(",", perks.stream().map(Enum::name).toList()));
		n.putIntArray("parts", parts);
		return n;
	}

	public static Profile read(NbtCompound n) {
		migrate(n);
		Profile p = new Profile();
		p.tp = Math.max(0, n.getInt("tp"));
		p.points = Math.max(0, n.getInt("points"));
		p.earned = Math.max(p.tp, n.getInt("earned"));
		p.slots = Math.max(BASE_SLOTS, Math.min(MAX_SLOTS, n.getInt("slots")));
		p.perks = n.getInt("perks") & (1 << Perk.values().length) - 1;
		p.parts = n.getInt("parts");
		NbtCompound own = n.getCompound("loadout");
		p.protocol = protocol(own);
		perks(own, p.equipped);
		p.equipped.removeIf(perk -> !p.unlocked(perk));
		while (p.equipped.size() > p.slots) {
			p.equipped.remove(p.equipped.size() - 1);
		}
		parts(own, p.fitted);
		for (PartSlot slot : PartSlot.values()) {
			if (!p.owns(slot, p.fitted[slot.ordinal()])) {
				p.fitted[slot.ordinal()] = 0;
			}
		}
		NbtList list = n.getList("presets", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < Math.min(PRESETS, list.size()); i++) {
			NbtCompound c = list.getCompound(i);
			Preset preset = p.presets[i];
			preset.protocol = protocol(c);
			String core = c.getString("core");
			preset.core = core.isEmpty() ? -1 : CoreType.byName(core).ordinal();
			preset.perks.clear();
			perks(c, preset.perks);
			parts(c, preset.parts);
		}
		NbtCompound r = n.getCompound("records");
		p.kills = r.getInt("kills");
		p.hits = r.getInt("hits");
		p.crits = r.getInt("crits");
		p.syncReloads = r.getInt("syncReloads");
		p.intercepts = r.getInt("intercepts");
		copy(r.getIntArray("protocolKills"), p.protocolKills);
		copy(r.getIntArray("coreShots"), p.coreShots);
		return p;
	}

	/** 옛 저장을 지금 형식으로 옮긴다. */
	private static void migrate(NbtCompound n) {
		int from = n.contains("version") ? n.getInt("version") : 1;
		if (from < 2 && !n.contains("loadout")) {
			// 1: 프로토콜과 특전이 바깥에 번호로 적혀 있었다
			List<Perk> perks = new ArrayList<>();
			for (int id : n.getIntArray("equipped")) {
				Perk perk = Perk.byId(id);
				if (perk != null) {
					perks.add(perk);
				}
			}
			n.put("loadout", loadout(Protocol.byId(n.getInt("protocol")), -1, perks, Arrays.copyOf(n.getIntArray("fitted"), PartSlot.values().length)));
		}
		n.putInt("version", VERSION);
	}

	private static Protocol protocol(NbtCompound n) {
		for (Protocol p : Protocol.values()) {
			if (p.name().equals(n.getString("protocol"))) {
				return p;
			}
		}
		return Protocol.NONE;
	}

	private static void perks(NbtCompound n, List<Perk> out) {
		for (String name : n.getString("perks").split(",")) {
			for (Perk p : Perk.values()) {
				if (p.name().equals(name) && !out.contains(p)) {
					out.add(p);
				}
			}
		}
	}

	private static void parts(NbtCompound n, int[] out) {
		copy(n.getIntArray("parts"), out);
		for (int i = 0; i < out.length; i++) {
			out[i] = Math.floorMod(out[i], PartSlot.OPTIONS);
		}
	}

	private static void copy(int[] from, int[] to) {
		System.arraycopy(from, 0, to, 0, Math.min(from.length, to.length));
	}
}
