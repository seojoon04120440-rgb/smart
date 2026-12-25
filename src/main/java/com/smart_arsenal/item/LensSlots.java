package com.smart_arsenal.item;

import com.smart_arsenal.registry.ModItems;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Pair;

/** 렌즈를 어디에 끼웠는가: 왼손 → 머리 칸 → (있으면) Trinkets·Accessories 칸 → 인벤토리 순서로 찾는다. 지니고만 있어도 연결된다. */
public final class LensSlots {
	private static Method component, equipped, accessories, worn;
	private static boolean ready, readyAccessories;

	private LensSlots() {
	}

	/** @return 끼고 있는 렌즈. 없으면 빈 스택 */
	public static ItemStack find(LivingEntity entity) {
		ItemStack off = entity.getOffHandStack();
		if (off.isOf(ModItems.AI_LENS)) {
			return off;
		}
		ItemStack head = entity.getEquippedStack(EquipmentSlot.HEAD);
		if (head.isOf(ModItems.AI_LENS)) {
			return head;
		}
		ItemStack slot = trinket(entity);
		slot = slot.isEmpty() ? accessory(entity) : slot;
		if (slot.isEmpty() && entity instanceof PlayerEntity player) {
			for (ItemStack stack : player.getInventory().main) {
				if (stack.isOf(ModItems.AI_LENS)) {
					return stack;
				}
			}
		}
		return slot;
	}

	/** Accessories 도 이름으로만 부른다. */
	private static ItemStack accessory(LivingEntity entity) {
		if (!readyAccessories) {
			readyAccessories = true;
			if (FabricLoader.getInstance().isModLoaded("accessories")) {
				try {
					Class<?> type = Class.forName("io.wispforest.accessories.api.AccessoriesCapability");
					accessories = type.getMethod("get", LivingEntity.class);
					worn = type.getMethod("getEquipped", Predicate.class);
				} catch (ReflectiveOperationException e) {
					accessories = null;
				}
			}
		}
		if (accessories == null || worn == null) {
			return ItemStack.EMPTY;
		}
		try {
			Object found = accessories.invoke(null, entity);
			Predicate<ItemStack> lens = stack -> stack.isOf(ModItems.AI_LENS);
			if (found != null && worn.invoke(found, lens) instanceof List<?> list && !list.isEmpty() && list.get(0).getClass().getMethod("stack").invoke(list.get(0)) instanceof ItemStack stack) {
				return stack;
			}
		} catch (ReflectiveOperationException | RuntimeException e) {
			accessories = null;
		}
		return ItemStack.EMPTY;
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
