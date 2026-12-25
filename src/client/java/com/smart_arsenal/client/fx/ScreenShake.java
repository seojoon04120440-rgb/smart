package com.smart_arsenal.client.fx;

import com.smart_arsenal.client.ClientConfig;
import com.smart_arsenal.client.Clock;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** 발사와 폭발의 짧은 흔들림. 화면만 흔들리고 조준은 그대로다. */
public final class ScreenShake {
	private static float amount, previous, kick, kickBefore;

	private ScreenShake() {
	}

	public static void add(float strength) {
		amount = Math.min(1.4f, Math.max(amount, strength * ClientConfig.INSTANCE.shake));
	}

	/** 총구가 튀는 만큼 화면이 위로 젖혀졌다 돌아온다. */
	public static void kick(float degrees) {
		kick = Math.min(5f, kick + degrees * ClientConfig.INSTANCE.shake);
	}

	public static void tick() {
		previous = amount;
		amount = amount < 0.02f ? 0f : amount * 0.66f;
		kickBefore = kick;
		kick = kick < 0.02f ? 0f : kick * 0.58f;
	}

	public static void apply(MatrixStack matrices, float tickDelta) {
		float a = MathHelper.lerp(tickDelta, previous, amount), k = MathHelper.lerp(tickDelta, kickBefore, kick), t = Clock.now();
		if (k > 0.01f) {
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-k));
		}
		if (a > 0.01f) {
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(t * 3.7f) * a * 1.1f));
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.sin(t * 4.9f + 1f) * a * 0.8f));
		}
	}
}
