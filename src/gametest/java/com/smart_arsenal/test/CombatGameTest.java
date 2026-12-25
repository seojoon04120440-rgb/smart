package com.smart_arsenal.test;

import com.smart_arsenal.ArsenalConfig;
import com.smart_arsenal.combat.Arsenal;
import com.smart_arsenal.combat.WeakPoint;
import com.smart_arsenal.entity.HomingBulletEntity;
import com.smart_arsenal.entity.RelayBeaconEntity;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.GearItem;
import com.smart_arsenal.item.LensData;
import com.smart_arsenal.item.RevolverData;
import com.smart_arsenal.item.ScanMode;
import com.smart_arsenal.progress.Perk;
import com.smart_arsenal.progress.Protocol;
import com.smart_arsenal.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** 전투의 서버 자동 시험. 배포 jar 에는 들어가지 않는다. */
public class CombatGameTest implements FabricGameTest {
	private static int bullets(Range r) {
		return r.player.getWorld().getEntitiesByClass(HomingBulletEntity.class, r.player.getBoundingBox().expand(60), b -> true).size();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_hip", tickLimit = 60)
	public void hipFire(TestContext context) {
		// 렌즈 없이: 겨눈 곳으로 곧장 나간다
		Range r = new Range(context, false);
		MobEntity a = r.mob(EntityType.HUSK, 2.5, 6), b = r.mob(EntityType.HUSK, 5.5, 6);
		check(r, !r.gun().isDamageable(), "it should last forever");
		r.head(a);
		float crit = Range.lost(a);
		check(r, crit > 11 && RevolverData.ammo(r.gun()) == 5, "a head shot should be a crit: " + crit + ", ammo " + RevolverData.ammo(r.gun()));
		r.head(a);
		check(r, RevolverData.ammo(r.gun()) == 5, "the fire interval should hold");
		r.after(8, () -> {
			r.fire(b.getPos().add(0, 0.7, 0));
			float body = Range.lost(b);
			check(r, body > 6 && body < crit * 0.75f, "a body shot should be plain: " + body);
			check(r, r.profile().crits == 1 && r.profile().hits == 2, "the record should count");
			r.done();
		});
	}


	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_smart", tickLimit = 100)
	public void smartRoundsCurveNearTheCrosshair(TestContext context) {
		// 조준점 둘레에서만 휘고, 약점은 그 근처를 겨눠야 맞는다
		Range r = new Range(context, true);
		MobEntity a = r.mob(EntityType.RAVAGER, 4, 7);
		Vec3d weak = WeakPoint.of(a), wide = a.getPos().add(2.2, 1.0, 0);
		r.look(a.getPos().add(9, 1, 0));
		r.after(6, () -> {
			check(r, r.state().locked().contains(a) && r.state().next() == null, "locked, but too far from the crosshair to curve");
			r.fire(a.getPos().add(9, 1, 0));
		});
		r.after(14, () -> {
			check(r, Range.lost(a) == 0, "a careless shot should miss: " + Range.lost(a));
			r.fire(wide);
		});
		r.after(24, () -> {
			check(r, Range.lost(a) > 5 && r.profile().crits == 0 && r.state().marks(a) == 1, "near the body it curves in: " + Range.lost(a) + ", marks " + r.state().marks(a));
			r.fire(weak);
		});
		r.after(34, () -> {
			check(r, r.profile().crits == 1 && r.state().marks(a) == 3, "aiming at the head pays double: " + r.state().marks(a));
			r.done();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_pocket", tickLimit = 40)
	public void lensWorksFromThePocket(TestContext context) {
		Range r = new Range(context, false);
		MobEntity a = r.mob(EntityType.HUSK, 1.5, 6);
		r.player.getInventory().setStack(20, ModItems.AI_LENS.getDefaultStack());
		r.look(context.getAbsolute(new Vec3d(4, 3, 6)));
		r.after(8, () -> {
			check(r, Arsenal.linked(r.player) && r.state().locked().contains(a), "carrying the lens should be enough");
			r.done();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_cow", tickLimit = 40)
	public void animalsNeedALook(TestContext context) {
		Range r = new Range(context, true);
		MobEntity cow = r.mob(EntityType.COW, 4, 6);
		r.look(context.getAbsolute(new Vec3d(0.5, 2, 6)));
		r.after(6, () -> {
			check(r, r.state().locked().isEmpty() && r.state().next() == null, "a cow at the side is left alone");
			r.fire(WeakPoint.body(cow));
		});
		r.after(20, () -> {
			check(r, Range.lost(cow) > 5, "but looking at it is enough: " + Range.lost(cow));
			r.done();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_focus", tickLimit = 100)
	public void holdingFocusesOne(TestContext context) {
		Range r = new Range(context, true).mode(ScanMode.WEAKPOINT_CRIT);
		MobEntity a = r.mob(EntityType.RAVAGER, 1.5, 7), b = r.mob(EntityType.RAVAGER, 6.5, 7);
		r.after(4, () -> r.head(a));
		r.after(12, () -> r.head(b));
		r.after(20, r::hold);
		r.after(34, () -> {
			check(r, r.state().pinned() == b, "the one near the crosshair should be the focus");
			r.release();
			check(r, r.state().marks(b) == 0 && r.state().marks(a) == 2, "only its marks should go");
			r.done();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_salvo", tickLimit = 120)
	public void marksDetonate(TestContext context) {
		Range r = new Range(context, true);
		MobEntity a = r.mob(EntityType.RAVAGER, 1.5, 7), b = r.mob(EntityType.RAVAGER, 6.5, 7);
		r.after(4, () -> r.head(a));
		r.after(12, () -> r.head(b));
		float[] before = new float[1];
		r.after(20, () -> {
			// 광역 모드는 곁의 적에게도 하나씩 번진다
			check(r, r.state().marks(a) == 3 && r.state().marks(b) == 3 && RevolverData.ammo(r.gun()) == 4, "marks: " + r.state().marks(a) + " " + r.state().marks(b));
			before[0] = Range.lost(a) + Range.lost(b);
			r.hold();
			r.release();
		});
		r.after(60, () -> {
			float burst = Range.lost(a) + Range.lost(b) - before[0];
			check(r, r.profile().hits == 8 && burst > 14 && burst < 20 && RevolverData.ammo(r.gun()) == 4, "six marks, six free missiles: hits " + r.profile().hits + ", damage " + burst);
			check(r, r.state().marks(a) == 0, "marks are spent");
			r.done();
		});
	}


	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_solo", tickLimit = 80)
	public void withoutLensOnlyTheCentreLocks(TestContext context) {
		Range r = new Range(context, false);
		MobEntity side = r.mob(EntityType.HUSK, 0.6, 3.6), front = r.mob(EntityType.HUSK, 4, 7);
		r.look(WeakPoint.body(front));
		r.hold();
		r.after(40, () -> {
			check(r, !r.state().locked().contains(side) && r.state().locked().contains(front), "without the lens only the centre cone should lock");
			check(r, r.state().locked().size() <= 4, "it should not waste rounds, got " + r.state().locked().size());
			r.done();
		});
	}


	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_redirect", tickLimit = 120)
	public void deadTargetsHandTheirBulletsOver(TestContext context) {
		Range r = new Range(context, true);
		MobEntity a = r.mob(EntityType.HUSK, 2, 7), b = r.mob(EntityType.RAVAGER, 6, 7);
		r.look(new Vec3d(a.getX() + 2, a.getY() + 1.2, a.getZ()));
		r.after(6, () -> {
			check(r, r.state().locked().contains(a) && r.state().locked().contains(b), "both should be locked");
			r.hold();
			r.release();
		});
		r.after(8, a::discard);
		r.after(60, () -> {
			check(r, r.profile().hits >= 3 && Range.lost(b) > 10, "the survivor should take the rest: " + Range.lost(b) + ", hits " + r.profile().hits);
			r.done();
		});
	}


	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_refund", tickLimit = 120)
	public void bulletsWithNowhereToGoComeBack(TestContext context) {
		Range r = new Range(context, true);
		MobEntity a = r.mob(EntityType.RAVAGER, 4, 7);
		r.look(WeakPoint.body(a));
		r.after(6, () -> {
			r.hold();
			r.release();
		});
		r.after(9, () -> {
			check(r, RevolverData.ammo(r.gun()) < 6, "rounds should be spent");
			a.discard();
		});
		r.after(40, () -> {
			check(r, RevolverData.ammo(r.gun()) == 6, "they should be back in the cylinder: " + RevolverData.ammo(r.gun()));
			r.done();
		});
	}


	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_reload", tickLimit = 260)
	public void reloadAndSyncReload(TestContext context) {
		Range r = new Range(context, true);
		RevolverData.ammo(r.gun(), 0);
		Arsenal.reload(r.player);
		check(r, RevolverData.reloading(r.gun()) && !r.state().fastReload(), "a normal reload should start");
		r.after(6, () -> {
			Arsenal.reload(r.player);
			check(r, RevolverData.ammo(r.gun()) == 0 && r.state().hot() == 0, "too early does nothing");
		});
		r.after(17, () -> {
			Arsenal.reload(r.player);
			check(r, RevolverData.ammo(r.gun()) == 0, "one try per reload");
		});
		r.after(ArsenalConfig.RELOAD_TICKS + 2, () -> {
			check(r, RevolverData.ammo(r.gun()) == 6 && !RevolverData.reloading(r.gun()), "it should be loaded");
			RevolverData.ammo(r.gun(), 0);
			Arsenal.reload(r.player);
		});
		r.after(ArsenalConfig.RELOAD_TICKS + 2 + 17, () -> {
			Arsenal.reload(r.player);
			check(r, RevolverData.ammo(r.gun()) == 6 && r.state().hot() == 6, "in the golden window it should finish at once");
		});
		// 막 접속한 플레이어는 60틱 동안 다치지 않는다
		r.after(80, () -> {
			RevolverData.ammo(r.gun(), 2);
			r.player.damage(r.player.getDamageSources().generic(), 2f);
		});
		r.after(84, () -> {
			check(r, Arsenal.canSync(r.player), "a fresh wound should open the sync window");
			Arsenal.reload(r.player);
			check(r, r.state().fastReload(), "it should be a sync reload");
		});
		r.after(84 + ArsenalConfig.SYNC_RELOAD_TICKS + 2, () -> {
			check(r, RevolverData.ammo(r.gun()) == 6 && r.profile().syncReloads == 1, "the sync reload should be quick");
			r.done();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_shutter", tickLimit = 100)
	public void overheatShutsTheLens(TestContext context) {
		Range r = new Range(context, true);
		MobEntity a = r.mob(EntityType.HUSK, 4, 6);
		LensData.heat(r.lens(), 0.995f);
		LensData.overclock(r.lens(), true);
		r.mode(ScanMode.WEAKPOINT_CRIT);
		r.after(2, () -> {
			r.head(a);
			check(r, r.state().shutter() > 0 && !Arsenal.linked(r.player), "the shutter should fall");
		});
		r.after(12, () -> {
			r.head(a);
			check(r, RevolverData.ammo(r.gun()) == 4, "the revolver should still fire");
		});
		r.after(2 + ArsenalConfig.SHUTTER_TICKS + 2, () -> {
			check(r, r.state().shutter() == 0 && Arsenal.linked(r.player) && r.state().heat() < 0.4f, "it should open again, heat " + r.state().heat());
			r.done();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_mode")
	public void modesAndOverclock(TestContext context) {
		Range r = new Range(context, true);
		r.after(2, () -> {
			Arsenal.scanMode(r.player, 1);
			check(r, LensData.mode(r.lens()) == ScanMode.WEAKPOINT_CRIT, "V should step the mode");
			Arsenal.scanMode(r.player, 1);
			Arsenal.scanMode(r.player, 1);
			check(r, LensData.mode(r.lens()) == ScanMode.WIDE_LOCK, "it should wrap");
			Arsenal.overclock(r.player);
			check(r, LensData.overclock(r.lens()), "overclock should be on");
			Arsenal.setSync(r.player, 1f);
			Arsenal.fullSync(r.player);
			check(r, r.state().sync() == 0, "full sync should spend the gauge");
			r.done();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_wall", tickLimit = 140)
	public void wallPierceSeesAndShootsThrough(TestContext context) {
		Range r = new Range(context, true).protocol(Protocol.NETRUNNER);
		r.wall(4, 4);
		MobEntity a = r.mob(EntityType.RAVAGER, 4, 6.6);
		r.look(WeakPoint.body(a));
		r.hold();
		r.after(16, () -> {
			r.release();
			check(r, r.state().locked().isEmpty(), "the wide mode should not see through stone");
			Arsenal.scanMode(r.player, -1);
			check(r, LensData.mode(r.lens()) == ScanMode.WALL_PIERCE, "wall pierce");
		});
		r.after(36, () -> {
			check(r, r.state().locked().contains(a), "now it should lock");
			r.hold();
			r.release();
		});
		r.after(70, () -> {
			check(r, Range.lost(a) > 5, "rounds should go through the wall: " + Range.lost(a));
			check(r, a.hasStatusEffect(StatusEffects.SLOWNESS), "NETRUNNER should slow it");
			r.done();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_wallstop", tickLimit = 100)
	public void plainRoundsStopAtWalls(TestContext context) {
		Range r = new Range(context, false);
		MobEntity a = r.mob(EntityType.HUSK, 4, 6.6);
		r.wall(4, 4);
		r.head(a);
		check(r, Range.lost(a) == 0, "a wall should stop a plain round");
		r.core(CoreType.PIERCE);
		r.after(8, () -> {
			r.head(a);
			check(r, Range.lost(a) > 0, "the pierce core should punch through");
			r.done();
		});
	}


	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_shock", tickLimit = 60)
	public void shockChains(TestContext context) {
		Range r = new Range(context, true).core(CoreType.SHOCK).mode(ScanMode.WEAKPOINT_CRIT);
		MobEntity a = r.mob(EntityType.HUSK, 4, 6), b = r.mob(EntityType.HUSK, 6, 6), c = r.mob(EntityType.HUSK, 2, 6);
		r.after(4, () -> r.head(a));
		r.after(14, () -> {
			check(r, Range.lost(b) > 1 && Range.lost(c) > 1, "the arc should reach both: " + Range.lost(b) + " " + Range.lost(c));
			r.done();
		});
	}


	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_ricochet", tickLimit = 100)
	public void ricochetFindsTheNext(TestContext context) {
		Range r = new Range(context, true).core(CoreType.RICOCHET).mode(ScanMode.WEAKPOINT_CRIT);
		MobEntity a = r.mob(EntityType.HUSK, 2.5, 6), b = r.mob(EntityType.HUSK, 5.5, 6);
		r.after(4, () -> r.head(a));
		r.after(40, () -> {
			check(r, Range.lost(a) > 0 && Range.lost(b) > 0, "one round should hit both: " + Range.lost(a) + " " + Range.lost(b));
			r.done();
		});
	}


	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_echo", tickLimit = 120)
	public void echoAddsPhantomRounds(TestContext context) {
		Range r = new Range(context, true).core(CoreType.ECHO).mode(ScanMode.WEAKPOINT_CRIT);
		MobEntity a = r.mob(EntityType.RAVAGER, 4, 6.4);
		RevolverData.ammo(r.gun(), 1);
		r.look(WeakPoint.body(a));
		r.after(4, () -> {
			r.hold();
			r.release();
		});
		r.after(50, () -> {
			check(r, r.profile().hits == 2, "one round and one phantom, got " + r.profile().hits);
			check(r, RevolverData.ammo(r.gun()) == 0, "phantoms are free");
			r.done();
		});
	}


	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_core")
	public void coresSwapFromTheInventory(TestContext context) {
		Range r = new Range(context, true);
		Arsenal.installCore(r.player, CoreType.MAGNET);
		check(r, RevolverData.core(r.gun()) == CoreType.NONE, "you need the core first");
		r.player.getInventory().setStack(5, new ItemStack(CoreType.MAGNET.item()));
		r.player.getInventory().setStack(6, new ItemStack(CoreType.ECHO.item()));
		Arsenal.installCore(r.player, CoreType.MAGNET);
		check(r, RevolverData.core(r.gun()) == CoreType.MAGNET && !r.player.getInventory().contains(new ItemStack(CoreType.MAGNET.item())), "the magnet should move in");
		Arsenal.installCore(r.player, CoreType.ECHO);
		check(r, RevolverData.core(r.gun()) == CoreType.ECHO && r.player.getInventory().contains(new ItemStack(CoreType.MAGNET.item())), "the old core should come back");
		r.done();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_beacon", tickLimit = 140)
	public void beaconsLinkAndSync(TestContext context) {
		Range r = new Range(context, true);
		r.player.getInventory().setStack(5, new ItemStack(ModItems.LINK_RELAY_BEACON));
		r.look(r.player.getPos().add(-2, 0, 2));
		Arsenal.quickThrow(r.player, GearItem.BEACON);
		Arsenal.quickThrow(r.player, GearItem.BEACON);
		check(r, RelayBeaconEntity.of(r.player).size() == 1 && r.player.getInventory().contains(new ItemStack(ModItems.LINK_RELAY_BEACON)), "one throw per cooldown, and it is not used up");
		r.after(ArsenalConfig.BEACON_COOLDOWN + 2, () -> {
			check(r, Arsenal.canSync(r.player), "near a beacon every reload should sync");
			// 가짜 플레이어는 재사용 대기가 흐르지 않는다
			r.player.getItemCooldownManager().remove(ModItems.LINK_RELAY_BEACON);
			r.look(r.player.getPos().add(2, 0, 2));
			Arsenal.quickThrow(r.player, GearItem.BEACON);
		});
		r.after(ArsenalConfig.BEACON_COOLDOWN + 20, () -> {
			Vec3d p = r.player.getPos().add(0, 0.5, 0);
			check(r, RelayBeaconEntity.of(r.player).size() == 2 && RelayBeaconEntity.onLane(r.player, p.add(0, 0, 1), p.add(0, 0, 3)), "two beacons should make a lane");
			r.done();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_flare", tickLimit = 60)
	public void flareCoolsAndLures(TestContext context) {
		Range r = new Range(context, true);
		r.player.getInventory().setStack(5, new ItemStack(ModItems.PULSE_DECOY_FLARE));
		LensData.heat(r.lens(), 0.8f);
		MobEntity a = r.mob(EntityType.HUSK, 4, 6);
		a.setTarget(r.player);
		r.after(2, () -> {
			r.look(a.getPos());
			float before = r.state().heat();
			Arsenal.quickThrow(r.player, GearItem.FLARE);
			check(r, before - r.state().heat() > 0.3f, "the lens should cool: " + before + " -> " + r.state().heat());
		});
		r.after(20, () -> {
			check(r, a.getTarget() == null, "the husk should lose me");
			r.done();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_intercept", tickLimit = 40)
	public void arrowsCanBeShotDown(TestContext context) {
		Range r = new Range(context, true).perk(Perk.INTERCEPT_PROTOCOL);
		RevolverData.ammo(r.gun(), 3);
		Vec3d at = context.getAbsolute(new Vec3d(4, 2.6, 7.5));
		ArrowEntity arrow = new ArrowEntity(r.player.getWorld(), at.x, at.y, at.z);
		arrow.setVelocity(0, 0, -0.8);
		r.player.getWorld().spawnEntity(arrow);
		r.after(2, () -> {
			r.fire(arrow.getPos());
			check(r, arrow.isRemoved() && r.profile().intercepts == 1, "the arrow should be gone");
			check(r, RevolverData.ammo(r.gun()) == 3, "the perk should give the round back");
			r.done();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_deadeye", tickLimit = 120)
	public void deadeyeFillsTheStack(TestContext context) {
		Range r = new Range(context, true).protocol(Protocol.DEADEYE).mode(ScanMode.WEAKPOINT_CRIT);
		MobEntity a = r.mob(EntityType.RAVAGER, 4, 7);
		for (int i = 0; i < 4; i++) {
			r.after(4 + i * 8, () -> r.head(a));
		}
		r.after(38, () -> {
			check(r, r.state().marks(a) == ArsenalConfig.MARK_MAX, "four weak points should fill the stack: " + r.state().marks(a));
			r.done();
		});
	}


	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_gunslinger", tickLimit = 40)
	public void gunslingerBouncesOffWalls(TestContext context) {
		Range r = new Range(context, false).protocol(Protocol.GUNSLINGER);
		r.wall(7, 4);
		MobEntity a = r.mob(EntityType.HUSK, 6.5, 4.5);
		r.after(2, () -> {
			check(r, Arsenal.fireInterval(r.state().profile) == ArsenalConfig.GUNSLINGER_FIRE_INTERVAL, "it should fire faster");
			r.fire(context.getAbsolute(new Vec3d(2, 2.5, 7)));
			check(r, Range.lost(a) > 3, "the bounce should find the husk: " + Range.lost(a));
			r.done();
		});
	}


	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_friends", tickLimit = 60)
	public void friendsAreNeverLocked(TestContext context) {
		Range r = new Range(context, true).protocol(Protocol.DEADEYE);
		WolfEntity wolf = (WolfEntity) r.mob(EntityType.WOLF, 4, 5);
		wolf.setOwner(r.player);
		r.mob(EntityType.VILLAGER, 2.5, 6);
		r.mob(EntityType.COW, 5.5, 6);
		r.look(WeakPoint.body(wolf));
		r.hold();
		r.after(20, () -> {
			check(r, r.state().locked().isEmpty(), "nobody here is a foe");
			r.release();
			r.head(wolf);
			check(r, Range.lost(wolf) == 0, "my own wolf should be safe even from hip fire");
			r.done();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "a_balance", tickLimit = 160)
	public void stackedBonusesStayCapped(TestContext context) {
		Range r = new Range(context, true).protocol(Protocol.GUNSLINGER).core(CoreType.ECHO).perk(Perk.QUICKDRAW, Perk.COMBAT_MEMORY, Perk.THREAT_ANALYSIS, Perk.PHANTOM_ECHO, Perk.COOLANT_LOOP);
		r.profile().parts = 0xFFF;
		System.arraycopy(new int[] {2, 2, 2, 1}, 0, r.profile().fitted, 0, 4);
		LensData.overclock(r.lens(), true);
		r.mode(ScanMode.WEAKPOINT_CRIT);
		MobEntity a = r.mob(EntityType.RAVAGER, 4, 6.4);
		int[] most = new int[1];
		r.look(WeakPoint.body(a));
		r.after(3, () -> r.head(a));
		r.after(6, () -> {
			float top = ArsenalConfig.HIP_DAMAGE * ArsenalConfig.PRECISE_DAMAGE * ArsenalConfig.CRIT_MULTIPLIER * ArsenalConfig.DAMAGE_CAP * 1.08f * 1.05f;
			check(r, Range.lost(a) > 10 && Range.lost(a) <= top + 0.1f, "one shot must stay under the cap: " + Range.lost(a) + " / " + top);
			a.setHealth(a.getMaxHealth());
		});
		r.after(16, () -> {
			RevolverData.ammo(r.gun(), 6);
			r.hold();
		});
		r.after(40, r::release);
		for (int t = 41; t < 90; t++) {
			r.after(t, () -> most[0] = Math.max(most[0], bullets(r)));
		}
		r.after(95, () -> {
			check(r, most[0] <= 12 + ArsenalConfig.ECHO_CAP && bullets(r) == 0, "never more bullets than split rounds and phantoms: " + most[0]);
			check(r, r.profile().hits <= 2 + 12 + ArsenalConfig.ECHO_CAP, "hits: " + r.profile().hits);
			r.done();
		});
	}


	private static void check(Range r, boolean ok, String message) {
		r.check(ok, message);
	}
}
