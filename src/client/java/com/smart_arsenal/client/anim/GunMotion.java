package com.smart_arsenal.client.anim;

import java.util.ArrayList;
import java.util.List;

/** 동작 하나. 핵심 자세 여러 장을 시간순으로 놓으면 바뀌는 채널만 부드러운 곡선으로 잇는다. at 은 0~1 이고, 길이는 재생할 때 정한다. */
public final class GunMotion {
	/** 기준 길이(틱). */
	public final float ticks;
	private final List<Key> hands = new ArrayList<>(), body = new ArrayList<>();
	private Curve[] handCurves, bodyCurves;

	private record Key(float at, GunPose pose) {
	}

	/** 앞 키를 이어받아 고칠 곳만 적는다. */
	public interface Edit {
		void apply(GunPose pose);
	}

	public GunMotion(float ticks) {
		this.ticks = ticks;
		hands.add(new Key(0, GunPose.hands()));
		body.add(new Key(0, GunPose.body().set(GunPose.STANCE, 1)));
	}

	/** 시작 자세를 바꾼다 (꺼내기처럼 기본 자세에서 출발하지 않는 동작). */
	public GunMotion from(Edit hand, Edit whole) {
		hand.apply(hands.get(0).pose);
		whole.apply(body.get(0).pose);
		return this;
	}

	public GunMotion hand(float at, Edit edit) {
		return add(hands, at, edit);
	}

	public GunMotion body(float at, Edit edit) {
		return add(body, at, edit);
	}

	private GunMotion add(List<Key> keys, float at, Edit edit) {
		GunPose pose = keys.get(keys.size() - 1).pose.copy();
		edit.apply(pose);
		keys.add(new Key(at, pose));
		return this;
	}

	/** 기본 자세로 돌아오며 끝난다. 돌던 것은 되감지 않는다. */
	public GunMotion done() {
		for (List<Key> keys : List.of(hands, body)) {
			GunPose last = keys.get(keys.size() - 1).pose, end = keys == hands ? GunPose.hands() : GunPose.body().set(GunPose.STANCE, 1);
			end.set(GunPose.TWIRL, last.get(GunPose.TWIRL)).set(GunPose.SPIN, last.get(GunPose.SPIN)).set(GunPose.LOADER, last.get(GunPose.LOADER));
			keys.add(new Key(1, end));
		}
		handCurves = curves(hands);
		bodyCurves = curves(body);
		return this;
	}

	private static Curve[] curves(List<Key> keys) {
		Curve[] out = new Curve[GunPose.COUNT];
		for (int c = 0; c < GunPose.COUNT; c++) {
			float[] flat = new float[keys.size() * 2];
			for (int i = 0; i < keys.size(); i++) {
				flat[i * 2] = keys.get(i).at;
				flat[i * 2 + 1] = keys.get(i).pose.v[c];
			}
			out[c] = Curve.of(flat);
		}
		return out;
	}

	public GunPose hands(float p) {
		return sample(handCurves, p);
	}

	public GunPose body(float p) {
		return sample(bodyCurves, p);
	}

	private static GunPose sample(Curve[] curves, float p) {
		GunPose pose = new GunPose();
		for (int c = 0; c < GunPose.COUNT; c++) {
			pose.v[c] = curves[c].at(p);
		}
		return pose;
	}
}
