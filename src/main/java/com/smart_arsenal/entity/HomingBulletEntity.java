package com.smart_arsenal.entity;

import com.smart_arsenal.ArsenalConfig;
import com.smart_arsenal.combat.Arsenal;
import com.smart_arsenal.combat.BezierPath;
import com.smart_arsenal.combat.Targets;
import com.smart_arsenal.combat.WeakPoint;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.ScanMode;
import com.smart_arsenal.item.Theme;
import com.smart_arsenal.network.Net;
import com.smart_arsenal.progress.PartSlot;
import com.smart_arsenal.progress.Perk;
import com.smart_arsenal.progress.Profile;
import com.smart_arsenal.progress.Protocol;
import com.smart_arsenal.registry.ModEntities;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.joml.Vector3f;

/**
 * 베지어 곡선을 따라 나는 유도탄. 곡선 한 토막(segment)의 조절점과 대상만 동기화하면 서버와 클라이언트가 같은 길을 그린다.
 * 방향을 바꿀 때(재배분, 도탄, 비콘 중계)는 지금 자리에서 새 토막이 시작된다.
 */
public class HomingBulletEntity extends ProjectileEntity {
	private static final TrackedData<Vector3f> LEAD = DataTracker.registerData(HomingBulletEntity.class, TrackedDataHandlerRegistry.VECTOR3F);
	private static final TrackedData<Vector3f> TAIL = DataTracker.registerData(HomingBulletEntity.class, TrackedDataHandlerRegistry.VECTOR3F);
	/** 대상이 없을 때 향하는 곳 (토막 시작점 기준). */
	private static final TrackedData<Vector3f> AIM = DataTracker.registerData(HomingBulletEntity.class, TrackedDataHandlerRegistry.VECTOR3F);
	private static final TrackedData<Integer> TARGET = DataTracker.registerData(HomingBulletEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** 토막 번호 × 256 + 걸리는 틱. */
	private static final TrackedData<Integer> SEGMENT = DataTracker.registerData(HomingBulletEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Byte> LOOK = DataTracker.registerData(HomingBulletEntity.class, TrackedDataHandlerRegistry.BYTE);
	private static final TrackedData<Byte> CORE = DataTracker.registerData(HomingBulletEntity.class, TrackedDataHandlerRegistry.BYTE);
	private static final int CRIT = 4, ECHO = 8, LINKED = 16, FULL = 32, SMART = 64;

	/** 클라이언트가 채워 넣는다: 이번 틱에 지나간 점들. */
	public static BiConsumer<HomingBulletEntity, List<Vec3d>> flown = (bullet, points) -> {
	};

	private BezierPath path = new BezierPath(Vec3d.ZERO, Vec3d.ZERO, Vec3d.ZERO);
	private Vec3d aim;
	private int segment = -1;
	/** 이 토막에서 흐른 틱과 걸리는 틱. */
	private double flight, duration = 8;
	private float damage = 1f, steer = ArsenalConfig.STEER;
	private int pierces, ricochets;
	/** 갈 곳을 잃었을 때 탄창으로 돌아가는 몫. 갈라진 탄은 여럿이 모여야 한 발이다. */
	private float worth = 1f;
	private boolean inside, boosted, refund = true, punched, slinger, math, resonance;
	private double reach = ArsenalConfig.RETARGET_RANGE;

	public HomingBulletEntity(EntityType<? extends HomingBulletEntity> type, World world) {
		super(type, world);
		setNoGravity(true);
		noClip = true;
	}

	/** @param crit 약점을 노린다 */
	public static HomingBulletEntity fire(ServerPlayerEntity owner, LivingEntity target, int slot, int total, ScanMode mode, boolean linked, boolean full, boolean crit, boolean echo, CoreType core, float damage, double haste, Profile profile) {
		HomingBulletEntity b = new HomingBulletEntity(ModEntities.HOMING_BULLET, owner.getWorld());
		b.setOwner(owner);
		Vec3d look = owner.getRotationVector(), from = BezierPath.muzzle(owner.getEyePos(), look);
		b.refreshPositionAndAngles(from.x, from.y, from.z, owner.getYaw(), owner.getPitch());
		b.dataTracker.set(LOOK, (byte) (mode.ordinal() | (crit ? CRIT : 0) | (echo ? ECHO : 0) | (linked ? LINKED : 0) | (full ? FULL : 0)));
		b.dataTracker.set(CORE, (byte) core.ordinal());
		b.damage = damage;
		b.pierces = (linked && mode == ScanMode.WALL_PIERCE ? ArsenalConfig.WALL_PIERCES : 0) + (core == CoreType.PIERCE ? ArsenalConfig.CORE_PIERCES : 0);
		b.slinger = profile.protocol == Protocol.GUNSLINGER;
		b.math = profile.has(Perk.RICOCHET_MATH);
		b.ricochets = echo ? 0 : (core == CoreType.RICOCHET ? ArsenalConfig.RICOCHETS : 0) + (b.slinger ? 1 : 0);
		b.ricochets = Math.min(ArsenalConfig.RICOCHET_CAP, b.ricochets + (b.math && b.ricochets > 0 ? 1 : 0));
		b.reach = ArsenalConfig.RETARGET_RANGE * (profile.fitted(PartSlot.GUIDE, 2) ? 1.4 : 1) * (b.math ? 1.4 : 1);
		b.resonance = profile.has(Perk.RELAY_RESONANCE);
		b.refund = !echo;
		b.steer = core == CoreType.MAGNET && Targets.metal(target) || profile.fitted(PartSlot.GUIDE, 1) || linked ? 1f : ArsenalConfig.STEER;
		Vec3d to = b.point(target);
		b.begin(BezierPath.plan(owner.getWorld(), owner, from, look, to, slot, total, b.pierces > 0), target, to, ArsenalConfig.FLIGHT_BASE + from.distanceTo(to) * ArsenalConfig.FLIGHT_PER_BLOCK * haste, ArsenalConfig.FLIGHT_MIN, ArsenalConfig.FLIGHT_MAX);
		owner.getWorld().spawnEntity(b);
		return b;
	}

	/** 좌클릭 스마트 탄: 총구에서 곧장 나가 대상의 약점으로 휘어 꽂힌다. 훨씬 빠르다. */
	public static HomingBulletEntity smart(ServerPlayerEntity owner, LivingEntity target, int slot, ScanMode mode, boolean full, boolean crit, CoreType core, float damage, Profile profile) {
		HomingBulletEntity b = fire(owner, target, slot, 2, mode, true, full, crit, false, core, damage, 1, profile);
		b.duration = Math.max(ArsenalConfig.SMART_FLIGHT_MIN, Math.min(ArsenalConfig.SMART_FLIGHT_MAX, Math.round(ArsenalConfig.SMART_BASE + b.getPos().distanceTo(b.aim) * ArsenalConfig.SMART_PER_BLOCK * (profile.fitted(PartSlot.GUIDE, 1) ? 0.8 : 1))));
		b.dataTracker.set(SEGMENT, b.segment * 256 + (int) b.duration);
		b.dataTracker.set(LOOK, (byte) (b.dataTracker.get(LOOK) | SMART));
		return b;
	}

	public HomingBulletEntity worth(float worth) {
		this.worth = worth;
		refund = worth > 0;
		return this;
	}

	/** 첫 토막의 궤적은 효과 패킷이 이미 그렸다. 탄이 두세 틱 만에 닿아서, 엔티티만 보고는 그릴 틈이 없다. */
	public boolean smart() {
		return flag(SMART);
	}

	public boolean drawn() {
		return flag(SMART) && segment == 0;
	}

	/** 화면에 그릴 길. 시간 간격이 고른 점들이다. */
	public List<Vec3d> samples() {
		List<Vec3d> out = new java.util.ArrayList<>();
		for (int i = 0; i <= 14; i++) {
			out.add(path.at(aim, BezierPath.ease(i / 14.0)));
		}
		return out;
	}

	public int span() {
		return (int) duration;
	}

	@Override
	protected void initDataTracker() {
		dataTracker.startTracking(LEAD, new Vector3f());
		dataTracker.startTracking(TAIL, new Vector3f());
		dataTracker.startTracking(AIM, new Vector3f());
		dataTracker.startTracking(TARGET, -1);
		dataTracker.startTracking(SEGMENT, -1);
		dataTracker.startTracking(LOOK, (byte) 0);
		dataTracker.startTracking(CORE, (byte) 0);
	}

	public ScanMode mode() {
		return ScanMode.byId(dataTracker.get(LOOK) & 3);
	}

	private boolean flag(int bit) {
		return (dataTracker.get(LOOK) & bit) != 0;
	}

	public boolean crit() {
		return flag(CRIT);
	}

	public boolean echo() {
		return flag(ECHO);
	}

	public boolean linked() {
		return flag(LINKED);
	}

	public boolean full() {
		return flag(FULL);
	}

	/** 벽을 뚫고 온 탄인가. */
	public boolean punched() {
		return punched;
	}

	public CoreType core() {
		return CoreType.byId(dataTracker.get(CORE));
	}

	/** 궤적의 색: 코어가 있으면 코어 색, 없으면 스캔 모드 색. */
	public int color() {
		return core() != CoreType.NONE ? core().color : linked() ? getOwner() instanceof LivingEntity holder ? Theme.color(holder) : mode().color : 0xFFD9A0;
	}

	public Entity target() {
		int id = dataTracker.get(TARGET);
		return id < 0 ? null : getWorld().getEntityById(id);
	}

	private Vec3d point(Entity target) {
		return target instanceof LivingEntity ? crit() ? WeakPoint.of(target) : WeakPoint.body(target) : target.getPos().add(0, target.getHeight() * 0.5, 0);
	}

	/** 지금 자리에서 새 토막을 시작한다 (서버). */
	private void begin(BezierPath path, Entity target, Vec3d to, double ticks, int least, int most) {
		dataTracker.set(LEAD, path.lead().toVector3f());
		dataTracker.set(TAIL, path.tail().toVector3f());
		dataTracker.set(AIM, to.subtract(path.from()).toVector3f());
		dataTracker.set(TARGET, target == null ? -1 : target.getId());
		int number = segment + 1, span = (int) Math.round(Math.max(least, Math.min(most, ticks)));
		dataTracker.set(SEGMENT, number * 256 + span);
		adopt();
	}

	/** 동기화된 값으로 토막을 연다. 양쪽이 같은 함수를 쓴다. */
	private void adopt() {
		int now = dataTracker.get(SEGMENT);
		if (now < 0 || now >> 8 == segment) {
			return;
		}
		segment = now >> 8;
		duration = now & 255;
		flight = 0;
		Vec3d from = getPos();
		path = new BezierPath(from, new Vec3d(dataTracker.get(LEAD)), new Vec3d(dataTracker.get(TAIL)));
		aim = from.add(new Vec3d(dataTracker.get(AIM)));
	}

	@Override
	public void updateTrackedPositionAndAngles(double x, double y, double z, float yaw, float pitch, int steps, boolean interpolate) {
		// 자리는 곡선이 정한다
	}

	@Override
	public void tick() {
		super.tick();
		if (getWorld().isClient) {
			adopt();
			if (segment >= 0) {
				Entity target = target();
				if (target != null) {
					aim = aim.lerp(point(target), ArsenalConfig.STEER);
				}
				Vec3d[] points = new Vec3d[4];
				for (int i = 0; i < 4; i++) {
					points[i] = along(flight + (i + 1) / 4.0);
				}
				flight++;
				move(points[3]);
				flown.accept(this, List.of(points));
			}
			return;
		}
		if (!(getOwner() instanceof ServerPlayerEntity owner) || owner.isRemoved() || owner.getWorld() != getWorld() || age > 100) {
			discard();
			return;
		}
		Entity target = target();
		if (dataTracker.get(TARGET) >= 0 && !(target instanceof RelayBeaconEntity beacon && !beacon.isRemoved()) && !(target instanceof LivingEntity living && living.isAlive())) {
			// 날아가는 동안 대상이 사라졌다: 살아 있는 대상 → 최근 비콘 → 탄 회수
			if (!reassign(owner, null)) {
				giveBack(owner);
				return;
			}
			target = target();
		}
		if (target != null) {
			aim = aim.lerp(point(target), steer);
		}
		Vec3d from = getPos(), next = along(flight + 1);
		flight++;
		if (!boosted && RelayBeaconEntity.onLane(owner, from, next)) {
			boosted = true;
			steer = 1f;
			damage *= resonance ? ArsenalConfig.RESONANCE_DAMAGE : 1.15f;
			duration = Math.max(flight + 1, flight + (duration - flight) * 0.6);
			Net.fx(owner, Net.Fx.BOOST, this, next, 0, 0, getId(), List.of());
		}
		if (blocked(owner, from, next)) {
			return;
		}
		sweep(owner, target, from, next);
		move(next);
		if (flight >= duration) {
			arrive(owner, target);
		}
	}

	private Vec3d along(double ticks) {
		double s = ticks / duration;
		if (s <= 1) {
			return path.at(aim, BezierPath.ease(s));
		}
		// 빗나간 탄은 가던 방향으로 조금 더 간다
		Vec3d end = path.at(aim, 1), dir = end.subtract(path.at(aim, 0.94));
		return end.add(dir.multiply((s - 1) * duration * 0.5));
	}

	private void move(Vec3d next) {
		setVelocity(next.subtract(getPos()));
		setPosition(next);
	}

	/** @return true 면 이번 틱은 여기서 끝난다 */
	private boolean blocked(ServerPlayerEntity owner, Vec3d from, Vec3d next) {
		BlockHitResult hit = getWorld().raycast(new RaycastContext(from, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
		if (inside) {
			inside = !getWorld().isSpaceEmpty(getBoundingBox().offset(next.subtract(getPos())));
			return false;
		}
		if (hit.getType() == HitResult.Type.MISS) {
			return false;
		}
		if (pierces > 0) {
			pierces--;
			steer *= ArsenalConfig.PIERCE_STEER;
			damage *= ArsenalConfig.PIERCE_DAMAGE;
			inside = punched = true;
			Net.fx(owner, Net.Fx.PUNCH, this, hit.getPos(), 0, 0, getId(), List.of(hit.getPos().add(Vec3d.of(hit.getSide().getVector()))));
			return false;
		}
		Vec3d normal = Vec3d.of(hit.getSide().getVector());
		setPosition(hit.getPos().add(normal.multiply(0.08)));
		if (ricochets > 0) {
			ricochets--;
			Vec3d in = next.subtract(from).normalize(), out = in.subtract(normal.multiply(2 * in.dotProduct(normal)));
			LivingEntity foe = Targets.nearest(owner, getPos(), reach, e -> true);
			Net.fx(owner, Net.Fx.RICOCHET, this, getPos(), 0, 0, getId(), List.of(getPos().add(normal)));
			if (foe != null) {
				bounced();
				chase(foe, out);
				return true;
			}
		}
		Net.fx(owner, Net.Fx.IMPACT, this, getPos(), 0, 0, getId(), List.of(getPos().add(normal)));
		discard();
		return true;
	}

	/** 관통 코어: 가는 길에 스친 다른 적도 꿰뚫는다. */
	private void sweep(ServerPlayerEntity owner, Entity target, Vec3d from, Vec3d next) {
		if (core() != CoreType.PIERCE || pierces <= 0) {
			return;
		}
		for (LivingEntity e : getWorld().getEntitiesByClass(LivingEntity.class, new net.minecraft.util.math.Box(from, next).expand(0.4), e -> e != target && e != last && Targets.isFoe(owner, e))) {
			if (pierces > 0 && e.getBoundingBox().expand(0.2).raycast(from, next).isPresent()) {
				pierces--;
				steer *= ArsenalConfig.PIERCE_STEER;
				last = e;
				Arsenal.bulletHit(owner, this, e, damage * 0.8f, false);
			}
		}
	}

	private LivingEntity last;

	private void arrive(ServerPlayerEntity owner, Entity target) {
		if (target instanceof RelayBeaconEntity beacon) {
			// 비콘은 탄을 받아 다시 쏘아 준다
			LivingEntity foe = Targets.nearest(owner, getPos(), ArsenalConfig.RELAY_RANGE, e -> true);
			if (foe == null) {
				giveBack(owner);
				return;
			}
			steer = 1f;
			bounced();
			Net.fx(owner, Net.Fx.RELAY, this, getPos(), 0, 0, beacon.getId(), List.of(WeakPoint.body(foe)));
			chase(foe, new Vec3d(0, 0.6, 0));
			return;
		}
		if (target instanceof LivingEntity living) {
			if (getPos().distanceTo(point(living)) > living.getWidth() * 0.5 + 0.9) {
				if (flight > duration + 3) {
					discard();
				}
				return;
			}
			Arsenal.bulletHit(owner, this, living, damage, crit());
			last = living;
			if (core() == CoreType.RICOCHET && ricochets > 0 || core() == CoreType.PIERCE && pierces > 0) {
				LivingEntity other = Targets.nearest(owner, getPos(), reach * 0.7, e -> e != living);
				if (other != null) {
					boolean bounce = core() == CoreType.RICOCHET;
					if (bounce) {
						ricochets--;
						bounced();
						Net.fx(owner, Net.Fx.RICOCHET, this, getPos(), 0, 0, getId(), List.of(getPos().add(getVelocity().normalize().multiply(-1))));
					} else {
						pierces--;
						steer *= ArsenalConfig.PIERCE_STEER;
					}
					damage *= bounce && math ? ArsenalConfig.MATH_BOUNCE : 0.7f;
					chase(other, getVelocity().normalize().multiply(bounce ? -1 : 1).add(0, bounce ? 0.5 : 0, 0));
					return;
				}
			}
		} else if (flight <= duration + 3) {
			return;
		}
		discard();
	}

	/** GUNSLINGER: 블록이나 비콘에 튄 탄은 다음 적의 약점을 노린다. */
	private void bounced() {
		if (slinger) {
			dataTracker.set(LOOK, (byte) (dataTracker.get(LOOK) | CRIT));
		}
	}

	/** out 방향으로 튀어 나가 휘어서 쫓는다. */
	private void chase(Entity target, Vec3d out) {
		Vec3d from = getPos(), to = point(target);
		double d = Math.max(1, from.distanceTo(to));
		inside = false;
		begin(new BezierPath(from, out.normalize().multiply(d * 0.42), to.subtract(from).multiply(-0.18)), target, to, ArsenalConfig.FLIGHT_BASE + d * ArsenalConfig.FLIGHT_PER_BLOCK, 3, ArsenalConfig.FLIGHT_MAX);
	}

	/** 살아 있는 대상이나 최근 비콘으로 방향을 돌린다. */
	public boolean reassign(ServerPlayerEntity owner, LivingEntity preferred) {
		Vec3d dir = getVelocity().lengthSquared() < 1.0e-4 ? owner.getRotationVector() : getVelocity().normalize();
		LivingEntity foe = preferred != null ? preferred : Arsenal.survivor(owner, this);
		if (foe == null) {
			foe = Targets.nearest(owner, getPos(), reach, e -> true);
		}
		if (foe != null) {
			chase(foe, dir);
			return true;
		}
		RelayBeaconEntity beacon = RelayBeaconEntity.latest(owner);
		if (beacon != null && beacon.getPos().distanceTo(getPos()) < 40) {
			chase(beacon, dir);
			return true;
		}
		return false;
	}

	/** 쏠 곳이 없어진 탄은 버리지 않고 탄창으로 돌아간다. */
	private void giveBack(ServerPlayerEntity owner) {
		if (refund) {
			Arsenal.refund(owner, worth);
		}
		Net.fx(owner, Net.Fx.IMPACT, this, getPos(), 1, 0, getId(), List.of());
		discard();
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 128 * 128;
	}

	@Override
	public boolean canHit() {
		return false;
	}
}
