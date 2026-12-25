package com.smart_arsenal.registry;

import com.smart_arsenal.SmartArsenal;
import com.smart_arsenal.entity.HomingBulletEntity;
import com.smart_arsenal.entity.PulseFlareEntity;
import com.smart_arsenal.entity.RelayBeaconEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;

public final class ModEntities {
	/** 자석 코어가 끌리는 몹. */
	public static final TagKey<EntityType<?>> METALLIC = TagKey.of(RegistryKeys.ENTITY_TYPE, SmartArsenal.id("metallic"));
	/** 플레어에 속지 않는 몹 (보스). */
	public static final TagKey<EntityType<?>> FLARE_IMMUNE = TagKey.of(RegistryKeys.ENTITY_TYPE, SmartArsenal.id("flare_immune"));

	/** 곡선은 양쪽이 같은 식으로 계산하므로 위치 패킷을 자주 보낼 필요가 없다. */
	public static final EntityType<HomingBulletEntity> HOMING_BULLET = register("homing_bullet", FabricEntityTypeBuilder.<HomingBulletEntity>create(SpawnGroup.MISC, HomingBulletEntity::new)
			.dimensions(EntityDimensions.fixed(0.2f, 0.2f)).trackRangeChunks(8).trackedUpdateRate(200).forceTrackedVelocityUpdates(false));
	public static final EntityType<RelayBeaconEntity> RELAY_BEACON = register("link_relay_beacon", FabricEntityTypeBuilder.<RelayBeaconEntity>create(SpawnGroup.MISC, RelayBeaconEntity::new)
			.dimensions(EntityDimensions.fixed(0.4f, 0.5f)).trackRangeChunks(8).trackedUpdateRate(4).forceTrackedVelocityUpdates(true));
	public static final EntityType<PulseFlareEntity> PULSE_FLARE = register("pulse_decoy_flare", FabricEntityTypeBuilder.<PulseFlareEntity>create(SpawnGroup.MISC, PulseFlareEntity::new)
			.dimensions(EntityDimensions.fixed(0.3f, 0.4f)).trackRangeChunks(8).trackedUpdateRate(4).forceTrackedVelocityUpdates(true));

	private ModEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, FabricEntityTypeBuilder<T> builder) {
		return Registry.register(Registries.ENTITY_TYPE, SmartArsenal.id(name), builder.disableSaving().disableSummon().fireImmune().build());
	}

	public static void register() {
		// 클래스가 읽히는 순간 위의 필드가 등록된다
	}
}
