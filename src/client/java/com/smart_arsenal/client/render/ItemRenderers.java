package com.smart_arsenal.client.render;

import com.smart_arsenal.client.Clock;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.CylinderCoreItem;
import com.smart_arsenal.item.LensData;
import com.smart_arsenal.item.RevolverData;
import com.smart_arsenal.progress.Protocol;
import com.smart_arsenal.registry.ModItems;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.joml.Matrix4f;

/** 인벤토리·바닥·액자·다른 몹의 손에 있는 우리 아이템. 플레이어가 든 리볼버와 낀 렌즈는 GunFeature 와 GunFirstPerson 이 그린다. */
public final class ItemRenderers {
	private ItemRenderers() {
	}

	public static void register() {
		BuiltinItemRendererRegistry.INSTANCE.register(ModItems.SMART_REVOLVER, ItemRenderers::revolver);
		BuiltinItemRendererRegistry.INSTANCE.register(ModItems.AI_LENS, ItemRenderers::lens);
		ModItems.CORES.values().forEach(core -> BuiltinItemRendererRegistry.INSTANCE.register(core, ItemRenderers::core));
		BuiltinItemRendererRegistry.INSTANCE.register(ModItems.LINK_RELAY_BEACON, ItemRenderers::beacon);
		BuiltinItemRendererRegistry.INSTANCE.register(ModItems.PULSE_DECOY_FLARE, ItemRenderers::flare);
	}

	private static Matrix4f place(MatrixStack matrices) {
		return new Matrix4f(matrices.peek().getPositionMatrix()).translate(0.5f, 0.5f, 0.5f);
	}

	private static boolean gui(ModelTransformationMode mode) {
		return mode == ModelTransformationMode.GUI;
	}

	private static boolean thirdPerson(ModelTransformationMode mode) {
		return mode == ModelTransformationMode.THIRD_PERSON_LEFT_HAND || mode == ModelTransformationMode.THIRD_PERSON_RIGHT_HAND;
	}

	/** 그 물건을 플레이어가 주 손(또는 왼손)에 들고 있는가. */
	private static boolean worn(ItemStack stack, boolean off) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world != null) {
			for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
				if ((off ? player.getOffHandStack() : player.getMainHandStack()) == stack) {
					return true;
				}
			}
		}
		return false;
	}

	private static GamePainter painter(VertexConsumerProvider consumers, int light, int overlay, ModelTransformationMode mode) {
		return new GamePainter(consumers, light, overlay, null, gui(mode));
	}

	private static float rad(float d) {
		return (float) Math.toRadians(d);
	}

	/** 아이콘에서 쓰는 총의 상태. */
	public static RevolverDrawer.Look look(ItemStack stack) {
		RevolverDrawer.Look k = new RevolverDrawer.Look();
		Protocol p = Protocol.byId(RevolverData.protocol(stack));
		CoreType core = RevolverData.core(stack);
		k.theme = p == Protocol.NONE ? 0x00F0FF : p.color;
		k.core = core == CoreType.NONE ? k.theme : core.color;
		k.coreType = core.ordinal();
		k.ammo = RevolverData.ammo(stack);
		k.power = 0.9f;
		k.screen = false;
		System.arraycopy(RevolverData.parts(stack), 0, k.parts, 0, 4);
		return k;
	}

	private static void revolver(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		if (thirdPerson(mode) && worn(stack, false)) {
			return;
		}
		Matrix4f m = place(matrices);
		switch (mode) {
			case GUI -> m.rotateX(rad(8)).rotateZ(rad(36)).rotateY(rad(-76)).scale(0.158f);
			case FIXED -> m.rotateY(rad(180)).rotateZ(rad(36)).rotateY(rad(-90)).scale(0.150f);
			case GROUND -> m.translate(0, 0.05f, 0).rotateZ(rad(12)).rotateY(rad(-90)).scale(0.075f);
			case HEAD -> m.scale(0.12f);
			default -> m.translate(0, 0.02f, 0.02f).rotateX(rad(-90)).rotateX(rad(90)).scale(0.105f).translate(0, 0.1f, -0.9f);
		}
		boolean near = gui(mode) || mode == ModelTransformationMode.FIXED;
		RevolverDrawer.draw(painter(consumers, light, overlay, mode), m.translate(0, 0.80f, 1.45f), look(stack), near);
	}

	private static void lens(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		// 머리 칸과 왼손의 렌즈는 눈에 끼워져 있다
		if (mode == ModelTransformationMode.HEAD || thirdPerson(mode) && worn(stack, true)) {
			return;
		}
		Matrix4f m = place(matrices);
		int color = LensData.mode(stack).color;
		float time = Clock.now();
		GamePainter painter = painter(consumers, light, overlay, mode);
		switch (mode) {
			case GUI -> {
				m.translate(0, -0.02f, 0).rotateX(rad(24)).rotateY(rad(-20));
				GearMesh.drawCase(painter, new Matrix4f(m).translate(0, -0.25f, 0).scale(0.40f), color, 0.9f);
				GearMesh.drawLens(painter, new Matrix4f(m).translate(0, 0.13f, 0.05f).rotateY(rad(180)).rotateX(rad(-10)).scale(0.36f), color, 1f, LensData.heat(stack), time);
			}
			case GROUND, FIXED -> {
				m.rotateY(mode == ModelTransformationMode.FIXED ? rad(180) : 0);
				GearMesh.drawCase(painter, new Matrix4f(m).translate(0, -0.16f, 0).scale(0.22f), color, 0.9f);
				GearMesh.drawLens(painter, new Matrix4f(m).translate(0, 0.08f, 0).rotateY(rad(180)).scale(0.20f), color, 1f, LensData.heat(stack), time);
			}
			default -> GearMesh.drawLens(painter, m.translate(0, 0.10f, -0.05f).rotateY(rad(180)).scale(0.16f), color, 1f, LensData.heat(stack), time);
		}
	}

	private static void core(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		CoreType type = ((CylinderCoreItem) stack.getItem()).type;
		Matrix4f m = place(matrices);
		switch (mode) {
			case GUI -> m.rotateX(rad(14)).rotateY(rad(206)).scale(0.42f);
			case GROUND -> m.scale(0.20f);
			case FIXED -> m.scale(0.36f);
			default -> m.translate(0, 0.08f, 0).rotateY(rad(180)).scale(0.17f);
		}
		GearMesh.drawCore(painter(consumers, light, overlay, mode), m, type.ordinal(), type.color, 1f);
	}

	private static void beacon(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		Matrix4f m = place(matrices);
		switch (mode) {
			case GUI -> m.rotateX(rad(18)).rotateZ(rad(-16)).rotateY(rad(30)).scale(0.40f);
			case GROUND -> m.scale(0.20f);
			case FIXED -> m.scale(0.36f);
			default -> m.translate(0, 0.10f, 0).scale(0.18f);
		}
		GearMesh.drawBeacon(painter(consumers, light, overlay, mode), m, 0x00F0FF, gui(mode) ? 0.75f : 0f, 20, 0.95f);
	}

	private static void flare(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		Matrix4f m = place(matrices);
		switch (mode) {
			case GUI -> m.rotateX(rad(14)).rotateZ(rad(-34)).rotateY(rad(25)).scale(0.44f);
			case GROUND -> m.scale(0.20f);
			case FIXED -> m.scale(0.38f);
			default -> m.translate(0, 0.10f, 0).scale(0.18f);
		}
		GearMesh.drawFlare(painter(consumers, light, overlay, mode), m, 0xFF8A2B, 0.95f);
	}
}
