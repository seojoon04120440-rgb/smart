package com.smart_arsenal.item;

import com.smart_arsenal.registry.ModItems;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Pair;

/** 렌즈를 어디에 끼웠는가: 왼손 → 머리 칸 → (있으면) Trinkets 칸 순서로 찾는다. */
public final class LensSlots {
	private static Method component, equipped;
	private static boolean ready;

	private LensSlots() {
	}

	/** @return 끼고 있는 렌즈. 없으면 빈 스택 */
	public static ItemStack find(LivingEntity entity) {
		ItemStack off = entity.getOffHandStack();
		if (off.isOf(ModItems.AI_LENS)) {
			return off;
		}
		ItemStack head = entity.getEquippedStack(EquipmentSlot.HEAD);
		return head.isOf(ModItems.AI_LENS) ? head : trinket(entity);
	}

	/** Trinkets 는 있을 때만 쓴다. 컴파일 의존성을 만들지 않으려고 이름으로 부른다. */
	private static ItemStack trinket(LivingEntity entity) {
		if (!ready) {
			ready = true;
			if (FabricLoader.getInstance().isModLoaded("trinkets")) {
				try {
					component = Class.forName("dev.emi.trinkets.api.TrinketsApi").getMethod("getTrinketComponent", LivingEntity.class);
					equipped = Class.forName("dev.emi.trinkets.api.TrinketComponent").getMethod("getEquipped", Predicate.class);
				} catch (ReflectiveOperationException e) {
					component = null;
				}
			}
		}
		if (component == null || equipped == null) {
			return ItemStack.EMPTY;
		}
		try {
			if (component.invoke(null, entity) instanceof Optional<?> found && found.isPresent()) {
				Predicate<ItemStack> lens = stack -> stack.isOf(ModItems.AI_LENS);
				if (equipped.invoke(found.get(), lens) instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Pair<?, ?> pair && pair.getRight() instanceof ItemStack stack) {
					return stack;
				}
			}
		} catch (ReflectiveOperationException | RuntimeException e) {
			component = null;
		}
		return ItemStack.EMPTY;
	}
}
