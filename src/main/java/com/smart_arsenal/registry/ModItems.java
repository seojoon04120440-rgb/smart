package com.smart_arsenal.registry;

import com.smart_arsenal.SmartArsenal;
import com.smart_arsenal.item.AiLensItem;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.CylinderCoreItem;
import com.smart_arsenal.item.GearItem;
import com.smart_arsenal.item.SmartRevolverItem;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

public final class ModItems {
	public static final Item SMART_REVOLVER = register("smart_revolver", new SmartRevolverItem(one().rarity(Rarity.EPIC)));
	public static final Item AI_LENS = register("ai_lens", new AiLensItem(one().rarity(Rarity.RARE)));
	public static final Map<CoreType, Item> CORES = new EnumMap<>(CoreType.class);
	public static final Item LINK_RELAY_BEACON = register("link_relay_beacon", new GearItem(GearItem.BEACON, "beacon", one().rarity(Rarity.UNCOMMON)));
	public static final Item PULSE_DECOY_FLARE = register("pulse_decoy_flare", new GearItem(GearItem.FLARE, "flare", one().rarity(Rarity.UNCOMMON)));

	static {
		for (CoreType type : CoreType.values()) {
			if (type != CoreType.NONE) {
				CORES.put(type, register("smart_cylinder_core_" + type.key(), new CylinderCoreItem(type, one().rarity(Rarity.UNCOMMON))));
			}
		}
	}

	public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP, SmartArsenal.id("main"), FabricItemGroup.builder().displayName(Text.translatable("itemGroup.smart_arsenal.main"))
			.icon(SMART_REVOLVER::getDefaultStack).entries((context, entries) -> {
				entries.add(SMART_REVOLVER.getDefaultStack());
				entries.add(AI_LENS.getDefaultStack());
				CORES.values().forEach(entries::add);
				entries.add(LINK_RELAY_BEACON);
				entries.add(PULSE_DECOY_FLARE);
			}).build());

	private ModItems() {
	}

	/** 내구도가 없고 불에 타지 않는다. */
	private static FabricItemSettings one() {
		return new FabricItemSettings().maxCount(1).fireproof();
	}

	private static Item register(String name, Item item) {
		return Registry.register(Registries.ITEM, SmartArsenal.id(name), item);
	}

	public static void register() {
		// 클래스가 읽히는 순간 위의 필드가 등록된다
	}
}
