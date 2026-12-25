package com.smart_arsenal.combat;

import com.smart_arsenal.ArsenalConfig;
import com.smart_arsenal.entity.HomingBulletEntity;
import com.smart_arsenal.entity.PulseFlareEntity;
import com.smart_arsenal.entity.RelayBeaconEntity;
import com.smart_arsenal.entity.ThrownGear;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.GearItem;
import com.smart_arsenal.item.LensData;
import com.smart_arsenal.item.LensSlots;
import com.smart_arsenal.item.RevolverData;
import com.smart_arsenal.item.ScanMode;
import com.smart_arsenal.item.SmartRevolverItem;
import com.smart_arsenal.network.Net;
import com.smart_arsenal.network.Net.Fx;
import com.smart_arsenal.progress.PartSlot;
import com.smart_arsenal.progress.Perk;
import com.smart_arsenal.progress.Profile;
import com.smart_arsenal.progress.Progress;
import com.smart_arsenal.progress.Protocol;
import com.smart_arsenal.progress.Threat;
import com.smart_arsenal.registry.ModItems;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** 스마트 링크 전투의 전부. 플레이어마다 State 하나가 렌즈의 열, 락온, 장전, 일제 사격을 매 틱 이어 간다. */
public final class Arsenal {
	private static final Map<UUID, State> STATES = new HashMap<>();
	/** 감전 표식: 이 표식이 있는 적은 락온이 오래 가고 먼저 잡힌다. 값은 남은 틱. */
	private static final Map<LivingEntity, Integer> MARKS = new HashMap<>();
	private static final List<Pull> PULLS = new ArrayList<>();

	/** 락온 하나. */
	static final class Lock {
		final LivingEntity target;
		boolean crit, chain, hidden;
		/** 일제 사격에서 탄약을 쓰는 탄인가. 갈라져 나온 탄은 쓰지 않는다. */
		boolean costs = true, free;
		float damage = ArsenalConfig.HOMING_DAMAGE;
		int lost;
		double score;

		Lock(LivingEntity target) {
			this.target = target;
		}
	}

	/** 좌클릭으로 쌓은 표식. 우클릭이 이만큼의 유도탄으로 터뜨린다. */
	private static final class Stack {
		int count, until;
	}

	/** 이미 날아가고 있는 피해. 곧 쓰러질 적에게 또 쏘지 않게 한다. */
	private record Claim(LivingEntity target, float damage, int until) {
	}

	public static final class State {
		final ServerPlayerEntity player;
		/** 화면 반각의 탄젠트. 클라이언트의 시야각과 화면비를 그대로 쓴다. */
		public double tanX = 1.4, tanY = 0.8;
		float heat;
		int cool, shutter;
		boolean hadLens;
		float sync;
		int full;
		int nextFire;
		int reload, reloadTotal;
		boolean loaded, fastReload;
		int hurtAt = -10000;
		boolean locking;
		int lockClock, gazeTicks;
		LivingEntity gaze, pinned;
		final List<Lock> locks = new ArrayList<>();
		final ArrayDeque<Lock> queue = new ArrayDeque<>();
		int salvo, fired, nextShot;
		/** 방금 쏜 대상들. 탄 재배분과 잔상탄이 쓴다. */
		final List<LivingEntity> recent = new ArrayList<>();
		int echoes, echoAt;
		byte[] sent = new byte[0];
		ItemStack gun = ItemStack.EMPTY;
		/** 지금 끼운 프로토콜·특전·부품. 매 틱 새로 읽는다. */
		public Profile profile = new Profile();
		int drawnAt = -10000, quick, reflexAt = -10000, pingAt = -10000, arcAt = -10000, ventAt = -10000, refundAt = -10000, salvos;
		/** 전투 기억: 쌓인 수와 사라지는 때. */
		int memory, memoryUntil;
		boolean scanned;
		/** 우클릭을 누르고 있은 틱, 단발이 향할 다음 대상, 모이면 한 발이 되는 돌아온 탄. */
		int hold, shots, interceptAt = -10000;
		LivingEntity next;
		float returned;
		int split = 1;
		/** 완벽한 장전 뒤에 남은 강한 탄, 이번 장전에서 이미 눌러 봤는가. */
		int hot, fullAt;
		boolean tried;
		float boost = 1f;
		final Map<LivingEntity, Stack> marks = new HashMap<>();
		final List<Claim> claims = new ArrayList<>();

		State(ServerPlayerEntity player) {
			this.player = player;
		}

		public float heat() {
			return heat;
		}

		public float sync() {
			return sync;
		}

		public int shutter() {
			return shutter;
		}

		public List<LivingEntity> locked() {
			return locks.stream().map(l -> l.target).toList();
		}

		public LivingEntity next() {
			return next;
		}

		public int marks(LivingEntity target) {
			Stack m = marks.get(target);
			return m == null ? 0 : m.count;
		}

		public int hot() {
			return hot;
		}

		public LivingEntity pinned() {
			return pinned;
		}

		public boolean busy() {
			return !queue.isEmpty();
		}

		public boolean fastReload() {
			return fastReload;
		}
	}

	/** 자석 코어: 쓰러진 자리의 드랍을 주인 쪽으로 살살 끈다. */
	private record Pull(ServerPlayerEntity player, Vec3d at, int until) {
	}

	private Arsenal() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Arsenal::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			STATES.remove(handler.player.getUuid());
			RelayBeaconEntity.forget(handler.player.getUuid());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			STATES.clear();
			MARKS.clear();
			PULLS.clear();
			RelayBeaconEntity.clear();
		});
	}

	public static State state(ServerPlayerEntity player) {
		State s = STATES.get(player.getUuid());
		if (s == null || s.player != player) {
			// 되살아나면 플레이어 객체가 바뀐다
			State fresh = new State(player);
			if (s != null) {
				fresh.sync = s.sync;
			}
			STATES.put(player.getUuid(), fresh);
			return fresh;
		}
		return s;
	}

	private static int now(ServerPlayerEntity player) {
		return player.getServer().getTicks();
	}

	static boolean marked(LivingEntity target) {
		return MARKS.containsKey(target);
	}

	/** 렌즈가 살아 있고 리볼버를 쥐고 있는가. */
	public static boolean linked(ServerPlayerEntity player) {
		return SmartRevolverItem.isHeld(player) && state(player).shutter == 0 && !LensSlots.find(player).isEmpty();
	}

	// ---- 매 틱 -------------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		MARKS.entrySet().removeIf(e -> {
			e.setValue(e.getValue() - 1);
			return e.getValue() <= 0 || !e.getKey().isAlive() || e.getKey().isRemoved();
		});
		pull(server);
		for (ServerPlayerEntity player : new ArrayList<>(server.getPlayerManager().getPlayerList())) {
			tick(player, state(player));
		}
	}

	private static void tick(ServerPlayerEntity player, State s) {
		int now = now(player);
		s.profile = Progress.of(player);
		if (player.hurtTime > 0 && player.hurtTime >= player.maxHurtTime - 1) {
			s.hurtAt = s.reflexAt = now;
		}
		ItemStack lens = LensSlots.find(player), gun = player.getMainHandStack();
		lens(player, s, lens);
		s.full = Math.max(0, s.full - 1);
		boolean held = SmartRevolverItem.isHeld(player) && player.isAlive() && !player.isSpectator();
		if (!held || gun != s.gun && !gun.isOf(ModItems.SMART_REVOLVER)) {
			holster(s);
		}
		if (held && s.gun.isEmpty()) {
			// 막 꺼냈다
			s.drawnAt = now;
			s.quick = 2;
			Progress.stamp(player);
		}
		s.gun = held ? gun : ItemStack.EMPTY;
		s.marks.entrySet().removeIf(e -> now > e.getValue().until || !e.getKey().isAlive() || e.getKey().isRemoved() || e.getKey().getWorld() != player.getWorld());
		if (now > s.memoryUntil) {
			s.memory = 0;
		}
		if (held) {
			reloading(player, s, gun);
			if (linked(player)) {
				track(player, s, gun, lens);
			} else if (s.locking && s.reload == 0) {
				locking(player, s, gun, lens);
			} else if (!s.locking) {
				s.locks.clear();
				s.next = null;
			}
			salvo(player, s, gun, lens);
		}
		if (s.echoes > 0 && now >= s.echoAt) {
			echo(player, s, lens);
		}
		send(player, s, lens);
		if (now % 8 == 0) {
			scan(player, s, lens);
		}
	}

	/** 총을 바꿔 들면 하던 일을 멈춘다. */
	private static void holster(State s) {
		s.locking = false;
		s.locks.clear();
		s.queue.clear();
		s.pinned = s.gaze = s.next = null;
		if (!s.gun.isEmpty()) {
			RevolverData.reloading(s.gun, false);
			RevolverData.targets(s.gun, List.of());
		}
		s.reload = 0;
	}

	private static void lens(ServerPlayerEntity player, State s, ItemStack lens) {
		boolean has = !lens.isEmpty();
		if (has) {
			float stored = LensData.heat(lens);
			if (!s.hadLens || Math.abs(stored - s.heat) > 0.07f) {
				// 새로 끼웠거나 밖에서 값을 바꿨다
				s.heat = stored;
			}
		}
		if (has && !s.hadLens) {
			s.shutter = 0;
			Net.fx(player, Fx.BOOT, player.getEyePos(), 0, 0, LensData.mode(lens).ordinal(), List.of());
		}
		s.hadLens = has;
		if (!has) {
			s.shutter = 0;
			s.full = 0;
			return;
		}
		if (s.shutter > 0) {
			s.heat = MathHelper.lerp(1f - s.shutter / (float) ArsenalConfig.SHUTTER_TICKS, 1f, ArsenalConfig.HEAT_AFTER_SHUTTER);
			if (--s.shutter == 0) {
				s.heat = Math.min(s.heat, ArsenalConfig.HEAT_AFTER_SHUTTER);
				Net.fx(player, Fx.BOOT, player.getEyePos(), 1, 0, LensData.mode(lens).ordinal(), List.of());
			}
		} else if (s.cool > 0) {
			s.cool--;
		} else {
			s.heat = Math.max(0f, s.heat - ArsenalConfig.COOL_RATE * (s.profile.fitted(PartSlot.COOLER, 1) ? 1.4f : 1f));
		}
		if (LensData.overclock(lens) && s.locking && s.shutter == 0 && s.full == 0) {
			heat(player, s, lens, 0.002f);
		}
		store(s, lens);
	}

	/** NBT 는 눈에 띄게 변했을 때만 적는다. 매 틱 적으면 아이템 패킷이 계속 나간다. */
	private static void store(State s, ItemStack lens) {
		float stored = LensData.heat(lens);
		if (Math.abs(stored - s.heat) >= 0.04f || s.heat == 0f && stored != 0f || s.heat >= 1f && stored < 1f) {
			LensData.heat(lens, s.heat);
		}
	}

	private static void heat(ServerPlayerEntity player, State s, ItemStack lens, float amount) {
		if (lens.isEmpty() || s.shutter > 0 || s.full > 0 && amount > 0) {
			return;
		}
		if (amount > 0) {
			ScanMode mode = LensData.mode(lens);
			amount *= mode == ScanMode.WEAKPOINT_CRIT ? ArsenalConfig.HEAT_CRIT : mode == ScanMode.WALL_PIERCE ? ArsenalConfig.HEAT_WALL : 1f;
			amount *= LensData.overclock(lens) ? ArsenalConfig.HEAT_OVERCLOCK : 1f;
			// 줄여 주는 효과가 겹쳐도 바닥 아래로는 내려가지 않는다
			amount *= Math.max(ArsenalConfig.HEAT_FLOOR, (s.profile.has(Perk.COOLANT_LOOP) ? ArsenalConfig.COOLANT_HEAT : 1f) * (s.profile.fitted(PartSlot.COOLER, 2) ? 0.92f : 1f));
			amount *= s.profile.fitted(PartSlot.OPTIC, 2) ? 1.08f : 1f;
			s.cool = s.profile.fitted(PartSlot.COOLER, 2) ? 6 : ArsenalConfig.COOL_DELAY;
		}
		s.heat = MathHelper.clamp(s.heat + amount, 0f, 1f);
		if (s.heat >= 1f) {
			s.shutter = ArsenalConfig.SHUTTER_TICKS;
			if (LensData.overclock(lens)) {
				LensData.overclock(lens, false);
			}
			Net.fx(player, Fx.SHUTTER, player.getEyePos(), ArsenalConfig.SHUTTER_TICKS, 0, 0, List.of());
		}
		store(s, lens);
	}

	private static void sync(State s, float amount) {
		if (s.hadLens && s.full == 0) {
			s.sync = Math.min(1f, s.sync + amount);
		}
	}

	// ---- 단발 ---------------------------------------------------------------------

	public static void fire(ServerPlayerEntity player, float yaw, float pitch) {
		State s = state(player);
		ItemStack gun = player.getMainHandStack();
		int now = now(player);
		if (!SmartRevolverItem.isHeld(player) || player.isSpectator() || !player.isAlive() || now < s.nextFire || !s.queue.isEmpty()) {
			return;
		}
		if (!cancelReload(s, gun) || RevolverData.ammo(gun) <= 0 && s.full == 0) {
			return;
		}
		if (Float.isFinite(yaw) && Float.isFinite(pitch)) {
			player.setYaw(MathHelper.wrapDegrees(yaw));
			player.setPitch(MathHelper.clamp(pitch, -90f, 90f));
		}
		// 네트워크 지연으로 두 발이 붙어 와도 놓치지 않게 한 틱 여유를 둔다
		s.nextFire = now + fireInterval(s.profile) - 1;
		spend(s, gun);
		Progress.shot(player, gun);
		boolean slinger = s.profile.protocol == Protocol.GUNSLINGER, first = s.profile.has(Perk.QUICKDRAW) && s.quick > 0 && now - s.drawnAt <= ArsenalConfig.QUICKDRAW_WINDOW;
		float hipHeat = ArsenalConfig.HEAT_HIP * (slinger ? ArsenalConfig.GUNSLINGER_HEAT : 1f);
		s.quick = 0;
		s.boost = s.hot > 0 ? ArsenalConfig.PERFECT_DAMAGE : 1f;
		s.hot = Math.max(0, s.hot - 1);
		ItemStack lens = LensSlots.find(player);
		boolean linked = linked(player);
		ScanMode mode = LensData.mode(lens);
		CoreType core = RevolverData.core(gun);
		Vec3d eye = player.getEyePos(), look = player.getRotationVector(), end = eye.add(look.multiply(ArsenalConfig.HIP_RANGE));
		BlockHitResult wall = player.getWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
		LivingEntity smart = linked && intercept(player, eye, wall.getPos(), true, s.profile) == null ? choose(player, s) : null;
		if (smart != null) {
			heat(player, s, lens, hipHeat);
			smart(player, s, lens, smart, mode, core, first);
			return;
		}
		boolean punched = false;
		if (wall.getType() == HitResult.Type.BLOCK) {
			end = wall.getPos();
			if (linked && mode == ScanMode.WALL_PIERCE || core == CoreType.PIERCE) {
				// 얇은 벽 하나는 뚫는다
				Vec3d behind = wall.getPos().add(look.multiply(1.3));
				if (player.getWorld().isSpaceEmpty(new Box(behind, behind).expand(0.05))) {
					punched = true;
					Net.fx(player, Fx.PUNCH, wall.getPos(), 0, 0, -1, List.of(wall.getPos().add(Vec3d.of(wall.getSide().getVector()))));
					BlockHitResult next = player.getWorld().raycast(new RaycastContext(behind, eye.add(look.multiply(ArsenalConfig.HIP_RANGE)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
					end = next.getPos();
				}
			}
		}
		int result = wall.getType() == HitResult.Type.BLOCK ? 1 : 0;
		ProjectileEntity incoming = intercept(player, eye, end, linked, s.profile);
		Vec3d bounce = null;
		EntityHitResult hit = ProjectileUtil.raycast(player, eye, end, new Box(eye, end).expand(1), e -> e.canHit() && !(e instanceof ProjectileEntity) && Targets.canHurt(player, e), eye.squaredDistanceTo(end) + 0.01);
		if (incoming != null && (hit == null || eye.squaredDistanceTo(incoming.getPos()) < eye.squaredDistanceTo(hit.getPos()))) {
			end = incoming.getPos();
			result = 0;
			shootDown(player, s, lens, incoming);
			heat(player, s, lens, hipHeat - ArsenalConfig.INTERCEPT_COOL);
		} else {
			heat(player, s, lens, hipHeat);
			if (hit != null) {
				end = hit.getPos();
				boolean crit = hit.getEntity() instanceof LivingEntity living && weakHit(living, eye, look, linked, s.profile);
				result = crit ? 3 : 2;
				float damage = ArsenalConfig.HIP_DAMAGE * (linked ? 1f : ArsenalConfig.SOLO_DAMAGE) * (crit ? ArsenalConfig.CRIT_MULTIPLIER : 1f) * (punched ? ArsenalConfig.PIERCE_DAMAGE : 1f) * power(s, lens, linked, core, hit.getEntity(), s.boost * (first ? ArsenalConfig.QUICKDRAW_DAMAGE : 1f) * (s.profile.fitted(PartSlot.STABILIZER, 1) ? 1.1f : 1f));
				strike(player, null, hit.getEntity(), end, damage, crit, core);
			} else if (slinger && result == 1 && !punched) {
				// GUNSLINGER: 벽에 튄 단발이 가까운 적의 약점으로 꺾인다. 한 발에 한 번뿐이다
				Vec3d wallAt = end.subtract(look.multiply(0.1));
				LivingEntity foe = Targets.nearest(player, wallAt, ArsenalConfig.GUNSLINGER_BOUNCE_RANGE, e -> Targets.clear(player, wallAt, WeakPoint.of(e)));
				if (foe != null) {
					bounce = WeakPoint.of(foe);
					strike(player, null, foe, bounce, ArsenalConfig.HIP_DAMAGE * ArsenalConfig.GUNSLINGER_BOUNCE_DAMAGE * ArsenalConfig.CRIT_MULTIPLIER * power(s, lens, linked, core, foe, 1f), true, core);
				}
			}
		}
		while (!linked && s.locks.size() > capacity(s, gun)) {
			s.locks.remove(s.locks.size() - 1);
		}
		Net.fx(player, Fx.SHOT, BezierPath.muzzle(eye, look), result, core.ordinal(), linked ? mode.ordinal() : -1, bounce == null ? List.of(end) : List.of(end, bounce));
	}

	// ---- 스마트 탄 -------------------------------------------------------------------

	/**
	 * 렌즈가 고르는 단발의 대상. 조준점이 닿은 상대가 있으면 그쪽, 아니면 조준점 둘레의 락온한 적 가운데 가장 가까운 쪽이다.
	 * 풀 싱크 동안에는 화면 어디에 있든 고른다.
	 * 이미 날아간 탄으로 쓰러질 적은 건너뛴다. 그래서 연달아 쏘면 다음 적으로 알아서 넘어간다.
	 */
	private static LivingEntity choose(ServerPlayerEntity player, State s) {
		int now = now(player);
		s.claims.removeIf(c -> now > c.until || !c.target.isAlive());
		Vec3d eye = player.getEyePos(), look = player.getRotationVector(), end = eye.add(look.multiply(ArsenalConfig.HIP_RANGE));
		HitResult wall = player.getWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
		EntityHitResult direct = ProjectileUtil.raycast(player, eye, wall.getPos(), new Box(eye, wall.getPos()).expand(1), e -> e.canHit() && e instanceof LivingEntity living && living.isAlive() && Targets.canHurt(player, e), eye.squaredDistanceTo(wall.getPos()) + 0.01);
		if (direct != null && direct.getEntity() instanceof LivingEntity living && !doomed(s, living)) {
			return living;
		}
		LivingEntity best = null;
		double least = Double.MAX_VALUE;
		for (Lock l : s.locks) {
			if (!l.target.isAlive() || l.target.isRemoved() || l.lost > 0) {
				continue;
			}
			double off = Targets.offCenter(player, WeakPoint.body(l.target), true, s.tanX, s.tanY) - (l.target == s.pinned ? 5 : 0) - (marked(l.target) ? 0.08 : 0) + (l.hidden ? 0.25 : 0);
			if (s.full == 0) {
				// 평소에는 조준점 둘레에서만 휜다
				double angle = aimAngle(eye, look, l.target);
				if (angle > ArsenalConfig.CURVE_ANGLE) {
					continue;
				}
				off = angle / ArsenalConfig.CURVE_ANGLE;
			}
			off += l.target instanceof net.minecraft.entity.mob.MobEntity mob && mob.getTarget() == player ? -0.12 : 0;
			off += s.profile.has(Perk.THREAT_ANALYSIS) ? -0.12 * Threat.of(l.target, player).ordinal() : 0;
			off += doomed(s, l.target) ? 20 : 0;
			if (off < least) {
				least = off;
				best = l.target;
			}
		}
		if (best != null) {
			return best;
		}
		// 적이 없을 때: 조준점 바로 곁의 가축이나 중립 몹
		double angle = ArsenalConfig.ASSIST_ANGLE;
		for (LivingEntity e : player.getWorld().getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(40), e -> e.isAlive() && !(e instanceof net.minecraft.entity.player.PlayerEntity) && !(e instanceof net.minecraft.village.Merchant) && !(e instanceof net.minecraft.entity.decoration.ArmorStandEntity) && Targets.canHurt(player, e))) {
			Vec3d to = WeakPoint.body(e).subtract(eye);
			double a = Math.toDegrees(Math.acos(MathHelper.clamp(to.normalize().dotProduct(look), -1, 1)));
			if (a < angle && Targets.visible(player, e)) {
				angle = a;
				best = e;
			}
		}
		return best;
	}

	/** 조준점에서 몸까지의 각도. 가까운 적은 몸집만큼 너그럽다. */
	private static double aimAngle(Vec3d eye, Vec3d look, LivingEntity target) {
		double least = 180;
		for (Vec3d p : new Vec3d[] {WeakPoint.of(target), WeakPoint.body(target)}) {
			Vec3d to = p.subtract(eye);
			least = Math.min(least, Math.toDegrees(Math.acos(MathHelper.clamp(to.normalize().dotProduct(look), -1, 1))) - Math.toDegrees(Math.atan(target.getWidth() * 0.35 / Math.max(0.5, to.length()))));
		}
		return Math.max(0, least);
	}

	/** 약점 근처를 겨누고 있는가. 풀 싱크 동안에는 언제나 그렇다. */
	private static boolean aimedWeak(ServerPlayerEntity player, State s, LivingEntity target, ScanMode mode) {
		if (s.full > 0) {
			return true;
		}
		Vec3d look = player.getRotationVector(), to = WeakPoint.of(target).subtract(player.getEyePos());
		double along = to.dotProduct(look), radius = WeakPoint.radius(target, true) * (s.profile.has(Perk.THREAT_ANALYSIS) ? 1.15 : 1) * (s.profile.fitted(PartSlot.OPTIC, 1) ? 1.12 : 1);
		return along > 0 && to.subtract(look.multiply(along)).length() <= radius + ArsenalConfig.WEAK_AIM + (mode == ScanMode.WEAKPOINT_CRIT ? ArsenalConfig.WEAK_AIM_PRECISE : 0) + along * 0.008;
	}

	private static void mark(ServerPlayerEntity player, State s, LivingEntity target, int count) {
		if (target.isAlive()) {
			Stack m = s.marks.computeIfAbsent(target, t -> new Stack());
			m.count = Math.min(ArsenalConfig.MARK_MAX, m.count + count);
			m.until = now(player) + ArsenalConfig.MARK_TICKS;
		}
	}

	private static boolean doomed(State s, LivingEntity target) {
		float coming = 0;
		for (Claim c : s.claims) {
			coming += c.target == target ? c.damage : 0;
		}
		return coming >= target.getHealth() + target.getAbsorptionAmount();
	}

	private static void claim(ServerPlayerEntity player, State s, LivingEntity target, float damage, int ticks) {
		float left = net.minecraft.entity.DamageUtil.getDamageLeft(damage, target.getArmor(), (float) target.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_ARMOR_TOUGHNESS));
		s.claims.add(new Claim(target, left * (target instanceof net.minecraft.entity.player.PlayerEntity ? ArsenalConfig.PLAYER_DAMAGE : 1f), now(player) + ticks + 1));
	}

	/** 약점이 드러나 있거나, 벽째 뚫을 수 있는가. */
	private static boolean weakOpen(ServerPlayerEntity player, LivingEntity target, ScanMode mode, CoreType core) {
		return mode == ScanMode.WALL_PIERCE || core == CoreType.PIERCE || Targets.clear(player, player.getEyePos(), WeakPoint.of(target));
	}

	/** 약점 배율까지 곱한 스마트 탄의 피해 배율. */
	private static float precise(State s, ScanMode mode, boolean crit) {
		return (mode == ScanMode.WEAKPOINT_CRIT ? ArsenalConfig.PRECISE_DAMAGE : 1f) * (crit && s.profile.protocol == Protocol.DEADEYE ? ArsenalConfig.DEADEYE_DAMAGE : 1f);
	}

	private static void smart(ServerPlayerEntity player, State s, ItemStack lens, LivingEntity target, ScanMode mode, CoreType core, boolean first) {
		boolean crit = aimedWeak(player, s, target, mode) && weakOpen(player, target, mode, core), full = s.full > 0;
		float damage = ArsenalConfig.HIP_DAMAGE * precise(s, mode, crit) * power(s, lens, true, core, target, s.boost * (first ? ArsenalConfig.QUICKDRAW_DAMAGE : 1f) * (s.profile.fitted(PartSlot.STABILIZER, 1) ? 1.1f : 1f));
		HomingBulletEntity b = HomingBulletEntity.smart(player, target, s.shots++, mode, full, crit, core, damage, s.profile);
		claim(player, s, target, damage * (crit ? ArsenalConfig.CRIT_MULTIPLIER : 1f), b.span());
		s.recent.remove(target);
		s.recent.add(0, target);
		while (s.recent.size() > 8) {
			s.recent.remove(s.recent.size() - 1);
		}
		Net.fx(player, Fx.SMART, b.getPos(), b.span(), core.ordinal(), 1, b.samples());
		if (mode == ScanMode.WIDE_LOCK && full) {
			// 풀 싱크의 광역 모드: 작은 탄 하나가 갈라져 다른 적에게도 간다
			LivingEntity other = null;
			for (Lock l : s.locks) {
				if (l.target != target && l.target.isAlive() && l.lost == 0 && !doomed(s, l.target)) {
					other = l.target;
					break;
				}
			}
			if (other != null) {
				boolean weak = weakOpen(player, other, mode, core);
				float part = damage * ArsenalConfig.WIDE_SIDE_DAMAGE;
				HomingBulletEntity side = HomingBulletEntity.smart(player, other, s.shots, mode, full, weak, CoreType.NONE, part, s.profile).worth(0);
				Net.fx(player, Fx.SMART, side.getPos(), side.span(), 0, 0, side.samples());
				claim(player, s, other, part * (weak ? ArsenalConfig.CRIT_MULTIPLIER : 1f), side.span());
			}
		}
		if (core == CoreType.ECHO && s.shots % 2 == 0) {
			s.echoes = Math.max(s.echoes, 1);
			s.echoAt = now(player) + 4;
		}
		if (now(player) >= s.interceptAt) {
			// 다가오는 투사체 하나를 덤으로 떨어뜨린다
			Vec3d eye = player.getEyePos();
			for (ProjectileEntity p : player.getWorld().getEntitiesByClass(ProjectileEntity.class, player.getBoundingBox().expand(ArsenalConfig.INTERCEPT_RANGE), p -> incoming(player, p) && Targets.offCenter(player, p.getPos(), true, s.tanX, s.tanY) <= 1 && Targets.clear(player, eye, p.getPos()))) {
				s.interceptAt = now(player) + ArsenalConfig.AUTO_INTERCEPT;
				shootDown(player, s, lens, p);
				break;
			}
		}
	}

	/** 조준선이 약점을 스치는가. */
	private static boolean weakHit(LivingEntity target, Vec3d eye, Vec3d look, boolean linked, Profile p) {
		Vec3d to = WeakPoint.of(target).subtract(eye);
		double along = to.dotProduct(look);
		return along > 0 && to.subtract(look.multiply(along)).length() <= WeakPoint.radius(target, linked) * (p.has(Perk.THREAT_ANALYSIS) ? 1.15 : 1) * (p.fitted(PartSlot.OPTIC, 1) ? 1.12 : 1);
	}

	/** 피해 배율을 모두 곱하고, 정해 둔 한도에서 자른다. 약점 배율은 따로 곱한다. */
	private static float power(State s, ItemStack lens, boolean linked, CoreType core, Entity target, float extra) {
		float k = extra * (linked && LensData.overclock(lens) ? ArsenalConfig.OVERCLOCK_DAMAGE : 1f);
		k *= 1f + ArsenalConfig.MEMORY_DAMAGE * s.memory;
		if (target instanceof LivingEntity living) {
			k *= core == CoreType.MAGNET && Targets.metal(living) ? ArsenalConfig.MAGNET_DAMAGE : 1f;
			k *= linked && s.profile.has(Perk.THREAT_ANALYSIS) && Threat.of(living, s.player).ordinal() >= Threat.ORANGE.ordinal() ? ArsenalConfig.THREAT_DAMAGE : 1f;
		}
		return Math.min(ArsenalConfig.DAMAGE_CAP, k);
	}

	public static int fireInterval(Profile p) {
		return Math.max(2, (p.protocol == Protocol.GUNSLINGER ? ArsenalConfig.GUNSLINGER_FIRE_INTERVAL : ArsenalConfig.FIRE_INTERVAL) - (p.fitted(PartSlot.STABILIZER, 2) ? 1 : 0));
	}

	private static void spend(State s, ItemStack gun) {
		if (s.full == 0) {
			RevolverData.ammo(gun, RevolverData.ammo(gun) - 1);
		}
	}

	// ---- 요격 ---------------------------------------------------------------------

	/** 나를 향해 날아오는 남의 투사체. 화면의 마커도 같은 조건을 쓴다. */
	public static boolean incoming(Entity player, Entity e) {
		if (!(e instanceof ProjectileEntity p) || e instanceof HomingBulletEntity || e instanceof ThrownGear || e.isRemoved() || p.getOwner() == player || e.getVelocity().lengthSquared() < 0.01 || stuck(e)) {
			return false;
		}
		Vec3d to = player.getPos().add(0, player.getHeight() * 0.5, 0).subtract(e.getPos()), v = e.getVelocity();
		double distance = to.length();
		// 앞으로 스쳐 갈 거리가 가까운 것만
		return distance < ArsenalConfig.INTERCEPT_RANGE && to.dotProduct(v) > 0 && to.crossProduct(v.normalize()).length() < 3.5 + distance * 0.08;
	}

	/** 땅에 박힌 화살은 속도 값이 남아 있어도 움직이지 않는다. */
	private static boolean stuck(Entity e) {
		return e.age > 1 && e.squaredDistanceTo(e.prevX, e.prevY, e.prevZ) < 1.0e-4;
	}

	private static ProjectileEntity intercept(ServerPlayerEntity player, Vec3d eye, Vec3d end, boolean linked, Profile profile) {
		double radius = (linked ? ArsenalConfig.INTERCEPT_LINKED : ArsenalConfig.INTERCEPT_SOLO) * (profile.has(Perk.INTERCEPT_PROTOCOL) ? ArsenalConfig.INTERCEPT_WIDER : 1), least = Double.MAX_VALUE;
		Vec3d line = end.subtract(eye), look = line.normalize();
		ProjectileEntity best = null;
		for (ProjectileEntity p : player.getWorld().getEntitiesByClass(ProjectileEntity.class, player.getBoundingBox().expand(ArsenalConfig.INTERCEPT_RANGE), p -> incoming(player, p))) {
			// 투사체는 한 틱에 여러 칸을 가므로, 지난 자리와 다음 자리 사이 어디든 맞으면 된다
			for (double t = -0.5; t <= 1; t += 0.5) {
				Vec3d to = p.getPos().add(0, p.getHeight() * 0.5, 0).add(p.getVelocity().multiply(t)).subtract(eye);
				double along = to.dotProduct(look);
				if (along > 0 && along < line.length() + 1 && to.subtract(look.multiply(along)).length() <= radius + p.getWidth() * 0.5 && along < least) {
					least = along;
					best = p;
				}
			}
		}
		return best;
	}

	private static void shootDown(ServerPlayerEntity player, State s, ItemStack lens, ProjectileEntity p) {
		Net.fx(player, Fx.INTERCEPT, p.getPos(), 0, 0, p.getId(), List.of());
		p.discard();
		sync(s, ArsenalConfig.SYNC_INTERCEPT);
		s.profile.intercepts++;
		s.reflexAt = now(player);
		if (s.profile.has(Perk.INTERCEPT_PROTOCOL) && now(player) >= s.refundAt) {
			s.refundAt = now(player) + ArsenalConfig.INTERCEPT_COOLDOWN;
			refund(player);
		}
	}

	// ---- 락온 ---------------------------------------------------------------------

	public static void lock(ServerPlayerEntity player, int kind, float tanX, float tanY) {
		State s = state(player);
		if (Float.isFinite(tanX) && Float.isFinite(tanY)) {
			s.tanX = MathHelper.clamp(tanX, 0.05, 4.5);
			s.tanY = MathHelper.clamp(tanY, 0.05, 3.0);
		}
		if (kind == Net.LOCK_VIEW || !SmartRevolverItem.isHeld(player) || player.isSpectator()) {
			return;
		}
		boolean linked = linked(player);
		switch (kind) {
			case Net.LOCK_START -> {
				ItemStack gun = player.getMainHandStack();
				if (s.locking || !s.queue.isEmpty() || !cancelReload(s, gun) || RevolverData.ammo(gun) <= 0 && s.full == 0) {
					return;
				}
				s.locking = true;
				s.hold = 0;
				if (!linked) {
					s.locks.clear();
					s.lockClock = 0;
				}
				s.pinned = s.gaze = null;
				s.gazeTicks = 0;
				if (linked && LensData.mode(LensSlots.find(player)) == ScanMode.WALL_PIERCE) {
					ping(player, s);
				}
			}
			case Net.LOCK_RELEASE -> release(player, s);
			default -> {
				s.locking = false;
				s.pinned = null;
				if (!linked) {
					s.locks.clear();
				}
				RevolverData.targets(player.getMainHandStack(), List.of());
			}
		}
	}

	/** 지금 잡을 수 있는 슬롯 수. */
	private static int capacity(State s, ItemStack gun) {
		return s.full > 0 ? ArsenalConfig.FULL_SYNC_SLOTS : RevolverData.ammo(gun);
	}

	/** 렌즈의 자동 락온: 아무것도 누르지 않아도 화면 안의 적을 모두 잡아 둔다. */
	private static void track(ServerPlayerEntity player, State s, ItemStack gun, ItemStack lens) {
		ScanMode mode = LensData.mode(lens);
		keep(player, s, true, mode);
		int every = s.full > 0 || LensData.overclock(lens) || s.profile.has(Perk.REFLEX_SNAP) && now(player) - s.reflexAt <= ArsenalConfig.REFLEX_WINDOW || s.quick > 0 && s.profile.has(Perk.QUICKDRAW) ? 1 : ArsenalConfig.AUTO_LOCK_SCAN;
		if (++s.lockClock >= every) {
			s.lockClock = 0;
			int room = every == 1 || s.profile.fitted(PartSlot.OPTIC, 1) ? 99 : ArsenalConfig.AUTO_LOCK_BATCH;
			for (Targets.Candidate c : Targets.scan(player, s, true, mode)) {
				Lock lock = s.locks.stream().filter(l -> l.target == c.target()).findFirst().orElse(null);
				if (lock == null) {
					if (room <= 0 || s.locks.size() >= ArsenalConfig.AUTO_LOCK_MAX) {
						continue;
					}
					room--;
					lock = new Lock(c.target());
					s.locks.add(lock);
				}
				lock.crit = c.weak();
				lock.hidden = !c.seen();
				lock.chain = marked(c.target());
				lock.score = c.score();
			}
			s.locks.sort((a, b) -> Double.compare(b.score, a.score));
			s.next = choose(player, s);
		}
		if (s.locking) {
			s.hold++;
			focus(player, s);
			if (now(player) % 4 == 0) {
				RevolverData.targets(gun, s.locks.stream().limit(6).map(l -> l.target.getUuid()).toList());
			}
		} else {
			s.pinned = null;
		}
	}

	/** 우클릭을 누르고 있는 동안: 조준점에 가장 가까운 락온 하나가 집중 사격의 대상이다. */
	private static void focus(ServerPlayerEntity player, State s) {
		Vec3d eye = player.getEyePos(), look = player.getRotationVector();
		LivingEntity on = null;
		double least = ArsenalConfig.FOCUS_ANGLE;
		for (Lock l : s.locks) {
			double angle = Math.toDegrees(Math.acos(MathHelper.clamp(WeakPoint.body(l.target).subtract(eye).normalize().dotProduct(look), -1, 1)));
			// 이미 고른 대상은 조금 더 붙들어 둔다
			angle -= l.target == s.pinned ? 3 : 0;
			if (l.lost == 0 && angle < least) {
				least = angle;
				on = l.target;
			}
		}
		s.pinned = s.hold >= 3 ? on : null;
	}

	private static void locking(ServerPlayerEntity player, State s, ItemStack gun, ItemStack lens) {
		boolean linked = linked(player), clock = linked && LensData.overclock(lens);
		ScanMode mode = LensData.mode(lens);
		boolean precise = linked && mode == ScanMode.WEAKPOINT_CRIT;
		keep(player, s, linked, mode);
		gaze(player, s, linked);
		int every = s.full > 0 ? ArsenalConfig.LOCK_FULL_SYNC : clock ? ArsenalConfig.LOCK_OVERCLOCK : linked ? ArsenalConfig.LOCK_LINKED : ArsenalConfig.LOCK_SOLO;
		if (precise && s.full == 0) {
			every += ArsenalConfig.LOCK_PRECISE;
		}
		boolean deadeye = linked && s.profile.protocol == Protocol.DEADEYE;
		if (s.full == 0) {
			if (deadeye) {
				every = Math.max(1, Math.round(every * ArsenalConfig.DEADEYE_LOCK));
			}
			if (s.profile.has(Perk.REFLEX_SNAP) && now(player) - s.reflexAt <= ArsenalConfig.REFLEX_WINDOW || s.profile.fitted(PartSlot.OPTIC, 1) && s.locks.isEmpty()) {
				every--;
			}
			if (s.profile.has(Perk.QUICKDRAW) && s.quick > 0 && now(player) - s.drawnAt <= ArsenalConfig.QUICKDRAW_WINDOW) {
				every = 1;
			}
			every = Math.max(1, every);
		}
		if (++s.lockClock < every || s.locks.size() >= capacity(s, gun)) {
			return;
		}
		Targets.Candidate next = pick(Targets.scan(player, s, linked, mode), s, power(s, lens, linked, RevolverData.core(gun), null, 1f) * ArsenalConfig.HOMING_DAMAGE * (precise || deadeye ? ArsenalConfig.CRIT_MULTIPLIER : 1f), deadeye);
		if (next == null) {
			return;
		}
		s.lockClock = 0;
		s.quick = Math.max(0, s.quick - 1);
		Lock lock = new Lock(next.target());
		lock.crit = (precise || deadeye) && next.weak() || s.pinned == next.target() || s.locks.isEmpty() && next.weak() && s.profile.has(Perk.REFLEX_SNAP) && now(player) - s.reflexAt <= ArsenalConfig.REFLEX_WINDOW;
		lock.chain = marked(next.target());
		lock.hidden = !next.seen();
		s.locks.add(lock);
		RevolverData.targets(gun, s.locks.stream().map(l -> l.target.getUuid()).toList());
	}

	/** 점수가 높은 대상부터, 쓰러뜨리는 데 필요한 만큼만 겹쳐 잡는다. */
	private static Targets.Candidate pick(List<Targets.Candidate> found, State s, float damage, boolean deadeye) {
		Targets.Candidate best = null;
		double top = -1000;
		for (Targets.Candidate c : found) {
			long mine = s.locks.stream().filter(l -> l.target == c.target()).count();
			// DEADEYE 는 두 명까지만 잡는 대신, 한 약점에 얼마든지 겹쳐 잡는다
			if (deadeye ? mine == 0 && s.locks.stream().map(l -> l.target).distinct().count() >= ArsenalConfig.DEADEYE_TARGETS : mine >= Targets.need(c.target(), damage) + (s.pinned == c.target() ? 1 : 0)) {
				continue;
			}
			double score = c.score() - mine * 2.2;
			if (score > top) {
				top = score;
				best = c;
			}
		}
		return best;
	}

	/** 화면에서 사라진 대상은 잠깐 기다렸다가 놓는다. 핀과 감전 표식은 더 오래 버틴다. */
	private static void keep(ServerPlayerEntity player, State s, boolean linked, ScanMode mode) {
		double range = (linked ? ArsenalConfig.LINK_RANGE : ArsenalConfig.SOLO_RANGE) * 1.2;
		for (Iterator<Lock> it = s.locks.iterator(); it.hasNext();) {
			Lock l = it.next();
			double distance = l.target.distanceTo(player);
			if (!l.target.isAlive() || l.target.isRemoved() || distance > range) {
				it.remove();
				continue;
			}
			boolean seen = Targets.visible(player, l.target), wall = linked && mode == ScanMode.WALL_PIERCE && distance <= ArsenalConfig.PING_RANGE;
			boolean inView = Targets.offCenter(player, WeakPoint.body(l.target), linked, s.tanX, s.tanY) <= 1.08;
			l.hidden = !seen;
			l.lost = inView && (seen || wall) ? 0 : l.lost + 1;
			float grace = (l.target == s.pinned ? ArsenalConfig.PIN_GRACE : ArsenalConfig.LOCK_GRACE) * (marked(l.target) ? ArsenalConfig.SHOCK_GRACE : 1f) * (s.profile.fitted(PartSlot.GUIDE, 2) ? 1.6f : 1f);
			if (l.lost > grace) {
				it.remove();
			}
		}
		if (s.pinned != null && s.locks.stream().noneMatch(l -> l.target == s.pinned)) {
			s.pinned = null;
		}
	}

	/** 락온한 대상 하나를 계속 바라보면 핀으로 고정된다. */
	private static void gaze(ServerPlayerEntity player, State s, boolean linked) {
		LivingEntity on = null;
		double least = ArsenalConfig.PIN_ANGLE;
		Vec3d eye = player.getEyePos(), look = player.getRotationVector();
		for (Lock l : s.locks) {
			for (Vec3d p : new Vec3d[] {WeakPoint.of(l.target), WeakPoint.body(l.target)}) {
				Vec3d to = p.subtract(eye);
				double angle = Math.toDegrees(Math.acos(MathHelper.clamp(to.normalize().dotProduct(look), -1, 1)));
				// 가까운 적은 몸집만큼 너그럽게
				angle -= Math.toDegrees(Math.atan(l.target.getWidth() * 0.35 / Math.max(0.5, to.length())));
				if (angle < least) {
					least = angle;
					on = l.target;
				}
			}
		}
		s.gazeTicks = on != null && on == s.gaze ? s.gazeTicks + 1 : 0;
		s.gaze = on;
		if (on != null && on != s.pinned && s.gazeTicks >= ArsenalConfig.PIN_TICKS) {
			s.pinned = on;
			LivingEntity pin = on;
			s.locks.stream().filter(l -> l.target == pin).forEach(l -> l.crit = true);
		}
	}

	/** 벽 너머까지 한 번 훑는다. */
	private static void ping(ServerPlayerEntity player, State s) {
		int now = now(player);
		if (now < s.pingAt) {
			return;
		}
		s.pingAt = now + (s.profile.protocol == Protocol.NETRUNNER ? ArsenalConfig.NETRUNNER_PING_COOLDOWN : ArsenalConfig.PING_COOLDOWN);
		List<Vec3d> points = new ArrayList<>();
		for (LivingEntity e : player.getWorld().getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(ArsenalConfig.PING_RANGE), e -> Targets.isFoe(player, e) && e.distanceTo(player) <= ArsenalConfig.PING_RANGE)) {
			if (points.size() < 60) {
				points.add(e.getPos());
				// 크기도 점처럼 실어 보낸다
				points.add(player.getEyePos().add(e.getWidth(), e.getHeight(), 0));
			}
		}
		Net.own(player, Fx.PING, player.getEyePos(), (float) ArsenalConfig.PING_RANGE, 0, 0, points);
	}

	private static void release(ServerPlayerEntity player, State s) {
		if (!s.locking) {
			return;
		}
		s.locking = false;
		if (linked(player)) {
			barrage(player, s);
			return;
		}
		ItemStack gun = player.getMainHandStack();
		s.split = 1;
		RevolverData.targets(gun, List.of());
		s.queue.clear();
		s.recent.clear();
		for (Lock l : s.locks) {
			if (l.target.isAlive() && s.queue.size() < capacity(s, gun)) {
				s.queue.add(l);
				if (!s.recent.contains(l.target)) {
					s.recent.add(l.target);
				}
			}
		}
		s.locks.clear();
		s.salvo = s.queue.size();
		s.fired = 0;
		s.nextShot = now(player);
		if (s.salvo > 0) {
			s.salvos++;
			Net.fx(player, Fx.SALVO, player.getEyePos(), s.salvo, 0, 0, List.of());
		}
	}

	// ---- 일제 사격 -----------------------------------------------------------------

	/**
	 * 렌즈의 일제 사격. 표식을 쌓아 둔 적이 있으면 표식만큼의 유도탄으로 터뜨린다 (탄약을 쓰지 않는다).
	 * 표식이 없으면 남은 탄약을 락온한 적에게 약하게 나눠 쏜다. 길게 누르면 하나에만 쏜다. 풀 싱크 동안에는 표식 없이도 세다.
	 */
	private static void barrage(ServerPlayerEntity player, State s) {
		ItemStack gun = player.getMainHandStack(), lens = LensSlots.find(player);
		RevolverData.targets(gun, List.of());
		int now = now(player);
		boolean full = s.full > 0, focus = s.hold >= ArsenalConfig.FOCUS_TICKS && s.pinned != null && s.pinned.isAlive();
		if (full && now < s.fullAt) {
			return;
		}
		ScanMode mode = LensData.mode(lens);
		CoreType core = RevolverData.core(gun);
		List<LivingEntity> targets = new ArrayList<>();
		if (focus) {
			targets.add(s.pinned);
		} else if (!full && !s.marks.isEmpty()) {
			targets.addAll(s.marks.keySet());
			targets.sort((a, b) -> s.marks(b) - s.marks(a));
		} else {
			for (Lock l : s.locks) {
				if (l.target.isAlive() && l.lost <= 4) {
					targets.add(l.target);
				}
			}
			LivingEntity near = targets.isEmpty() ? choose(player, s) : null;
			if (near != null) {
				targets.add(near);
			}
		}
		s.pinned = null;
		if (targets.isEmpty()) {
			return;
		}
		s.queue.clear();
		s.recent.clear();
		s.recent.addAll(targets);
		int stacked = 0;
		int[] need = new int[targets.size()];
		for (int i = 0; i < need.length; i++) {
			need[i] = full ? 0 : s.marks(targets.get(i));
			stacked += need[i];
		}
		boolean burst = stacked > 0;
		boolean[] weak = new boolean[need.length];
		float[] damage = new float[need.length];
		int most = burst ? ArsenalConfig.BARRAGE_MAX : full ? ArsenalConfig.FULL_BARRAGE : capacity(s, gun);
		s.split = burst ? 2 : full ? ArsenalConfig.SPLIT_WIDE : 1;
		for (int i = 0; i < need.length; i++) {
			LivingEntity t = targets.get(i);
			damage[i] = burst ? ArsenalConfig.MARK_DAMAGE * (need[i] >= ArsenalConfig.MARK_MAX ? ArsenalConfig.MARK_FULL : 1f) : full ? ArsenalConfig.MARK_DAMAGE : ArsenalConfig.WEAK_SALVO;
			weak[i] = full && weakOpen(player, t, mode, core);
			if (!burst) {
				need[i] = Targets.need(t, damage[i] * power(s, lens, true, core, t, 1f) * (weak[i] ? ArsenalConfig.CRIT_MULTIPLIER : 1f)) + 1;
			}
		}
		for (boolean more = true; more && s.queue.size() < most;) {
			more = false;
			for (int i = 0; i < need.length && s.queue.size() < most; i++) {
				if (need[i] > 0) {
					need[i]--;
					more = true;
					Lock l = new Lock(targets.get(i));
					l.crit = weak[i];
					l.damage = damage[i];
					l.free = burst;
					l.costs = s.queue.size() % s.split == 0;
					s.queue.add(l);
				}
			}
		}
		if (burst) {
			targets.forEach(s.marks::remove);
			heat(player, s, lens, 0.008f * s.queue.size());
		}
		s.fullAt = now + ArsenalConfig.FULL_BARRAGE_GAP;
		s.salvo = s.queue.size();
		s.fired = 0;
		s.nextShot = now;
		s.salvos++;
		Net.fx(player, Fx.SALVO, player.getEyePos(), s.salvo, burst ? 1 : 0, 0, List.of());
	}

	private static void salvo(ServerPlayerEntity player, State s, ItemStack gun, ItemStack lens) {
		while (!s.queue.isEmpty() && now(player) >= s.nextShot) {
			Lock l = s.queue.poll();
			boolean linked = linked(player), overclock = linked && LensData.overclock(lens);
			LivingEntity target = l.target;
			if (!target.isAlive() || target.isRemoved()) {
				// 쏘기 전에 쓰러졌다: 살아 있는 대상으로 돌리고, 없으면 탄을 아낀다
				target = survivor(player, null);
				if (target == null) {
					target = Targets.nearest(player, player.getEyePos(), ArsenalConfig.RETARGET_RANGE, e -> Targets.offCenter(player, WeakPoint.body(e), linked, s.tanX, s.tanY) <= 1);
				}
				if (target == null) {
					if (l.costs && s.split > 1) {
						// 이 탄약에서 갈라질 탄도 함께 거둔다
						while (!s.queue.isEmpty() && !s.queue.peek().costs) {
							s.queue.poll();
						}
					}
					continue;
				}
			}
			if (l.costs && !l.free) {
				if (RevolverData.ammo(gun) <= 0 && s.full == 0) {
					s.queue.clear();
					break;
				}
				spend(s, gun);
				Progress.shot(player, gun);
				heat(player, s, lens, ArsenalConfig.HEAT_BULLET);
			}
			CoreType core = RevolverData.core(gun);
			ScanMode mode = LensData.mode(lens);
			boolean crit = l.crit;
			HomingBulletEntity b = HomingBulletEntity.fire(player, target, s.fired, s.salvo, mode, linked, s.full > 0, crit, false, core, l.damage * (linked ? precise(s, mode, crit) : 1f) * power(s, lens, linked, core, target, 1f), (overclock || s.full > 0 ? 0.8 : 1) * (s.profile.fitted(PartSlot.GUIDE, 1) ? 0.88 : 1), s.profile).worth(l.free ? 0f : 1f / Math.max(1, s.split));
			if (l.costs) {
				Net.fx(player, Fx.LAUNCH, b.getPos(), s.fired / Math.max(1, s.split), core.ordinal(), b.getId(), List.of());
			}
			s.fired++;
			s.nextShot = now(player) + (!s.queue.isEmpty() && !s.queue.peek().costs ? 0 : s.full > 0 || l.free || s.profile.fitted(PartSlot.STABILIZER, 2) ? 1 : ArsenalConfig.SALVO_GAP);
			s.nextFire = now(player) + fireInterval(s.profile);
			boolean phantom = s.profile.has(Perk.PHANTOM_ECHO) && s.salvo >= 3 && s.salvos % Math.max(1, ArsenalConfig.PHANTOM_EVERY) == 0;
			if (s.queue.isEmpty() && (core == CoreType.ECHO || phantom)) {
				s.echoes = Math.min(ArsenalConfig.ECHO_CAP, (core == CoreType.ECHO ? s.salvo >= 4 ? 2 : 1 : 0) + (phantom ? 1 : 0));
				s.echoAt = now(player) + ArsenalConfig.ECHO_DELAY;
			}
		}
	}

	private static void echo(ServerPlayerEntity player, State s, ItemStack lens) {
		int count = s.echoes;
		s.echoes = 0;
		for (int i = 0; i < count; i++) {
			LivingEntity target = survivor(player, null);
			if (i > 0 && s.recent.size() > 1) {
				LivingEntity first = target;
				target = s.recent.stream().filter(e -> e != first && e.isAlive()).findFirst().orElse(first);
			}
			if (target == null) {
				target = Targets.nearest(player, player.getEyePos(), ArsenalConfig.RETARGET_RANGE, e -> true);
			}
			if (target != null) {
				HomingBulletEntity b = HomingBulletEntity.fire(player, target, i + 1, 3, LensData.mode(lens), linked(player), false, false, true, CoreType.ECHO, ArsenalConfig.HOMING_DAMAGE * ArsenalConfig.ECHO_DAMAGE, 1.2, s.profile);
				Net.fx(player, Fx.LAUNCH, b.getPos(), i, CoreType.ECHO.ordinal(), b.getId(), List.of());
			}
		}
	}

	/** 방금 잡았던 대상 가운데 살아 있는 하나. 남은 체력이 많은 쪽이 먼저다. */
	public static LivingEntity survivor(ServerPlayerEntity player, HomingBulletEntity bullet) {
		LivingEntity best = null;
		for (LivingEntity e : state(player).recent) {
			if (e.isAlive() && !e.isRemoved() && e.getWorld() == player.getWorld() && e.distanceTo(player) < ArsenalConfig.LINK_RANGE * 1.3 && (best == null || e.getHealth() > best.getHealth())) {
				best = e;
			}
		}
		return best;
	}

	/** 갈 곳이 없어진 탄 하나가 탄창으로 돌아온다. */
	public static void refund(ServerPlayerEntity player) {
		refund(player, 1f);
	}

	/** 갈라진 탄은 여럿이 모여야 한 발이 된다. */
	public static void refund(ServerPlayerEntity player, float worth) {
		State s = state(player);
		if (SmartRevolverItem.isHeld(player) && s.full == 0) {
			s.returned += worth;
			while (s.returned > 0.98f) {
				s.returned = Math.max(0, s.returned - 1);
				RevolverData.ammo(player.getMainHandStack(), RevolverData.ammo(player.getMainHandStack()) + 1);
			}
		}
	}

	// ---- 적중 ---------------------------------------------------------------------

	public static void bulletHit(ServerPlayerEntity player, HomingBulletEntity bullet, LivingEntity target, float damage, boolean crit) {
		strike(player, bullet, target, crit ? WeakPoint.of(target) : bullet.getPos(), damage * (crit ? ArsenalConfig.CRIT_MULTIPLIER * (state(player).profile.fitted(PartSlot.OPTIC, 2) ? 1.08f : 1f) : 1f), crit, bullet.core());
		State s = state(player);
		if (bullet.punched() && s.profile.protocol == Protocol.NETRUNNER) {
			// 벽을 뚫고 맞힌 탄은 감전과 둔화를 심고, 옆의 적까지 표시한다
			stun(target);
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ArsenalConfig.NETRUNNER_SLOW, 1, false, false, true));
			jump(player, s, target, ArsenalConfig.NETRUNNER_MARKS, ArsenalConfig.NETRUNNER_MARK_RANGE, 0f);
		} else if (crit && bullet.core() != CoreType.SHOCK && s.profile.has(Perk.CHAIN_ARC) && now(player) >= s.arcAt) {
			s.arcAt = now(player) + ArsenalConfig.ARC_COOLDOWN;
			jump(player, s, target, 1, ArsenalConfig.ARC_RANGE, ArsenalConfig.ARC_DAMAGE);
		}
	}

	private static void strike(ServerPlayerEntity player, HomingBulletEntity bullet, Entity target, Vec3d at, float damage, boolean crit, CoreType core) {
		State s = state(player);
		player.onAttacking(target);
		boolean shot = bullet == null || bullet.smart();
		boolean hurt = Targets.hurt(player, bullet == null ? player : bullet, target, damage, !shot ? 0.06 : crit ? 0.34 : 0.18);
		Net.fx(player, Fx.HIT, target, at, crit ? 1 : 0, hurt ? damage : 0, target.getId(), List.of());
		if (!hurt || !(target instanceof LivingEntity living)) {
			return;
		}
		boolean foe = Targets.isFoe(player, target) || !living.isAlive() && living instanceof net.minecraft.entity.mob.Monster;
		sync(s, (crit ? ArsenalConfig.SYNC_CRIT : ArsenalConfig.SYNC_HIT) * (shot ? 1f : 0.25f));
		if (shot && s.full == 0 && linked(player)) {
			mark(player, s, living, !crit ? ArsenalConfig.MARK_BODY : s.profile.protocol == Protocol.DEADEYE ? ArsenalConfig.MARK_DEADEYE : ArsenalConfig.MARK_CRIT);
			if (LensData.mode(LensSlots.find(player)) == ScanMode.WIDE_LOCK) {
				// 광역 모드: 곁의 적에게도 표식이 하나 번진다
				s.locks.stream().filter(l -> l.target != living && l.target.isAlive() && l.target.distanceTo(living) < 8).min(java.util.Comparator.comparingDouble(l -> l.target.squaredDistanceTo(living))).ifPresent(l -> mark(player, s, l.target, 1));
			}
		}
		Progress.hit(player, living, crit, foe);
		if (crit) {
			remember(player, s);
		}
		if (core == CoreType.SHOCK && crit) {
			stun(living);
			jump(player, s, living, ArsenalConfig.SHOCK_CHAIN_COUNT + (s.profile.has(Perk.CHAIN_ARC) ? 1 : 0), ArsenalConfig.SHOCK_CHAIN, ArsenalConfig.SHOCK_ARC_DAMAGE);
		}
		if (!living.isAlive()) {
			sync(s, ArsenalConfig.SYNC_KILL);
			Net.fx(player, Fx.KILL, target, at, 0, 0, target.getId(), List.of());
			Progress.kill(player, living, foe);
			remember(player, s);
			if (crit && s.profile.protocol == Protocol.DEADEYE) {
				for (int i = 0; i < ArsenalConfig.DEADEYE_REFUND; i++) {
					refund(player);
				}
			}
			ItemStack lens = LensSlots.find(player);
			if (s.profile.has(Perk.OVERCLOCK_VENT) && !lens.isEmpty() && LensData.overclock(lens) && now(player) >= s.ventAt) {
				s.ventAt = now(player) + ArsenalConfig.VENT_COOLDOWN;
				heat(player, s, lens, -ArsenalConfig.VENT_COOL);
			}
			if (core == CoreType.MAGNET || s.profile.has(Perk.MAG_PULL)) {
				PULLS.add(new Pull(player, living.getPos(), now(player) + 50));
			}
		}
	}

	/** 전투 기억: 약점 명중과 처치가 이어지면 피해가 조금씩 쌓인다. */
	private static void remember(ServerPlayerEntity player, State s) {
		if (s.profile.has(Perk.COMBAT_MEMORY)) {
			s.memory = Math.min(ArsenalConfig.MEMORY_STACKS, s.memory + 1);
			s.memoryUntil = now(player) + (s.profile.protocol == Protocol.GUNSLINGER ? ArsenalConfig.MEMORY_WINDOW_GUNSLINGER : ArsenalConfig.MEMORY_WINDOW);
		}
	}

	/** 감전 줄기: 가까운 적에게 차례로 튀며 표식을 남긴다. 표식은 다음 락온으로 이어진다. */
	private static void jump(ServerPlayerEntity player, State s, LivingEntity target, int count, double range, float damage) {
		List<Vec3d> points = new ArrayList<>();
		LivingEntity from = target;
		List<LivingEntity> seen = new ArrayList<>(List.of(target));
		for (int i = 0; i < count; i++) {
			LivingEntity next = Targets.nearest(player, WeakPoint.body(from), range, e -> !seen.contains(e));
			if (next == null) {
				break;
			}
			seen.add(next);
			points.add(WeakPoint.body(from));
			points.add(WeakPoint.body(next));
			if (damage > 0) {
				Targets.hurt(player, player, next, damage);
			}
			stun(next);
			// 다시 락온하는 중이면 튄 자리마다 슬롯이 바로 열린다
			if (s.locking && !linked(player) && next.isAlive() && s.locks.size() < capacity(s, player.getMainHandStack()) && s.locks.stream().noneMatch(l -> l.target == next)) {
				Lock lock = new Lock(next);
				lock.chain = true;
				s.locks.add(lock);
			}
			if (next.isAlive() && !s.recent.contains(next)) {
				s.recent.add(next);
			}
			from = next;
		}
		Net.fx(player, Fx.ARC, target, WeakPoint.of(target), points.size() / 2f, 0, target.getId(), points);
	}

	private static void stun(LivingEntity target) {
		if (target.isAlive()) {
			MARKS.merge(target, ArsenalConfig.SHOCK_TICKS, Math::max);
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ArsenalConfig.SHOCK_STUN, 5, false, false, false));
		}
	}

	private static void pull(MinecraftServer server) {
		PULLS.removeIf(p -> server.getTicks() > p.until || p.player.isRemoved());
		for (Pull p : PULLS) {
			Box box = new Box(p.at, p.at).expand(3.5);
			if (p.at.distanceTo(p.player.getPos()) > 24) {
				continue;
			}
			for (Entity e : p.player.getWorld().getOtherEntities(p.player, box.union(p.player.getBoundingBox().expand(ArsenalConfig.MAGNET_PULL + (Progress.of(p.player).has(Perk.MAG_PULL) ? ArsenalConfig.MAG_PULL_BONUS : 0))), e -> e instanceof ItemEntity || e instanceof ExperienceOrbEntity)) {
				Vec3d to = p.player.getPos().add(0, 0.6, 0).subtract(e.getPos());
				if (to.lengthSquared() > 1) {
					e.setVelocity(e.getVelocity().multiply(0.7).add(to.normalize().multiply(0.13)).add(0, 0.03, 0));
					e.velocityModified = true;
				}
			}
		}
	}

	// ---- 장전 ---------------------------------------------------------------------

	/** 피격 직후이거나 비콘 곁이면 싱크 리로드. */
	public static boolean canSync(ServerPlayerEntity player) {
		return now(player) - state(player).hurtAt <= ArsenalConfig.SYNC_HIT_WINDOW || RelayBeaconEntity.near(player, ArsenalConfig.SYNC_BEACON_RANGE + (state(player).profile.has(Perk.RELAY_RESONANCE) ? ArsenalConfig.RESONANCE_RANGE : 0));
	}

	public static void reload(ServerPlayerEntity player) {
		State s = state(player);
		ItemStack gun = player.getMainHandStack();
		if (SmartRevolverItem.isHeld(player) && s.reload > 0) {
			perfect(player, s, gun);
			return;
		}
		if (!SmartRevolverItem.isHeld(player) || !s.queue.isEmpty() || RevolverData.ammo(gun) >= ArsenalConfig.CHAMBERS) {
			return;
		}
		s.locking = false;
		if (!linked(player)) {
			s.locks.clear();
		}
		s.returned = 0;
		s.fastReload = canSync(player);
		s.reloadTotal = s.fastReload ? ArsenalConfig.SYNC_RELOAD_TICKS : ArsenalConfig.RELOAD_TICKS;
		if (s.profile.protocol == Protocol.GUNSLINGER) {
			s.reloadTotal = Math.max(8, Math.round(s.reloadTotal * (s.fastReload ? ArsenalConfig.GUNSLINGER_SYNC_RELOAD : ArsenalConfig.GUNSLINGER_RELOAD)));
		}
		s.reload = s.reloadTotal;
		s.loaded = s.tried = false;
		s.hot = 0;
		RevolverData.reloading(gun, true);
		RevolverData.targets(gun, List.of());
		Net.fx(player, Fx.RELOAD, player.getEyePos(), s.reloadTotal, s.fastReload ? 1 : 0, 0, List.of());
	}

	/** 장전 중에 R 을 한 번 더: 금색 구간이면 그 자리에서 끝난다. 한 번의 장전에 한 번만 눌러 볼 수 있다. */
	private static void perfect(ServerPlayerEntity player, State s, ItemStack gun) {
		float p = 1f - s.reload / (float) Math.max(1, s.reloadTotal);
		if (s.tried || s.loaded || p < 0.12f) {
			return;
		}
		s.tried = true;
		// 네트워크 지연만큼 조금 너그럽게
		float slack = 1.5f / Math.max(1, s.reloadTotal);
		boolean hit = p >= ArsenalConfig.PERFECT_FROM - slack && p <= ArsenalConfig.PERFECT_TO + slack;
		if (hit) {
			s.loaded = true;
			s.reload = 5;
			s.hot = ArsenalConfig.CHAMBERS;
			RevolverData.ammo(gun, ArsenalConfig.CHAMBERS);
			sync(s, 0.04f);
			ItemStack lens = LensSlots.find(player);
			if (!lens.isEmpty()) {
				heat(player, s, lens, -ArsenalConfig.SYNC_RELOAD_COOL);
			}
		}
		Net.fx(player, Fx.RELOAD, player.getEyePos(), 5, hit ? 2 : 3, 0, List.of());
	}

	private static void reloading(ServerPlayerEntity player, State s, ItemStack gun) {
		if (s.reload <= 0) {
			RevolverData.reloading(gun, false);
			return;
		}
		s.reload--;
		if (!s.loaded && s.reloadTotal - s.reload >= s.reloadTotal * ArsenalConfig.LOAD_AT) {
			s.loaded = true;
			RevolverData.ammo(gun, ArsenalConfig.CHAMBERS);
			ItemStack lens = LensSlots.find(player);
			if (!lens.isEmpty()) {
				heat(player, s, lens, -(s.fastReload ? ArsenalConfig.SYNC_RELOAD_COOL : ArsenalConfig.RELOAD_COOL));
			}
			if (s.fastReload) {
				Progress.syncReload(player, Targets.nearest(player, player.getEyePos(), 24, e -> true) != null);
			}
		}
		if (s.reload == 0) {
			RevolverData.reloading(gun, false);
		}
	}

	/** 탄이 이미 들어갔거나 남아 있으면 장전을 끊고 쏠 수 있다. */
	private static boolean cancelReload(State s, ItemStack gun) {
		if (s.reload > 0) {
			if (!s.loaded && RevolverData.ammo(gun) <= 0) {
				return false;
			}
			s.reload = 0;
			RevolverData.reloading(gun, false);
		}
		return true;
	}

	// ---- 렌즈 조작 -----------------------------------------------------------------

	public static void scanMode(ServerPlayerEntity player, int step) {
		ItemStack lens = LensSlots.find(player);
		State s = state(player);
		if (lens.isEmpty() || s.shutter > 0) {
			return;
		}
		ScanMode mode = LensData.mode(lens).next(step);
		LensData.mode(lens, mode);
		s.locks.clear();
		s.lockClock = 0;
		Net.fx(player, Fx.MODE, player.getEyePos(), mode.ordinal(), 0, 0, List.of());
		if (mode == ScanMode.WALL_PIERCE) {
			ping(player, s);
		}
	}

	public static void overclock(ServerPlayerEntity player) {
		ItemStack lens = LensSlots.find(player);
		if (lens.isEmpty() || state(player).shutter > 0) {
			return;
		}
		boolean on = !LensData.overclock(lens);
		LensData.overclock(lens, on);
		Net.fx(player, Fx.OVERCLOCK, player.getEyePos(), on ? 1 : 0, 0, 0, List.of());
	}

	public static void fullSync(ServerPlayerEntity player) {
		State s = state(player);
		if (!linked(player) || s.sync < 1f || s.full > 0) {
			return;
		}
		s.sync = 0f;
		s.full = ArsenalConfig.FULL_SYNC_TICKS;
		s.heat = 0f;
		s.cool = 0;
		store(s, LensSlots.find(player));
		RevolverData.ammo(player.getMainHandStack(), ArsenalConfig.CHAMBERS);
		s.reload = 0;
		RevolverData.reloading(player.getMainHandStack(), false);
		Net.fx(player, Fx.FULL_SYNC, player.getEyePos(), ArsenalConfig.FULL_SYNC_TICKS, 0, 0, List.of());
	}

	/** 시험과 명령어용. */
	public static void setSync(ServerPlayerEntity player, float value) {
		state(player).sync = MathHelper.clamp(value, 0f, 1f);
	}

	// ---- 코어와 기어 ----------------------------------------------------------------

	/** 인벤토리의 코어를 리볼버에 끼우고, 끼워져 있던 것은 돌려준다. */
	public static void installCore(ServerPlayerEntity player, CoreType core) {
		State s = state(player);
		ItemStack gun = player.getMainHandStack();
		CoreType old = RevolverData.core(gun);
		if (!SmartRevolverItem.isHeld(player) || core == old || !s.queue.isEmpty()) {
			return;
		}
		if (core != CoreType.NONE && !player.getAbilities().creativeMode) {
			int slot = -1;
			for (int i = 0; i < player.getInventory().size() && slot < 0; i++) {
				slot = player.getInventory().getStack(i).isOf(core.item()) ? i : -1;
			}
			if (slot < 0) {
				return;
			}
			player.getInventory().removeStack(slot, 1);
		}
		RevolverData.core(gun, core);
		if (old != CoreType.NONE && !player.getAbilities().creativeMode) {
			player.getInventory().offerOrDrop(new ItemStack(old.item()));
		}
		s.locks.clear();
		Net.fx(player, Fx.CORE, player.getEyePos(), core.ordinal(), 0, 0, List.of());
	}

	/** 손에 들지 않고 던지기. 인벤토리에 있기만 하면 된다. */
	public static void quickThrow(ServerPlayerEntity player, int kind) {
		Item item = kind == GearItem.FLARE ? ModItems.PULSE_DECOY_FLARE : ModItems.LINK_RELAY_BEACON;
		if (player.isSpectator() || !player.isAlive() || !player.getAbilities().creativeMode && !player.getInventory().contains(new ItemStack(item)) || player.getItemCooldownManager().isCoolingDown(item)) {
			return;
		}
		launch(player, kind);
	}

	public static void launch(ServerPlayerEntity player, int kind) {
		if (kind == GearItem.FLARE) {
			PulseFlareEntity.toss(player);
			player.getItemCooldownManager().set(ModItems.PULSE_DECOY_FLARE, ArsenalConfig.FLARE_COOLDOWN);
			ItemStack lens = LensSlots.find(player);
			if (!lens.isEmpty()) {
				heat(player, state(player), lens, -ArsenalConfig.FLARE_COOL);
			}
		} else {
			RelayBeaconEntity.toss(player);
			player.getItemCooldownManager().set(ModItems.LINK_RELAY_BEACON, ArsenalConfig.BEACON_COOLDOWN);
		}
	}

	/** 프로토콜을 바꾸면 잡고 있던 락온을 새로 시작한다. */
	public static void relink(ServerPlayerEntity player) {
		State s = state(player);
		s.locks.clear();
		s.lockClock = 0;
	}

	/** 렌즈가 켜져 있으면 둘레의 적과 위협도를 알려 준다. 화면 밖의 적은 가장자리 눈금이 된다. */
	private static void scan(ServerPlayerEntity player, State s, ItemStack lens) {
		PacketByteBuf buf = PacketByteBufs.create();
		List<LivingEntity> found = lens.isEmpty() || s.shutter > 0 ? List.of() : player.getWorld().getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(ArsenalConfig.LINK_RANGE), e -> Targets.isFoe(player, e) && e.distanceTo(player) <= ArsenalConfig.LINK_RANGE);
		if (found.isEmpty() && !s.scanned) {
			return;
		}
		s.scanned = !found.isEmpty();
		int n = Math.min(48, found.size());
		buf.writeByte(n);
		for (LivingEntity e : found.subList(0, n)) {
			buf.writeVarInt(e.getId());
			buf.writeByte(Threat.of(e, player).ordinal() | (e.distanceTo(player) < 56 && Targets.visible(player, e) ? 4 : 0) | (marked(e) ? 8 : 0));
		}
		Net.scan(player, buf);
	}

	// ---- 화면으로 보내기 -------------------------------------------------------------

	private static void send(ServerPlayerEntity player, State s, ItemStack lens) {
		PacketByteBuf buf = PacketByteBufs.create();
		buf.writeFloat(s.heat);
		buf.writeByte(s.shutter);
		buf.writeFloat(s.sync);
		buf.writeVarInt(s.full);
		buf.writeBoolean(s.locking);
		buf.writeBoolean(canSync(player));
		buf.writeByte(s.memory);
		boolean linked = linked(player);
		buf.writeByte(linked ? s.locking && s.pinned != null ? Math.min(ArsenalConfig.PIN_TICKS, s.hold * ArsenalConfig.PIN_TICKS / Math.max(1, ArsenalConfig.FOCUS_TICKS)) : 0 : s.gaze != null && s.pinned != s.gaze ? Math.min(ArsenalConfig.PIN_TICKS, s.gazeTicks) : 0);
		buf.writeBoolean(!s.queue.isEmpty());
		buf.writeByte(s.hot);
		buf.writeVarInt(linked && s.next != null && s.next.isAlive() ? s.next.getId() + 1 : 0);
		List<Lock> shown = new ArrayList<>(s.locks);
		if (!linked) {
			shown.addAll(s.queue);
		}
		buf.writeByte(shown.size());
		for (Lock l : shown) {
			buf.writeVarInt(l.target.getId());
			buf.writeByte((l.target == s.pinned ? Net.PINNED : 0) | ((linked ? l.target == s.next && l.crit && aimedWeak(player, s, l.target, LensData.mode(lens)) : l.crit) ? Net.CRIT : 0) | (l.chain ? Net.CHAIN : 0) | (l.hidden ? Net.HIDDEN : 0));
			buf.writeByte(s.marks(l.target));
		}
		byte[] now = new byte[buf.readableBytes()];
		buf.getBytes(0, now);
		if (!Arrays.equals(now, s.sent)) {
			s.sent = now;
			Net.state(player, buf);
		}
	}
}
