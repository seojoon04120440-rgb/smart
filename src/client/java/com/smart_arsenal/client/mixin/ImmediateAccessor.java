package com.smart_arsenal.client.mixin;

import java.util.Map;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 층마다 따로 모으는 버퍼의 목록. GamePainter.batch 가 우리 층을 넣는다. */
@Mixin(VertexConsumerProvider.Immediate.class)
public interface ImmediateAccessor {
	@Accessor
	Map<RenderLayer, BufferBuilder> getLayerBuffers();
}
