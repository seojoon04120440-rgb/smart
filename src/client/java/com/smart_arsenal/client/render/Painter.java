package com.smart_arsenal.client.render;

import org.joml.Matrix4f;

/**
 * 메시를 그리는 창구. 게임에서는 버퍼로 보내고, tools/Preview*.java 에서는 그림 파일로 그린다.
 * 같은 모델·자세 코드를 게임 밖에서 그대로 확인하기 위한 것이라 *Mesh, *Drawer, Forge, GunHands 는 마인크래프트 클래스를 쓰지 않는다.
 */
public interface Painter {
	enum Texture {
		/** 재질 그림판. */
		GEAR,
		/** 플레이어 스킨. */
		SKIN,
		/** 금속 반사: 법선으로 고르는 반사 그림을 빛으로 더한다. */
		STEEL,
		/** 스스로 빛나는 면. 색은 tint, 세기는 power. 빛으로 더한다. */
		LIGHT
	}

	/**
	 * @param tint  0xRRGGBB, 정점 색에 곱한다
	 * @param power STEEL 과 LIGHT 의 세기. GEAR 에서는 0 보다 크면 그만큼 스스로 밝다
	 */
	void draw(Mesh mesh, Matrix4f matrix, Texture texture, int tint, float power);
}
