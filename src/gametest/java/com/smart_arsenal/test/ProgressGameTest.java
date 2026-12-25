package com.smart_arsenal.test;

import com.smart_arsenal.ArsenalConfig;
import com.smart_arsenal.SmartArsenal;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.RevolverData;
import com.smart_arsenal.progress.PartSlot;
import com.smart_arsenal.progress.Perk;
import com.smart_arsenal.progress.Profile;
import com.smart_arsenal.progress.Progress;
import com.smart_arsenal.progress.Progress.Action;
import com.smart_arsenal.progress.Protocol;
import com.smart_arsenal.progress.Threat;
import com.smart_arsenal.registry.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;

/** 프로토콜, 특전, TP, 프리셋, 저장의 자동 시험. */
public class ProgressGameTest implements FabricGameTest {
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "b_unlock")
	public void unlocksAreChecked(TestContext context) {
		Range r = new Range(context, true);
		Profile p = r.profile();
		r.check(!Progress.handle(r.player, Action.UNLOCK_PERK, Perk.REFLEX_SNAP.ordinal(), 0), "no TP, no perk");
		Progress.give(r.player, 100);
		r.check(!Progress.handle(r.player, Action.UNLOCK_PERK, Perk.THREAT_ANALYSIS.ordinal(), 0), "the one below comes first");
		r.check(!Progress.handle(r.player, Action.EQUIP_PERK, Perk.REFLEX_SNAP.ordinal(), 0), "locked perks cannot be worn");
		for (Perk perk : List.of(Perk.REFLEX_SNAP, Perk.THREAT_ANALYSIS, Perk.INTERCEPT_PROTOCOL, Perk.COMBAT_MEMORY)) {
			r.check(Progress.handle(r.player, Action.UNLOCK_PERK, perk.ordinal(), 0), perk + " should unlock");
		}
		r.check(p.tp == 90 && p.equipped.size() == 3, "costs 1+2+3+4 and fills three slots: " + p.tp + ", " + p.equipped.size());
		r.check(!Progress.handle(r.player, Action.UNLOCK_PERK, Perk.REFLEX_SNAP.ordinal(), 0) && p.tp == 90, "never charged twice");
		r.check(!Progress.handle(r.player, Action.EQUIP_PERK, Perk.COMBAT_MEMORY.ordinal(), 0), "no fourth slot yet");
		r.check(Progress.handle(r.player, Action.UNLOCK_SLOT, 0, 0) && Progress.handle(r.player, Action.EQUIP_PERK, Perk.COMBAT_MEMORY.ordinal(), 0), "the fourth slot");
		r.check(Progress.handle(r.player, Action.UNLOCK_SLOT, 0, 0) && !Progress.handle(r.player, Action.UNLOCK_SLOT, 0, 0) && p.slots == 5, "five at most");
		r.check(!Progress.handle(r.player, Action.FIT_PART, 0, 2) && Progress.handle(r.player, Action.UNLOCK_PART, 0, 2) && p.fitted(PartSlot.OPTIC, 2), "parts are bought once and fitted");
		r.check(!Progress.handle(r.player, Action.UNLOCK_PART, 9, 1) && !Progress.handle(r.player, Action.UNLOCK_PERK, 77, 0) && !Progress.handle(r.player, Action.SAVE_PRESET, -3, 0), "nonsense is refused");
		r.done();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "b_preset")
	public void presetsAndStamp(TestContext context) {
		Range r = new Range(context, true);
		Progress.give(r.player, 60);
		Progress.handle(r.player, Action.PROTOCOL, Protocol.GUNSLINGER.ordinal(), 0);
		Progress.handle(r.player, Action.UNLOCK_PERK, Perk.QUICKDRAW.ordinal(), 0);
		Progress.handle(r.player, Action.UNLOCK_PART, PartSlot.STABILIZER.ordinal(), 2);
		r.check(RevolverData.protocol(r.gun()) == 3 && RevolverData.parts(r.gun())[3] == 2, "others should see the look");
		r.core(CoreType.PIERCE);
		r.check(Progress.handle(r.player, Action.SAVE_PRESET, 3, 0), "save");
		int tp = r.profile().tp;
		Progress.handle(r.player, Action.PROTOCOL, 0, 0);
		Progress.handle(r.player, Action.REMOVE_PERK, Perk.QUICKDRAW.ordinal(), 0);
		Progress.handle(r.player, Action.FIT_PART, 3, 0);
		r.check(Progress.handle(r.player, Action.LOAD_PRESET, 3, 0), "load");
		Profile p = r.profile();
		r.check(p.protocol == Protocol.GUNSLINGER && p.has(Perk.QUICKDRAW) && p.fitted(PartSlot.STABILIZER, 2) && p.tp == tp, "everything should be back, TP untouched");
		Progress.handle(r.player, Action.LOAD_PRESET, 0, 0);
		r.check(p.protocol == Protocol.DEADEYE && p.equipped.isEmpty() && p.fitted[0] == 0, "locked things in a preset are skipped");
		r.done();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "b_save")
	public void savesAndMigrates(TestContext context) {
		Profile p = new Profile();
		p.tp = p.earned = 7;
		p.points = 5;
		p.slots = 4;
		p.protocol = Protocol.NETRUNNER;
		p.perks = 1 << Perk.CHAIN_ARC.ordinal();
		p.equipped.add(Perk.CHAIN_ARC);
		p.parts = PartSlot.COOLER.bit(1);
		p.fitted[1] = 1;
		p.kills = 12;
		p.coreShots[2] = 9;
		p.presets[4].core = CoreType.ECHO.ordinal();
		Profile q = Profile.read(p.write());
		context.assertTrue(q.write().equals(p.write()), "a round trip should change nothing");
		// 옛 형식 (1): 번호로 적힌 프로토콜과 특전
		NbtCompound old = new NbtCompound();
		old.putInt("tp", 3);
		old.putInt("perks", 1 << Perk.QUICKDRAW.ordinal());
		old.putInt("protocol", 3);
		old.putIntArray("equipped", new int[] {Perk.QUICKDRAW.ordinal(), Perk.MAG_PULL.ordinal()});
		Profile m = Profile.read(old);
		context.assertTrue(m.tp == 3 && m.protocol == Protocol.GUNSLINGER && m.has(Perk.QUICKDRAW) && !m.has(Perk.MAG_PULL) && m.slots == 3, "an old save should move over, dropping what was never unlocked");
		context.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "b_farm")
	public void farmingDriesUp(TestContext context) {
		Range r = new Range(context, true);
		int half = 0;
		for (int i = 0; i < 80; i++) {
			MobEntity m = r.mob(EntityType.HUSK, 4, 6);
			Progress.kill(r.player, m, true);
			m.discard();
			if (i == 39) {
				half = r.profile().earned * 1000 + r.profile().points;
			}
		}
		r.check(half > 0 && half == r.profile().earned * 1000 + r.profile().points, "the same mob over and over should stop paying");
		int before = r.profile().earned;
		MobEntity wither = r.mob(EntityType.WITHER, 4, 6);
		r.check(Threat.grade(Threat.nature(wither)) == Threat.RED, "a wither is red");
		Progress.kill(r.player, wither, true);
		r.check(r.profile().earned >= before + ArsenalConfig.POINTS_RED / ArsenalConfig.TP_POINTS, "a boss should still pay");
		int kills = r.profile().kills;
		before = r.profile().earned * 1000 + r.profile().points;
		Progress.kill(r.player, r.mob(EntityType.COW, 4, 5), false);
		r.check(r.profile().kills == kills + 1 && before == r.profile().earned * 1000 + r.profile().points, "a cow pays nothing");
		r.done();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "b_data")
	public void everyItemHasARecipe(TestContext context) {
		var manager = context.getWorld().getServer().getRecipeManager();
		for (Item item : List.of(ModItems.SMART_REVOLVER, ModItems.AI_LENS, ModItems.LINK_RELAY_BEACON, ModItems.PULSE_DECOY_FLARE, CoreType.SHOCK.item(), CoreType.PIERCE.item(), CoreType.RICOCHET.item(), CoreType.MAGNET.item(), CoreType.ECHO.item())) {
			context.assertTrue(manager.get(Registries.ITEM.getId(item)).isPresent(), item + " should be craftable");
			context.assertTrue(new ItemStack(item).getMaxCount() == 1 && item.isFireproof(), item + " should be single and fireproof");
		}
		context.assertTrue(context.getWorld().getServer().getAdvancementLoader().get(SmartArsenal.id("root")) != null, "advancements should load");
		context.complete();
	}
}
