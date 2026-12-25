package com.smart_arsenal.client.fx;

import com.smart_arsenal.ArsenalConfig;
import com.smart_arsenal.client.ClientConfig;
import com.smart_arsenal.client.ClientState;
import com.smart_arsenal.client.Clock;
import com.smart_arsenal.client.hud.Projector;
import com.smart_arsenal.client.render.GamePainter;
import com.smart_arsenal.client.render.GunFirstPerson;
import com.smart_arsenal.client.render.RevolverDrawer;
import com.smart_arsenal.client.render.RevolverMesh;
import com.smart_arsenal.combat.Arsenal;
import com.smart_arsenal.combat.BezierPath;
import com.smart_arsenal.combat.WeakPoint;
import com.smart_arsenal.entity.HomingBulletEntity;
import com.smart_arsenal.entity.RelayBeaconEntity;
import com.smart_arsenal.entity.ThrownGear;
import com.smart_arsenal.item.ScanMode;
import com.smart_arsenal.item.Theme;
import com.smart_arsenal.network.Net;
import com.smart_arsenal.progress.Protocol;
import com.smart_arsenal.registry.ModSounds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 월드 공간의 빛: 탄 궤적, 예상 곡선, 약점 마커, 벽 너머 핑, 불꽃, 감전 줄기, 비콘의 공명 레인, 튀는 탄피. */
public final class WorldFx {
	private record Point(Vec3d pos, float at) {
	}

	private static final class Trail {
		final Deque<Point> points = new ArrayDeque<>();
		int color;
		float width;
		boolean echo;
		/** 보이는 총구와 판정 총구의 차이. 처음 몇 점에서 사라진다. */
		Vec3d shift = Vec3d.ZERO;
		int count;
	}

	private record Beam(Vec3d a, Vec3d b, int color, float at, float life, float width) {
	}

	private static final class Spark {
		Vec3d pos, before, vel;
		int color;
		float life, age, width;
	}

	/** 총구에서 피어오르는 옅은 연기. */
	private static final class Puff {
		Vec3d pos, before, vel;
		float age, life, size;
	}

	private record Ring(Vec3d pos, Vec3d normal, int color, float from, float to, float at, float life, float width) {
	}

	private record Ghost(Vec3d feet, float width, float height, float at, float delay) {
	}

	private record Bolt(List<Vec3d> points, float at, int seed) {
	}

	private static final class Casing {
		Vec3d pos, before, vel;
		float spin, turn, age;
		boolean rang;
	}

	private record Preview(BezierPath path, float at) {
	}

	private static final Map<Integer, Trail> TRAILS = new HashMap<>();
	private static final List<Beam> BEAMS = new ArrayList<>();
	private static final List<Spark> SPARKS = new ArrayList<>();
	private static final List<Puff> PUFFS = new ArrayList<>();
	private static final List<Ring> RINGS = new ArrayList<>();
	private static final List<Ghost> GHOSTS = new ArrayList<>();
	private static final List<Bolt> BOLTS = new ArrayList<>();
	private static final List<Casing> CASINGS = new ArrayList<>();
	private static final Map<Integer, Preview> PREVIEWS = new HashMap<>();
	private static final float TRAIL_LIFE = 8f;

	private WorldFx() {
	}

	public static void clear() {
		TRAILS.clear();
		BEAMS.clear();
		SPARKS.clear();
		RINGS.clear();
		PUFFS.clear();
		GHOSTS.clear();
		BOLTS.clear();
		CASINGS.clear();
		PREVIEWS.clear();
	}

	// ---- 넣기 --------------------------------------------------------------------

	private static int curves;

	/** 스마트 탄: 길 전체를 한 번에 받아, 시간에 맞춰 총구에서 대상까지 그려 나간다. */
	public static void curve(AbstractClientPlayerEntity player, List<Vec3d> points, float ticks, int color, float width) {
		if (points.size() < 2) {
			return;
		}
		Trail t = new Trail();
		t.width = width;
		t.color = color;
		Vec3d shift = muzzle(player).subtract(points.get(0));
		float now = Clock.now();
		int n = points.size() - 1;
		for (int i = 0; i <= n; i++) {
			double k = Math.max(0, 1 - i / (double) n);
			t.points.add(new Point(points.get(i).add(shift.multiply(k * k)), now + ticks * i / n));
		}
		TRAILS.put(--curves, t);
	}

	/** 유도탄이 이번 틱에 지나간 점들. */
	public static void flown(HomingBulletEntity bullet, List<Vec3d> points) {
		if (bullet.drawn()) {
			return;
		}
		Trail trail = TRAILS.computeIfAbsent(bullet.getId(), id -> {
			Trail t = new Trail();
			t.width = bullet.echo() ? 0.030f : bullet.full() ? 0.075f : 0.052f;
			t.echo = bullet.echo();
			if (bullet.getOwner() instanceof AbstractClientPlayerEntity owner) {
				Vec3d from = new Vec3d(bullet.prevX, bullet.prevY, bullet.prevZ);
				t.shift = muzzle(owner).subtract(from);
				t.points.add(new Point(from.add(t.shift), Clock.now()));
			}
			return t;
		});
		trail.color = bullet.color();
		float now = Clock.now();
		for (int i = 0; i < points.size(); i++) {
			float k = Math.max(0, 1 - ++trail.count / 14f);
			trail.points.add(new Point(points.get(i).add(trail.shift.multiply(k * k)), now + (i - points.size() + 1) / (float) points.size() + 1));
		}
		while (trail.points.size() > 60) {
			trail.points.removeFirst();
		}
	}

	/** 지금 화면에 보이는 총구의 월드 위치. */
	public static Vec3d muzzle(AbstractClientPlayerEntity player) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (player == client.player && client.options.getPerspective().isFirstPerson()) {
			Vector3f v = GunFirstPerson.muzzle(player);
			// 손은 70도로 그려지므로 월드의 시야각에 맞춰 옆으로 옮긴다
			float k = Projector.tanY() / 0.7002f;
			Camera c = client.gameRenderer.getCamera();
			Vector3f f = new Vector3f(c.getHorizontalPlane()), u = new Vector3f(c.getVerticalPlane()), l = new Vector3f(c.getDiagonalPlane());
			Vector3f d = f.mul(-v.z).fma(v.y * k, u).fma(-v.x * k, l);
			return c.getPos().add(d.x, d.y, d.z);
		}
		return BezierPath.muzzle(player.getCameraPosVec(Clock.delta()), player.getRotationVec(Clock.delta()));
	}

	public static void beam(Vec3d a, Vec3d b, int color, float life, float width) {
		if (BEAMS.size() < 120) {
			BEAMS.add(new Beam(a, b, color, Clock.now(), life, width));
		}
	}

	public static void ring(Vec3d pos, Vec3d normal, int color, float from, float to, float life, float width) {
		if (RINGS.size() < 120) {
			RINGS.add(new Ring(pos, normal, color, from, to, Clock.now(), life, width));
		}
	}

	/** dir 쪽으로 퍼지는 불꽃 줄기. */
	public static void sparks(Vec3d pos, Vec3d dir, int color, int count, double speed, double spread) {
		count = Math.round(count * ClientConfig.INSTANCE.effects);
		for (int i = 0; i < count && SPARKS.size() < 500; i++) {
			Spark s = new Spark();
			s.pos = s.before = pos;
			s.vel = dir.multiply(speed * (0.4 + Math.random())).add((Math.random() - 0.5) * spread, (Math.random() - 0.3) * spread, (Math.random() - 0.5) * spread);
			s.color = Math.random() < 0.35 ? 0xFFFFFF : color;
			s.life = 5 + (float) Math.random() * 7;
			s.width = 0.010f + 0.012f * (float) Math.random();
			SPARKS.add(s);
		}
	}

	public static void bolt(List<Vec3d> points) {
		BOLTS.add(new Bolt(points, Clock.now(), (int) (Math.random() * 10000)));
	}

	public static void ping(Vec3d eye, List<Vec3d> data) {
		for (int i = 0; i + 1 < data.size() && GHOSTS.size() < 200; i += 2) {
			Vec3d size = data.get(i + 1).subtract(eye);
			// 멀리 있는 것일수록 파동이 늦게 닿는다
			GHOSTS.add(new Ghost(data.get(i), (float) size.x, (float) size.y, Clock.now(), (float) data.get(i).distanceTo(eye) / 5f));
		}
	}

	/** 열린 실린더에서 탄피가 쏟아진다. */
	public static void casings(AbstractClientPlayerEntity player, int count) {
		Vec3d look = player.getRotationVec(1), right = BezierPath.side(look, 0), at = player.getEyePos().add(look.multiply(0.55)).add(right.multiply(0.12)).add(0, -0.35, 0);
		for (int i = 0; i < count && CASINGS.size() < 60; i++) {
			Casing c = new Casing();
			c.pos = c.before = at.add((Math.random() - 0.5) * 0.10, (Math.random() - 0.5) * 0.06, (Math.random() - 0.5) * 0.10);
			c.vel = right.multiply(-0.02 - Math.random() * 0.04).add(look.multiply(-0.02 + Math.random() * 0.03)).add(0, -0.02 - Math.random() * 0.03, 0).add(player.getVelocity().multiply(0.8));
			c.spin = (float) (Math.random() - 0.5) * 60;
			c.turn = (float) Math.random() * 360;
			CASINGS.add(c);
		}
	}

	// ---- 매 틱 --------------------------------------------------------------------

	public static void puff(Vec3d pos, Vec3d vel) {
		if (PUFFS.size() < 90 && Math.random() < ClientConfig.INSTANCE.effects) {
			Puff p = new Puff();
			p.pos = p.before = pos;
			p.vel = vel;
			p.life = 11 + (float) Math.random() * 9;
			p.size = 0.05f + 0.05f * (float) Math.random();
			PUFFS.add(p);
		}
	}

	public static void tick(MinecraftClient client) {
		PUFFS.removeIf(p -> {
			p.before = p.pos;
			p.pos = p.pos.add(p.vel);
			p.vel = p.vel.multiply(0.88).add(0, 0.0012, 0);
			return ++p.age > p.life;
		});
		float now = Clock.now();
		TRAILS.values().removeIf(t -> {
			while (!t.points.isEmpty() && (now - t.points.peekFirst().at > TRAIL_LIFE || now < t.points.peekFirst().at - 100)) {
				t.points.removeFirst();
			}
			return t.points.isEmpty();
		});
		BEAMS.removeIf(b -> now - b.at > b.life || now < b.at);
		RINGS.removeIf(r -> now - r.at > r.life || now < r.at);
		GHOSTS.removeIf(g -> now - g.at > 30 + g.delay || now < g.at);
		BOLTS.removeIf(b -> now - b.at > 9 || now < b.at);
		SPARKS.removeIf(s -> {
			s.before = s.pos;
			s.pos = s.pos.add(s.vel);
			s.vel = s.vel.multiply(0.86).add(0, -0.035, 0);
			return ++s.age > s.life;
		});
		for (Iterator<Casing> it = CASINGS.iterator(); it.hasNext();) {
			Casing c = it.next();
			c.before = c.pos;
			c.vel = c.vel.add(0, -0.045, 0);
			Vec3d next = c.pos.add(c.vel);
			HitResult hit = client.world.raycast(new RaycastContext(c.pos, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, client.player));
			if (hit.getType() != HitResult.Type.MISS) {
				if (!c.rang) {
					c.rang = true;
					client.world.playSound(c.pos.x, c.pos.y, c.pos.z, net.minecraft.sound.SoundEvents.BLOCK_CHAIN_STEP, SoundCategory.PLAYERS, 0.25f, 1.7f + (float) Math.random() * 0.3f, false);
				}
				c.vel = new Vec3d(c.vel.x * 0.5, Math.abs(c.vel.y) * 0.32, c.vel.z * 0.5);
				c.spin *= 0.4f;
				next = hit.getPos().add(0, 0.02, 0);
			}
			c.pos = next;
			c.turn += c.spin;
			if (++c.age > 50) {
				it.remove();
			}
		}
		if (!ClientState.locking && ClientState.next < 0) {
			PREVIEWS.clear();
		}
	}

	// ---- 그리기 -------------------------------------------------------------------

	public static void render(WorldRenderContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		VertexConsumerProvider consumers = context.consumers();
		if (consumers == null || client.player == null) {
			return;
		}
		Matrix4f view = context.matrixStack().peek().getPositionMatrix();
		Vec3d cam = context.camera().getPos();
		casings(client, consumers, view, cam);
		for (boolean base : new boolean[] {true, false}) {
			Glow g = new Glow(consumers.getBuffer(base ? FxLayers.COLOR : FxLayers.GLOW), view, base);
			if (base) {
				puffs(g, cam, client);
			}
			trails(g, cam);
			beams(g, cam);
			sparks(g, cam);
			rings(g, cam);
			bolts(g, cam);
			lanes(g, cam, client);
			if (ClientState.linked()) {
				weakPoints(g, cam, client);
			}
			if ((ClientState.locking || ClientState.linked() && ClientState.next >= 0) && ClientConfig.INSTANCE.pathPreview) {
				previews(g, cam, client.player);
			}
		}
		if (!GHOSTS.isEmpty() || ClientState.LOCKS.stream().anyMatch(l -> l.is(Net.HIDDEN))) {
			for (boolean base : new boolean[] {true, false}) {
				Glow g = new Glow(consumers.getBuffer(base ? FxLayers.COLOR_XRAY : FxLayers.GLOW_XRAY), view, base);
				ghosts(g, cam);
				for (ClientState.Lock l : ClientState.LOCKS) {
					Entity e = l.is(Net.HIDDEN) ? client.world.getEntityById(l.entity) : null;
					if (e != null) {
						hologram(g, e.getLerpedPos(Clock.delta()).subtract(cam).toVector3f(), e.getWidth(), e.getHeight(), ClientState.color(), 0.55f, Clock.now());
					}
				}
			}
		}
	}

	private static Vector3f rel(Vec3d p, Vec3d cam) {
		return new Vector3f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
	}

	private static void trails(Glow g, Vec3d cam) {
		float now = Clock.now();
		for (Trail t : TRAILS.values()) {
			Point last = null;
			Vector3f before = null;
			for (Point p : t.points) {
				if (p.at > now + 0.02f) {
					// 아직 지나지 않은 자리: 마지막 점과의 사이까지만 잇는다
					if (last != null && last.at < now) {
						Vec3d head = last.pos.lerp(p.pos, (now - last.at) / Math.max(1.0e-3f, p.at - last.at));
						segment(g, before, rel(head, cam), t, now - last.at, 0);
						head(g, rel(head, cam), t);
					}
					last = null;
					break;
				}
				Vector3f at = rel(p.pos, cam);
				if (last != null) {
					segment(g, before, at, t, now - last.at, now - p.at);
				}
				last = p;
				before = at;
			}
		}
	}

	private static void segment(Glow g, Vector3f a, Vector3f b, Trail t, float ageA, float ageB) {
		float fa = Math.max(0, 1 - ageA / TRAIL_LIFE), fb = Math.max(0, 1 - ageB / TRAIL_LIFE), k = t.echo ? 0.45f : 0.9f;
		g.ribbon(a, b, t.width * (0.35f + 0.65f * fb), t.color, k * fa * fa, k * fb * fb);
		g.ribbon(a, b, t.width * 0.34f * fb, 0xFFFFFF, k * fa * fa * fa, k * fb * fb * fb);
	}

	private static void head(Glow g, Vector3f p, Trail t) {
		star(g, p, t.width * 5.5f, t.color, t.echo ? 0.4f : 0.9f);
		star(g, p, t.width * 2.2f, 0xFFFFFF, t.echo ? 0.4f : 1f);
	}

	private static void puffs(Glow g, Vec3d cam, MinecraftClient client) {
		float d = Clock.delta();
		for (Puff p : PUFFS) {
			Vector3f at = rel(p.before.lerp(p.pos, d), cam);
			float t = Math.min(1, (p.age + d) / p.life), light = 0.22f + 0.78f * client.world.getLightLevel(BlockPos.ofFloored(p.pos)) / 15f;
			int c = Math.round(190 * light);
			// 막 나온 연기는 눈앞을 가리지 않게 옅고 작다
			star(g, at, p.size + 0.30f * (1 - (1 - t) * (1 - t)), c << 16 | c << 8 | Math.min(255, c + 8), 0.34f * Math.min(1, t * 8) * (1 - t));
		}
	}

	/** 카메라를 보는 둥근 빛. */
	private static void star(Glow g, Vector3f p, float r, int color, float alpha) {
		Vector3f d = new Vector3f(p).normalize(), u = Math.abs(d.y) > 0.95f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(d).normalize(), v = new Vector3f(d).cross(u);
		g.ring(p, u, v, 0, r, color, alpha, 0, 10);
	}

	private static void beams(Glow g, Vec3d cam) {
		float now = Clock.now();
		for (Beam b : BEAMS) {
			float t = (now - b.at) / b.life;
			if (t < 0 || t > 1) {
				continue;
			}
			// 뒤쪽부터 앞으로 사라지는 줄기
			float tail = Math.min(1, t * 1.15f), a = (1 - t) * (1 - t);
			Vector3f from = rel(b.a.lerp(b.b, tail * 0.85), cam), to = rel(b.b, cam);
			g.ribbon(from, to, b.width * (1 - 0.5f * t), b.color, 0.15f * a, a);
			g.ribbon(from, to, b.width * 0.35f, 0xFFFFFF, 0.1f * a, a);
		}
	}

	private static void sparks(Glow g, Vec3d cam) {
		float d = Clock.delta();
		for (Spark s : SPARKS) {
			Vec3d p = s.before.lerp(s.pos, d);
			float a = Math.max(0, 1 - (s.age + d) / s.life);
			g.ribbon(rel(p.subtract(s.vel.multiply(0.9)), cam), rel(p, cam), s.width, s.color, 0f, a);
		}
	}

	private static void rings(Glow g, Vec3d cam) {
		float now = Clock.now();
		for (Ring r : RINGS) {
			float t = (now - r.at) / r.life;
			if (t < 0 || t > 1) {
				continue;
			}
			float e = 1 - (1 - t) * (1 - t) * (1 - t), radius = r.from + (r.to - r.from) * e, a = (1 - t) * (1 - t);
			Vector3f c = rel(r.pos, cam), n = r.normal == null ? new Vector3f(c).normalize() : r.normal.toVector3f().normalize();
			Vector3f u = Math.abs(n.y) > 0.95f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(n).normalize(), v = new Vector3f(n).cross(u);
			int steps = Math.max(14, Math.min(64, (int) (radius * 20)));
			g.ring(c, u, v, Math.max(0, radius - r.width), radius, r.color, 0f, 0.9f * a, steps);
			g.ring(c, u, v, radius, radius + r.width * 0.25f, r.color, 0.9f * a, 0f, steps);
		}
	}

	private static void bolts(Glow g, Vec3d cam) {
		float now = Clock.now();
		for (Bolt b : BOLTS) {
			float t = (now - b.at) / 9f, a = 1 - t;
			java.util.Random random = new java.util.Random(b.seed + (int) (now * 0.8f));
			for (int i = 0; i + 1 < b.points.size(); i += 2) {
				Vector3f from = rel(b.points.get(i), cam), to = rel(b.points.get(i + 1), cam), last = from;
				int n = Math.max(4, (int) (from.distance(to) * 3));
				for (int k = 1; k <= n; k++) {
					Vector3f p = new Vector3f(from).lerp(to, k / (float) n);
					if (k < n) {
						p.add((random.nextFloat() - 0.5f) * 0.42f, (random.nextFloat() - 0.5f) * 0.42f, (random.nextFloat() - 0.5f) * 0.42f);
					}
					g.ribbon(last, p, 0.050f, 0x62B4FF, a, a);
					g.ribbon(last, p, 0.016f, 0xFFFFFF, a, a);
					last = p;
				}
			}
		}
	}

	/** 비콘 사이의 공명 레인. */
	private static void lanes(Glow g, Vec3d cam, MinecraftClient client) {
		List<RelayBeaconEntity> found = new ArrayList<>();
		for (Entity e : client.world.getEntities()) {
			if (e instanceof RelayBeaconEntity b && b.settled()) {
				found.add(b);
			}
		}
		float now = Clock.now();
		for (int i = 0; i < found.size(); i++) {
			for (int j = i + 1; j < found.size(); j++) {
				RelayBeaconEntity a = found.get(i), b = found.get(j);
				if (a.getOwner() != b.getOwner() || !RelayBeaconEntity.linked(a, b)) {
					continue;
				}
				int color = a.getOwner() instanceof LivingEntity owner ? Theme.color(owner) : 0x00F0FF;
				Vec3d from = a.middle(), to = b.middle();
				double length = from.distanceTo(to);
				int n = Math.max(6, (int) (length * 2.5));
				Vec3d dir = to.subtract(from).normalize(), u = BezierPath.side(dir, 0), v = BezierPath.side(dir, 90);
				// 두 가닥이 꼬이며 흐르고, 알갱이가 오간다
				for (int s = 0; s < 2; s++) {
					Vector3f last = null;
					for (int k = 0; k <= n; k++) {
						double t = k / (double) n, w = t * length * 1.7 - now * 0.22 + s * Math.PI, r = 0.16 * Math.sin(Math.PI * t);
						Vector3f p = rel(from.lerp(to, t).add(u.multiply(Math.cos(w) * r)).add(v.multiply(Math.sin(w) * r)), cam);
						if (last != null) {
							g.ribbon(last, p, 0.022f, color, 0.55f, 0.55f);
						}
						last = p;
					}
				}
				g.ribbon(rel(from, cam), rel(to, cam), 0.10f, color, 0.14f, 0.14f);
				for (int k = 0; k < 3; k++) {
					star(g, rel(from.lerp(to, (now * 0.03 + k / 3.0) % 1), cam), 0.10f, 0xFFFFFF, 0.8f);
				}
			}
		}
	}

	/** 약점 다이아몬드: 약점 모드이거나 DEADEYE 일 때 모든 적에, 아니면 약점을 노리는 락온에만. */
	private static void weakPoints(Glow g, Vec3d cam, MinecraftClient client) {
		boolean all = ClientState.mode() == ScanMode.WEAKPOINT_CRIT || ClientState.profile.protocol == Protocol.DEADEYE;
		float now = Clock.now(), boot = Math.max(0, Math.min(1, (ClientState.bootProgress() - 0.5f) * 3));
		for (Map.Entry<Integer, Integer> entry : ClientState.SCAN.entrySet()) {
			boolean crit = ClientState.LOCKS.stream().anyMatch(l -> l.entity == entry.getKey() && l.is(Net.CRIT)), aimed = entry.getKey() == ClientState.next;
			crit &= aimed || all;
			if (!crit && !all || (entry.getValue() & 4) == 0 || !(client.world.getEntityById(entry.getKey()) instanceof LivingEntity e) || !e.isAlive()) {
				continue;
			}
			Vector3f p = rel(e.getLerpedPos(Clock.delta()).add(WeakPoint.offset(e)), cam);
			float distance = p.length(), size = Math.max(0.09f, distance * 0.013f) * (crit ? 1.35f : 1f);
			// 얼굴에 파묻히지 않게 카메라 쪽으로 당긴다
			p.fma(-Math.min(distance * 0.5f, e.getWidth() * 0.75f), new Vector3f(p).normalize());
			Vector3f d = new Vector3f(p).normalize(), u = Math.abs(d.y) > 0.95f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(d).normalize(), v = new Vector3f(d).cross(u);
			float turn = crit ? now * 0.10f : 0, a = boot * (crit ? 0.95f : 0.5f);
			diamond(g, p, u, v, size, turn, 0xFF9E00, a);
			if (crit) {
				diamond(g, p, u, v, size * 0.42f, -turn, 0xFFFFFF, a);
			}
		}
	}

	private static void diamond(Glow g, Vector3f c, Vector3f u, Vector3f v, float r, float turn, int color, float a) {
		Vector3f[] p = new Vector3f[4];
		for (int i = 0; i < 4; i++) {
			p[i] = Glow.polar(c, u, v, Math.PI / 2 * i + turn, r);
		}
		for (int i = 0; i < 4; i++) {
			g.ribbon(p[i], p[(i + 1) % 4], r * 0.10f, color, a, a);
		}
	}

	/** 유도 곡선의 예상 길. 실제 탄과 같은 식으로 구한다. */
	private static void previews(Glow g, Vec3d cam, ClientPlayerEntity player) {
		float now = Clock.now();
		int color = ClientState.color(), total = ClientState.LOCKS.size();
		boolean through = ClientState.linked() && ClientState.mode() == ScanMode.WALL_PIERCE;
		Vec3d seen = muzzle(player), eye = player.getCameraPosVec(Clock.delta()), look = player.getRotationVec(Clock.delta());
		for (int i = 0; i < total; i++) {
			ClientState.Lock lock = ClientState.LOCKS.get(i);
			// 평소에는 다음 대상으로 가는 길 하나만, 우클릭 중에는 나눠 쏠 길을 모두 (집중이면 그 하나만) 보인다
			boolean pin = ClientState.LOCKS.stream().anyMatch(l -> l.is(Net.PINNED));
			if (ClientState.linked() && (ClientState.locking ? pin && ClientState.gaze >= ArsenalConfig.PIN_TICKS && !lock.is(Net.PINNED) || i >= 16 || lock.marks == 0 && ClientState.full == 0 && ClientState.LOCKS.stream().anyMatch(l -> l.marks > 0) : lock.entity != ClientState.next)) {
				continue;
			}
			float soft = ClientState.locking ? 1f : 0.45f;
			Entity e = player.getWorld().getEntityById(lock.entity);
			if (e == null) {
				continue;
			}
			Vec3d aim = e.getLerpedPos(Clock.delta()).add(lock.is(Net.CRIT) ? WeakPoint.offset(e) : new Vec3d(0, e.getHeight() * 0.55, 0)), from = BezierPath.muzzle(eye, look);
			Preview cached = PREVIEWS.get(i);
			if (cached == null || now - cached.at > 3 + i * 0.3f || now < cached.at) {
				cached = new Preview(BezierPath.plan(player.getWorld(), player, from, look, aim, ClientState.locking ? i : 0, ClientState.locking ? total : 1, through), now);
				PREVIEWS.put(i, cached);
			}
			BezierPath path = new BezierPath(from, cached.path.lead(), cached.path.tail());
			float grow = Math.min(1, (now - lock.born) / 4f);
			Vec3d shift = seen.subtract(from);
			Vector3f last = null;
			int n = 30;
			for (int k = 0; k <= n; k++) {
				float t = k / (float) n;
				Vector3f p = rel(path.at(aim, t).add(shift.multiply((1 - t) * (1 - t))), cam);
				// 점선이 대상 쪽으로 흐른다. 눈앞에서는 옅게 해 가운데를 가리지 않는다
				float flow = ((t * 9 - now * 0.16f) % 1 + 1) % 1, a = t > grow ? 0 : (flow < 0.55f ? 0.75f : 0.10f) * Math.min(1, Math.max(0, (t - 0.10f) * 3)) * (0.35f + 0.65f * t) * soft;
				if (last != null && a > 0.01f) {
					g.ribbon(last, p, 0.012f + 0.0012f * p.length(), color, a, a);
				}
				last = p;
			}
		}
	}

	private static void ghosts(Glow g, Vec3d cam) {
		float now = Clock.now();
		for (Ghost h : GHOSTS) {
			float t = now - h.at - h.delay;
			if (t >= 0 && t <= 30) {
				hologram(g, rel(h.feet, cam), h.width, h.height, 0xD84BC4, (1 - t / 30) * Math.min(1, t), now);
			}
		}
	}

	/** 벽 너머의 몸: 모서리 브래킷과 위로 훑는 주사선. */
	private static void hologram(Glow g, Vector3f feet, float width, float height, int color, float alpha, float now) {
		float w = width * 0.55f, line = Math.max(0.018f, feet.length() * 0.0016f);
		for (int i = 0; i < 4; i++) {
			float x = i == 0 || i == 3 ? -w : w, z = i < 2 ? -w : w;
			Vector3f low = new Vector3f(feet).add(x, 0, z), high = new Vector3f(low).add(0, height, 0);
			for (int end = 0; end < 2; end++) {
				Vector3f c = end == 0 ? low : high;
				g.ribbon(c, new Vector3f(c).add(0, (end == 0 ? 1 : -1) * height * 0.24f, 0), line, color, alpha, alpha * 0.4f);
				g.ribbon(c, new Vector3f(c).add(-x * 0.55f, 0, 0), line, color, alpha, alpha * 0.4f);
				g.ribbon(c, new Vector3f(c).add(0, 0, -z * 0.55f), line, color, alpha, alpha * 0.4f);
			}
		}
		for (int k = 0; k < 2; k++) {
			float y = height * ((now * 0.03f + k * 0.5f) % 1);
			Vector3f a = new Vector3f(feet).add(-w, y, -w), b = new Vector3f(feet).add(w, y, -w), c = new Vector3f(feet).add(w, y, w), d = new Vector3f(feet).add(-w, y, w);
			g.flat(a, b, c, d, color, 0.32f * alpha, 0.32f * alpha, 0.32f * alpha, 0.32f * alpha);
		}
	}

	private static void casings(MinecraftClient client, VertexConsumerProvider consumers, Matrix4f view, Vec3d cam) {
		for (Casing c : CASINGS) {
			Vec3d p = c.before.lerp(c.pos, Clock.delta());
			int light = WorldRenderer.getLightmapCoordinates(client.world, BlockPos.ofFloored(p));
			Matrix4f m = new Matrix4f(view).translate(rel(p, cam)).rotateY(c.turn * 0.02f).rotateX((float) Math.toRadians(c.turn + c.spin * Clock.delta())).scale(0.10f).translate(0, 0, 0.25f);
			RevolverMesh.far().casing.draw(new GamePainter(consumers, light == 0 ? LightmapTextureManager.pack(0, 0) : light, OverlayTexture.DEFAULT_UV, null, false), m, 0, 0, 0, 1);
		}
	}

	/** 접근하는 투사체들 (요격 가이드). */
	public static List<Entity> incoming(MinecraftClient client) {
		List<Entity> out = new ArrayList<>();
		for (Entity e : client.world.getEntities()) {
			if (Arsenal.incoming(client.player, e)) {
				out.add(e);
			}
		}
		return out;
	}
}
