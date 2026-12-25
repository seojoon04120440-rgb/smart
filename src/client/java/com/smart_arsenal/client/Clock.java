package com.smart_arsenal.client;

/**
 * 지금 그리는 프레임의 시각 (틱).
 * playerAnimator 는 틱 도중에도 우리를 부르는데, 그때 getTickDelta() 는 지난 프레임의 값이라 시각이 앞뒤로 튄다.
 * 그래서 프레임을 그리기 시작할 때 한 번만 정하고 모두가 같은 값을 쓴다.
 */
public final class Clock {
	private static int ticks;
	private static float frame, delta;

	private Clock() {
	}

	public static float now() {
		return frame;
	}

	/** 이번 프레임의 틱 사이 비율. */
	public static float delta() {
		return delta;
	}

	public static void tick() {
		// 한 시간마다 0 으로 돌아가 정밀도를 지킨다
		ticks = (ticks + 1) % 72000;
	}

	public static void beginFrame(float tickDelta) {
		delta = tickDelta;
		frame = ticks + tickDelta;
	}
}
