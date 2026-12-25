package com.smart_arsenal.combat;

import com.smart_arsenal.ArsenalConfig;
import com.smart_arsenal.item.ScanMode;
import com.smart_arsenal.progress.PartSlot;
import com.smart_arsenal.progress.Perk;
import com.smart_arsenal.progress.Threat;
import com.smart_arsenal.registry.ModEntities;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Tameable;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Angerable;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** 누가 적인가, 보이는가, 누구부터 잡을 것인가, 얼마나 아픈가. */
public final class Targets {
	public static final RegistryKey<DamageType> BULLET = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, com.smart_arsenal.SmartArsenal.id("smart_bullet"));

	private Targets() {
	}

	/** 화면 안의 후보 하나. seen = 벽에 가리지 않음, weak = 약점이 드러남. */
	public record Candidate(LivingEntity target, double score, boolean seen, boolean weak) {
	}

	// ---- 편 가르기 ---------------------------------------------------------------

	/** 때려도 되는 상대인가. 내 팀과 길들인 동물은 언제나 안전하다. */
	public static boolean canHurt(PlayerEntity player, Entity entity) {
		if (entity == player || entity.isRemoved() || entity.isSpectator() || player.isTeammate(entity) || player.isConnectedThroughVehicle(entity)) {
			return false;
		}
		if (entity instanceof Tameable pet && pet.getOwnerUuid() != null || entity instanceof AbstractHorseEntity horse && horse.isTame()) {
			return false;
		}
		return !(entity instanceof PlayerEntity other) || player.shouldDamagePlayer(other) && !other.getAbilities().invulnerable;
	}

	/** 렌즈가 저절로 잡는 상대: 적대적인 몹, 나를 노리는 몹, 방금 서로 때린 상대. 가축과 친구는 잡지 않는다. */
	public static boolean isFoe(PlayerEntity player, Entity entity) {
		if (!(entity instanceof LivingEntity living) || !living.isAlive() || entity instanceof ArmorStandEntity || !canHurt(player, entity)) {
			return false;
		}
		if (living instanceof MobEntity mob && mob.getTarget() == player || fighting(player, living)) {
			return true;
		}
		return entity instanceof Monster && !(entity instanceof Angerable);
	}

	private static boolean fighting(PlayerEntity player, LivingEntity other) {
		return player.getAttacker() == other && player.age - player.getLastAttackedTime() < 200 || player.getAttacking() == other && player.age - player.getLastAttackTime() < 200;
	}

	// ---- 시야 --------------------------------------------------------------------

	public static boolean clear(Entity viewer, Vec3d from, Vec3d to) {
		return viewer.getWorld().raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, viewer)).getType() == HitResult.Type.MISS;
	}

	public static boolean visible(LivingEntity viewer, LivingEntity target) {
		Vec3d eye = viewer.getEyePos();
		return clear(viewer, eye, WeakPoint.of(target)) || clear(viewer, eye, WeakPoint.body(target)) || clear(viewer, eye, target.getPos().add(0, 0.15, 0));
	}

	/** 화면 중심에서 벗어난 정도. 0 = 정중앙, 1 = 화면(또는 원뿔) 가장자리, 1 보다 크면 밖. */
	public static double offCenter(LivingEntity viewer, Vec3d at, boolean linked, double tanX, double tanY) {
		Vec3d d = at.subtract(viewer.getEyePos()), look = viewer.getRotationVector();
		double depth = d.dotProduct(look);
		if (depth <= 0.05) {
			return 99;
		}
		if (!linked) {
			return Math.toDegrees(Math.acos(Math.min(1, depth / Math.max(1.0e-6, d.length())))) / ArsenalConfig.SOLO_CONE;
		}
		// 카메라의 오른쪽과 위쪽. 고개를 끝까지 젖혀도 방위각으로 구하므로 흔들리지 않는다
		double yaw = Math.toRadians(viewer.getYaw());
		Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw)), up = right.crossProduct(look);
		return Math.max(Math.abs(d.dotProduct(right)) / depth / tanX, Math.abs(d.dotProduct(up)) / depth / tanY);
	}

	// ---- 우선순위 -----------------------------------------------------------------

	public static List<Candidate> scan(ServerPlayerEntity player, Arsenal.State state, boolean linked, ScanMode mode) {
		double range = (linked ? ArsenalConfig.LINK_RANGE : ArsenalConfig.SOLO_RANGE) + (state.profile.fitted(PartSlot.OPTIC, 2) ? 8 : 0);
		boolean analysis = linked && state.profile.has(Perk.THREAT_ANALYSIS);
		List<Candidate> out = new ArrayList<>();
		for (LivingEntity e : player.getWorld().getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(range), e -> isFoe(player, e))) {
			double distance = player.getEyePos().distanceTo(WeakPoint.body(e));
			double off = Math.min(offCenter(player, WeakPoint.body(e), linked, state.tanX, state.tanY), offCenter(player, WeakPoint.of(e), linked, state.tanX, state.tanY));
			if (distance > range || off > 1) {
				continue;
			}
			boolean seen = visible(player, e);
			if (!seen && !(linked && mode == ScanMode.WALL_PIERCE && distance <= ArsenalConfig.PING_RANGE)) {
				continue;
			}
			boolean weak = seen && clear(player, player.getEyePos(), WeakPoint.of(e));
			double score = 3.0 * (1 - off) + 0.7 * (1 - distance / range);
			score += mode == ScanMode.WEAKPOINT_CRIT && linked && weak ? 1.6 : 0;
			score += e instanceof MobEntity mob && mob.getTarget() == player ? 0.8 : 0;
			score += Arsenal.marked(e) ? 1.4 : 0;
			score += analysis ? Threat.of(e, player).ordinal() * 0.5 : 0;
			score += state.pinned == e ? 100 : 0;
			out.add(new Candidate(e, score, seen, weak));
		}
		out.sort(Comparator.comparingDouble(Candidate::score).reversed());
		return out;
	}

	/** 이 상대를 쓰러뜨리는 데 드는 탄 수. 렌즈는 필요한 만큼만 나눠 준다. */
	public static int need(LivingEntity target, float damage) {
		float left = DamageUtil.getDamageLeft(damage, target.getArmor(), (float) target.getAttributeValue(EntityAttributes.GENERIC_ARMOR_TOUGHNESS));
		return Math.max(1, (int) Math.ceil((target.getHealth() + target.getAbsorptionAmount()) / Math.max(0.1f, left)));
	}

	/** 가까운 다른 적. */
	public static LivingEntity nearest(PlayerEntity player, Vec3d at, double range, Predicate<LivingEntity> filter) {
		LivingEntity best = null;
		double least = range * range;
		for (LivingEntity e : player.getWorld().getEntitiesByClass(LivingEntity.class, new net.minecraft.util.math.Box(at, at).expand(range), e -> isFoe(player, e) && filter.test(e))) {
			double d = WeakPoint.body(e).squaredDistanceTo(at);
			if (d < least && clear(player, at, WeakPoint.body(e))) {
				least = d;
				best = e;
			}
		}
		return best;
	}

	/** 자석 코어가 끌리는 상대: 갑옷을 입었거나 쇠로 된 몹. */
	public static boolean metal(LivingEntity target) {
		return target.getArmor() >= 4 || target instanceof IronGolemEntity || target.getType().isIn(ModEntities.METALLIC);
	}

	// ---- 피해 --------------------------------------------------------------------

	/** 여러 발이 겹쳐도 모두 들어가고, 멀리 튕겨 나가지 않는다. */
	public static boolean hurt(ServerPlayerEntity player, Entity bullet, Entity target, float amount) {
		return hurt(player, bullet, target, amount, 0.10);
	}

	/** @param shove 움찔하며 밀리는 세기 */
	public static boolean hurt(ServerPlayerEntity player, Entity bullet, Entity target, float amount, double shove) {
		DamageSource source = player.getDamageSources().create(BULLET, bullet, player);
		Vec3d before = target.getVelocity();
		amount *= target instanceof PlayerEntity ? ArsenalConfig.PLAYER_DAMAGE : 1f;
		target.timeUntilRegen = 0;
		boolean done = target.damage(source, amount);
		if (done && target instanceof LivingEntity living && living.isAlive()) {
			Vec3d push = target.getPos().subtract(player.getPos()).multiply(1, 0, 1);
			push = push.lengthSquared() < 1.0e-4 ? Vec3d.ZERO : push.normalize().multiply(shove * (1 - living.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE)));
			target.setVelocity(before.add(push));
			target.velocityModified = true;
		}
		return done;
	}
}
