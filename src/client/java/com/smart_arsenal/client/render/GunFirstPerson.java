package com.smart_arsenal.client.render;

import com.smart_arsenal.client.ClientGun;
import com.smart_arsenal.client.ClientState;
import com.smart_arsenal.client.Clock;
import com.smart_arsenal.client.anim.GunPose;
import com.smart_arsenal.client.fx.MuzzleFlash;
import com.smart_arsenal.item.SmartRevolverItem;
import com.smart_arsenal.registry.ModItems;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 1인칭 모델 렌더러: 두 손과 리볼버, 눈에 끼우는 렌즈, 총구 화염. */
public final class GunFirstPerson {
	private GunFirstPerson() {
	}

	/** @return true 면 바닐라가 그 손을 그리지 않는다 */
	public static boolean render(AbstractClientPlayerEntity player, Hand hand, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		boolean held = SmartRevolverItem.isHeld(player);
		if (hand == Hand.OFF_HAND) {
			// 렌즈는 눈에 끼는 것이라 왼손에 들려 있지 않다. 총을 들었으면 왼손은 총이 쓴다
			return held || player.getOffHandStack().isOf(ModItems.AI_LENS);
		}
		ClientGun gun = ClientGun.of(player);
		if (!held && !gun.linking()) {
			return false;
		}
		gun.update(player);
		GamePainter painter = new GamePainter(consumers, light, OverlayTexture.DEFAULT_UV, player.getSkinTexture(), false);
		Matrix4f view = new Matrix4f(matrices.peek().getPositionMatrix());
		float mirror = ClientGun.mirror(player);
		boolean slim = "slim".equals(player.getModel()), hands = !player.isInvisible();
		if (!held) {
			GunHands.lensOnly(painter, new Matrix4f(view).scale(mirror, 1, 1), gun.hands(), gun.look, ClientState.shownHeat, slim, hands, mirror);
			return false;
		}
		GunHands.draw(painter, view, gun.hands(), gun.look, ClientState.shownHeat, slim, hands, mirror);
		Matrix4f barrel = new Matrix4f(view).scale(mirror, 1, 1).mul(GunHands.gun(gun.hands(), GunHands.UNIT));
		MuzzleFlash.draw(player.getId(), barrel, consumers, Clock.now());
		return true;
	}

	/** 화면 좌표계(카메라 원점, 블록)에서 총구의 자리. 월드 효과가 여기서 시작된다. */
	public static Vector3f muzzle(AbstractClientPlayerEntity player) {
		GunPose p = ClientGun.of(player).hands();
		Vector3f at = GunHands.gun(p, GunHands.UNIT).transformPosition(new Vector3f(0, 0, RevolverMesh.MUZZLE));
		at.x *= ClientGun.mirror(player);
		return at;
	}
}
