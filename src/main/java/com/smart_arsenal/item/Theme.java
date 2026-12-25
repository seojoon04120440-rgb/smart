package com.smart_arsenal.item;

import com.smart_arsenal.progress.Protocol;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

/** 장비의 색. 프로토콜을 골랐으면 그 색, 아니면 렌즈의 스캔 모드 색이다. 렌즈가 없으면 꺼진 듯한 호박색. */
public final class Theme {
	public static final int UNLINKED = 0x8A6A46;

	private Theme() {
	}

	public static int color(LivingEntity holder) {
		ItemStack lens = LensSlots.find(holder), gun = holder.getMainHandStack();
		if (lens.isEmpty()) {
			return UNLINKED;
		}
		Protocol p = gun.getItem() instanceof SmartRevolverItem ? Protocol.byId(RevolverData.protocol(gun)) : Protocol.NONE;
		return p != Protocol.NONE ? p.color : LensData.mode(lens).color;
	}
}
