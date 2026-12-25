package com.smart_arsenal.entity;

import com.smart_arsenal.ArsenalConfig;
import com.smart_arsenal.network.Net;
import com.smart_arsenal.registry.ModEntities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** 링크 릴레이 비콘. 6초 동안 남은 탄을 받아 다시 쏘아 주고, 둘 이상이면 사이에 공명 레인이 이어진다. */
public class RelayBeaconEntity extends ThrownGear {
	/** 서버에 살아 있는 비콘들. 던진 순서대로다. */
	private static final Map<UUID, List<RelayBeaconEntity>> ALIVE = new HashMap<>();

	public RelayBeaconEntity(EntityType<? extends RelayBeaconEntity> type, World world) {
		super(type, world);
	}

	public static RelayBeaconEntity toss(ServerPlayerEntity owner) {
		RelayBeaconEntity beacon = new RelayBeaconEntity(ModEntities.RELAY_BEACON, owner.getWorld());
		beacon.launch(owner, 1.15);
		List<RelayBeaconEntity> mine = of(owner);
		mine.add(beacon);
		ALIVE.put(owner.getUuid(), mine);
		while (mine.size() > ArsenalConfig.BEACON_MAX) {
			mine.remove(0).discard();
		}
		return beacon;
	}

	/** 이 플레이어의 비콘. 서버에서만 부른다. */
	public static List<RelayBeaconEntity> of(PlayerEntity owner) {
		List<RelayBeaconEntity> mine = ALIVE.computeIfAbsent(owner.getUuid(), id -> new ArrayList<>());
		mine.removeIf(b -> b.isRemoved() || b.getWorld() != owner.getWorld());
		return mine;
	}

	public static void clear() {
		ALIVE.clear();
	}

	public static void forget(UUID owner) {
		ALIVE.remove(owner);
	}

	/** 가장 최근에 자리 잡은 비콘. */
	public static RelayBeaconEntity latest(PlayerEntity owner) {
		List<RelayBeaconEntity> mine = of(owner);
		for (int i = mine.size() - 1; i >= 0; i--) {
			if (mine.get(i).settled()) {
				return mine.get(i);
			}
		}
		return null;
	}

	public static boolean near(PlayerEntity owner, double range) {
		return of(owner).stream().anyMatch(b -> b.settled() && b.getPos().distanceTo(owner.getPos()) <= range);
	}

	/** 두 비콘이 공명하는가. */
	public static boolean linked(Entity a, Entity b) {
		return a.squaredDistanceTo(b) <= ArsenalConfig.BEACON_LINK * ArsenalConfig.BEACON_LINK;
	}

	/** 탄이 공명 레인 곁을 지났는가. */
	public static boolean onLane(PlayerEntity owner, Vec3d from, Vec3d to) {
		List<RelayBeaconEntity> mine = of(owner);
		for (int i = 0; i < mine.size(); i++) {
			for (int j = i + 1; j < mine.size(); j++) {
				RelayBeaconEntity a = mine.get(i), b = mine.get(j);
				if (a.settled() && b.settled() && linked(a, b) && apart(from, to, a.middle(), b.middle()) <= ArsenalConfig.BEACON_LANE) {
					return true;
				}
			}
		}
		return false;
	}

	public Vec3d middle() {
		return getPos().add(0, getHeight() * 0.5, 0);
	}

	/** 두 선분 사이의 가장 가까운 거리. */
	static double apart(Vec3d a, Vec3d b, Vec3d c, Vec3d d) {
		double least = Double.MAX_VALUE;
		for (int i = 0; i <= 4; i++) {
			Vec3d p = a.lerp(b, i / 4.0), cd = d.subtract(c);
			double t = Math.max(0, Math.min(1, p.subtract(c).dotProduct(cd) / Math.max(1.0e-6, cd.lengthSquared())));
			least = Math.min(least, p.distanceTo(c.add(cd.multiply(t))));
		}
		return least;
	}

	@Override
	public int life() {
		return ArsenalConfig.BEACON_LIFE + (getOwner() instanceof ServerPlayerEntity player && com.smart_arsenal.progress.Progress.of(player).has(com.smart_arsenal.progress.Perk.RELAY_RESONANCE) ? ArsenalConfig.RESONANCE_LIFE : 0);
	}

	@Override
	protected double hover() {
		return 0.75;
	}

	@Override
	protected void onSettle(ServerPlayerEntity owner) {
		Net.fx(owner, Net.Fx.BEACON, this, getPos(), of(owner).size(), 0, getId(), List.of());
	}

	@Override
	protected void work(ServerPlayerEntity owner) {
		// 중계와 공명은 탄이 스스로 찾아온다
	}
}
