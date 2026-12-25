package com.smart_arsenal.item;

import java.util.List;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Equipment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** 전술 AI 렌즈. 왼손이나 머리 칸에 끼운다. 우클릭하면 빈 자리를 찾아 바로 끼운다. */
public class AiLensItem extends Item implements Equipment {
	public AiLensItem(Settings settings) {
		super(settings);
	}

	@Override
	public ItemStack getDefaultStack() {
		return LensData.init(super.getDefaultStack());
	}

	@Override
	public void onCraft(ItemStack stack, World world, PlayerEntity player) {
		LensData.init(stack);
	}

	@Override
	public EquipmentSlot getSlotType() {
		return EquipmentSlot.HEAD;
	}

	@Override
	public SoundEvent getEquipSound() {
		return SoundEvents.ITEM_ARMOR_EQUIP_CHAIN;
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		if (hand == Hand.OFF_HAND) {
			return TypedActionResult.pass(stack);
		}
		// 왼손이 비었으면 왼손에, 투구가 없으면 머리에, 둘 다 찼으면 왼손 물건과 바꾼다. 투구를 벗기지는 않는다
		if (!user.getOffHandStack().isEmpty() && user.getEquippedStack(EquipmentSlot.HEAD).isEmpty()) {
			user.equipStack(EquipmentSlot.HEAD, stack.copy());
			return TypedActionResult.success(ItemStack.EMPTY, world.isClient);
		}
		ItemStack before = user.getOffHandStack().copy();
		user.equipStack(EquipmentSlot.OFFHAND, stack.copy());
		return TypedActionResult.success(before, world.isClient);
	}

	@Override
	public boolean allowNbtUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
		ScanMode mode = LensData.mode(stack);
		tooltip.add(Text.translatable("tooltip.smart_arsenal.lens.mode", Text.translatable(mode.translationKey()).styled(s -> s.withColor(mode.bright))).formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.smart_arsenal.lens.heat", Math.round(LensData.heat(stack) * 100)).formatted(Formatting.GRAY));
		if (LensData.overclock(stack)) {
			tooltip.add(Text.translatable("tooltip.smart_arsenal.lens.overclock").formatted(Formatting.RED));
		}
		tooltip.add(Text.translatable("tooltip.smart_arsenal.lens.how").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("tooltip.smart_arsenal.lens.keys").formatted(Formatting.DARK_GRAY));
	}
}
