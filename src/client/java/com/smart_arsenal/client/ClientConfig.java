package com.smart_arsenal.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.smart_arsenal.SmartArsenal;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** 화면과 조작 취향. 메뉴의 설정 탭에서 바꾸고 config/smart_arsenal_client.json 에 저장된다. */
public final class ClientConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	public static ClientConfig INSTANCE = new ClientConfig();

	/** HUD 진하기, 크기, 화면 흔들림, 효과의 양 (0~1 또는 배율). */
	public float hudOpacity = 0.9f, hudScale = 1f, shake = 1f, effects = 1f;
	/** 부팅 인트로, 빈 총이면 저절로 장전, 누르고 있으면 연사, 우클릭을 한 번 눌러 락온하고 다시 눌러 발사. */
	public boolean bootIntro = true, autoReload = true, holdToFire = true, toggleLock = false;
	/** 가장자리 적 눈금, 위협도 표시, 예상 궤적, 조작 안내. */
	public boolean edgeTicks = true, threatMarks = true, pathPreview = true, keyHints = true;

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("smart_arsenal_client.json");
	}

	public static void load() {
		try {
			if (Files.exists(file())) {
				ClientConfig read = GSON.fromJson(Files.readString(file()), ClientConfig.class);
				if (read != null) {
					INSTANCE = read;
				}
			}
		} catch (IOException | RuntimeException e) {
			SmartArsenal.LOGGER.warn("smart_arsenal_client.json could not be read", e);
		}
		INSTANCE.clamp();
	}

	public void save() {
		clamp();
		try {
			Files.writeString(file(), GSON.toJson(this));
		} catch (IOException e) {
			SmartArsenal.LOGGER.warn("smart_arsenal_client.json could not be written", e);
		}
	}

	private void clamp() {
		hudOpacity = limit(hudOpacity, 0.2f, 1f);
		hudScale = limit(hudScale, 0.6f, 1.5f);
		shake = limit(shake, 0f, 1.5f);
		effects = limit(effects, 0.2f, 1f);
	}

	private static float limit(float v, float a, float b) {
		return Float.isFinite(v) ? Math.max(a, Math.min(b, v)) : b;
	}
}
