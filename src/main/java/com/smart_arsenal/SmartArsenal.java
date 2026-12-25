package com.smart_arsenal;

import com.smart_arsenal.combat.Arsenal;
import com.smart_arsenal.network.Net;
import com.smart_arsenal.progress.Progress;
import com.smart_arsenal.registry.ModEntities;
import com.smart_arsenal.registry.ModItems;
import com.smart_arsenal.registry.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 스마트 아스널: AI 렌즈와 스마트 리볼버가 서로 연결되어 움직이는 전술 건슈터. */
public class SmartArsenal implements ModInitializer {
	public static final String MOD_ID = "smart_arsenal";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return new Identifier(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ArsenalConfig.load();
		ModItems.register();
		ModEntities.register();
		ModSounds.register();
		Net.registerServer();
		Arsenal.register();
		Progress.register();
		ArsenalCommand.register();
	}
}
