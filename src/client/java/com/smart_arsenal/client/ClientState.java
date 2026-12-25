package com.smart_arsenal.client;

import com.smart_arsenal.ArsenalConfig;
import com.smart_arsenal.item.LensData;
import com.smart_arsenal.item.LensSlots;
import com.smart_arsenal.item.ScanMode;
import com.smart_arsenal.item.SmartRevolverItem;
import com.smart_arsenal.item.Theme;
import com.smart_arsenal.network.Net;
import com.smart_arsenal.progress.Profile;
import com.smart_arsenal.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.MathHelper;

/** 내 렌즈와 총의 연결 상태. 서버가 보낸 값과 부팅 연출의 시계가 여기 있다. */
public final class ClientState {
	/** 락온 하나. born = 잡힌 시각, 화면 연출에 쓴다. */
	public static final class Lock {
		public final int entity;
		public int flags, marks;
		public final float born;

		Lock(int entity, int flags, float born) {
			this.entity = entity;
			this.flags = flags;
			this.born = born;
		}

		public boolean is(int flag) {
			return (flags & flag) != 0;
		}
	}

	public static float heat, shownHeat, sync, shownSync;
	public static int shutter, full, gaze, memory, hot;
	public static boolean locking, canSync, busy;
	/** 단발이 향할 다음 대상의 엔티티 번호. 없으면 -1. */
	public static int next = -1;
	public static float nextAt = -10000;
	public static final List<Lock> LOCKS = new ArrayList<>();
	/** 둘레의 적: 엔티티 → 위협도(0~3) + 4 보임 + 8 표식. */
	public static final Map<Integer, Integer> SCAN = new HashMap<>();
	public static Profile profile = new Profile();

	/** 부팅: 시작 시각, 걸리는 틱, 종류 (0 렌즈 끼움, 1 셔터 뒤 재가동, 2 프로토콜). */
	private static float bootAt = -10000, bootTicks = 20;
	public static int bootKind;
	/** 눈을 깜빡인 시각, 모드 색이 바뀌기 시작한 시각과 그 전의 색, 셔터가 닫힌 시각. */
	public static float blinkAt = -10000, tintAt = -10000, shutAt = -10000, modeAt = -10000, syncReadyAt = -10000;
	private static int tintFrom, tint;
	/** 최근의 명중 표시: 시각, 0 보통 1 약점 2 처치. */
	public static float hitAt = -10000, tpAt = -10000;
	public static int hitKind, tpGained;

	private ClientState() {
	}

	public static void clear() {
		LOCKS.clear();
		SCAN.clear();
		heat = shownHeat = sync = shownSync = 0;
		shutter = full = gaze = memory = 0;
		locking = canSync = busy = false;
		next = -1;
		profile = new Profile();
		bootAt = blinkAt = tintAt = shutAt = modeAt = hitAt = tpAt = syncReadyAt = -10000;
	}

	public static ItemStack lens() {
		ClientPlayerEntity player = MinecraftClient.getInstance().player;
		return player == null ? ItemStack.EMPTY : LensSlots.find(player);
	}

	public static ScanMode mode() {
		return LensData.mode(lens());
	}

	/** 렌즈가 켜져 있고 리볼버를 들었는가. */
	public static boolean linked() {
		ClientPlayerEntity player = MinecraftClient.getInstance().player;
		return player != null && shutter == 0 && SmartRevolverItem.isHeld(player) && !lens().isEmpty();
	}

	// ---- 부팅 ---------------------------------------------------------------------

	public static void boot(int kind, float ticks, float delay) {
		bootKind = kind;
		bootTicks = ticks;
		bootAt = Clock.now() + delay;
		if (!ClientConfig.INSTANCE.bootIntro) {
			skipBoot();
		}
	}

	/** 0~1. 전투 입력이 오면 곧바로 1 이 된다. */
	public static float bootProgress() {
		float t = Clock.now() - bootAt;
		return t < 0 && t > -40 ? 0f : t < 0 ? 1f : Math.min(1f, t / bootTicks);
	}

	public static void skipBoot() {
		bootAt = -10000;
	}

	/** 지금의 테마 색. 바뀌는 동안에는 중앙에서 바깥으로 번지므로, 화면 중심에서 떨어진 정도(0~1)를 받는다. */
	public static int color(float reach) {
		float t = (Clock.now() - tintAt) / 7f - reach * 0.6f;
		return t >= 1 || t < -20 ? tint : mix(tintFrom, tint, MathHelper.clamp(t * 2.5f, 0f, 1f));
	}

	public static int color() {
		return color(0.5f);
	}

	private static int mix(int a, int b, float t) {
		return com.smart_arsenal.client.render.RevolverDrawer.mix(a, b, t);
	}

	// ---- 매 틱 ---------------------------------------------------------------------

	public static void tick(ClientPlayerEntity player) {
		int now = Theme.color(player);
		if (now != tint) {
			tintFrom = tint == 0 ? now : tint;
			tint = now;
			tintAt = Clock.now();
		}
		shownHeat += (heat - shownHeat) * 0.35f;
		shownSync += (sync - shownSync) * 0.25f;
		if (lens().isEmpty()) {
			SCAN.clear();
		}
	}

	// ---- 받기 ----------------------------------------------------------------------

	public static void read(PacketByteBuf buf) {
		heat = buf.readFloat();
		int shut = buf.readByte();
		float synced = buf.readFloat();
		if (synced >= 1f && sync < 1f) {
			syncReadyAt = Clock.now();
			play(ModSounds.SYNC_READY, 0.7f, 1f);
		}
		sync = synced;
		shutter = shut;
		full = buf.readVarInt();
		locking = buf.readBoolean();
		canSync = buf.readBoolean();
		memory = buf.readByte();
		gaze = buf.readByte();
		busy = buf.readBoolean();
		hot = buf.readByte();
		int aimed = buf.readVarInt() - 1;
		if (aimed != next) {
			next = aimed;
			nextAt = Clock.now();
		}
		int n = buf.readByte(), before = LOCKS.size();
		boolean pinned = LOCKS.stream().anyMatch(l -> l.is(Net.PINNED));
		List<Lock> next = new ArrayList<>();
		List<Lock> old = new ArrayList<>(LOCKS);
		for (int i = 0; i < n; i++) {
			int entity = buf.readVarInt(), flags = buf.readByte(), marks = buf.readByte();
			// 이미 있던 락온은 태어난 시각을 이어받아 브래킷이 다시 튀지 않게 한다
			Lock same = old.stream().filter(l -> l.entity == entity).findFirst().orElse(null);
			if (same != null) {
				old.remove(same);
				same.flags = flags;
				next.add(same);
			} else {
				next.add(new Lock(entity, flags, Clock.now()));
			}
			next.get(next.size() - 1).marks = marks;
		}
		LOCKS.clear();
		LOCKS.addAll(next);
		if ((locking || linked()) && n > before) {
			// 슬롯이 찰수록 음이 올라간다. 저절로 잡힐 때는 작게 난다
			play(ModSounds.REVOLVER_LOCK_BEEP, linked() ? 0.28f : 0.55f, (float) Math.pow(2, Math.min(12, n - 1) / 12.0 * 1.6));
		}
		if (locking && !pinned && LOCKS.stream().anyMatch(l -> l.is(Net.PINNED))) {
			play(ModSounds.LOCK_PIN, 0.7f, 1f);
		}
	}

	public static void readScan(PacketByteBuf buf) {
		SCAN.clear();
		int n = buf.readByte();
		for (int i = 0; i < n; i++) {
			SCAN.put(buf.readVarInt(), (int) buf.readByte());
		}
	}

	private static void play(net.minecraft.sound.SoundEvent sound, float volume, float pitch) {
		ClientPlayerEntity player = MinecraftClient.getInstance().player;
		if (player != null) {
			player.playSound(sound, volume, pitch);
		}
	}

	public static float shutProgress() {
		return shutter <= 0 ? 0 : 1f - shutter / (float) ArsenalConfig.SHUTTER_TICKS;
	}
}
