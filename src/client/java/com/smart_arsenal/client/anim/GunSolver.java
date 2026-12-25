package com.smart_arsenal.client.anim;

import static com.smart_arsenal.client.anim.GunPose.*;

import com.smart_arsenal.client.render.GunHands;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 3인칭: 자세 → 몸 부위의 각도와 총의 자리. 총의 자리만 정하면 두 팔이 그 자리까지 뻗는다. */
public final class GunSolver {
	/** 손 단위 1 = 몇 픽셀. */
	public static final float UNIT = 1.75f;

	public final float[] torso = new float[3], right = new float[6], left = new float[6], rightLeg = new float[3], leftLeg = new float[3], body = new float[6];
	/** 장면(목 기준 픽셀, y 위) → 모델 좌표(픽셀, y 아래). */
	public final Matrix4f scene = new Matrix4f();
	/** 총과 왼손 (장면 좌표). */
	public final Matrix4f gun = new Matrix4f(), leftHand = new Matrix4f();

	/** @param pitch 머리 상하 각(라디안, 아래가 +), yaw 머리와 몸의 각도 차(라디안). 조준할 때 총이 시선을 따라간다 */
	public GunSolver solve(GunPose p, float crouch, float pitch, float yaw) {
		float[] v = p.v;
		float follow = v[FOLLOW], look = Math.max(-1.25f, Math.min(1.25f, pitch)) * follow, turn = Math.max(-0.9f, Math.min(0.9f, yaw)) * follow;
		torso[0] = v[TORSO_PITCH] + 0.5f * crouch;
		torso[1] = v[TORSO_YAW] + turn * 0.45f;
		torso[2] = v[TORSO_ROLL];
		Matrix4f twist = new Matrix4f().rotateZ(torso[2]).rotateY(torso[1]);
		float shoulderY = 2f + 3.2f * crouch;
		Vector3f rs = twist.transformPosition(new Vector3f(-5f, shoulderY, 0f)), ls = twist.transformPosition(new Vector3f(5f, shoulderY, 0f));
		// 시선의 위아래는 어깨 높이를 축으로 총을 들어 올리고 내린다
		scene.identity().rotateY(turn).translate(0, shoulderY, 0).rotateX(look).translate(0, -shoulderY, 0).translate(0, 3.2f * crouch, -1.2f * crouch).rotateZ((float) Math.PI);
		gun.set(GunHands.gun(p, UNIT));
		Vector3f grip = scene.transformPosition(GunHands.hold(p, UNIT).transformPosition(new Vector3f(0.1f, GunHands.GRIP_Y, GunHands.GRIP_Z + 0.2f)));
		aim(right, rs, grip, 1f);
		Vector3f hand = new Vector3f(v[LX], v[LY], v[LZ]);
		if (v[ATTACH] > 0.001f) {
			hand.lerp(GunHands.hold(p, UNIT).transformPosition(new Vector3f(-0.75f, GunHands.GRIP_Y - 0.05f, 0.35f)), v[ATTACH]);
		}
		leftHand.identity().translate(hand);
		aim(left, ls, scene.transformPosition(hand), -1f);
		float stance = v[STANCE], step = v[STEP];
		rightLeg[0] = 0.05f * stance + 0.20f * step;
		leftLeg[0] = -0.07f * stance - 0.20f * step;
		rightLeg[1] = 0.16f * stance;
		leftLeg[1] = -0.10f * stance;
		rightLeg[2] = 0.05f * stance + 0.05f * Math.abs(step);
		leftLeg[2] = -0.05f * stance - 0.05f * Math.abs(step);
		body[1] = v[LIFT];
		body[3] = (float) Math.toRadians(-v[LEAN]);
		return this;
	}

	/** 어깨에서 목표까지 팔을 뻗는다. 팔 상자의 중심선이 어깨 축에서 1픽셀 바깥이라 그만큼 보정한다. */
	private static void aim(float[] out, Vector3f shoulder, Vector3f target, float side) {
		float dx = target.x - shoulder.x + side * 0.9f, dy = target.y - shoulder.y, dz = target.z - shoulder.z;
		float length = (float) Math.max(1.0e-3, Math.sqrt(dx * dx + dy * dy + dz * dz));
		// 멀리 뻗을 때 어깨가 앞으로 최대 2픽셀 따라 나간다
		float push = Math.max(0f, Math.min(2f, (length - 10.5f) * 0.7f));
		out[0] = shoulder.x + dx / length * push * 0.5f;
		out[1] = shoulder.y + dy / length * push * 0.5f;
		out[2] = shoulder.z + dz / length * push;
		out[3] = -(float) Math.acos(Math.max(-1f, Math.min(1f, dy / length)));
		out[4] = (float) Math.atan2(-dx, -dz);
		out[5] = 0f;
	}
}
