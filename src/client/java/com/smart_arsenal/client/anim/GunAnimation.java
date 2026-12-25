package com.smart_arsenal.client.anim;

import com.smart_arsenal.client.ClientGun;
import com.smart_arsenal.item.SmartRevolverItem;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import org.jetbrains.annotations.NotNull;

/** playerAnimator 층. 매 프레임 계산한 관절 각도를 바닐라 값 위에 섞는다. 쓰지 않는 왼팔과 걷는 다리는 바닐라에 맡긴다. */
public final class GunAnimation implements IAnimation {
	private final AbstractClientPlayerEntity player;

	public GunAnimation(AbstractClientPlayerEntity player) {
		this.player = player;
	}

	@Override
	public boolean isActive() {
		ClientGun gun = ClientGun.of(player);
		if (!SmartRevolverItem.isHeld(player) && gun.weight <= 0.001f && !gun.linking()) {
			return false;
		}
		gun.update(player);
		return gun.weight > 0.001f || gun.linking();
	}

	@Override
	public void setupAnim(float tickDelta) {
		ClientGun.of(player).update(player);
	}

	@Override
	public @NotNull Vec3f get3DTransform(@NotNull String part, @NotNull TransformType type, float tickDelta, @NotNull Vec3f value0) {
		ClientGun gun = ClientGun.of(player);
		GunSolver s = gun.solver;
		boolean rotation = type == TransformType.ROTATION, mirrored = ClientGun.mirror(player) < 0;
		if (!rotation && type != TransformType.POSITION) {
			return value0;
		}
		float w = gun.weight, left = (gun.linking() ? Math.max(w, 1) : w) * (1f - gun.body().get(GunPose.LEFT_OUT));
		return switch (mirrored ? other(part) : part) {
			case "body" -> rotation ? new Vec3f(value0.getX() + s.body[3] * w, value0.getY(), value0.getZ()) : new Vec3f(value0.getX(), value0.getY() + s.body[1] * w, value0.getZ());
			case "head" -> rotation ? new Vec3f(value0.getX() + (float) gun.body().get(GunPose.HEAD_PITCH) * w, value0.getY(), value0.getZ()) : value0;
			case "torso" -> rotation ? mix(value0, s.torso, 0, w, mirrored, true) : value0;
			case "rightArm" -> mix(value0, s.right, rotation ? 3 : 0, w, mirrored, rotation);
			case "leftArm" -> mix(value0, s.left, rotation ? 3 : 0, left, mirrored, rotation);
			case "rightLeg" -> rotation ? mix(value0, s.rightLeg, 0, gun.legWeight, mirrored, true) : value0;
			case "leftLeg" -> rotation ? mix(value0, s.leftLeg, 0, gun.legWeight, mirrored, true) : value0;
			default -> value0;
		};
	}

	/** 왼손잡이는 좌우를 바꾼다. */
	private static String other(String part) {
		return switch (part) {
			case "rightArm" -> "leftArm";
			case "leftArm" -> "rightArm";
			case "rightLeg" -> "leftLeg";
			case "leftLeg" -> "rightLeg";
			default -> part;
		};
	}

	private static Vec3f mix(Vec3f from, float[] to, int at, float w, boolean mirrored, boolean rotation) {
		float x = to[at], y = to[at + 1], z = to[at + 2];
		if (mirrored) {
			// 거울: 위치는 x, 각도는 y 와 z 가 뒤집힌다
			x = rotation ? x : -x;
			y = rotation ? -y : y;
			z = rotation ? -z : z;
		}
		return new Vec3f(from.getX() + (x - from.getX()) * w, from.getY() + (y - from.getY()) * w, from.getZ() + (z - from.getZ()) * w);
	}
}
