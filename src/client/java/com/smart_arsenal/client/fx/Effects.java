package com.smart_arsenal.client.fx;

import com.smart_arsenal.client.ClientConfig;
import com.smart_arsenal.client.ClientGun;
import com.smart_arsenal.client.ClientState;
import com.smart_arsenal.client.Clock;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.Theme;
import com.smart_arsenal.network.Net.Fx;
import com.smart_arsenal.registry.ModSounds;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** 서버가 알린 일을 소리와 빛과 동작으로 바꾼다. */
public final class Effects {
	private Effects() {
	}

	private static void sound(Vec3d at, SoundEvent sound, float volume, float pitch) {
		MinecraftClient.getInstance().world.playSound(at.x, at.y, at.z, sound, SoundCategory.PLAYERS, volume, pitch, false);
	}

	/** 내 화면에서만 나는 소리 (렌즈의 신호음). */
	private static void own(SoundEvent sound, float volume, float pitch) {
		MinecraftClient.getInstance().player.playSound(sound, volume, pitch);
	}

	/** 방아쇠를 당긴 순간. 내 총은 서버를 기다리지 않고 바로 보여 준다. */
	public static void shoot(AbstractClientPlayerEntity player, boolean self) {
		ClientGun.of(player).fire(1f);
		MuzzleFlash.add(player.getId(), Clock.now(), warm(Theme.color(player)), 1f);
		Vec3d muzzle = WorldFx.muzzle(player);
		sound(player.getEyePos(), ModSounds.REVOLVER_FIRE, 1f, 0.96f + (float) Math.random() * 0.08f);
		smoke(player, muzzle, 3);
		if (self) {
			ScreenShake.add(0.70f);
			ScreenShake.kick(2.5f);
		}
	}

	/** 화염은 테마 색에 불빛을 섞는다. */
	private static int warm(int color) {
		return com.smart_arsenal.client.render.RevolverDrawer.mix(color, 0xFFC27A, 0.35f);
	}

	private static void smoke(AbstractClientPlayerEntity player, Vec3d at, int count) {
		Vec3d look = player.getRotationVec(1);
		for (int i = 0; i < count; i++) {
			WorldFx.puff(at.add(look.multiply(0.12 * i)), look.multiply(0.05 + 0.05 * Math.random()).add((Math.random() - 0.5) * 0.03, 0.012 + Math.random() * 0.02, (Math.random() - 0.5) * 0.03));
		}
	}

	private static void chips(Vec3d at, Vec3d normal, int count) {
		MinecraftClient client = MinecraftClient.getInstance();
		BlockState state = client.world.getBlockState(BlockPos.ofFloored(at.subtract(normal.multiply(0.2))));
		if (!state.isAir()) {
			for (int i = 0; i < count; i++) {
				client.world.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, state), at.x, at.y, at.z, normal.x * 0.1 + (Math.random() - 0.5) * 0.12, normal.y * 0.1 + Math.random() * 0.1, normal.z * 0.1 + (Math.random() - 0.5) * 0.12);
			}
		}
	}

	public static void play(Fx fx, int owner, Vec3d pos, float a, float b, int id, List<Vec3d> points) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || client.player == null) {
			return;
		}
		ClientPlayerEntity me = client.player;
		AbstractClientPlayerEntity player = client.world.getEntityById(owner) instanceof AbstractClientPlayerEntity p ? p : null;
		boolean self = player == me;
		int color = player == null ? 0x00F0FF : Theme.color(player);
		ClientGun gun = player == null ? null : ClientGun.of(player);
		switch (fx) {
			case SHOT -> {
				if (player == null || points.isEmpty()) {
					return;
				}
				if (!self) {
					shoot(player, false);
				}
				CoreType core = CoreType.byId((int) b);
				int tint = id < 0 ? 0xFFD9A0 : core == CoreType.NONE ? color : core.color;
				Vec3d from = WorldFx.muzzle(player), end = points.get(0);
				WorldFx.beam(from, end, tint, 4.5f, 0.045f);
				if (a == 1) {
					Vec3d back = from.subtract(end).normalize();
					impact(end, back, tint, 10);
				}
				if (points.size() > 1) {
					// 벽에 튀어 꺾인 단발
					WorldFx.beam(end, points.get(1), tint, 6f, 0.045f);
					sound(end, ModSounds.BULLET_RICOCHET, 0.8f, 1.1f);
				}
			}
			case SMART -> {
				// 내 총의 화염은 방아쇠를 당길 때 이미 나왔다
				if (player != null) {
					if (!self && id > 0) {
						shoot(player, false);
					}
					CoreType core = CoreType.byId((int) b);
					WorldFx.curve(player, points, a, core == CoreType.NONE ? color : core.color, id > 0 ? 0.085f : 0.045f);
				}
			}
			case SALVO -> {
				if (self) {
					ScreenShake.add(0.35f);
				}
			}
			case LAUNCH -> {
				if (player != null) {
					gun.fire(0.75f);
					MuzzleFlash.add(owner, Clock.now(), warm(CoreType.byId((int) b) == CoreType.NONE ? color : CoreType.byId((int) b).color), 0.85f);
					sound(player.getEyePos(), ModSounds.REVOLVER_LAUNCH, 0.9f, 0.95f + 0.035f * a);
					smoke(player, WorldFx.muzzle(player), 1);
					if (self) {
						ScreenShake.add(0.40f);
						ScreenShake.kick(0.8f);
					}
				}
			}
			case HIT -> {
				boolean crit = a > 0;
				Vec3d away = player == null ? new Vec3d(0, 1, 0) : pos.subtract(player.getEyePos()).normalize();
				WorldFx.sparks(pos, away.multiply(-0.4), crit ? 0xFFB52E : color, crit ? 16 : 8, 0.25, 0.35);
				WorldFx.ring(pos, null, crit ? 0xFF9E00 : color, 0.05f, crit ? 1.05f : 0.55f, crit ? 7 : 5, crit ? 0.16f : 0.09f);
				if (self) {
					ClientState.hitAt = Clock.now();
					ClientState.hitKind = crit ? 1 : 0;
					if (crit) {
						own(ModSounds.REVOLVER_CRIT_PING, 0.85f, 1f);
						own(ModSounds.BULLET_IMPACT, 0.7f, 0.75f);
						ScreenShake.add(0.22f);
					} else {
						own(ModSounds.BULLET_IMPACT, 0.45f, 1.1f);
					}
				}
			}
			case KILL -> {
				WorldFx.ring(pos, null, color, 0.1f, 1.8f, 9, 0.22f);
				WorldFx.sparks(pos, new Vec3d(0, 0.3, 0), color, 14, 0.2, 0.5);
				if (self) {
					ClientState.hitAt = Clock.now();
					ClientState.hitKind = 2;
					own(ModSounds.TARGET_DOWN, 0.8f, 1f);
					ScreenShake.add(0.30f);
				}
			}
			case IMPACT -> {
				if (a > 0) {
					WorldFx.ring(pos, null, color, 0.4f, 0.02f, 6, 0.05f);
				} else {
					impact(pos, points.isEmpty() ? new Vec3d(0, 1, 0) : points.get(0).subtract(pos), color, 8);
				}
			}
			case PUNCH -> {
				Vec3d normal = points.isEmpty() ? new Vec3d(0, 1, 0) : points.get(0).subtract(pos);
				WorldFx.ring(pos.add(normal.multiply(0.03)), normal, 0xD84BC4, 0.05f, 0.9f, 9, 0.12f);
				WorldFx.sparks(pos, normal.multiply(0.3), 0xF08CE4, 8, 0.25, 0.2);
				chips(pos, normal, 6);
			}
			case RICOCHET -> {
				Vec3d normal = points.isEmpty() ? new Vec3d(0, 1, 0) : points.get(0).subtract(pos);
				WorldFx.ring(pos.add(normal.multiply(0.03)), normal, 0x7CFF6B, 0.05f, 0.8f, 7, 0.10f);
				WorldFx.sparks(pos, normal.multiply(0.5), 0x7CFF6B, 12, 0.35, 0.3);
				sound(pos, ModSounds.BULLET_RICOCHET, 0.8f, 0.95f + (float) Math.random() * 0.15f);
			}
			case RELAY -> {
				WorldFx.ring(pos, null, color, 1.4f, 0.1f, 5, 0.12f);
				WorldFx.ring(pos, null, 0xFFFFFF, 0.1f, 1.6f, 8, 0.14f);
				sound(pos, ModSounds.BEACON_DEPLOY, 0.5f, 1.5f);
			}
			case BOOST -> WorldFx.ring(pos, null, 0xFFFFFF, 0.1f, 1.1f, 6, 0.12f);
			case ARC -> {
				WorldFx.bolt(points);
				if (!points.isEmpty()) {
					sound(pos, ModSounds.SHOCK_ARC, 0.8f, 0.95f + (float) Math.random() * 0.15f);
				}
				WorldFx.sparks(pos, new Vec3d(0, 0.2, 0), 0x9AD0FF, 12, 0.2, 0.5);
			}
			case INTERCEPT -> {
				WorldFx.ring(pos, null, color, 0.05f, 1.3f, 7, 0.16f);
				WorldFx.sparks(pos, Vec3d.ZERO, 0xFFFFFF, 16, 0, 0.6);
				sound(pos, ModSounds.REVOLVER_CRIT_PING, 0.8f, 1.35f);
				if (self) {
					ClientState.hitAt = Clock.now();
					ClientState.hitKind = 1;
				}
			}
			case RELOAD -> {
				if (b >= 2) {
					// 장전 중에 R 을 눌러 본 결과
					if (b == 2 && gun != null) {
						gun.finish(a);
						WorldFx.ring(WorldFx.muzzle(player), null, 0xFFC53D, 0.05f, 0.5f, 7, 0.06f);
					}
					if (self) {
						own(b == 2 ? ModSounds.SYNC_READY : ModSounds.REVOLVER_DRY, 0.9f, b == 2 ? 1.25f : 0.8f);
						ScreenShake.add(b == 2 ? 0.35f : 0.1f);
					}
					return;
				}
				if (gun != null) {
					gun.reload(a);
				}
				if (self && b > 0) {
					own(ModSounds.LOCK_PIN, 0.6f, 1.3f);
				}
			}
			case BOOT -> {
				if (gun == null) {
					return;
				}
				if (a > 0) {
					// 셔터 뒤의 재가동
					gun.leds(12);
					if (self) {
						ClientState.boot(1, 16, 0);
						own(ModSounds.LENS_LINK_BOOT, 0.7f, 1.12f);
					}
				} else {
					gun.link();
					if (self) {
						float wait = 7.0f;
						ClientState.blinkAt = Clock.now() + wait - 1.5f;
						ClientState.boot(0, 20, wait + 1);
						Later.run((int) wait, () -> own(ModSounds.LENS_LINK_BOOT, 0.8f, 1f));
					}
				}
			}
			case SHUTTER -> {
				if (self) {
					ClientState.shutAt = Clock.now();
					own(ModSounds.LENS_OVERHEAT_SHUT, 0.9f, 1f);
					ScreenShake.add(0.4f);
				}
				if (player != null) {
					smoke(player, WorldFx.muzzle(player), 10);
				}
			}
			case MODE -> {
				if (gun != null) {
					gun.tap();
				}
				if (self) {
					ClientState.modeAt = Clock.now();
					own(ModSounds.LENS_MODE_SWITCH, 0.7f, 0.92f + 0.08f * a);
				}
			}
			case OVERCLOCK -> {
				if (gun != null) {
					gun.tap();
				}
				if (self) {
					ClientState.modeAt = Clock.now();
					own(ModSounds.LENS_MODE_SWITCH, 0.8f, a > 0 ? 1.35f : 0.75f);
				}
			}
			case FULL_SYNC -> {
				if (gun != null) {
					gun.surge();
				}
				sound(pos, ModSounds.FULL_SYNC, 1f, 1f);
				if (player != null) {
					WorldFx.ring(player.getPos().add(0, 0.1, 0), new Vec3d(0, 1, 0), color, 0.3f, 5f, 16, 0.5f);
				}
			}
			case PING -> {
				WorldFx.ping(pos, points);
				if (self) {
					WorldFx.ring(me.getPos().add(0, 0.1, 0), new Vec3d(0, 1, 0), 0xB5179E, 0.5f, a, 14, 1.4f);
					own(ModSounds.SCAN_PING, 0.7f, 1f);
				}
			}
			case BEACON -> {
				WorldFx.ring(pos, new Vec3d(0, 1, 0), color, 0.1f, 2.2f, 10, 0.25f);
				sound(pos, ModSounds.BEACON_DEPLOY, 0.9f, 1f);
			}
			case FLARE -> {
				WorldFx.ring(pos.add(0, 0.15, 0), new Vec3d(0, 1, 0), 0xFF8A2B, 0.3f, a * 0.55f, 16, 0.9f);
				WorldFx.ring(pos.add(0, 0.25, 0), null, 0xFFD48A, 0.1f, 1.6f, 9, 0.3f);
				WorldFx.sparks(pos.add(0, 0.3, 0), new Vec3d(0, 0.5, 0), 0xFFB060, 14, 0.4, 0.4);
				sound(pos, ModSounds.FLARE_PULSE, 0.9f, 1f);
			}
			case CORE -> {
				if (gun != null) {
					gun.core();
				}
				sound(pos, ModSounds.CORE_SWAP, 0.8f, 1f);
			}
			case PROTOCOL -> {
				if (gun != null) {
					gun.tap();
					gun.leds(6);
				}
				if (self) {
					ClientState.boot(2, 16, 0);
					own(ModSounds.PROTOCOL_SHIFT, 0.8f, 0.94f + 0.04f * a);
				}
			}
			case UNLOCK -> own(ModSounds.PERK_UNLOCK, 0.8f, a == 0 ? 1f : a == 1 ? 0.9f : 1.1f);
			case TP -> {
				ClientState.tpAt = Clock.now();
				ClientState.tpGained = (int) a;
				own(ModSounds.PERK_UNLOCK, 0.35f, 1.5f);
			}
		}
	}

	private static void impact(Vec3d pos, Vec3d normal, int color, int count) {
		WorldFx.ring(pos.add(normal.multiply(0.03)), normal, color, 0.04f, 0.45f, 6, 0.08f);
		WorldFx.sparks(pos, normal.multiply(0.5), color, count, 0.3, 0.25);
		chips(pos, normal, Math.round(6 * ClientConfig.INSTANCE.effects));
		sound(pos, ModSounds.BULLET_IMPACT, 0.6f, 0.9f + (float) Math.random() * 0.2f);
	}
}
