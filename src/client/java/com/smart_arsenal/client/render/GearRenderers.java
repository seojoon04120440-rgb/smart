package com.smart_arsenal.client.render;

import com.smart_arsenal.client.Clock;
import com.smart_arsenal.entity.HomingBulletEntity;
import com.smart_arsenal.entity.PulseFlareEntity;
import com.smart_arsenal.entity.RelayBeaconEntity;
import com.smart_arsenal.entity.ThrownGear;
import com.smart_arsenal.item.Theme;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** 날아가는 탄, 비콘, 플레어의 몸. 궤적과 고리는 WorldFx 가 그린다. */
public final class GearRenderers {
	private static final Identifier TEXTURE = com.smart_arsenal.SmartArsenal.id("textures/entity/gear.png");

	private GearRenderers() {
	}

	public static final class Bullet extends EntityRenderer<HomingBulletEntity> {
		public Bullet(EntityRendererFactory.Context context) {
			super(context);
		}

		@Override
		public void render(HomingBulletEntity bullet, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
			Vec3d v = bullet.getVelocity();
			if (bullet.age < 2 || bullet.echo() || v.lengthSquared() < 1.0e-5) {
				return;
			}
			Matrix4f m = new Matrix4f(matrices.peek().getPositionMatrix()).rotateY((float) Math.atan2(-v.x, -v.z)).rotateX((float) Math.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z))).rotateZ(Clock.now() * 0.9f).scale(0.30f).translate(0, 0, 0.7f);
			RevolverMesh.far().round.draw(new GamePainter(consumers, light, OverlayTexture.DEFAULT_UV, null, false), m, bullet.color(), bullet.color(), 1f, 1f);
		}

		@Override
		public Identifier getTexture(HomingBulletEntity entity) {
			return TEXTURE;
		}
	}

	/** 자리 잡은 뒤 떠서 도는 정도와, 꺼지기 직전의 깜빡임. */
	private static float fade(ThrownGear gear, float tickDelta) {
		float left = gear.life() - gear.settledFor - tickDelta;
		return left > 20 || !gear.settled() ? 1f : 0.35f + 0.65f * Math.abs(MathHelper.sin(left * 0.8f));
	}

	public static final class Beacon extends EntityRenderer<RelayBeaconEntity> {
		public Beacon(EntityRendererFactory.Context context) {
			super(context);
		}

		@Override
		public void render(RelayBeaconEntity beacon, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
			float t = beacon.settled() ? beacon.settledFor + tickDelta : 0, open = MathHelper.clamp(t / 6f, 0, 1), k = open - 1, spread = beacon.settled() ? 1 + 2.2f * k * k * k + 1.2f * k * k : 0;
			Matrix4f m = new Matrix4f(matrices.peek().getPositionMatrix()).translate(0, 0.25f + 0.05f * MathHelper.sin(t * 0.12f) * open, 0);
			if (!beacon.settled()) {
				m.rotateX((beacon.age + tickDelta) * 0.7f).rotateZ((beacon.age + tickDelta) * 0.3f);
			}
			int color = beacon.getOwner() instanceof LivingEntity owner ? Theme.color(owner) : 0x00F0FF;
			GearMesh.drawBeacon(new GamePainter(consumers, light, OverlayTexture.DEFAULT_UV, null, false), m.scale(0.36f), color, spread, t * 5f, fade(beacon, tickDelta));
		}

		@Override
		public Identifier getTexture(RelayBeaconEntity entity) {
			return TEXTURE;
		}
	}

	public static final class Flare extends EntityRenderer<PulseFlareEntity> {
		public Flare(EntityRendererFactory.Context context) {
			super(context);
		}

		@Override
		public void render(PulseFlareEntity flare, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
			float t = flare.settledFor + tickDelta, beat = flare.settled() ? 0.5f + 0.5f * (1 - (t % PulseFlareEntity.PULSE) / PulseFlareEntity.PULSE) : 0.6f;
			Matrix4f m = new Matrix4f(matrices.peek().getPositionMatrix()).translate(0, 0.2f, 0);
			if (!flare.settled()) {
				m.rotateX((flare.age + tickDelta) * 0.6f);
			}
			GearMesh.drawFlare(new GamePainter(consumers, light, OverlayTexture.DEFAULT_UV, null, false), m.rotateY(t * 0.1f).scale(0.32f), 0xFF8A2B, beat * fade(flare, tickDelta));
		}

		@Override
		public Identifier getTexture(PulseFlareEntity entity) {
			return TEXTURE;
		}
	}
}
