package com.smart_arsenal.client;

import static com.smart_arsenal.client.anim.GunPose.*;

import com.smart_arsenal.ArsenalConfig;
import com.smart_arsenal.client.anim.GunMotion;
import com.smart_arsenal.client.anim.GunMotions;
import com.smart_arsenal.client.anim.GunPose;
import com.smart_arsenal.client.anim.GunSolver;
import com.smart_arsenal.client.fx.WorldFx;
import com.smart_arsenal.client.render.RevolverDrawer;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.LensData;
import com.smart_arsenal.item.LensSlots;
import com.smart_arsenal.item.RevolverData;
import com.smart_arsenal.item.SmartRevolverItem;
import com.smart_arsenal.item.Theme;
import com.smart_arsenal.registry.ModSounds;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 플레이어 한 사람이 든 총의 화면 상태. 1인칭과 3인칭이 같은 시계, 같은 부품 상태를 본다. */
public final class ClientGun {
	private static final Map<Integer, ClientGun> ALL = new HashMap<>();
	public final GunSolver solver = new GunSolver();
	public final RevolverDrawer.Look look = new RevolverDrawer.Look();
	/** 자세가 바닐라 위에 덮이는 정도 0~1. */
	public float weight, legWeight;
	private float last = -1f;
	private boolean wasHeld, lensHeld;
	private GunMotion motion;
	private float elapsed, duration = 1, blend = 1, blendTicks = 1;
	private GunPose hands = GunPose.hands(), body = GunPose.body(), fromHands = hands, fromBody = body;
	private float aim, aimBody, firedAt = -1000, punch, punchAt = -1000, spin, spinTo, hammer, power, trackYaw, trackPitch, lagYaw, lagPitch, lastYaw, lastPitch, ledAt = -1000, glow, moving, full;
	private int ammo = 6;
	private boolean ejected, inserted, snapped, opened;

	public static ClientGun of(Entity entity) {
		return ALL.computeIfAbsent(entity.getId(), id -> new ClientGun());
	}

	public static void clear() {
		ALL.clear();
	}

	public static void prune(MinecraftClient client) {
		if (client.world.getTime() % 100 == 0) {
			ALL.keySet().removeIf(id -> client.world.getEntityById(id) == null);
		}
	}

	// ---- 신호 --------------------------------------------------------------------

	private void play(GunMotion next, float ticks, float fade) {
		fromHands = hands.copy();
		fromBody = body.copy();
		// 돌던 총은 되감기지 않게 한 바퀴 안의 각도로 줄인다
		for (GunPose p : new GunPose[] {fromHands, fromBody}) {
			p.set(TWIRL, p.get(TWIRL) % 360f).set(SPIN, 0);
		}
		blend = 0;
		blendTicks = Math.max(0.1f, fade);
		motion = next;
		elapsed = 0;
		duration = ticks;
	}

	private void stop(float fade) {
		if (motion != null) {
			play(null, 1, fade);
		}
	}

	public boolean reloading() {
		return motion == GunMotions.RELOAD;
	}

	/** 장전 진행도 0~1. 장전 중이 아니면 -1. */
	public float reloadProgress() {
		return reloading() ? Math.min(1, elapsed / duration) : -1;
	}

	/** 한 발. 반동은 겹쳐 쌓이고 실린더는 한 칸 돈다. */
	public void fire(float strength) {
		if (motion != null && motion != GunMotions.LINK) {
			stop(1.2f);
		}
		punch = Math.min(1.7f, punch * 0.55f + strength * (look.parts[3] == 1 ? 0.55f : 1f));
		punchAt = firedAt = Clock.now();
		spinTo += 60;
		hammer = 0;
		glow = 1;
	}

	public void reload(float ticks) {
		play(GunMotions.RELOAD, ticks, 2f);
		ejected = inserted = snapped = opened = false;
	}

	/** 완벽한 장전: 남은 동작을 단숨에 끝낸다. */
	public void finish(float ticks) {
		if (reloading()) {
			float p = Math.max(elapsed / duration, GunMotions.INSERTED);
			duration = ticks / Math.max(0.05f, 1 - p);
			elapsed = duration * p;
			glow = 1;
		}
	}

	public void link() {
		if (!reloading()) {
			play(GunMotions.LINK, GunMotions.LINK.ticks, 1.5f);
		}
		ledAt = Clock.now() + GunMotions.LINK.ticks * GunMotions.LENS_ON + 9;
	}

	/** 렌즈가 다시 켜졌다: 약실의 불이 하나씩 들어온다. */
	public void leds(float delay) {
		ledAt = Clock.now() + delay;
	}

	public void tap() {
		if (motion == null || motion == GunMotions.TAP) {
			play(GunMotions.TAP, GunMotions.TAP.ticks, 1.5f);
		}
		glow = 1;
	}

	public void toss() {
		if (!reloading()) {
			play(GunMotions.THROW, GunMotions.THROW.ticks, 1.5f);
		}
	}

	public void core() {
		play(GunMotions.CORE_SWAP, GunMotions.CORE_SWAP.ticks, 1.5f);
	}

	public void surge() {
		play(GunMotions.SURGE, GunMotions.SURGE.ticks, 1.5f);
		leds(1);
	}

	public void flourish() {
		if (motion == null) {
			play(GunMotions.FLOURISH, GunMotions.FLOURISH.ticks, 2f);
		}
	}

	public boolean idle() {
		return motion == null;
	}

	/** 렌즈를 끼우는 손짓이 진행 중인가 (총이 없어도 왼손은 보인다). */
	public boolean linking() {
		return motion == GunMotions.LINK;
	}

	public boolean aiming() {
		return aim > 0.5f;
	}

	public GunPose hands() {
		return hands;
	}

	public GunPose body() {
		return body;
	}

	public static float mirror(AbstractClientPlayerEntity player) {
		return player.getMainArm() == Arm.LEFT ? -1 : 1;
	}

	// ---- 매 프레임 ------------------------------------------------------------------

	public void update(AbstractClientPlayerEntity player) {
		float now = Clock.now();
		if (last == now) {
			return;
		}
		float dt = last < 0 || now < last ? 1 : Math.min(5, now - last);
		last = now;
		boolean held = SmartRevolverItem.isHeld(player), self = player == MinecraftClient.getInstance().player;
		ItemStack gun = player.getMainHandStack(), lens = LensSlots.find(player);
		if (held && !wasHeld) {
			if (motion != GunMotions.LINK) {
				boolean quick = self && ClientState.profile.has(com.smart_arsenal.progress.Perk.QUICKDRAW);
				play(GunMotions.DRAW, GunMotions.DRAW.ticks * (quick ? 0.6f : 1f), 0.1f);
			}
			ammo = RevolverData.ammo(gun);
		} else if (!held && wasHeld && motion != null) {
			motion = null;
		}
		wasHeld = held;
		weight = approach(weight, held ? 1 : 0, dt * 0.28f);
		boolean linked = held && !lens.isEmpty() && (!self || ClientState.shutter == 0);
		boolean locking = self ? ClientState.locking : !RevolverData.targets(gun).isEmpty();
		moving = approach(moving, player.getVelocity().horizontalLengthSquared() > 0.004 ? 1 : 0, dt * 0.2f);
		legWeight = weight * (1 - moving) * (player.isOnGround() && !player.isInSneakingPose() && !player.hasVehicle() ? 1 : 0);

		if (motion != null) {
			float before = elapsed / duration;
			elapsed += dt;
			if (motion == GunMotions.RELOAD) {
				steps(player, before, elapsed / duration);
			}
			if (elapsed >= duration) {
				play(null, 1, 3f);
			}
		}
		aim = ease(aim, locking && motion == null ? 1 : 0, dt * 0.42f);
		aimBody = ease(aimBody, (locking || now - firedAt < 16 && now >= firedAt) && motion == null ? 1 : 0, dt * 0.45f);
		pose(player, now, dt, linked, self);

		// 부품
		int real = held ? RevolverData.ammo(gun) : ammo;
		if (!reloading()) {
			ammo = real;
		}
		spin += (spinTo - spin) * (1 - (float) Math.exp(-dt * 1.1f));
		hammer = approach(hammer, 1, dt * (now - punchAt > 1.2f || now < punchAt ? 0.45f : 0));
		glow = Math.max(0, glow - dt * 0.14f);
		// 렌즈가 없으면 희미한 호박색, 셔터가 닫히면 깜깜하다
		float want = lens.isEmpty() ? 0.30f : self && ClientState.shutter > 0 ? 0.03f : 0.82f + 0.10f * MathHelper.sin(now * 0.12f);
		power += (want - power) * (1 - (float) Math.exp(-dt * 0.45f));
		full += ((self && ClientState.full > 0 ? 1 : 0) - full) * (1 - (float) Math.exp(-dt * 0.3f));
		CoreType core = RevolverData.core(gun);
		look.ammo = ammo;
		look.theme = self ? ClientState.color(0.9f) : Theme.color(player);
		look.core = core == CoreType.NONE ? look.theme : core.color;
		look.coreType = core.ordinal();
		look.crane = hands.get(CRANE);
		look.eject = hands.get(EJECT);
		look.spin = spin + hands.get(SPIN);
		look.hammer = motion == GunMotions.DRAW ? 0 : hammer * 0.55f;
		look.trigger = Math.max(hands.get(TRIGGER), now - punchAt < 2 && now >= punchAt ? 1 : 0);
		look.power = Math.min(1.25f, power + 0.35f * Math.max(glow, hands.get(GLOW)) * (lens.isEmpty() ? 0.3f : 1) + 0.2f * full);
		look.heat = lens.isEmpty() ? 0 : self ? ClientState.shownHeat : LensData.heat(lens);
		look.locks = self ? ClientState.LOCKS.size() : RevolverData.targets(gun).size();
		look.leds = now < ledAt - 60 || now - ledAt > 20 ? 6 : Math.max(0, (now - ledAt) * 0.75f);
		look.full = full;
		look.time = now;
		System.arraycopy(RevolverData.parts(gun), 0, look.parts, 0, 4);
		float r = reloadProgress();
		look.rounds = r < 0 || r >= GunMotions.INSERTED ? 2 : r < GunMotions.EJECTED ? 1 : 0;
		look.loader = r >= GunMotions.INSERTED && r < 0.675f ? 0 : r >= 0 && r < GunMotions.INSERTED ? -1 : -2;
	}

	/** 장전 안의 순간들: 소리, 탄피, 빛. */
	private void steps(AbstractClientPlayerEntity player, float before, float p) {
		if (!opened && p >= 0.04f) {
			opened = true;
			sound(player, ModSounds.REVOLVER_CYLINDER_OPEN, 0.8f, 1f);
		}
		if (!ejected && p >= GunMotions.EJECTED) {
			ejected = true;
			ammo = 0;
			WorldFx.casings(player, 6);
		}
		if (!inserted && p >= GunMotions.INSERTED) {
			inserted = true;
			ammo = ArsenalConfig.CHAMBERS;
			leds(-0.5f);
			sound(player, ModSounds.REVOLVER_LOAD, 0.8f, 1f);
		}
		if (!snapped && p >= GunMotions.SNAPPED - 0.02f) {
			snapped = true;
			spinTo += 360;
			glow = 1;
			sound(player, ModSounds.REVOLVER_CYLINDER_SNAP, 0.9f, 1f);
		}
	}

	private static void sound(AbstractClientPlayerEntity player, SoundEvent sound, float volume, float pitch) {
		player.getWorld().playSound(player.getX(), player.getY() + 1.2, player.getZ(), sound, SoundCategory.PLAYERS, volume, pitch, false);
	}

	private void pose(AbstractClientPlayerEntity player, float now, float dt, boolean linked, boolean self) {
		GunPose restHands = GunPose.hands(), restBody = GunPose.body().set(STANCE, 1);
		if (aim > 0.001f) {
			restHands.mix(GunPose.aim().set(ATTACH, 1).set(CUP, 1), aim);
		}
		if (aimBody > 0.001f) {
			GunPose shoot = GunPose.bodyAim().set(STANCE, 1);
			// 링크되어 있으면 왼손은 관자놀이에, 아니면 총을 받친다
			if (linked) {
				shoot.left(-5.2f, 3.6f, -2.8f, 0, 0, 0).set(LEFT_OUT, aim > 0.1f ? 0 : 1);
			} else {
				shoot.gun(1.2f, -2.2f, -10.6f, 0, 0, 0).torso(0.12f, 0.02f, 0).set(ATTACH, 1);
			}
			restBody.mix(shoot, aimBody);
		}
		GunPose nextHands = motion == null ? restHands : motion.hands(elapsed / duration), nextBody = motion == null ? restBody : motion.body(elapsed / duration);
		if (blend < 1) {
			blend = Math.min(1, blend + dt / blendTicks);
			float w = blend * blend * (3 - 2 * blend);
			GunPose a = fromHands.copy().mix(nextHands, w), b = fromBody.copy().mix(nextBody, w);
			// 나타나고 사라지는 것은 섞지 않는다
			for (int c : new int[] {LOADER, HOLD, LENS, CORE, SPIN}) {
				a.set(c, nextHands.get(c));
				b.set(c, nextBody.get(c));
			}
			nextHands = a;
			nextBody = b;
		}
		hands = nextHands;
		body = nextBody;

		// 반동: 쏜 순간 빠르게 튀고 천천히 돌아온다
		float since = now - punchAt, k = since < 0 || since > 40 ? 0 : punch * (1 - (float) Math.exp(-since * 2.2f)) * (float) Math.exp(-since * 0.30f);
		hands.add(GPITCH, 25 * k).add(GZ, 0.095f * k).add(GY, 0.016f * k).add(GROLL, -4 * k);
		body.add(GPITCH, 24 * k).add(GZ, 1.4f * k).add(GY, 0.8f * k).add(TORSO_PITCH, -0.05f * k);
		if (self) {
			// 고개를 돌리면 총이 살짝 늦게 따라온다
			float yaw = player.getYaw(Clock.delta()), pitch = player.getPitch(Clock.delta()), dy = MathHelper.wrapDegrees(yaw - lastYaw), dp = pitch - lastPitch;
			lastYaw = yaw;
			lastPitch = pitch;
			lagYaw = MathHelper.clamp((lagYaw + dy * 0.22f) * (float) Math.exp(-dt * 0.45f), -9, 9);
			lagPitch = MathHelper.clamp((lagPitch + dp * 0.22f) * (float) Math.exp(-dt * 0.45f), -7, 7);
			hands.add(GYAW, lagYaw).add(GPITCH, lagPitch).add(GX, -lagYaw * 0.0016f).add(GY, lagPitch * 0.0016f).add(GROLL, lagYaw * 0.6f);
			hands.add(GY, MathHelper.sin(now * 0.055f) * 0.0035f).add(GPITCH, MathHelper.sin(now * 0.055f + 1.2f) * 0.35f);
			servo(player, dt);
			hands.add(GYAW, trackYaw).add(GPITCH, trackPitch);
		}
		solver.solve(body, player.isInSneakingPose() || player.getPose() == EntityPose.CROUCHING ? 1 : 0, (float) Math.toRadians(player.getPitch(Clock.delta())), (float) Math.toRadians(MathHelper.wrapDegrees(player.headYaw - player.bodyYaw)) * mirror(player));
	}

	/** 링크된 총은 다음에 쏠 대상 쪽으로 스스로 고쳐 겨눈다. */
	private void servo(AbstractClientPlayerEntity player, float dt) {
		float wantYaw = 0, wantPitch = 0;
		if (motion == null && ClientState.linked() && ClientState.next >= 0) {
			Entity target = player.getWorld().getEntityById(ClientState.next);
			if (target != null) {
				Vec3d d = target.getLerpedPos(Clock.delta()).add(0, target.getHeight() * 0.6, 0).subtract(player.getCameraPosVec(Clock.delta()));
				float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
				wantYaw = -MathHelper.clamp(MathHelper.wrapDegrees(yaw - player.getYaw(Clock.delta())) * 0.30f, -13, 13) * mirror(player);
				wantPitch = -MathHelper.clamp((pitch - player.getPitch(Clock.delta())) * 0.30f, -9, 9);
			}
		}
		float w = 1 - (float) Math.exp(-dt * 0.7f);
		trackYaw += (wantYaw - trackYaw) * w;
		trackPitch += (wantPitch - trackPitch) * w;
	}

	private static float approach(float from, float to, float step) {
		return from < to ? Math.min(to, from + step) : Math.max(to, from - step);
	}

	private static float ease(float from, float to, float rate) {
		float next = from + (to - from) * (1 - (float) Math.exp(-rate * 1.6f));
		return Math.abs(next - to) < 0.002f ? to : next;
	}
}
