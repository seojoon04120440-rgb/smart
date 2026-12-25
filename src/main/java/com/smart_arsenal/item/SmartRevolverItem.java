package com.smart_arsenal.item;

import com.smart_arsenal.registry.ModItems;
import com.smart_arsenal.registry.ModSounds;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.StackReference;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.ClickType;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** 유도탄 리볼버. 쏘고 잡는 입력은 클라이언트가 읽어 패킷으로 보낸다. */
public class SmartRevolverItem extends Item {
	/** 클라이언트가 채워 넣는다: 문이나 상자를 누른 것이 아닌 우클릭 = 락온 시작. */
	public static Runnable aimed = () -> {
	};

	public SmartRevolverItem(Settings settings) {
		super(settings);
	}

	public static boolean isHeld(LivingEntity entity) {
		return entity.getMainHandStack().isOf(ModItems.SMART_REVOLVER);
	}

	@Override
	public ItemStack getDefaultStack() {
		return RevolverData.init(super.getDefaultStack());
	}

	@Override
	public void onCraft(ItemStack stack, World world, PlayerEntity player) {
		RevolverData.init(stack);
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		if (hand == Hand.OFF_HAND) {
			return TypedActionResult.pass(stack);
		}
		if (world.isClient) {
			aimed.run();
		}
		return TypedActionResult.consume(stack);
	}

	/** 왼쪽 버튼은 언제나 방아쇠다. */
	@Override
	public boolean canMine(BlockState state, World world, BlockPos pos, PlayerEntity miner) {
		return false;
	}

	@Override
	public boolean allowNbtUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public boolean allowContinuingBlockBreaking(PlayerEntity player, ItemStack oldStack, ItemStack newStack) {
		return true;
	}

	/** 인벤토리에서 코어를 들고 리볼버를 우클릭하면 바로 갈아 끼운다. 빈손 우클릭은 코어를 뺀다. */
	@Override
	public boolean onClicked(ItemStack stack, ItemStack cursor, Slot slot, ClickType click, PlayerEntity player, StackReference reference) {
		if (click != ClickType.RIGHT || !slot.canTakePartial(player)) {
			return false;
		}
		CoreType now = RevolverData.core(stack);
		if (cursor.getItem() instanceof CylinderCoreItem core) {
			if (core.type == now) {
				return false;
			}
			RevolverData.core(stack, core.type);
			reference.set(now == CoreType.NONE ? ItemStack.EMPTY : new ItemStack(now.item()));
			player.playSound(ModSounds.CORE_SWAP, 0.8f, 1f);
			return true;
		}
		if (cursor.isEmpty() && now != CoreType.NONE) {
			RevolverData.core(stack, CoreType.NONE);
			reference.set(new ItemStack(now.item()));
			player.playSound(ModSounds.CORE_SWAP, 0.8f, 0.85f);
			return true;
		}
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
		CoreType core = RevolverData.core(stack);
		tooltip.add(Text.translatable("tooltip.smart_arsenal.revolver.ammo", RevolverData.ammo(stack)).formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.smart_arsenal.revolver.core", Text.translatable("core.smart_arsenal." + core.key()).styled(s -> s.withColor(core.color))).formatted(Formatting.GRAY));
		for (int i = 1; i <= 3; i++) {
			tooltip.add(Text.translatable("tooltip.smart_arsenal.revolver.how" + i).formatted(Formatting.DARK_GRAY));
		}
	}
}
