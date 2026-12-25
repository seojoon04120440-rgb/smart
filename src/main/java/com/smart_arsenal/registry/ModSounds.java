package com.smart_arsenal.registry;

import com.smart_arsenal.SmartArsenal;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class ModSounds {
	public static final SoundEvent LENS_LINK_BOOT = register("lens_link_boot"), LENS_MODE_SWITCH = register("lens_mode_switch"), LENS_OVERHEAT_SHUT = register("lens_overheat_shut"),
			REVOLVER_LOCK_BEEP = register("revolver_lock_beep"), REVOLVER_FIRE = register("revolver_fire"), REVOLVER_CRIT_PING = register("revolver_crit_ping"),
			REVOLVER_CYLINDER_OPEN = register("revolver_cylinder_open"), REVOLVER_CYLINDER_SNAP = register("revolver_cylinder_snap"), BEACON_DEPLOY = register("beacon_deploy"), FLARE_PULSE = register("flare_pulse");
	/** 요청에 없던 소리들: 유도탄 발사, 벽 충돌, 장전 삽입, 빈 총, 도탄, 감전, 핀, 핑, 처치, 코어 교체, 풀 싱크, 건스핀. */
	public static final SoundEvent REVOLVER_LAUNCH = register("revolver_launch"), BULLET_IMPACT = register("bullet_impact"), REVOLVER_LOAD = register("revolver_load"), REVOLVER_DRY = register("revolver_dry"),
			BULLET_RICOCHET = register("bullet_ricochet"), SHOCK_ARC = register("shock_arc"), LOCK_PIN = register("lock_pin"), SCAN_PING = register("scan_ping"), TARGET_DOWN = register("target_down"), CORE_SWAP = register("core_swap"),
			FULL_SYNC = register("full_sync"), GUN_SPIN = register("gun_spin"), SYNC_READY = register("sync_ready"), PROTOCOL_SHIFT = register("protocol_shift"), PERK_UNLOCK = register("perk_unlock");

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		Identifier id = SmartArsenal.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	public static void register() {
		// 클래스가 읽히는 순간 위의 필드가 등록된다
	}
}
