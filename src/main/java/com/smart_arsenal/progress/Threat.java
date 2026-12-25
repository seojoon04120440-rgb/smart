package com.smart_arsenal.progress;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.player.PlayerEntity;

/** 위협도. 공격력, 체력, 방어력, 원거리·폭발 여부에 지금의 상황(나를 노리는지, 거리, 내 체력)을 더해 네 등급으로 나눈다. */
public enum Threat {
	GREEN(0x4DFF88), YELLOW(0xFFE14D), ORANGE(0xFF8A2B), RED(0xFF3048);

	public final int color;

	Threat(int color) {
		this.color = color;
	}

	public static Threat byId(int id) {
		return values()[Math.max(0, Math.min(3, id))];
	}

	/** 몹이 본래 지닌 위험. 처치 점수는 상황과 무관하게 이것으로 정한다. */
	public static float nature(LivingEntity e) {
		if (e instanceof EnderDragonEntity || e instanceof WitherEntity || e instanceof WardenEntity) {
			return 100;
		}
		float attack = e.getAttributes().hasAttribute(EntityAttributes.GENERIC_ATTACK_DAMAGE) ? (float) e.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) : 0;
		float score = attack * 1.1f + e.getMaxHealth() / 9f + e.getArmor() * 0.35f;
		score += e instanceof CreeperEntity c ? c.shouldRenderOverlay() ? 14 : 5 : 0;
		score += e instanceof RangedAttackMob ? 3.5f : 0;
		return score;
	}

	public static Threat of(LivingEntity e, PlayerEntity player) {
		float score = nature(e);
		if (e instanceof MobEntity mob && mob.getTarget() == player || e instanceof PlayerEntity) {
			score += 3f;
			double d = e.distanceTo(player);
			score += d < 4 ? 4f : d < 9 ? 1.5f : 0;
			score *= player.getHealth() < player.getMaxHealth() * 0.35f ? 1.35f : 1f;
		}
		if (e instanceof CreeperEntity c && c.getFuseSpeed() > 0) {
			score += 12;
		}
		// 다 죽어 가는 적은 한 단계 덜 위험하다
		score *= 0.6f + 0.4f * Math.min(1f, e.getHealth() / Math.max(1f, e.getMaxHealth()));
		return grade(score);
	}

	public static Threat grade(float score) {
		return score >= 24 ? RED : score >= 14 ? ORANGE : score >= 8 ? YELLOW : GREEN;
	}
}
