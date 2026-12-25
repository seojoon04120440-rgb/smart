package com.smart_arsenal.combat;

import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/**
 * 유도탄이 그리는 3차 베지어 곡선. 화면의 예상 궤적과 서버의 실제 탄이 이 식 하나를 함께 쓴다.
 * 끝점은 움직이는 대상이라서, 두 번째 조절점은 끝점에서 떨어진 정도(tail)로 적어 둔다.
 */
public record BezierPath(Vec3d from, Vec3d lead, Vec3d tail) {
	private static final double[] TURNS = {0, 40, -40, 85, -85, 130, -130, 180};
	private static final double[] SPREADS = {1, 0.45, 1.6};

	public Vec3d at(Vec3d aim, double t) {
		double k = 1 - t, a = k * k * k, b = 3 * k * k * t, c = 3 * k * t * t, d = t * t * t;
		Vec3d p1 = from.add(lead), p2 = aim.add(tail);
		return new Vec3d(a * from.x + b * p1.x + c * p2.x + d * aim.x, a * from.y + b * p1.y + c * p2.y + d * aim.y, a * from.z + b * p1.z + c * p2.z + d * aim.z);
	}

	/** 천천히 떠나 빨라지며 꽂힌다. */
	public static double ease(double s) {
		return s <= 0 ? 0 : s >= 1 ? 1 : 0.45 * s + 0.55 * s * s;
	}

	public static Vec3d side(Vec3d forward, double degrees) {
		Vec3d right = Math.abs(forward.y) > 0.98 ? new Vec3d(1, 0, 0) : forward.crossProduct(new Vec3d(0, 1, 0)).normalize(), up = right.crossProduct(forward).normalize();
		double a = Math.toRadians(degrees);
		return right.multiply(Math.cos(a)).add(up.multiply(Math.sin(a)));
	}

	/** 총구의 월드 위치. 화면의 총과 비슷한 자리에서 나간다. */
	public static Vec3d muzzle(Vec3d eye, Vec3d look) {
		return eye.add(look.multiply(0.95)).add(side(look, -35).multiply(0.24));
	}

	/**
	 * 슬롯마다 다른 방향으로 부푸는 길을 고른다. 벽에 걸리면 부푸는 방향과 크기를 바꿔 가며 뚫린 길을 찾는다.
	 *
	 * @param through 벽을 뚫는 탄이면 막힌 길도 그대로 쓴다
	 */
	public static BezierPath plan(World world, Entity shooter, Vec3d from, Vec3d look, Vec3d aim, int slot, int total, boolean through) {
		Vec3d to = aim.subtract(from);
		double distance = Math.max(0.5, to.length());
		Vec3d dir = to.multiply(1 / distance);
		// 짝수는 오른쪽 위, 홀수는 왼쪽 위로 번갈아 부채처럼 벌어진다
		int pair = slot / 2;
		double base = slot % 2 == 0 ? 18 + pair * 34 : 162 - pair * 34, spread = Math.max(0.5, Math.min(5.5, distance * (total <= 1 ? 0.12 : 0.24)));
		BezierPath first = null;
		for (double k : SPREADS) {
			for (double turn : TURNS) {
				Vec3d out = side(dir, base + turn).multiply(spread * k);
				BezierPath path = new BezierPath(from, look.multiply(distance * 0.30).add(out), dir.multiply(-distance * 0.20).add(out.multiply(0.55)));
				if (first == null) {
					first = path;
				}
				if (through || path.clear(world, shooter, aim)) {
					return path;
				}
			}
		}
		BezierPath straight = new BezierPath(from, to.multiply(1 / 3.0), to.multiply(-1 / 3.0));
		return straight.clear(world, shooter, aim) ? straight : first;
	}

	private boolean clear(World world, Entity shooter, Vec3d aim) {
		Vec3d last = from;
		for (int i = 1; i <= 7; i++) {
			// 마지막 토막은 대상 앞에서 멈춘다. 대상이 벽에 붙어 있어도 막힌 것으로 치지 않는다
			Vec3d next = at(aim, i == 7 ? 0.96 : i / 7.0);
			if (world.raycast(new RaycastContext(last, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, shooter)).getType() != HitResult.Type.MISS) {
				return false;
			}
			last = next;
		}
		return true;
	}
}
