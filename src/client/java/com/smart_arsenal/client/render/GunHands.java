package com.smart_arsenal.client.render;

import static com.smart_arsenal.client.anim.GunPose.*;

import com.smart_arsenal.client.anim.GunPose;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 1인칭: 총을 쥔 오른손과, 렌즈·스피드로더를 다루는 왼손. */
public final class GunHands {
	/** 손 단위 1 = 몇 블록. */
	public static final float UNIT = 0.120f;
	/** 총의 손잡이 가운데. 자세의 자리는 이 점을 가리킨다. */
	public static final float GRIP_Y = -1.42f, GRIP_Z = 1.02f, RAKE = -30f;
	private static final HandDrawer HANDS = new HandDrawer();
	/** 오른손 기준 손끝 자리 (검지·중지·약지·새끼·엄지). 왼손은 x 를 뒤집는다. */
	private static final float[][] PINCH_TIPS = {{-0.62f, 0.22f, -2.06f}, {-0.16f, 0.12f, -2.12f}, {0.06f, -0.34f, -1.96f}, {0.42f, -0.72f, -1.42f}, {-1.02f, -0.26f, -1.72f}};
	private static final float[][] OPEN_TIPS = {{-0.96f, 0.00f, -2.40f}, {-0.28f, 0.08f, -2.56f}, {0.40f, 0.02f, -2.42f}, {1.02f, -0.12f, -2.00f}, {-1.66f, -0.24f, -1.22f}};
	private static final float[][] CUP_TIPS = {{-0.66f, -1.02f, -1.62f}, {-0.22f, -1.10f, -1.68f}, {0.24f, -1.10f, -1.60f}, {0.66f, -1.02f, -1.36f}, {-1.24f, -0.72f, -1.10f}};
	private static final float[][] POINT_TIPS = {{-0.52f, -0.10f, -2.44f}, {-0.10f, -0.16f, -2.50f}, {0.20f, -1.06f, -0.96f}, {0.62f, -1.02f, -0.80f}, {-0.62f, -0.92f, -1.10f}};
	private static final float[][] FIST_TIPS = {{-0.92f, -0.72f, -1.02f}, {-0.36f, -1.10f, -0.92f}, {0.16f, -1.12f, -0.86f}, {0.62f, -1.02f, -0.74f}, {-1.16f, -0.38f, -1.12f}};

	private GunHands() {
	}

	private static float rad(float d) {
		return (float) Math.toRadians(d);
	}

	/** 손(총을 쥔 틀)의 행렬. 단위는 손 단위이고 원점은 총의 원점이다. unit = 손 단위 1 이 바깥 좌표로 얼마인가 */
	public static Matrix4f hold(GunPose p, float unit) {
		return new Matrix4f().translate(p.get(GX), p.get(GY), p.get(GZ)).rotateY(rad(p.get(GYAW))).rotateX(rad(p.get(GPITCH))).rotateZ(rad(p.get(GROLL))).scale(unit).translate(0, -GRIP_Y, -GRIP_Z);
	}

	/** 총의 행렬: 건스핀 중에는 방아쇠 자리를 축으로 돈다. */
	public static Matrix4f gun(GunPose p, float unit) {
		return hold(p, unit).translate(0, -1.34f, -0.24f).rotateX(rad(p.get(TWIRL))).translate(0, 1.34f, 0.24f);
	}

	private static Matrix4f free(GunPose p, float unit) {
		return new Matrix4f().translate(p.get(LX), p.get(LY), p.get(LZ)).rotateY(rad(p.get(LYAW))).rotateX(rad(p.get(LPITCH))).rotateZ(rad(p.get(LROLL))).scale(unit);
	}

	private static Matrix4f attached(GunPose p, float unit) {
		return hold(p, unit).translate(p.get(HX), p.get(HY), p.get(HZ)).rotateY(rad(p.get(HYAW))).rotateX(rad(p.get(HPITCH))).rotateZ(rad(p.get(HROLL)));
	}

	/** 왼손의 행렬. 원점은 손바닥 끝, z- 가 손가락 쪽, y+ 가 손등이다. */
	public static Matrix4f left(GunPose p, float unit) {
		float w = Math.max(0, Math.min(1, p.get(ATTACH)));
		Matrix4f a = free(p, unit), b = attached(p, unit);
		Matrix4f out = w <= 0 ? a : w >= 1 ? b : blend(a, b, w, unit);
		float gone = p.get(LEFT_OUT);
		return gone > 0.001f ? new Matrix4f().translate(-0.30f * gone, -0.42f * gone, 0.10f * gone).mul(out) : out;
	}

	private static Matrix4f blend(Matrix4f a, Matrix4f b, float w, float unit) {
		org.joml.Quaternionf q = a.getNormalizedRotation(new org.joml.Quaternionf()).slerp(b.getNormalizedRotation(new org.joml.Quaternionf()), w);
		return new Matrix4f().translate(a.getTranslation(new Vector3f()).lerp(b.getTranslation(new Vector3f()), w)).rotate(q).scale(unit);
	}

	/** 왼손에 쥔 스피드로더의 자리: 손등이 이쪽을 보게 옆에서 꼭지를 집는다. 꽂히는 순간 실린더의 자리와 포개진다. */
	public static Matrix4f heldLoader(Matrix4f left) {
		return new Matrix4f(left).translate(0.25f, -0.65f, -2.05f).rotateX(rad(-90));
	}

	/** @param view 카메라 좌표계 → 버퍼. hands = false 면 총만 그린다 (투명 상태) */
	public static void draw(Painter painter, Matrix4f view, GunPose p, RevolverDrawer.Look look, float lensHeat, boolean slim, boolean hands, float mirror) {
		Matrix4f base = new Matrix4f(view).scale(mirror, 1, 1);
		RevolverDrawer.draw(painter, new Matrix4f(base).mul(gun(p, UNIT)), look, true);
		leftSide(painter, base, p, look, lensHeat, slim, hands, mirror);
		if (hands) {
			right(painter, base, p, slim, mirror);
		}
	}

	/** 총 없이 왼손과 렌즈만. */
	public static void lensOnly(Painter painter, Matrix4f base, GunPose p, RevolverDrawer.Look look, float lensHeat, boolean slim, boolean hands, float mirror) {
		leftSide(painter, base, p, look, lensHeat, slim, hands, mirror);
	}

	private static void leftSide(Painter painter, Matrix4f base, GunPose p, RevolverDrawer.Look look, float lensHeat, boolean slim, boolean hands, float mirror) {
		Matrix4f left = left(p, UNIT);
		boolean shown = p.get(LEFT_OUT) < 0.97f;
		if (shown && p.get(HOLD) > 0.5f) {
			RevolverDrawer.loader(painter, new Matrix4f(base).mul(heldLoader(left)), look, RevolverMesh.fine(), look.loader > -1.5f);
		}
		if (shown && p.get(LENS) > 0.5f) {
			// 검지 끝에 콘택트렌즈를 올려 눈으로 가져온다. 오목한 쪽이 이쪽을 본다
			GearMesh.drawLens(painter, new Matrix4f(base).mul(left).translate(0.30f, 0.10f, -2.95f).rotateX(rad(-62)).scale(0.62f), look.theme, 0.9f, lensHeat, look.time);
		}
		if (shown && p.get(CORE) > 0.5f) {
			GearMesh.drawCore(painter, new Matrix4f(base).mul(left).translate(0.25f, -0.35f, -2.05f).rotateX(rad(-90)).scale(0.42f), Math.max(1, look.coreType), look.core, 1);
		}
		if (hands && shown) {
			leftHand(painter, base, left, p, slim, mirror);
		}
	}

	private static void right(Painter painter, Matrix4f base, GunPose p, boolean slim, float mirror) {
		// 손은 누운 손잡이를 따라 기운 좌표계에서 쥔다: 원점이 손잡이 가운데, y 가 손잡이 축
		Matrix4f lean = new Matrix4f().translate(0, GRIP_Y, GRIP_Z).rotateX(rad(RAKE)), toLocal = new Matrix4f(lean).invert(), hold = hold(p, UNIT).mul(lean), back = new Matrix4f(hold).invert();
		float width = (slim ? 3f : 4f) * HandDrawer.PX, relax = p.get(RELAX), pull = p.get(TRIGGER);
		// 팔꿈치는 화면 오른쪽 아래에 있다. 총이 돌아가도 팔은 그쪽에서 나온다
		Vector3f elbow = back.transformPosition(new Vector3f(0.52f + 0.25f * p.get(GX), -0.98f + 0.30f * p.get(GY), 0.42f));
		Vector3f end = new Vector3f(0.13f, 0.08f, 0.52f), away = new Vector3f(elbow).sub(end).normalize();
		// 손목은 팔과 총열 방향 사이의 중간 각도로 꺾인다
		away.lerp(toLocal.transformDirection(new Vector3f(0.12f, -0.20f, 1f)).normalize(), 0.45f).normalize();
		Vector3f across = new Vector3f(1, 0, 0);
		across.fma(-across.dot(away), away).normalize();
		Vector3f up = new Vector3f(away).cross(across).normalize();
		int side = mirror > 0 ? 0 : 1;
		HANDS.begin();
		HANDS.forearm(end, away, across, up, width, side, slim, false);
		HANDS.forearm(end, away, across, up, width, side, slim, true);
		float edge = 0.13f + width / 2 - 0.12f;
		for (int i = 0; i < 5; i++) {
			if (i == HandDrawer.THUMB) {
				HANDS.finger(new Vector3f(-0.46f, 0.62f, 0.42f), new Vector3f(-0.33f, 0.84f - 0.1f * relax, -0.42f), new Vector3f(-1f, 0.5f, 0f), 0.60f, 0.54f, 0.215f, i, side, slim);
			} else if (i == HandDrawer.INDEX) {
				Vector3f tip = toLocal.transformPosition(new Vector3f(0.09f, -1.36f, -0.40f + 0.09f * pull));
				HANDS.finger(new Vector3f(edge, 0.60f, 0.40f), tip, new Vector3f(1f, 0.25f, -0.35f), 0.98f, 0.84f, 0.185f, i, side, slim);
			} else {
				float y = 0.56f - 0.38f * i;
				Vector3f tip = new Vector3f(-0.24f, y - 0.03f, -0.50f), open = new Vector3f(0.75f, y - 0.10f, -0.95f + 0.12f * i);
				HANDS.finger(new Vector3f(edge, y + 0.05f, 0.42f), tip.lerp(open, relax), new Vector3f(1f, 0f, -0.75f), i == HandDrawer.PINKY ? 0.70f : 0.80f, i == HandDrawer.PINKY ? 0.62f : 0.74f, i == HandDrawer.PINKY ? 0.185f : 0.205f, i, side, slim);
			}
		}
		HANDS.end(painter, new Matrix4f(base).mul(hold));
	}

	private static void leftHand(Painter painter, Matrix4f base, Matrix4f frame, GunPose p, boolean slim, float mirror) {
		float width = (slim ? 3f : 4f) * HandDrawer.PX, pinch = p.get(PINCH), open = p.get(OPEN), cup = p.get(CUP), point = p.get(POINT), fist = Math.max(0, 1 - pinch - open - cup - point);
		int side = mirror > 0 ? 1 : 0;
		HANDS.begin();
		Vector3f end = new Vector3f(0, -0.15f, 0.15f);
		// 팔은 언제나 화면 왼쪽 아래의 팔꿈치에서 나온다. 손목이 그 차이만큼 꺾인다
		Vector3f elbow = new Matrix4f(frame).invert().transformPosition(new Vector3f(-0.80f, -0.95f, 0.10f)), away = new Vector3f(elbow).sub(end).normalize().lerp(new Vector3f(0, 0, 1), 0.30f).normalize();
		Vector3f across = new Vector3f(0, 1, 0);
		across.fma(-across.dot(away), away).normalize();
		Vector3f wide = new Vector3f(across).cross(away).normalize();
		HANDS.forearm(end, away, wide, across, width, side, slim, false);
		HANDS.forearm(end, away, wide, across, width, side, slim, true);
		for (int i = 0; i < 5; i++) {
			Vector3f t = new Vector3f();
			add(t, PINCH_TIPS[i], pinch);
			add(t, OPEN_TIPS[i], open);
			add(t, CUP_TIPS[i], cup);
			add(t, POINT_TIPS[i], point);
			add(t, FIST_TIPS[i], fist);
			t.x = -t.x;
			if (i == HandDrawer.THUMB) {
				HANDS.finger(new Vector3f(0.62f * width / 1.6f, -0.46f, 0.30f), t, new Vector3f(1, 0.15f, -0.35f), 1.02f, 0.92f, 0.240f, i, side, slim);
			} else {
				boolean pinky = i == HandDrawer.PINKY;
				HANDS.finger(new Vector3f(-(-0.62f + i * 0.415f) * width / 1.6f, -0.10f, 0.08f), t, new Vector3f(0, 1f - 0.4f * fist, -0.15f - 0.8f * fist), pinky ? 1.05f : 1.24f, pinky ? 0.90f : 1.08f, pinky ? 0.185f : 0.210f, i, side, slim);
			}
		}
		HANDS.end(painter, new Matrix4f(base).mul(frame));
	}

	private static void add(Vector3f t, float[] at, float w) {
		if (w > 0.001f) {
			t.add(at[0] * w, at[1] * w, at[2] * w);
		}
	}
}
