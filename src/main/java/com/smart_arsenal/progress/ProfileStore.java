package com.smart_arsenal.progress;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/** 월드에 함께 저장되는 모든 플레이어의 기록. 죽거나 다시 접속해도 남는다. */
public final class ProfileStore extends PersistentState {
	private static final String NAME = "smart_arsenal_profiles";
	private final Map<UUID, Profile> all = new HashMap<>();

	public static ProfileStore of(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(ProfileStore::read, ProfileStore::new, NAME);
	}

	public Profile get(UUID id) {
		return all.computeIfAbsent(id, key -> new Profile());
	}

	private static ProfileStore read(NbtCompound nbt) {
		ProfileStore store = new ProfileStore();
		NbtCompound players = nbt.getCompound("players");
		for (String key : players.getKeys()) {
			try {
				store.all.put(UUID.fromString(key), Profile.read(players.getCompound(key)));
			} catch (IllegalArgumentException e) {
				com.smart_arsenal.SmartArsenal.LOGGER.warn("skipping a broken profile {}", key);
			}
		}
		return store;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt) {
		NbtCompound players = new NbtCompound();
		all.forEach((id, profile) -> players.put(id.toString(), profile.write()));
		nbt.put("players", players);
		return nbt;
	}
}
