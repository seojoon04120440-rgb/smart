package com.smart_arsenal;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.smart_arsenal.combat.Arsenal;
import com.smart_arsenal.progress.Progress;
import com.smart_arsenal.registry.ModItems;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/** /smartarsenal kit: 한 벌을 한 번에. /smartarsenal sync 값: 싱크 게이지 맞추기. 관리자만 쓴다. */
final class ArsenalCommand {
	private ArsenalCommand() {
	}

	static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(CommandManager.literal("smartarsenal").requires(source -> source.hasPermissionLevel(2))
				.then(CommandManager.literal("kit").executes(context -> {
					ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
					player.getInventory().offerOrDrop(ModItems.SMART_REVOLVER.getDefaultStack());
					player.getInventory().offerOrDrop(ModItems.AI_LENS.getDefaultStack());
					ModItems.CORES.values().forEach(core -> player.getInventory().offerOrDrop(new ItemStack(core)));
					player.getInventory().offerOrDrop(new ItemStack(ModItems.LINK_RELAY_BEACON));
					player.getInventory().offerOrDrop(new ItemStack(ModItems.PULSE_DECOY_FLARE));
					context.getSource().sendFeedback(() -> Text.translatable("command.smart_arsenal.kit"), false);
					return 1;
				}))
				.then(CommandManager.literal("tp").then(CommandManager.argument("amount", IntegerArgumentType.integer(-1000, 1000)).executes(context -> {
					Progress.give(context.getSource().getPlayerOrThrow(), IntegerArgumentType.getInteger(context, "amount"));
					return 1;
				})))
				.then(CommandManager.literal("sync").then(CommandManager.argument("percent", IntegerArgumentType.integer(0, 100)).executes(context -> {
					Arsenal.setSync(context.getSource().getPlayerOrThrow(), IntegerArgumentType.getInteger(context, "percent") / 100f);
					return 1;
				})))));
	}
}
