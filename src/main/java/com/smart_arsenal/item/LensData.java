package com.smart_arsenal.item;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/** AI 렌즈의 NBT: scanMode (0~2), heat (0~1), overclock. */
public final class LensData {
	public static final String MODE = "scanMode", HEAT = "heat", OVERCLOCK = "overclock";

	private LensData() {
	}

	public static ScanMode mode(ItemStack stack) {
		NbtCompound nbt = stack.getNbt();
		return nbt == null ? ScanMode.WIDE_LOCK : ScanMode.byId(nbt.getInt(MODE));
	}

	public static float heat(ItemStack stack) {
		NbtCompound nbt = stack.getNbt();
		return nbt == null ? 0f : Math.max(0f, Math.min(1f, nbt.getFloat(HEAT)));
	}

	public static boolean overclock(ItemStack stack) {
		NbtCompound nbt = stack.getNbt();
		return nbt != null && nbt.getBoolean(OVERCLOCK);
	}

	public static void mode(ItemStack stack, ScanMode mode) {
		stack.getOrCreateNbt().putInt(MODE, mode.ordinal());
	}

	public static void heat(ItemStack stack, float heat) {
		stack.getOrCreateNbt().putFloat(HEAT, Math.max(0f, Math.min(1f, heat)));
	}

	public static void overclock(ItemStack stack, boolean on) {
		stack.getOrCreateNbt().putBoolean(OVERCLOCK, on);
	}

	/** 새로 만든 렌즈에 기본값을 적어 둔다. */
	public static ItemStack init(ItemStack stack) {
		mode(stack, ScanMode.WIDE_LOCK);
		heat(stack, 0f);
		overclock(stack, false);
		return stack;
	}
}
