package com.smart_arsenal.progress;

import com.smart_arsenal.ArsenalConfig;
import com.smart_arsenal.combat.Arsenal;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.RevolverData;
import com.smart_arsenal.item.SmartRevolverItem;
import com.smart_arsenal.network.Net;
import com.smart_arsenal.network.Net.Fx;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;

/** 프로토콜, 특전, 부품, 프리셋을 바꾸는 창구이자 TP 를 주는 곳. 메뉴가 보낸 요청은 모두 여기서 다시 검사한다. */
public final class Progress {
	/** 메뉴의 요청. a, b 의 뜻은 종류마다 다르다. */
	public enum Action {
		/** a = 프로토콜. */
		PROTOCOL,
		/** a = 특전. */
		UNLOCK_PERK, EQUIP_PERK, REMOVE_PERK,
		/** 다음 특전 칸을 연다. */
		UNLOCK_SLOT,
		/** a = 부품 자리, b = 종류. */
		UNLOCK_PART, FIT_PART,
		/** a = 프리셋 번호. */
		SAVE_PRESET, LOAD_PRESET
	}

	/** 반복 파밍을 막는 기록. 저장하지 않는다. */
	private static final class Farm {
		final Map<EntityType<?>, Float> killed = new HashMap<>();
		final Set<UUID> pinged = new HashSet<>();
		int seen, nextSync;
	}

	private static final Map<UUID, Farm> FARMS = new HashMap<>();

	private Progress() {
	}

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> FARMS.remove(handler.player.getUuid()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> FARMS.clear());
	}

	public static Profile of(ServerPlayerEntity player) {
		return ProfileStore.of(player.getServer()).get(player.getUuid());
	}

	/** 바뀐 것을 저장하고 본인에게 알린다. */
	public static void changed(ServerPlayerEntity player) {
		ProfileStore.of(player.getServer()).markDirty();
		stamp(player);
		send(player);
	}

	public static void refresh(ServerPlayerEntity player) {
		send(player);
	}

	private static void send(ServerPlayerEntity player) {
		PacketByteBuf buf = PacketByteBufs.create();
		buf.writeNbt(of(player).write());
		Net.profile(player, buf);
	}

	/** 다른 사람에게도 보이도록, 들고 있는 리볼버에 프로토콜과 부품을 새긴다. */
	public static void stamp(ServerPlayerEntity player) {
		if (SmartRevolverItem.isHeld(player)) {
			Profile p = of(player);
			RevolverData.look(player.getMainHandStack(), p.protocol.ordinal(), p.fitted);
		}
	}

	// ---- 메뉴의 요청 ----------------------------------------------------------------

	/** @return 받아들였으면 true */
	public static boolean handle(ServerPlayerEntity player, Action action, int a, int b) {
		Profile p = of(player);
		boolean done = switch (action) {
			case PROTOCOL -> protocol(player, p, Protocol.byId(a));
			case UNLOCK_PERK -> unlock(player, p, Perk.byId(a));
			case EQUIP_PERK -> {
				Perk perk = Perk.byId(a);
				yield perk != null && p.unlocked(perk) && !p.has(perk) && p.equipped.size() < p.slots && p.equipped.add(perk);
			}
			case REMOVE_PERK -> p.equipped.remove(Perk.byId(a));
			case UNLOCK_SLOT -> {
				int at = p.slots - Profile.BASE_SLOTS;
				if (p.slots >= Profile.MAX_SLOTS || p.tp < Profile.SLOT_COST[at]) {
					yield false;
				}
				p.tp -= Profile.SLOT_COST[at];
				p.slots++;
				Net.own(player, Fx.UNLOCK, player.getEyePos(), 1, 0, p.slots, List.of());
				yield true;
			}
			case UNLOCK_PART -> {
				PartSlot slot = PartSlot.byId(a);
				if (slot == null || b <= 0 || b >= PartSlot.OPTIONS || p.owns(slot, b) || p.tp < PartSlot.COST) {
					yield false;
				}
				p.tp -= PartSlot.COST;
				p.parts |= slot.bit(b);
				p.fitted[a] = b;
				Net.own(player, Fx.UNLOCK, player.getEyePos(), 2, 0, a * 10 + b, List.of());
				yield true;
			}
			case FIT_PART -> {
				PartSlot slot = PartSlot.byId(a);
				if (slot == null || !p.owns(slot, b) || p.fitted[a] == b) {
					yield false;
				}
				p.fitted[a] = b;
				yield true;
			}
			case SAVE_PRESET -> {
				if (a < 0 || a >= Profile.PRESETS) {
					yield false;
				}
				Profile.Preset preset = p.presets[a];
				preset.protocol = p.protocol;
				preset.core = SmartRevolverItem.isHeld(player) ? RevolverData.core(player.getMainHandStack()).ordinal() : -1;
				preset.perks.clear();
				preset.perks.addAll(p.equipped);
				System.arraycopy(p.fitted, 0, preset.parts, 0, preset.parts.length);
				yield true;
			}
			case LOAD_PRESET -> a >= 0 && a < Profile.PRESETS && load(player, p, p.presets[a]);
		};
		if (done) {
			changed(player);
		}
		return done;
	}

	private static boolean protocol(ServerPlayerEntity player, Profile p, Protocol next) {
		if (p.protocol == next) {
			return false;
		}
		p.protocol = next;
		stamp(player);
		Arsenal.relink(player);
		Net.fx(player, Fx.PROTOCOL, player.getEyePos(), next.ordinal(), 0, 0, List.of());
		return true;
	}

	private static boolean unlock(ServerPlayerEntity player, Profile p, Perk perk) {
		if (perk == null || p.unlocked(perk) || p.tp < perk.cost || perk.before() != null && !p.unlocked(perk.before())) {
			return false;
		}
		p.tp -= perk.cost;
		p.perks |= 1 << perk.ordinal();
		if (p.equipped.size() < p.slots) {
			p.equipped.add(perk);
		}
		Net.own(player, Fx.UNLOCK, player.getEyePos(), 0, 0, perk.ordinal(), List.of());
		return true;
	}

	/** 아직 열지 않은 특전과 부품은 건너뛰고, 없는 코어는 그대로 둔다. TP 와 해금은 건드리지 않는다. */
	private static boolean load(ServerPlayerEntity player, Profile p, Profile.Preset preset) {
		p.equipped.clear();
		for (Perk perk : preset.perks) {
			if (p.unlocked(perk) && p.equipped.size() < p.slots) {
				p.equipped.add(perk);
			}
		}
		for (PartSlot slot : PartSlot.values()) {
			int want = preset.parts[slot.ordinal()];
			p.fitted[slot.ordinal()] = p.owns(slot, want) ? want : 0;
		}
		protocol(player, p, preset.protocol);
		if (preset.core >= 0) {
			Arsenal.installCore(player, CoreType.byId(preset.core));
		}
		return true;
	}

	// ---- 전술 포인트 ----------------------------------------------------------------

	private static Farm farm(ServerPlayerEntity player) {
		Farm f = FARMS.computeIfAbsent(player.getUuid(), id -> new Farm());
		int now = player.getServer().getTicks();
		if (now - f.seen >= 200) {
			// 시간이 지나면 같은 몹을 다시 잡아도 점수가 돌아온다
			float back = (now - f.seen) / 1200f * ArsenalConfig.FARM_RECOVER;
			f.killed.replaceAll((type, n) -> n - back);
			f.killed.values().removeIf(n -> n <= 0);
			f.seen = now;
			if (f.pinged.size() > 400) {
				f.pinged.clear();
			}
		}
		return f;
	}

	/** 점수를 더하고, 모이면 TP 로 바꾼다. */
	private static void points(ServerPlayerEntity player, Profile p, int amount) {
		if (amount <= 0) {
			return;
		}
		p.points += amount;
		int gained = p.points / Math.max(1, ArsenalConfig.TP_POINTS);
		if (gained > 0) {
			p.points %= Math.max(1, ArsenalConfig.TP_POINTS);
			p.tp += gained;
			p.earned += gained;
			Net.own(player, Fx.TP, player.getEyePos(), gained, p.tp, 0, List.of());
		}
	}

	/** 소환하지 않은 적대적인 몹만 점수를 준다. 같은 종류를 되풀이해 잡으면 점점 줄어 0 이 된다. */
	public static void kill(ServerPlayerEntity player, LivingEntity target, boolean foe) {
		Profile p = of(player);
		p.kills++;
		p.protocolKills[p.protocol.ordinal()]++;
		Farm f = farm(player);
		f.pinged.remove(target.getUuid());
		if (foe) {
			float count = f.killed.merge(target.getType(), 1f, Float::sum) - 1, rate = Math.max(0, 1 - count / Math.max(1, ArsenalConfig.FARM_LIMIT));
			int base = switch (Threat.grade(Threat.nature(target))) {
				case GREEN -> ArsenalConfig.POINTS_GREEN;
				case YELLOW -> ArsenalConfig.POINTS_YELLOW;
				case ORANGE -> ArsenalConfig.POINTS_ORANGE;
				case RED -> ArsenalConfig.POINTS_RED;
			};
			points(player, p, Math.round(base * rate));
		}
		changed(player);
	}

	/** 약점 점수는 적 하나에 한 번뿐이다. */
	public static void hit(ServerPlayerEntity player, LivingEntity target, boolean crit, boolean foe) {
		Profile p = of(player);
		p.hits++;
		if (crit) {
			p.crits++;
			Farm f = farm(player);
			if (foe && f.pinged.add(target.getUuid()) && f.killed.getOrDefault(target.getType(), 0f) < ArsenalConfig.FARM_LIMIT) {
				points(player, p, ArsenalConfig.POINTS_CRIT);
			}
		}
		ProfileStore.of(player.getServer()).markDirty();
	}

	/** 싱크 리로드 점수는 근처에 적이 있을 때, 30초에 한 번만. */
	public static void syncReload(ServerPlayerEntity player, boolean fighting) {
		Profile p = of(player);
		p.syncReloads++;
		Farm f = farm(player);
		int now = player.getServer().getTicks();
		if (fighting && now >= f.nextSync) {
			f.nextSync = now + ArsenalConfig.SYNC_POINT_COOLDOWN;
			points(player, p, ArsenalConfig.POINTS_SYNC);
		}
		changed(player);
	}

	public static void shot(ServerPlayerEntity player, ItemStack gun) {
		of(player).coreShots[RevolverData.core(gun).ordinal()]++;
	}

	/** 명령어용. */
	public static void give(ServerPlayerEntity player, int tp) {
		Profile p = of(player);
		p.tp = Math.max(0, p.tp + tp);
		p.earned = Math.max(p.earned, p.tp);
		changed(player);
	}
}
