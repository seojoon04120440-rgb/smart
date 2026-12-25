package com.smart_arsenal.client.mixin;

import com.smart_arsenal.client.fx.ScreenShake;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 발사의 짧은 화면 흔들림. 조준에는 영향이 없다. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "tiltViewWhenHurt(Lnet/minecraft/client/util/math/MatrixStack;F)V", at = @At("HEAD"))
	private void smartArsenal$shake(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
		ScreenShake.apply(matrices, tickDelta);
	}
}
