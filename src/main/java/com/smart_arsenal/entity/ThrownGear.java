package com.smart_arsenal.entity;

import net.minecraft.entity.EntityType;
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

/** 던지면 날아가다 닿은 곳(또는 공중)에 자리 잡고, 정해진 시간 뒤 꺼지는 기어. */
public abstract class ThrownGear extends ProjectileEntity {
	/** 자리 잡은 뒤 흐른 틱. 음수면 아직 나는 중. */
	private static final TrackedData<Boolean> SETTLED = DataTracker.registerData(ThrownGear.class, TrackedDataHandlerRegistry.BOOLEAN);
	/** 자리 잡은 뒤 흐른 시간. 클라이언트도 스스로 센다. */
	public int settledFor;

	protected ThrownGear(EntityType<? extends ThrownGear> type, World world) {
		super(type, world);
	}

	@Override
	protected void initDataTracker() {
		dataTracker.startTracking(SETTLED, false);
	}

	public boolean settled() {
		return dataTracker.get(SETTLED);
	}

	/** 자리 잡고 나서 살아 있는 틱. */
	public abstract int life();

	/** 벽이나 바닥에서 띄우는 거리. */
	protected abstract double hover();

	protected abstract void onSettle(ServerPlayerEntity owner);

	protected abstract void work(ServerPlayerEntity owner);

	public void launch(ServerPlayerEntity owner, double speed) {
		setOwner(owner);
		Vec3d look = owner.getRotationVector(), at = owner.getEyePos().add(look.multiply(0.4)).add(0, -0.25, 0);
		refreshPositionAndAngles(at.x, at.y, at.z, owner.getYaw(), owner.getPitch());
		setVelocity(look.multiply(speed).add(0, 0.12, 0).add(owner.getVelocity().multiply(0.6, 0, 0.6)));
		owner.getWorld().spawnEntity(this);
	}

	@Override
	public void tick() {
		super.tick();
		if (settled()) {
			settledFor++;
			setVelocity(Vec3d.ZERO);
			if (getWorld().isClient) {
				return;
			}
			if (!(getOwner() instanceof ServerPlayerEntity owner) || owner.isRemoved() || owner.getWorld() != getWorld() || settledFor > life()) {
				discard();
			} else {
				work(owner);
			}
			return;
		}
		Vec3d from = getPos(), next = from.add(getVelocity());
		if (!getWorld().isClient) {
			BlockHitResult hit = getWorld().raycast(new RaycastContext(from, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
			boolean stop = hit.getType() == HitResult.Type.BLOCK;
			if (stop || age > 22) {
				Vec3d at = stop ? hit.getPos().add(Vec3d.of(hit.getSide().getVector()).multiply(hover())) : next;
				setPosition(at.x, at.y, at.z);
				setVelocity(Vec3d.ZERO);
				velocityDirty = true;
				dataTracker.set(SETTLED, true);
				if (getOwner() instanceof ServerPlayerEntity owner) {
					onSettle(owner);
				} else {
					discard();
				}
				return;
			}
		}
		setPosition(next);
		setVelocity(getVelocity().multiply(0.97).add(0, -0.045, 0));
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 128 * 128;
	}
}
