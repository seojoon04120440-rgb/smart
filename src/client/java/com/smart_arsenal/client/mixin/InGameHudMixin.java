package com.smart_arsenal.client.mixin;

import com.smart_arsenal.item.SmartRevolverItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 리볼버를 들면 바닐라 십자선 대신 렌즈의 조준점을 쓴다. */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
	@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void smartArsenal$crosshair(DrawContext context, CallbackInfo ci) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player != null && !client.player.isSpectator() && SmartRevolverItem.isHeld(client.player)) {
			ci.cancel();
		}
	}
}
