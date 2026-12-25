package com.smart_arsenal.client.render;

import com.smart_arsenal.client.ClientGun;
import com.smart_arsenal.client.ClientState;
import com.smart_arsenal.client.Clock;
import com.smart_arsenal.client.anim.GunPose;
import com.smart_arsenal.client.fx.MuzzleFlash;
import com.smart_arsenal.item.LensData;
import com.smart_arsenal.item.LensSlots;
import com.smart_arsenal.item.SmartRevolverItem;
import com.smart_arsenal.item.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 3인칭의 리볼버와, 렌즈를 낀 빛나는 눈. */
public final class GunFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
	public GunFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, AbstractClientPlayerEntity player, float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
		if (player.isInvisible()) {
			return;
		}
		ClientGun gun = ClientGun.of(player);
		GamePainter painter = new GamePainter(consumers, light, OverlayTexture.DEFAULT_UV, null, false);
		ItemStack lens = LensSlots.find(player);
		if (!lens.isEmpty()) {
			eyes(matrices, painter, player, lens);
		}
		if (!SmartRevolverItem.isHeld(player)) {
			return;
		}
		gun.update(player);
		float mirror = ClientGun.mirror(player);
		Matrix4f base = new Matrix4f(matrices.peek().getPositionMatrix()).scale(1f / 16f).scale(mirror, 1, 1);
		if (gun.weight < 0.999f) {
			// 자세가 덮이는 동안에는 바닐라 손에서 출발한다
			ModelPart arm = mirror > 0 ? getContextModel().rightArm : getContextModel().leftArm;
			Vector3f at = new Matrix4f().translate(arm.pivotX, arm.pivotY, arm.pivotZ).rotateZ(arm.roll).rotateY(arm.yaw).rotateX(arm.pitch).transformPosition(new Vector3f(mirror > 0 ? -1f : 1f, 10f, -1f));
			at.x *= mirror;
			base.translate(at.sub(new Matrix4f(gun.solver.scene).mul(gun.solver.gun).transformPosition(new Vector3f(0, GunHands.GRIP_Y, GunHands.GRIP_Z))).mul(1f - gun.weight));
		}
		Matrix4f scene = new Matrix4f(base).mul(gun.solver.scene), m = new Matrix4f(scene).mul(gun.solver.gun);
		boolean near = player.squaredDistanceTo(MinecraftClient.getInstance().gameRenderer.getCamera().getPos()) < 30;
		RevolverDrawer.draw(painter, m, gun.look, near);
		GunPose p = gun.body();
		if (gun.hands().get(GunPose.HOLD) > 0.5f && p.get(GunPose.LEFT_OUT) < 0.9f) {
			RevolverDrawer.loader(painter, new Matrix4f(scene).mul(gun.solver.leftHand).translate(0, 0, -2.2f).scale(com.smart_arsenal.client.anim.GunSolver.UNIT), gun.look, RevolverMesh.far(), gun.look.loader > -1.5f);
		}
		MuzzleFlash.draw(player.getId(), m, consumers, Clock.now());
	}

	private void eyes(MatrixStack matrices, GamePainter painter, AbstractClientPlayerEntity player, ItemStack lens) {
		boolean self = player == MinecraftClient.getInstance().player;
		matrices.push();
		getContextModel().head.rotate(matrices);
		Matrix4f m = new Matrix4f(matrices.peek().getPositionMatrix()).scale(1f / 16f).rotateZ((float) Math.PI);
		matrices.pop();
		float now = Clock.now(), blink = blink(player.getId(), now);
		float power = self && ClientState.shutter > 0 ? 0.12f : self ? 0.25f + 0.75f * ClientState.bootProgress() : 1f;
		GearMesh.drawEyes(painter, m, self ? ClientState.color(0f) : Theme.color(player), power, LensData.heat(lens), now, blink);
	}

	/** 사람마다 다른 때에 눈을 깜빡인다. */
	private static float blink(int id, float now) {
		float t = (now + id * 37) % 97;
		return t < 4 ? 1 - Math.abs(t - 2) / 2 : 0;
	}
}
