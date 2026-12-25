package com.smart_arsenal.item;

import com.smart_arsenal.combat.Arsenal;
import java.util.List;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** 던지는 보조 기어: 링크 릴레이 비콘과 펄스 디코이 플레어. 닳지 않고, 대신 재사용 대기가 있다. */
public class GearItem extends Item {
	public static final int BEACON = 0, FLARE = 1;
	private final int kind;
	private final String key;

	public GearItem(int kind, String key, Settings settings) {
		super(settings);
		this.kind = kind;
		this.key = key;
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		if (user.getItemCooldownManager().isCoolingDown(this)) {
			return TypedActionResult.fail(stack);
		}
		if (user instanceof ServerPlayerEntity player) {
			Arsenal.launch(player, kind);
		}
		return TypedActionResult.success(stack, world.isClient);
	}

	@Override
	public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
		tooltip.add(Text.translatable("tooltip.smart_arsenal." + key + ".1").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.smart_arsenal." + key + ".2").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.smart_arsenal." + key + ".how").formatted(Formatting.DARK_GRAY));
	}
}
