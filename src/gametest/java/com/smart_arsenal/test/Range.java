package com.smart_arsenal.test;

import com.smart_arsenal.combat.Arsenal;
import com.smart_arsenal.combat.WeakPoint;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.LensData;
import com.smart_arsenal.item.RevolverData;
import com.smart_arsenal.item.ScanMode;
import com.smart_arsenal.network.Net;
import com.smart_arsenal.progress.Perk;
import com.smart_arsenal.progress.Profile;
import com.smart_arsenal.progress.Progress;
import com.smart_arsenal.progress.Protocol;
import com.smart_arsenal.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

/** 시험장 하나: 8칸 바닥, 리볼버를 든 플레이어, 움직이지 않는 표적. */
final class Range {
	final TestContext context;
	final ServerPlayerEntity player;
	private final List<Entity> spawned = new ArrayList<>();

	Range(TestContext context, boolean lens) {
		this.context = context;
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				context.setBlockState(new BlockPos(x, 0, z), Blocks.STONE);
			}
		}
		player = context.createMockCreativeServerPlayerInWorld();
		player.changeGameMode(GameMode.SURVIVAL);
		Vec3d at = context.getAbsolute(new Vec3d(4, 1, 0.8));
		player.refreshPositionAndAngles(at.x, at.y, at.z, 0f, 0f);
		player.getInventory().selectedSlot = 0;
		player.getInventory().setStack(0, ModItems.SMART_REVOLVER.getDefaultStack());
		if (lens) {
			player.equipStack(EquipmentSlot.OFFHAND, ModItems.AI_LENS.getDefaultStack());
		}
	}

	ItemStack gun() {
		return player.getInventory().getStack(0);
	}

	ItemStack lens() {
		return player.getOffHandStack();
	}

	Arsenal.State state() {
		return Arsenal.state(player);
	}

	Profile profile() {
		return Progress.of(player);
	}

	Range mode(ScanMode mode) {
		LensData.mode(lens(), mode);
		return this;
	}

	Range core(CoreType core) {
		RevolverData.core(gun(), core);
		return this;
	}

	Range protocol(Protocol protocol) {
		profile().protocol = protocol;
		return this;
	}

	Range perk(Perk... perks) {
		for (Perk p : perks) {
			profile().perks |= 1 << p.ordinal();
			profile().equipped.add(p);
		}
		return this;
	}

	MobEntity mob(EntityType<? extends MobEntity> type, double x, double z) {
		MobEntity mob = context.spawnMob(type, new Vec3d(x, 1, z));
		mob.setAiDisabled(true);
		mob.setSilent(true);
		mob.setBaby(false);
		// 갑옷이나 무기를 우연히 들고 나오면 숫자가 흔들린다
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			mob.equipStack(slot, ItemStack.EMPTY);
		}
		spawned.add(mob);
		return mob;
	}

	/** 뒤에 벽을 세운다. */
	void wall(int z, int height) {
		for (int x = 0; x < 8; x++) {
			for (int y = 1; y <= height; y++) {
				context.setBlockState(new BlockPos(x, y, z), Blocks.STONE);
			}
		}
	}

	static float lost(MobEntity mob) {
		return mob.getMaxHealth() - Math.max(0, mob.getHealth());
	}

	void look(Vec3d at) {
		Vec3d d = at.subtract(player.getEyePos());
		float yaw = (float) (MathHelper.atan2(d.z, d.x) * 57.2957763671875) - 90f, pitch = (float) -(MathHelper.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 57.2957763671875);
		player.setYaw(yaw);
		player.setHeadYaw(yaw);
		player.setPitch(pitch);
	}

	void fire(Vec3d at) {
		look(at);
		Arsenal.fire(player, player.getYaw(), player.getPitch());
	}

	void head(MobEntity mob) {
		fire(WeakPoint.of(mob));
	}

	void hold() {
		Arsenal.lock(player, Net.LOCK_START, 1.4f, 0.8f);
	}

	void release() {
		Arsenal.lock(player, Net.LOCK_RELEASE, 1.4f, 0.8f);
	}

	void check(boolean ok, String message) {
		if (!ok) {
			clean();
		}
		context.assertTrue(ok, message);
	}

	void after(int ticks, Runnable run) {
		context.waitAndRun(ticks, run);
	}

	private void clean() {
		spawned.forEach(Entity::discard);
		player.getServer().getPlayerManager().remove(player);
	}

	void done() {
		clean();
		context.complete();
	}
}
