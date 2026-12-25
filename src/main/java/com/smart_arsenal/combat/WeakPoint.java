package com.smart_arsenal.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.util.math.Vec3d;

/** 약점의 자리. 서버 판정과 화면 표시가 같은 식을 쓴다. */
public final class WeakPoint {
	private WeakPoint() {
	}

	/** 발 위치에서 약점까지. 대부분의 몹은 눈높이다. */
	public static Vec3d offset(Entity entity) {
		if (entity instanceof SlimeEntity) {
			return new Vec3d(0, entity.getHeight() * 0.5, 0);
		}
		return new Vec3d(0, Math.min(entity.getStandingEyeHeight(), entity.getHeight() * 0.95), 0);
	}

	public static Vec3d of(Entity entity) {
		if (entity instanceof EnderDragonEntity dragon) {
			return dragon.head.getPos().add(0, dragon.head.getHeight() * 0.5, 0);
		}
		return entity.getPos().add(offset(entity));
	}

	/** 몸통 가운데. */
	public static Vec3d body(Entity entity) {
		return entity.getPos().add(0, entity.getHeight() * 0.55, 0);
	}

	public static double radius(LivingEntity entity, boolean linked) {
		return Math.max(linked ? com.smart_arsenal.ArsenalConfig.WEAK_RADIUS_LINKED : com.smart_arsenal.ArsenalConfig.WEAK_RADIUS, entity.getWidth() * 0.42);
	}
}
