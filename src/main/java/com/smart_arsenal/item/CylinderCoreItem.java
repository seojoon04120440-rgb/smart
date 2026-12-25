package com.smart_arsenal.item;

import java.util.List;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** 스마트 실린더 코어. 손에 들고 우클릭하거나, C 휠, 또는 인벤토리에서 리볼버에 우클릭해 끼운다. */
public class CylinderCoreItem extends Item {
	public final CoreType type;

	public CylinderCoreItem(CoreType type, Settings settings) {
		super(settings);
		this.type = type;
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		for (int i = 0; i < user.getInventory().size(); i++) {
			ItemStack gun = user.getInventory().getStack(i);
			if (gun.getItem() instanceof SmartRevolverItem && RevolverData.core(gun) != type) {
				CoreType now = RevolverData.core(gun);
				RevolverData.core(gun, type);
				world.playSound(null, user.getX(), user.getY(), user.getZ(), com.smart_arsenal.registry.ModSounds.CORE_SWAP, SoundCategory.PLAYERS, 0.8f, 1f);
				return TypedActionResult.success(now == CoreType.NONE ? ItemStack.EMPTY : new ItemStack(now.item()), world.isClient);
			}
		}
		return TypedActionResult.pass(stack);
	}

	@Override
	public Text getName(ItemStack stack) {
		return super.getName(stack).copy().styled(s -> s.withColor(type.color));
	}

	@Override
	public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
		tooltip.add(Text.translatable("tooltip.smart_arsenal.core." + type.key()).formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.smart_arsenal.core.how").formatted(Formatting.DARK_GRAY));
	}
}
