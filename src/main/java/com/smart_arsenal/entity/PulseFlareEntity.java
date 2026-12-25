package com.smart_arsenal.entity;

import com.smart_arsenal.ArsenalConfig;
import com.smart_arsenal.network.Net;
import com.smart_arsenal.registry.ModEntities;
import java.util.List;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.ShulkerBulletEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;

/** 펄스 디코이 플레어. 맥동할 때마다 둘레의 몹이 나를 놓치고 플레어를 쫓는다. */
public class PulseFlareEntity extends ThrownGear {
	public static final int PULSE = 20;

	public PulseFlareEntity(EntityType<? extends PulseFlareEntity> type, World world) {
		super(type, world);
	}

	public static PulseFlareEntity toss(ServerPlayerEntity owner) {
		PulseFlareEntity flare = new PulseFlareEntity(ModEntities.PULSE_FLARE, owner.getWorld());
		flare.launch(owner, 1.0);
		return flare;
	}

	@Override
	public int life() {
		return ArsenalConfig.FLARE_LIFE;
	}

	@Override
	protected double hover() {
		return 0.35;
	}

	@Override
	protected void onSettle(ServerPlayerEntity owner) {
		pulse(owner);
	}

	@Override
	protected void work(ServerPlayerEntity owner) {
		if (settledFor % PULSE == 0) {
			pulse(owner);
		} else if (settledFor % 4 == 0) {
			lure(owner);
		}
	}

	private void pulse(ServerPlayerEntity owner) {
		Net.fx(owner, Net.Fx.FLARE, this, getPos(), (float) ArsenalConfig.FLARE_RANGE, 0, getId(), List.of());
		getWorld().getEntitiesByClass(ShulkerBulletEntity.class, getBoundingBox().expand(ArsenalConfig.FLARE_RANGE), b -> true).forEach(net.minecraft.entity.Entity::discard);
		lure(owner);
	}

	/** 나를 노리던 몹의 표적을 지우고 플레어 쪽으로 걷게 한다. 보스는 속지 않는다. */
	private void lure(ServerPlayerEntity owner) {
		for (MobEntity mob : getWorld().getEntitiesByClass(MobEntity.class, getBoundingBox().expand(ArsenalConfig.FLARE_RANGE), m -> m.getTarget() == owner && !m.getType().isIn(ModEntities.FLARE_IMMUNE))) {
			mob.setTarget(null);
			mob.setAttacker(null);
			mob.getNavigation().startMovingTo(getX(), getY(), getZ(), 1.15);
		}
	}
}
