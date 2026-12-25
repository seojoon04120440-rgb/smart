package com.smart_arsenal.client.mixin;

import com.smart_arsenal.SmartArsenal;
import com.smart_arsenal.client.fx.FxLayers;
import net.minecraft.client.font.TextRenderLayerSet;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 우리 글꼴만 부드럽게 줄이고 늘린다. 바닐라 글자는 그대로다. */
@Mixin(TextRenderLayerSet.class)
public class TextRenderLayerSetMixin {
	@Inject(method = "ofIntensity", at = @At("HEAD"), cancellable = true)
	private static void smart_arsenal$smooth(Identifier texture, CallbackInfoReturnable<TextRenderLayerSet> info) {
		if (texture.getNamespace().equals(SmartArsenal.MOD_ID)) {
			RenderLayer layer = FxLayers.text(texture);
			info.setReturnValue(new TextRenderLayerSet(layer, layer, layer));
		}
	}
}
