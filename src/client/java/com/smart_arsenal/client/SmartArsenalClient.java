package com.smart_arsenal.client;

import com.smart_arsenal.SmartArsenal;
import com.smart_arsenal.client.anim.GunAnimation;
import com.smart_arsenal.client.fx.Effects;
import com.smart_arsenal.client.fx.Later;
import com.smart_arsenal.client.fx.MuzzleFlash;
import com.smart_arsenal.client.fx.ScreenShake;
import com.smart_arsenal.client.fx.WorldFx;
import com.smart_arsenal.client.gui.CoreWheelScreen;
import com.smart_arsenal.client.gui.TacticalMenuScreen;
import com.smart_arsenal.client.hud.LensArHudRenderer;
import com.smart_arsenal.client.hud.Projector;
import com.smart_arsenal.client.mixin.ImmediateAccessor;
import com.smart_arsenal.client.render.GamePainter;
import com.smart_arsenal.client.render.GearRenderers;
import com.smart_arsenal.client.render.GunFeature;
import com.smart_arsenal.client.render.ItemRenderers;
import com.smart_arsenal.combat.Arsenal;
import com.smart_arsenal.entity.HomingBulletEntity;
import com.smart_arsenal.item.GearItem;
import com.smart_arsenal.item.RevolverData;
import com.smart_arsenal.item.SmartRevolverItem;
import com.smart_arsenal.network.Net;
import com.smart_arsenal.progress.Profile;
import com.smart_arsenal.progress.Progress;
import com.smart_arsenal.progress.Protocol;
import com.smart_arsenal.registry.ModEntities;
import com.smart_arsenal.registry.ModItems;
import com.smart_arsenal.registry.ModSounds;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.Vec3d;

/** 클라이언트 진입점: 입력을 읽어 보내고, 받은 것을 화면으로 넘긴다. */
public class SmartArsenalClient implements ClientModInitializer {
	private static float nextFire;
	/** 락온을 시작하겠다고 보냈는가, 우클릭이 한 번 떼어졌는가. */
	private static boolean aiming, armed = true;
	/** 서버가 알고 있는 내 화면의 크기. 바뀌면 바로 알린다. */
	private static float sentX, sentY;

	@Override
	public void onInitializeClient() {
		ClientConfig.load();
		Keys.register();
		ItemRenderers.register();
		EntityRendererRegistry.register(ModEntities.HOMING_BULLET, GearRenderers.Bullet::new);
		EntityRendererRegistry.register(ModEntities.RELAY_BEACON, GearRenderers.Beacon::new);
		EntityRendererRegistry.register(ModEntities.PULSE_FLARE, GearRenderers.Flare::new);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer player) {
				helper.register(new GunFeature(player));
			}
		});
		PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(SmartArsenal.id("gunner"), 1210, GunAnimation::new);
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> GamePainter.batch(((ImmediateAccessor) client.getBufferBuilders().getEntityVertexConsumers()).getLayerBuffers()));

		HomingBulletEntity.flown = WorldFx::flown;
		SmartRevolverItem.aimed = SmartArsenalClient::aim;
		ClientPreAttackCallback.EVENT.register((client, player, clicks) -> trigger(player, clicks > 0));
		ClientTickEvents.END_CLIENT_TICK.register(SmartArsenalClient::tick);
		WorldRenderEvents.START.register(context -> Clock.beginFrame(context.tickDelta()));
		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			Projector.capture(context);
			WorldFx.render(context);
		});
		HudRenderCallback.EVENT.register(LensArHudRenderer::render);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(SmartArsenalClient::reset));

		ClientPlayNetworking.registerGlobalReceiver(Net.STATE, (client, handler, buf, sender) -> {
			PacketByteBuf copy = new PacketByteBuf(buf.copy());
			client.execute(() -> ClientState.read(copy));
		});
		ClientPlayNetworking.registerGlobalReceiver(Net.SCAN, (client, handler, buf, sender) -> {
			PacketByteBuf copy = new PacketByteBuf(buf.copy());
			client.execute(() -> ClientState.readScan(copy));
		});
		ClientPlayNetworking.registerGlobalReceiver(Net.PROFILE, (client, handler, buf, sender) -> {
			NbtCompound nbt = buf.readNbt();
			client.execute(() -> ClientState.profile = nbt == null ? new Profile() : Profile.read(nbt));
		});
		ClientPlayNetworking.registerGlobalReceiver(Net.FX, (client, handler, buf, sender) -> {
			Net.Fx fx = Net.Fx.byId(buf.readByte());
			int owner = buf.readVarInt();
			Vec3d pos = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
			float a = buf.readFloat(), b = buf.readFloat();
			int id = buf.readVarInt(), count = buf.readByte();
			List<Vec3d> points = new ArrayList<>(Math.max(0, count));
			for (int i = 0; i < count; i++) {
				points.add(pos.add(buf.readFloat(), buf.readFloat(), buf.readFloat()));
			}
			client.execute(() -> Effects.play(fx, owner, pos, a, b, id, points));
		});
	}

	// ---- 보내기 -------------------------------------------------------------------

	private static void send(net.minecraft.util.Identifier id, java.util.function.Consumer<PacketByteBuf> write) {
		if (ClientPlayNetworking.canSend(id)) {
			PacketByteBuf buf = PacketByteBufs.create();
			write.accept(buf);
			ClientPlayNetworking.send(id, buf);
		}
	}

	public static void progress(Progress.Action action, int a, int b) {
		send(Net.PROGRESS, buf -> buf.writeByte(action.ordinal()).writeByte(a).writeByte(b));
	}

	/** 메뉴를 열 때 최신 기록을 달라고 한다. */
	public static void refresh() {
		send(Net.PROGRESS, buf -> buf.writeByte(-1).writeByte(0).writeByte(0));
	}

	public static void core(int type) {
		send(Net.CORE, buf -> buf.writeByte(type));
	}

	private static void lock(int kind) {
		send(Net.LOCK, buf -> {
			buf.writeByte(kind);
			buf.writeFloat(Projector.tanX() * 0.97f);
			buf.writeFloat(Projector.tanY() * 0.97f);
		});
	}

	// ---- 방아쇠 -------------------------------------------------------------------

	private static boolean waiting(float next) {
		return Clock.now() < next && next - Clock.now() < 60;
	}

	/** 좌클릭. true 를 돌려주면 바닐라 공격과 블록 캐기가 취소된다. */
	private static boolean trigger(ClientPlayerEntity player, boolean click) {
		if (player.isSpectator() || !SmartRevolverItem.isHeld(player)) {
			return false;
		}
		if (!click && !ClientConfig.INSTANCE.holdToFire || waiting(nextFire)) {
			return true;
		}
		ClientState.skipBoot();
		ItemStack gun = player.getMainHandStack();
		ClientGun state = ClientGun.of(player);
		int ammo = RevolverData.ammo(gun);
		if (ammo <= 0 && ClientState.full == 0) {
			if (!state.reloading()) {
				if (click) {
					player.playSound(ModSounds.REVOLVER_DRY, 0.7f, 1f);
				}
				if (ClientConfig.INSTANCE.autoReload) {
					reload(player);
				}
			}
			return true;
		}
		// 락온한 채 쏜 단발이 서버와 어긋나지 않게, 일제 사격 중에는 기다린다
		if (ClientState.busy) {
			return true;
		}
		nextFire = Clock.now() + Arsenal.fireInterval(ClientState.profile);
		if (ClientState.full == 0) {
			RevolverData.ammo(gun, ammo - 1);
		}
		send(Net.FIRE, buf -> {
			buf.writeFloat(player.getYaw());
			buf.writeFloat(player.getPitch());
		});
		Effects.shoot(player, true);
		return true;
	}

	/** 우클릭 (문이나 상자를 누른 것이 아닐 때). 누르고 있으면 바닐라가 4틱마다 다시 부른다. */
	private static void aim() {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (player == null || !armed) {
			return;
		}
		armed = false;
		ClientState.skipBoot();
		if (aiming) {
			// 토글 방식: 두 번째 누름이 발사다
			lock(Net.LOCK_RELEASE);
			aiming = false;
			return;
		}
		if (RevolverData.ammo(player.getMainHandStack()) <= 0 && ClientState.full == 0) {
			if (ClientConfig.INSTANCE.autoReload && !ClientGun.of(player).reloading()) {
				reload(player);
			}
			return;
		}
		lock(Net.LOCK_START);
		aiming = true;
	}

	private static void reload(ClientPlayerEntity player) {
		if (RevolverData.ammo(player.getMainHandStack()) >= 6) {
			// 가득 찬 총에 R: 건스핀
			ClientGun gun = ClientGun.of(player);
			if (gun.idle() && !aiming) {
				gun.flourish();
				player.playSound(ModSounds.GUN_SPIN, 0.7f, 1f);
			}
			return;
		}
		aiming = false;
		send(Net.RELOAD, buf -> {
		});
	}

	// ---- 매 틱 --------------------------------------------------------------------

	private static void tick(MinecraftClient client) {
		if (client.world == null || client.player == null || client.isPaused()) {
			return;
		}
		ClientPlayerEntity player = client.player;
		Clock.tick();
		Later.tick();
		ScreenShake.tick();
		ClientState.tick(player);
		WorldFx.tick(client);
		ClientGun.prune(client);
		Keys.tick(client);
		boolean held = SmartRevolverItem.isHeld(player), use = client.options.useKey.isPressed();
		if (!use) {
			armed = true;
		}
		if (aiming && (!held || client.currentScreen != null || player.isSpectator())) {
			lock(Net.LOCK_CANCEL);
			aiming = false;
		} else if (aiming && !use && !ClientConfig.INSTANCE.toggleLock) {
			lock(Net.LOCK_RELEASE);
			aiming = false;
		}
		if (client.currentScreen != null || player.isSpectator()) {
			return;
		}
		boolean lens = !ClientState.lens().isEmpty();
		if (held && lens && (Clock.now() % 40 < 1 || Math.abs(Projector.tanX() - sentX) > 0.02f || Math.abs(Projector.tanY() - sentY) > 0.02f)) {
			sentX = Projector.tanX();
			sentY = Projector.tanY();
			lock(Net.LOCK_VIEW);
		}
		if (Keys.MENU.pressed() && (held || lens)) {
			refresh();
			client.setScreen(new TacticalMenuScreen());
			return;
		}
		if (lens && Keys.MODE.pressed()) {
			if (player.isSneaking()) {
				send(Net.OVERCLOCK, buf -> {
				});
			} else {
				send(Net.SCAN_MODE, buf -> buf.writeByte(1));
			}
		}
		if ((lens || held) && Keys.PROTOCOL.pressed()) {
			int next = (ClientState.profile.protocol.ordinal() + (player.isSneaking() ? Protocol.values().length - 1 : 1)) % Protocol.values().length;
			progress(Progress.Action.PROTOCOL, next, 0);
		}
		if (!held) {
			return;
		}
		if (Keys.RELOAD.pressed()) {
			if (ClientGun.of(player).reloading()) {
				// 장전 중의 R: 완벽한 장전을 노린다
				send(Net.RELOAD, buf -> {
				});
			} else {
				reload(player);
			}
		}
		if (Keys.SYNC.pressed() && lens) {
			if (ClientState.sync >= 1f) {
				send(Net.FULL_SYNC, buf -> {
				});
			} else {
				player.playSound(ModSounds.REVOLVER_DRY, 0.4f, 1.4f);
			}
		}
		if (Keys.BEACON.pressed()) {
			toss(player, GearItem.BEACON, ModItems.LINK_RELAY_BEACON);
		}
		if (Keys.FLARE.pressed()) {
			toss(player, GearItem.FLARE, ModItems.PULSE_DECOY_FLARE);
		}
		if (Keys.CORE.pressed()) {
			client.setScreen(new CoreWheelScreen());
		}
	}

	private static void toss(ClientPlayerEntity player, int kind, Item item) {
		if (player.getItemCooldownManager().isCoolingDown(item) || !player.isCreative() && !player.getInventory().contains(new ItemStack(item))) {
			return;
		}
		send(Net.THROW, buf -> buf.writeByte(kind));
		ClientGun.of(player).toss();
	}

	private static void reset() {
		ClientGun.clear();
		ClientState.clear();
		WorldFx.clear();
		MuzzleFlash.clear();
		Later.clear();
		aiming = false;
		armed = true;
		nextFire = sentX = sentY = 0;
	}
}
