package com.smart_arsenal.network;

import com.smart_arsenal.SmartArsenal;
import com.smart_arsenal.combat.Arsenal;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.progress.Progress;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** 모든 패킷. C2S 는 입력만 보내고, 판정은 서버가 한다. */
public final class Net {
	/** C2S */
	public static final Identifier FIRE = SmartArsenal.id("fire"), LOCK = SmartArsenal.id("lock"), RELOAD = SmartArsenal.id("reload"), SCAN_MODE = SmartArsenal.id("scan_mode"),
			OVERCLOCK = SmartArsenal.id("overclock"), FULL_SYNC = SmartArsenal.id("full_sync"), CORE = SmartArsenal.id("core"), THROW = SmartArsenal.id("throw"), PROGRESS = SmartArsenal.id("progress");
	/** S2C */
	public static final Identifier STATE = SmartArsenal.id("state"), FX = SmartArsenal.id("fx"), PROFILE = SmartArsenal.id("profile"), SCAN = SmartArsenal.id("scan");

	/** LOCK 패킷의 첫 바이트. */
	public static final int LOCK_START = 0, LOCK_RELEASE = 1, LOCK_CANCEL = 2, LOCK_VIEW = 3;

	/** 락온 하나의 표시. */
	public static final int PINNED = 1, CRIT = 2, CHAIN = 4, HIDDEN = 8;

	/** 보이고 들리는 일들. a, b, id, 점 목록의 뜻은 종류마다 다르다. */
	public enum Fx {
		/** 단발. pos = 총구, 점 = 끝, a = 0 허공 1 블록 2 몸 3 약점, id = 스캔 모드(렌즈 없으면 -1). */
		SHOT,
		/** 일제 사격 시작. a = 발 수. */
		SALVO,
		/** 유도탄 한 발이 떠남. a = 슬롯, id = 탄. */
		LAUNCH,
		/** 유도탄 적중. a = 1 약점, b = 피해, id = 맞은 엔티티. */
		HIT,
		/** 쓰러뜨림. id = 엔티티. */
		KILL,
		/** 탄이 벽에 막힘 / 뚫음 / 튕김 / 비콘을 거쳐 방향을 바꿈 / 공명 레인을 지나 빨라짐. */
		IMPACT, PUNCH, RICOCHET, RELAY, BOOST,
		/** 감전 줄기. 점 = 튄 자리들. */
		ARC,
		/** 투사체 격추. */
		INTERCEPT,
		/** 장전. a = 걸리는 틱, b = 1 이면 싱크. */
		RELOAD,
		/** 렌즈 부팅 / 과열 셔터 / 모드 바꾸기(a = 모드) / 오버클럭(a = 1 켬) / 풀 싱크. */
		BOOT, SHUTTER, MODE, OVERCLOCK, FULL_SYNC,
		/** 벽 너머 핑. id 는 쓰지 않고, 점 = {발 위치, (폭, 키, 0)} 쌍. */
		PING,
		/** 비콘 전개 / 플레어 맥동(a = 반경). */
		BEACON, FLARE,
		/** 코어 교체. a = 코어 번호. */
		CORE,
		/** 프로토콜 바꾸기 (a = 프로토콜). 해금 (a = 0 특전 1 칸 2 부품). TP 얻음 (a = 얻은 수, b = 가진 수). */
		PROTOCOL, UNLOCK, TP,
		/** 렌즈가 겨눈 단발. 점 = 휘어 가는 길, a = 닿기까지의 틱, b = 코어, id = 1 이면 방아쇠를 당긴 본탄, 0 이면 딸려 간 작은 탄. */
		SMART;

		public static Fx byId(int id) {
			return values()[Math.floorMod(id, values().length)];
		}
	}

	private Net() {
	}

	public static void registerServer() {
		ServerPlayNetworking.registerGlobalReceiver(FIRE, (server, player, handler, buf, sender) -> {
			// 쏜 순간의 시선을 같이 받아, 서버의 각도가 한 틱 늦어도 조준한 곳으로 나간다
			float yaw = buf.readFloat(), pitch = buf.readFloat();
			server.execute(() -> Arsenal.fire(player, yaw, pitch));
		});
		ServerPlayNetworking.registerGlobalReceiver(LOCK, (server, player, handler, buf, sender) -> {
			int kind = buf.readByte();
			float tanX = buf.readFloat(), tanY = buf.readFloat();
			server.execute(() -> Arsenal.lock(player, kind, tanX, tanY));
		});
		ServerPlayNetworking.registerGlobalReceiver(RELOAD, (server, player, handler, buf, sender) -> server.execute(() -> Arsenal.reload(player)));
		ServerPlayNetworking.registerGlobalReceiver(SCAN_MODE, (server, player, handler, buf, sender) -> {
			int step = buf.readByte() < 0 ? -1 : 1;
			server.execute(() -> Arsenal.scanMode(player, step));
		});
		ServerPlayNetworking.registerGlobalReceiver(OVERCLOCK, (server, player, handler, buf, sender) -> server.execute(() -> Arsenal.overclock(player)));
		ServerPlayNetworking.registerGlobalReceiver(FULL_SYNC, (server, player, handler, buf, sender) -> server.execute(() -> Arsenal.fullSync(player)));
		ServerPlayNetworking.registerGlobalReceiver(CORE, (server, player, handler, buf, sender) -> {
			CoreType core = CoreType.byId(buf.readByte());
			server.execute(() -> Arsenal.installCore(player, core));
		});
		ServerPlayNetworking.registerGlobalReceiver(THROW, (server, player, handler, buf, sender) -> {
			int kind = buf.readByte();
			server.execute(() -> Arsenal.quickThrow(player, kind));
		});
		ServerPlayNetworking.registerGlobalReceiver(PROGRESS, (server, player, handler, buf, sender) -> {
			int kind = buf.readByte(), a = buf.readByte(), b = buf.readByte();
			server.execute(() -> {
				if (kind >= 0 && kind < Progress.Action.values().length) {
					Progress.handle(player, Progress.Action.values()[kind], a, b);
				} else {
					// 메뉴를 열 때 최신 기록을 달라고 한다
					Progress.refresh(player);
				}
			});
		});
	}

	public static void profile(ServerPlayerEntity player, PacketByteBuf buf) {
		if (ServerPlayNetworking.canSend(player, PROFILE)) {
			ServerPlayNetworking.send(player, PROFILE, buf);
		}
	}

	public static void scan(ServerPlayerEntity player, PacketByteBuf buf) {
		if (ServerPlayNetworking.canSend(player, SCAN)) {
			ServerPlayNetworking.send(player, SCAN, buf);
		}
	}

	public static void state(ServerPlayerEntity player, PacketByteBuf buf) {
		if (ServerPlayNetworking.canSend(player, STATE)) {
			ServerPlayNetworking.send(player, STATE, buf);
		}
	}

	/** 주인공과, 그를 보고 있는 모두에게. */
	public static void fx(ServerPlayerEntity player, Fx fx, Vec3d pos, float a, float b, int id, List<Vec3d> points) {
		fx(player, fx, player, pos, a, b, id, points);
	}

	/** @param around 이 엔티티를 보고 있는 사람들에게 보낸다. 멀리 날아간 탄은 탄을 기준으로 삼는다. */
	public static void fx(ServerPlayerEntity player, Fx fx, Entity around, Vec3d pos, float a, float b, int id, List<Vec3d> points) {
		PacketByteBuf buf = write(player, fx, pos, a, b, id, points);
		boolean self = false;
		for (ServerPlayerEntity other : PlayerLookup.tracking(around)) {
			self |= other == player;
			send(other, buf);
		}
		if (!self) {
			send(player, buf);
		}
	}

	/** 본인에게만. */
	public static void own(ServerPlayerEntity player, Fx fx, Vec3d pos, float a, float b, int id, List<Vec3d> points) {
		send(player, write(player, fx, pos, a, b, id, points));
	}

	private static void send(ServerPlayerEntity to, PacketByteBuf buf) {
		if (ServerPlayNetworking.canSend(to, FX)) {
			ServerPlayNetworking.send(to, FX, new PacketByteBuf(buf.copy()));
		}
	}

	private static PacketByteBuf write(ServerPlayerEntity player, Fx fx, Vec3d pos, float a, float b, int id, List<Vec3d> points) {
		PacketByteBuf buf = PacketByteBufs.create();
		buf.writeByte(fx.ordinal());
		buf.writeVarInt(player.getId());
		buf.writeDouble(pos.x);
		buf.writeDouble(pos.y);
		buf.writeDouble(pos.z);
		buf.writeFloat(a);
		buf.writeFloat(b);
		buf.writeVarInt(id);
		buf.writeByte(points.size());
		for (Vec3d p : points) {
			// 가까운 상대 좌표라 float 로 충분하다
			buf.writeFloat((float) (p.x - pos.x));
			buf.writeFloat((float) (p.y - pos.y));
			buf.writeFloat((float) (p.z - pos.z));
		}
		return buf;
	}
}
