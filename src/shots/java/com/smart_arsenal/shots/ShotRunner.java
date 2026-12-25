package com.smart_arsenal.shots;

import com.smart_arsenal.client.gui.CoreWheelScreen;
import com.smart_arsenal.client.gui.TacticalMenuScreen;
import com.smart_arsenal.item.CoreType;
import com.smart_arsenal.item.RevolverData;
import com.smart_arsenal.network.Net;
import com.smart_arsenal.progress.Progress.Action;
import com.smart_arsenal.registry.ModItems;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;

/** 개발용: 평지 월드를 만들고 정해진 순서대로 움직이며 화면을 찍은 뒤 게임을 끈다. 배포 jar 에는 들어가지 않는다. */
public class ShotRunner implements ClientModInitializer {
	private final TreeMap<Integer, Consumer<MinecraftClient>> script = new TreeMap<>();
	private int time = -1, title, recordUntil = -1;
	private String recordName = "";
	private boolean creating;

	@Override
	public void onInitializeClient() {
		write();
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
	}

	private void write() {
		at(20, c -> {
			for (String s : new String[] {"time set 6000", "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule doWeatherCycle false", "weather clear", "gamerule announceAdvancements false", "gamerule doMobLoot false", "tp @s 0.5 -60 0.5 0 4"}) {
				command(c, s);
			}
			server(c, p -> {
				p.getInventory().selectedSlot = 0;
				p.getInventory().setStack(0, ModItems.SMART_REVOLVER.getDefaultStack());
				p.getInventory().setStack(1, ModItems.AI_LENS.getDefaultStack());
				p.playerScreenHandler.sendContentUpdates();
			});
			c.player.getInventory().selectedSlot = 0;
		});
		at(80, c -> {
			c.inGameHud.getChatHud().clear(true);
			shot(c, "01_idle_no_lens");
		});
		// 렌즈를 눈에 넣는다
		at(90, c -> {
			record(36, "02_link");
			server(c, p -> {
				ItemStack lens = p.getInventory().getStack(1);
				p.getInventory().setStack(1, ItemStack.EMPTY);
				p.getInventory().offHand.set(0, lens);
			});
		});
		at(180, c -> shot(c, "03_hud_idle"));
		at(185, ShotRunner::mobs);
		at(210, c -> shot(c, "04_hud_threat"));
		at(215, c -> {
			record(12, "05_fire");
			c.options.attackKey.setPressed(true);
			net.minecraft.client.option.KeyBinding.onKeyPressed(c.options.attackKey.getDefaultKey());
		});
		at(217, c -> c.options.attackKey.setPressed(false));
		at(222, c -> command(c, "tp @s 0.5 -60 0.5 0 -14"));
		at(230, c -> {
			record(14, "05b_curve");
			c.options.attackKey.setPressed(true);
		});
		at(243, c -> c.options.attackKey.setPressed(false));
		at(246, c -> command(c, "tp @s 0.5 -60 0.5 0 4"));
		at(250, c -> c.options.useKey.setPressed(true));
		at(253, c -> shot(c, "06_lock_a"));
		at(262, c -> shot(c, "06_lock_b"));
		at(263, c -> {
			record(26, "07_salvo");
			c.options.useKey.setPressed(false);
		});
		at(300, c -> {
			record(36, "08_reload");
			send(Net.RELOAD);
		});
		at(350, c -> send(Net.SCAN_MODE, 1));
		at(356, c -> shot(c, "09_mode_change"));
		at(360, c -> c.options.useKey.setPressed(true));
		at(388, c -> shot(c, "10_lock_crit"));
		at(390, c -> c.options.useKey.setPressed(false));
		at(420, c -> {
			command(c, "fill -8 -60 6 8 -57 6 minecraft:stone_bricks");
			send(Net.RELOAD);
		});
		at(462, c -> send(Net.SCAN_MODE, 1));
		at(466, c -> shot(c, "11_ping_a"));
		at(474, c -> shot(c, "11_ping_b"));
		at(480, c -> c.options.useKey.setPressed(true));
		at(505, c -> shot(c, "12_lock_wall"));
		at(506, c -> {
			record(16, "13_pierce");
			c.options.useKey.setPressed(false);
		});
		at(540, c -> {
			command(c, "fill -8 -60 6 8 -57 6 minecraft:air");
			server(c, p -> com.smart_arsenal.item.LensData.heat(p.getOffHandStack(), 0.97f));
			send(Net.SCAN_MODE, 1);
			send(Net.RELOAD);
		});
		at(545, c -> shot(c, "14_hot"));
		at(585, c -> {
			server(c, p -> com.smart_arsenal.item.LensData.heat(p.getOffHandStack(), 1f));
			send(Net.OVERCLOCK);
		});
		at(588, c -> {
			record(44, "15_shutter");
			send(Net.FIRE, 0f, 0f);
		});
		at(596, c -> send(Net.FIRE, 0f, 0f));
		at(640, c -> command(c, "smartarsenal sync 100"));
		at(646, c -> shot(c, "16_sync_ready"));
		at(650, c -> {
			record(14, "17_full_sync");
			send(Net.FULL_SYNC);
		});
		at(668, c -> c.options.useKey.setPressed(true));
		at(684, c -> shot(c, "18_full_lock"));
		at(685, c -> {
			record(20, "19_full_salvo");
			c.options.useKey.setPressed(false);
		});
		// 프로토콜과 특전
		at(790, c -> {
			command(c, "smartarsenal tp 60");
			for (int perk : new int[] {0, 9, 7, 2, 5, 8, 10}) {
				send(Net.PROGRESS, Action.UNLOCK_PERK.ordinal(), perk, 0);
			}
			send(Net.PROGRESS, Action.UNLOCK_SLOT.ordinal(), 0, 0);
			send(Net.PROGRESS, Action.EQUIP_PERK.ordinal(), 2, 0);
			send(Net.PROGRESS, Action.UNLOCK_PART.ordinal(), 0, 1);
			send(Net.PROGRESS, Action.UNLOCK_PART.ordinal(), 3, 1);
		});
		for (int i = 1; i <= 3; i++) {
			int p = i;
			at(800 + i * 30, c -> send(Net.PROGRESS, Action.PROTOCOL.ordinal(), p, 0));
			at(806 + i * 30, c -> shot(c, "20_protocol_" + p + "a"));
			at(826 + i * 30, c -> shot(c, "20_protocol_" + p + "b"));
		}
		// 3인칭
		at(925, c -> {
			command(c, "kill @e[type=!player]");
			c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
		});
		at(945, c -> shot(c, "21_tp_front"));
		at(947, c -> c.options.setPerspective(Perspective.THIRD_PERSON_BACK));
		at(955, c -> shot(c, "21_tp_back"));
		at(957, c -> {
			c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
			c.options.useKey.setPressed(true);
		});
		at(975, c -> shot(c, "22_tp_aim"));
		at(976, c -> c.options.useKey.setPressed(false));
		at(985, c -> {
			record(5, "23_tp_fire");
			c.options.attackKey.setPressed(true);
		});
		at(990, c -> c.options.attackKey.setPressed(false));
		at(1010, c -> {
			record(32, "24_tp_reload");
			send(Net.RELOAD);
		});
		at(1050, c -> c.options.sneakKey.setPressed(true));
		at(1062, c -> {
			shot(c, "25_tp_sneak");
			c.options.sneakKey.setPressed(false);
			c.options.setPerspective(Perspective.FIRST_PERSON);
		});
		// 메뉴
		for (int i = 0; i < 6; i++) {
			int tab = i;
			at(1080 + i * 26, c -> {
				TacticalMenuScreen.open(tab);
				c.setScreen(new TacticalMenuScreen());
			});
			at(1104 + i * 26, c -> shot(c, "30_menu_" + tab));
		}
		at(1240, c -> c.setScreen(null));
		at(1245, c -> {
			server(c, p -> {
				int slot = 9;
				for (CoreType t : CoreType.values()) {
					if (t != CoreType.NONE) {
						p.getInventory().setStack(slot++, new ItemStack(t.item()));
					}
				}
				p.getInventory().setStack(slot++, new ItemStack(ModItems.LINK_RELAY_BEACON));
				p.getInventory().setStack(slot++, new ItemStack(ModItems.PULSE_DECOY_FLARE));
				p.getInventory().setStack(slot, ModItems.AI_LENS.getDefaultStack());
				RevolverData.core(p.getMainHandStack(), CoreType.SHOCK);
				p.changeGameMode(GameMode.SURVIVAL);
				p.playerScreenHandler.sendContentUpdates();
			});
		});
		at(1260, c -> c.setScreen(new InventoryScreen(c.player)));
		at(1275, c -> shot(c, "31_inventory"));
		at(1280, c -> {
			CoreWheelScreen.stay = true;
			c.setScreen(new CoreWheelScreen());
		});
		at(1292, c -> {
			shot(c, "32_core_wheel");
			c.setScreen(null);
			server(c, p -> p.changeGameMode(GameMode.CREATIVE));
			mobs(c);
			command(c, "time set 18000");
		});
		// 밤: 비콘 두 개와 플레어
		at(1310, c -> {
			command(c, "tp @s 0.5 -60 0.5 -25 12");
			send(Net.THROW, 0);
		});
		at(1338, c -> {
			command(c, "tp @s 0.5 -60 0.5 25 12");
			send(Net.THROW, 0);
		});
		at(1344, c -> {
			command(c, "tp @s 0.5 -60 0.5 0 10");
			send(Net.THROW, 1);
		});
		at(1372, c -> shot(c, "33_beacons"));
		at(1374, c -> c.options.useKey.setPressed(true));
		at(1394, c -> {
			record(16, "34_night_salvo");
			c.options.useKey.setPressed(false);
		});
		at(1430, c -> {
			command(c, "time set 6000");
			command(c, "kill @e[type=!player]");
			c.options.getMainArm().setValue(Arm.LEFT);
			c.options.sendClientSettings();
		});
		at(1460, c -> {
			shot(c, "35_left");
			c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
		});
		at(1475, c -> shot(c, "36_left_tp"));
		at(1480, MinecraftClient::scheduleStop);
	}

	private void at(int tick, Consumer<MinecraftClient> action) {
		script.merge(tick, action, Consumer::andThen);
	}

	private void tick(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			client.options.pauseOnLostFocus = false;
			if (client.currentScreen instanceof TitleScreen && !creating && ++title > 20) {
				creating = true;
				System.out.println("[shots] creating world");
				client.createIntegratedServerLoader().createAndStart("shots", new LevelInfo("shots", GameMode.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), DataConfiguration.SAFE_MODE),
						new GeneratorOptions(17L, false, false), registries -> registries.get(RegistryKeys.WORLD_PRESET).entryOf(WorldPresets.FLAT).value().createDimensionsRegistryHolder());
			}
			return;
		}
		if (time < 0 && client.currentScreen != null) {
			return;
		}
		time++;
		Consumer<MinecraftClient> action = script.get(time);
		if (action != null) {
			System.out.println("[shots] t=" + time);
			action.accept(client);
		}
		if (time <= recordUntil) {
			shot(client, recordName + String.format("_%04d", time));
		}
	}

	private void record(int ticks, String name) {
		recordUntil = time + ticks;
		recordName = name;
	}

	private static void send(Identifier id, Object... values) {
		PacketByteBuf buf = PacketByteBufs.create();
		for (Object v : values) {
			if (v instanceof Float f) {
				buf.writeFloat(f);
			} else {
				buf.writeByte((Integer) v);
			}
		}
		ClientPlayNetworking.send(id, buf);
	}

	private static void command(MinecraftClient client, String command) {
		client.getServer().execute(() -> client.getServer().getCommandManager().executeWithPrefix(serverPlayer(client).getCommandSource().withLevel(4).withSilent(), command));
	}

	private static ServerPlayerEntity serverPlayer(MinecraftClient client) {
		return client.getServer().getPlayerManager().getPlayerList().get(0);
	}

	private static void server(MinecraftClient client, Consumer<ServerPlayerEntity> action) {
		client.getServer().execute(() -> action.accept(serverPlayer(client)));
	}

	/** 화면 곳곳에 네 등급의 적을 세운다. */
	private static void mobs(MinecraftClient client) {
		Object[][] at = {{"husk", 0.5, 9.0}, {"husk", 4.5, 10.0}, {"skeleton", -4.0, 11.0}, {"creeper", 8.5, 13.0}, {"ravager", -8.0, 15.0}, {"spider", 2.6, 6.5}, {"vindicator", -2.0, 8.0}};
		for (Object[] p : at) {
			command(client, "summon minecraft:" + p[0] + " " + p[1] + " -60 " + p[2] + " {NoAI:1b,Attributes:[{Name:\"generic.max_health\",Base:90}],Health:90f,Rotation:[180f,0f],Silent:1b,PersistenceRequired:1b}");
		}
	}

	private static void shot(MinecraftClient client, String name) {
		ScreenshotRecorder.saveScreenshot(client.runDirectory, name + ".png", client.getFramebuffer(), text -> {
		});
	}
}
