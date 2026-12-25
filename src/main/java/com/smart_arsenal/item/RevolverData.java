package com.smart_arsenal.item;

import com.smart_arsenal.ArsenalConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;

/** 스마트 리볼버의 NBT: ammo (0~6), lockedTargets (UUID 목록), isReloading, coreType. */
public final class RevolverData {
	public static final String AMMO = "ammo", TARGETS = "lockedTargets", RELOADING = "isReloading", CORE = "coreType";
	/** 겉모습에 쓰는 값: 든 사람의 프로토콜과 끼운 부품. */
	public static final String PROTOCOL = "protocol", PARTS = "parts";

	private RevolverData() {
	}

	public static int ammo(ItemStack stack) {
		NbtCompound nbt = stack.getNbt();
		return nbt == null || !nbt.contains(AMMO, NbtElement.NUMBER_TYPE) ? ArsenalConfig.CHAMBERS : Math.max(0, Math.min(ArsenalConfig.CHAMBERS, nbt.getInt(AMMO)));
	}

	public static void ammo(ItemStack stack, int ammo) {
		stack.getOrCreateNbt().putInt(AMMO, Math.max(0, Math.min(ArsenalConfig.CHAMBERS, ammo)));
	}

	public static boolean reloading(ItemStack stack) {
		NbtCompound nbt = stack.getNbt();
		return nbt != null && nbt.getBoolean(RELOADING);
	}

	public static void reloading(ItemStack stack, boolean on) {
		if (reloading(stack) != on) {
			stack.getOrCreateNbt().putBoolean(RELOADING, on);
		}
	}

	public static CoreType core(ItemStack stack) {
		NbtCompound nbt = stack.getNbt();
		return nbt == null ? CoreType.NONE : CoreType.byName(nbt.getString(CORE));
	}

	public static void core(ItemStack stack, CoreType type) {
		stack.getOrCreateNbt().putString(CORE, type.name());
	}

	public static List<UUID> targets(ItemStack stack) {
		List<UUID> out = new ArrayList<>();
		NbtCompound nbt = stack.getNbt();
		if (nbt != null) {
			for (NbtElement e : nbt.getList(TARGETS, NbtElement.INT_ARRAY_TYPE)) {
				out.add(NbtHelper.toUuid(e));
			}
		}
		return out;
	}

	public static void targets(ItemStack stack, List<UUID> targets) {
		if (targets.equals(targets(stack))) {
			return;
		}
		NbtList list = new NbtList();
		for (UUID id : targets) {
			list.add(NbtHelper.fromUuid(id));
		}
		stack.getOrCreateNbt().put(TARGETS, list);
	}

	public static int protocol(ItemStack stack) {
		NbtCompound nbt = stack.getNbt();
		return nbt == null ? 0 : nbt.getInt(PROTOCOL);
	}

	public static int[] parts(ItemStack stack) {
		NbtCompound nbt = stack.getNbt();
		int[] out = new int[4], found = nbt == null ? out : nbt.getIntArray(PARTS);
		for (int i = 0; i < Math.min(4, found.length); i++) {
			out[i] = Math.floorMod(found[i], 3);
		}
		return out;
	}

	public static void look(ItemStack stack, int protocol, int[] parts) {
		if (protocol(stack) != protocol) {
			stack.getOrCreateNbt().putInt(PROTOCOL, protocol);
		}
		if (!java.util.Arrays.equals(parts(stack), parts)) {
			stack.getOrCreateNbt().putIntArray(PARTS, parts.clone());
		}
	}

	public static ItemStack init(ItemStack stack) {
		ammo(stack, ArsenalConfig.CHAMBERS);
		stack.getOrCreateNbt().put(TARGETS, new NbtList());
		stack.getOrCreateNbt().putBoolean(RELOADING, false);
		core(stack, core(stack));
		return stack;
	}
}
