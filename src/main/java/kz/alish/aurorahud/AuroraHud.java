package kz.alish.aurorahud;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.gui.ConfigScreen;
import kz.alish.aurorahud.gui.EditorScreen;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.hud.modules.AirModule;
import kz.alish.aurorahud.hud.modules.ArmorModule;
import kz.alish.aurorahud.hud.modules.BiomeTitleModule;
import kz.alish.aurorahud.hud.modules.CompassModule;
import kz.alish.aurorahud.hud.modules.CrosshairModule;
import kz.alish.aurorahud.hud.modules.DamageDirectionModule;
import kz.alish.aurorahud.hud.modules.EffectsModule;
import kz.alish.aurorahud.hud.modules.EquipmentModule;
import kz.alish.aurorahud.hud.modules.FlightModule;
import kz.alish.aurorahud.hud.modules.FoodModule;
import kz.alish.aurorahud.hud.modules.HealthModule;
import kz.alish.aurorahud.hud.modules.HotbarModule;
import kz.alish.aurorahud.hud.modules.InfoModule;
import kz.alish.aurorahud.hud.modules.MountModule;
import kz.alish.aurorahud.hud.modules.PickupFeedModule;
import kz.alish.aurorahud.hud.modules.ScreenFxModule;
import kz.alish.aurorahud.hud.modules.TargetModule;
import kz.alish.aurorahud.hud.modules.XpModule;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AuroraHud implements ClientModInitializer {
	public static final String MOD_ID = "aurorahud";
	public static final Logger LOGGER = LoggerFactory.getLogger("Aurora HUD");

	private static KeyMapping openConfig, openEditor, toggleHud;
	public static KeyMapping mapKey, waypointKey;

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitializeClient() {
		HudManager hud = HudManager.get();
		// Порядок = порядок отрисовки (нижние — поверх верхних)
		hud.register(new ScreenFxModule());
		hud.register(new kz.alish.aurorahud.music.MusicModule());
		hud.register(new CompassModule());
		hud.register(new InfoModule());
		hud.register(new kz.alish.aurorahud.hud.modules.RouteModule());
		hud.register(new BiomeTitleModule());
		hud.register(new EffectsModule());
		hud.register(new EquipmentModule());
		hud.register(new PickupFeedModule());
		hud.register(new TargetModule());
		hud.register(new kz.alish.aurorahud.hud.modules.MinimapModule());
		hud.register(new kz.alish.aurorahud.hud.modules.NearbyModule());
		hud.register(new kz.alish.aurorahud.combat.CombatModule());
		hud.register(new kz.alish.aurorahud.voice.VoiceModule());
		hud.register(new kz.alish.aurorahud.stream.StreamChatModule());
		hud.register(new kz.alish.aurorahud.schem.BuildModule());
		hud.register(new kz.alish.aurorahud.hud.modules.ServerModule());
		hud.register(new kz.alish.aurorahud.hud.modules.PerformanceModule());
		hud.register(new kz.alish.aurorahud.hud.modules.ComboModule());
		hud.register(new kz.alish.aurorahud.hud.modules.ConsumablesModule());
		hud.register(new kz.alish.aurorahud.hud.modules.KeystrokesModule());
		hud.register(new kz.alish.aurorahud.hud.modules.ClockModule());
		hud.register(new kz.alish.aurorahud.hud.modules.SessionStatsModule());
		hud.register(new kz.alish.aurorahud.hud.modules.BlockInfoModule());
		hud.register(new FlightModule());
		hud.register(new DamageDirectionModule());
		hud.register(new CrosshairModule());
		hud.register(new XpModule());
		hud.register(new ArmorModule());
		hud.register(new AirModule());
		hud.register(new MountModule());
		hud.register(new HealthModule());
		hud.register(new FoodModule());
		hud.register(new HotbarModule());
		kz.alish.aurorahud.world.WorldFx.settings = hud.registerGroup(new kz.alish.aurorahud.world.WorldSettings());
		kz.alish.aurorahud.inventory.InventoryFx.settings = hud.registerGroup(new kz.alish.aurorahud.inventory.InventorySettings());
		kz.alish.aurorahud.fx.AlertFx.settings = hud.registerGroup(new kz.alish.aurorahud.fx.AlertSettings());
		kz.alish.aurorahud.fx.ZoomFx.settings = hud.registerGroup(new kz.alish.aurorahud.fx.ZoomSettings());
		kz.alish.aurorahud.perf.PerfFx.settings = hud.registerGroup(new kz.alish.aurorahud.perf.PerfSettings());
		kz.alish.aurorahud.map.MapScanner.settings = hud.registerGroup(new kz.alish.aurorahud.map.MapSettings());
		kz.alish.aurorahud.vanilla.VanillaElementsSettings vanillaUi = hud.registerGroup(new kz.alish.aurorahud.vanilla.VanillaElementsSettings());
		kz.alish.aurorahud.cosmetics.CosmeticsFx.settings = hud.registerGroup(new kz.alish.aurorahud.cosmetics.CosmeticsSettings());
		kz.alish.aurorahud.fx.FreelookFx.settings = hud.registerGroup(new kz.alish.aurorahud.fx.FreelookSettings());
		kz.alish.aurorahud.map.Markers.settings = hud.registerGroup(new kz.alish.aurorahud.map.MarkerSettings());
		kz.alish.aurorahud.menu.MenuFx.settings = hud.registerGroup(new kz.alish.aurorahud.menu.MenuSettings());
		kz.alish.aurorahud.ui.UiStyle.settings = hud.registerGroup(new kz.alish.aurorahud.ui.UiStyleSettings());
		kz.alish.aurorahud.extras.ExtrasFx.settings = hud.registerGroup(new kz.alish.aurorahud.extras.ExtrasSettings());
		kz.alish.aurorahud.combat.CombatFx.settings = hud.registerGroup(new kz.alish.aurorahud.combat.CombatSettings());
		kz.alish.aurorahud.trade.AutoTrade.settings = hud.registerGroup(new kz.alish.aurorahud.trade.AutoTradeSettings());
		kz.alish.aurorahud.sort.ChestSorter.settings = hud.registerGroup(new kz.alish.aurorahud.sort.ChestSortSettings());
		kz.alish.aurorahud.schem.BuildFx.settings = hud.registerGroup(new kz.alish.aurorahud.schem.BuildSettings());
		kz.alish.aurorahud.stream.TwitchChat.settings = hud.registerGroup(new kz.alish.aurorahud.stream.StreamSettings());
		kz.alish.aurorahud.stream.WorldPanels.settings = hud.registerGroup(new kz.alish.aurorahud.stream.PanelSettings());
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(c -> { kz.alish.aurorahud.stream.Tts.shutdown(); kz.alish.aurorahud.stream.TikTokChat.close(); kz.alish.aurorahud.stream.AvatarBridge.stop(); });
		kz.alish.aurorahud.stream.Moments.settings = hud.registerGroup(new kz.alish.aurorahud.stream.MomentSettings());
		kz.alish.aurorahud.stream.Filming.settings = hud.registerGroup(new kz.alish.aurorahud.stream.FilmingSettings());
		kz.alish.aurorahud.voice.VoiceFx.settings = hud.registerGroup(new kz.alish.aurorahud.voice.VoiceSettings());
		kz.alish.aurorahud.music.Music.settings = hud.registerGroup(new kz.alish.aurorahud.music.MusicSettings());
		kz.alish.aurorahud.music.Beat.settings = hud.registerGroup(new kz.alish.aurorahud.music.BeatSettings());
		kz.alish.aurorahud.ambient.AmbientFx.settings = hud.registerGroup(new kz.alish.aurorahud.ambient.AmbientSettings());
		kz.alish.aurorahud.motion.MotionFx.hands = hud.registerGroup(new kz.alish.aurorahud.motion.MotionSettings());
		kz.alish.aurorahud.motion.MotionFx.camera = hud.registerGroup(new kz.alish.aurorahud.motion.CameraSettings());
		hud.load();
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(c -> {
			kz.alish.aurorahud.music.Music.stop();
			kz.alish.aurorahud.map.MapStorage.shutdown();
		});
		net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(c -> {
			long t0 = kz.alish.aurorahud.perf.Prof.start();
			kz.alish.aurorahud.ambient.AmbientFx.render(c);
			kz.alish.aurorahud.music.LyricWorld.render(c);
			kz.alish.aurorahud.perf.Prof.end(1, t0);
		});
		kz.alish.aurorahud.menu.MenuFx.register();
		net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(c -> { long t0 = kz.alish.aurorahud.perf.Prof.start(); kz.alish.aurorahud.map.Markers.renderWorld(c); kz.alish.aurorahud.perf.Prof.end(1, t0); });
		net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(c -> { long t0 = kz.alish.aurorahud.perf.Prof.start(); kz.alish.aurorahud.extras.ExtrasFx.renderWorld(c); kz.alish.aurorahud.perf.Prof.end(1, t0); });
		net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(c -> { long t0 = kz.alish.aurorahud.perf.Prof.start(); kz.alish.aurorahud.combat.CombatFx.renderWorld(c); kz.alish.aurorahud.perf.Prof.end(1, t0); });
		kz.alish.aurorahud.combat.CombatFx.register();
		kz.alish.aurorahud.trade.AutoTrade.register();
		kz.alish.aurorahud.sort.ChestSorter.registerEvents();
		net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(c -> { long t0 = kz.alish.aurorahud.perf.Prof.start(); kz.alish.aurorahud.schem.BuildFx.renderWorld(c); kz.alish.aurorahud.perf.Prof.end(1, t0); });
		net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(c -> { long t0 = kz.alish.aurorahud.perf.Prof.start(); kz.alish.aurorahud.sort.ChestSorter.renderWorld(c); kz.alish.aurorahud.perf.Prof.end(1, t0); });
		net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(c -> { long t0 = kz.alish.aurorahud.perf.Prof.start(); kz.alish.aurorahud.cosmetics.CosmeticsRender.render(c); kz.alish.aurorahud.perf.Prof.end(1, t0); });
		for (kz.alish.aurorahud.vanilla.VanillaElementsSettings.Element el : vanillaUi.elements) {
			HudElementRegistry.replaceElement(el.id, original -> (graphics, tracker) -> {
				// компас вверху по центру закрывал полосу босса и боя — опускаем её под него
				int under = el.id.equals(VanillaHudElements.BOSS_BAR) && hud.masterOn() ? kz.alish.aurorahud.vanilla.VanillaElementsSettings.underCompass(hud) : 0;
				if (!hud.masterOn() || !el.changed() && under == 0) {
					original.render(graphics, tracker);
					return;
				}
				if (el.hide.on()) return;
				float px = el.pivotX * graphics.guiWidth(), py = el.pivotY * graphics.guiHeight();
				float s = el.scale.f();
				graphics.pose().pushMatrix();
				graphics.pose().translate(px + el.dx.i(), py + el.dy.i() + (el.dy.i() == 0 ? under : 0));
				graphics.pose().scale(s, s);
				graphics.pose().translate(-px, -py);
				try {
					original.render(graphics, tracker);
				} finally {
					graphics.pose().popMatrix();
				}
			});
		}
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
				client.execute(() -> kz.alish.aurorahud.map.MapStorage.get().close()));
		kz.alish.aurorahud.inventory.InventoryFx.register();
		net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register(kz.alish.aurorahud.world.WorldFx::beforeOutline);

		// Наш HUD рисуется перед чатом, чтобы чат оставался сверху
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id("hud"), (g, tr) -> {
			long t0 = kz.alish.aurorahud.perf.Prof.start();
			hud.render(g, tr);
			kz.alish.aurorahud.perf.Prof.end(0, t0);
			kz.alish.aurorahud.perf.Prof.frame();
			kz.alish.aurorahud.perf.FpsCheck.overlay(g);
			kz.alish.aurorahud.perf.FpsCheck.frame();
		});

		// Ванильные элементы прячутся только если соответствующий модуль включён и «скрывать ванильный» = да
		Map<Identifier, List<HudModule>> owners = new HashMap<>();
		for (HudModule m : hud.modules()) {
			for (Identifier v : m.replacedVanilla()) owners.computeIfAbsent(v, k -> new ArrayList<>()).add(m);
		}
		for (Map.Entry<Identifier, List<HudModule>> e : owners.entrySet()) {
			List<HudModule> ms = e.getValue();
			HudElementRegistry.replaceElement(e.getKey(), original -> (graphics, tracker) -> {
				for (HudModule m : ms) {
					if (m.suppressesVanilla(e.getKey())) return;
				}
				original.render(graphics, tracker);
			});
		}

		KeyMapping.Category category = KeyMapping.Category.register(id("main"));
		openConfig = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.config", InputConstants.Type.KEYBOARD, InputConstants.KEY_RSHIFT, category));
		openEditor = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.editor", InputConstants.Type.KEYBOARD, InputConstants.KEY_H, category));
		kz.alish.aurorahud.fx.ZoomFx.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.zoom", InputConstants.Type.KEYBOARD, InputConstants.KEY_C, category));
		mapKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.map", InputConstants.Type.KEYBOARD, InputConstants.KEY_Y, category));
		waypointKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.waypoint", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, category));
		kz.alish.aurorahud.fx.FreelookFx.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.freelook", InputConstants.Type.KEYBOARD, InputConstants.KEY_LALT, category));
		toggleHud = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.toggle", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping hitboxKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.hitboxes", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping voiceFxKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.voice_effect", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping sortKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.chest_sort", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping ttsSkipKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.tts_skip", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping ttsMuteKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.tts_mute", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping buildKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.build", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping pos1Key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.build_pos1", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping pos2Key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.build_pos2", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping soundboardKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.soundboard", InputConstants.Type.KEYBOARD, InputConstants.KEY_U, category));
		kz.alish.aurorahud.stream.Questions.doneKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.question_done", InputConstants.Type.KEYBOARD, InputConstants.KEY_DOWN, category));
		kz.alish.aurorahud.stream.Questions.recallKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.question_recall", InputConstants.Type.KEYBOARD, InputConstants.KEY_RIGHT, category));
		kz.alish.aurorahud.stream.Questions.undoKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.question_undo", InputConstants.Type.KEYBOARD, InputConstants.KEY_LEFT, category));
		kz.alish.aurorahud.stream.Questions.answerKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.question_answer", InputConstants.Type.KEYBOARD, InputConstants.KEY_UP, category));
		kz.alish.aurorahud.stream.Questions.listKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.stream_chat", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, category));
		kz.alish.aurorahud.stream.Questions.followKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.question_follow", InputConstants.Type.KEYBOARD, InputConstants.KEY_X, category));
		KeyMapping playerKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.music", InputConstants.Type.KEYBOARD, InputConstants.KEY_J, category));
		KeyMapping playKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.music_play", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping nextKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.music_next", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping prevKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.music_prev", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping lyricsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.music_lyrics", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		KeyMapping momentKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.moment", InputConstants.Type.KEYBOARD, InputConstants.KEY_GRAVE, category));
		KeyMapping filmingKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.filming", InputConstants.Type.KEYBOARD, InputConstants.KEY_F7, category));
		KeyMapping profileKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.aurorahud.next_profile", InputConstants.Type.KEYBOARD, InputConstants.KEY_F6, category));
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
			// в прошлых версиях у звуков клавиши не было, и это сохранилось в настройках игры: назначаем один раз
			var mem = kz.alish.aurorahud.gui.UiMemory.get();
			if (mem.soundKey) return;
			mem.soundKey = true;
			mem.save();
			InputConstants.Key k = InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_U);
			for (KeyMapping o : mc.options.keyMappings) if (o != soundboardKey && !o.getName().startsWith("key.debug") && KeyMappingHelper.getBoundKeyOf(o).equals(k)) {
				if (!soundboardKey.isUnbound() && KeyMappingHelper.getBoundKeyOf(soundboardKey).equals(k)) soundboardKey.setKey(InputConstants.UNKNOWN);
				KeyMapping.resetMapping();
				return;
			}
			if (soundboardKey.isUnbound()) soundboardKey.setKey(k);
			KeyMapping.resetMapping();
			mc.options.save();
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (momentKey.consumeClick()) kz.alish.aurorahud.stream.Moments.manual(mc);
			while (filmingKey.consumeClick()) kz.alish.aurorahud.stream.Filming.toggle(mc);
			while (profileKey.consumeClick()) if (!kz.alish.aurorahud.perf.FpsCheck.running()) mc.gui.hud.setOverlayMessage(Component.literal(hud.nextProfile()), false);
			kz.alish.aurorahud.stream.Moments.tick(mc);
			kz.alish.aurorahud.perf.FpsCheck.tick(mc);
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			kz.alish.aurorahud.music.Music.tick(mc);
			kz.alish.aurorahud.ambient.AmbientFx.tick(mc);
			while (playerKey.consumeClick()) if (mc.gui.screen() == null) mc.gui.setScreen(new kz.alish.aurorahud.music.MusicScreen(null));
			while (playKey.consumeClick()) kz.alish.aurorahud.music.Music.toggle();
			while (nextKey.consumeClick()) kz.alish.aurorahud.music.Music.next();
			while (prevKey.consumeClick()) kz.alish.aurorahud.music.Music.prev();
			while (lyricsKey.consumeClick()) {
				var k = kz.alish.aurorahud.music.Music.settings.karaoke;
				k.toggle();
				hud.save();
				mc.gui.hud.setOverlayMessage(Component.literal(k.on() ? "Караоке в мире включено" : "Караоке в мире выключено"), false);
			}
		});
		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			kz.alish.aurorahud.extras.InvMove.tick(mc);
			kz.alish.aurorahud.extras.AutoRefill.tick(mc);
			kz.alish.aurorahud.extras.AutoTool.tick(mc);
			kz.alish.aurorahud.extras.ScreenshotClipboard.tick(mc);
			kz.alish.aurorahud.net.PingTracker.tick(mc);
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			long tickA = kz.alish.aurorahud.perf.Prof.start();
			while (hitboxKey.consumeClick()) kz.alish.aurorahud.combat.CombatFx.toggleHitboxes();
			while (voiceFxKey.consumeClick()) {
				var vs = kz.alish.aurorahud.voice.VoiceFx.settings;
				if (vs != null) {
					vs.effect.cycle(1);
					hud.save();
					mc.gui.hud.setOverlayMessage(Component.literal("Голос: " + vs.effect.e().label()), false);
				}
			}
			while (soundboardKey.consumeClick()) if (mc.gui.screen() == null) mc.gui.setScreen(new kz.alish.aurorahud.voice.SoundboardScreen());
			kz.alish.aurorahud.combat.CombatFx.tick(mc);
			kz.alish.aurorahud.trade.AutoTrade.tick(mc);
			while (sortKey.consumeClick()) kz.alish.aurorahud.sort.ChestSorter.toggle();
			kz.alish.aurorahud.sort.ChestSorter.tick(mc);
			while (buildKey.consumeClick()) if (mc.gui.screen() == null) mc.gui.setScreen(new kz.alish.aurorahud.schem.BuildScreen());
			while (pos1Key.consumeClick()) kz.alish.aurorahud.schem.BuildFx.setPos1();
			while (pos2Key.consumeClick()) kz.alish.aurorahud.schem.BuildFx.setPos2();
			kz.alish.aurorahud.schem.BuildFx.tick(mc);
			kz.alish.aurorahud.stream.TwitchChat.tick(mc);
			kz.alish.aurorahud.stream.Questions.tick(mc);
			kz.alish.aurorahud.stream.Tts.tick();
			kz.alish.aurorahud.stream.AvatarBridge.tick(mc);
			while (ttsSkipKey.consumeClick()) kz.alish.aurorahud.stream.Tts.skip();
			while (ttsMuteKey.consumeClick()) {
				kz.alish.aurorahud.stream.Tts.toggleMute();
				mc.gui.hud.setOverlayMessage(Component.literal(kz.alish.aurorahud.stream.Tts.muted() ? "🔇 Озвучка чата выключена" : "🔊 Озвучка чата включена"), false);
			}
			kz.alish.aurorahud.voice.VoiceFx.tick();
			kz.alish.aurorahud.cosmetics.CosmeticSync.tick(mc);
			kz.alish.aurorahud.perf.Prof.end(2, tickA);
		});

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			long tickT0 = kz.alish.aurorahud.perf.Prof.start();
			kz.alish.aurorahud.perf.PerfFx.tick(mc);
			hud.tick(mc);
			kz.alish.aurorahud.map.MapScanner.tick(mc);
			kz.alish.aurorahud.cosmetics.CosmeticsFx.tick(mc);
			kz.alish.aurorahud.fx.FreelookFx.tick(mc);
			while (mapKey.consumeClick()) {
				if (mc.gui.screen() != null || mc.player == null) continue;
				if (kz.alish.aurorahud.stream.Filming.map()) mc.gui.hud.setOverlayMessage(Component.literal("🎬 Режим съёмки: карта спрятана. Выключить — F7"), false);
				else mc.gui.setScreen(new kz.alish.aurorahud.gui.MapScreen());
			}
			while (waypointKey.consumeClick()) {
				if (mc.player != null && kz.alish.aurorahud.map.MapStorage.get().dimension() != null) {
					var wps = kz.alish.aurorahud.map.Waypoints.get();
					String name = "Метка " + (wps.all().size() + 1);
					var wp = new kz.alish.aurorahud.map.Waypoint(name, mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(),
							wps.nextColor(), kz.alish.aurorahud.map.MapStorage.get().dimension());
					wps.add(wp);
					var ms = kz.alish.aurorahud.map.MapScanner.settings;
					wps.changed();
					boolean shift = (GLFW.glfwGetKey(mc.getWindow().handle(), InputConstants.KEY_LSHIFT) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(mc.getWindow().handle(), InputConstants.KEY_RSHIFT) == GLFW.GLFW_PRESS);
					if (mc.gui.screen() == null && ms != null && (ms.editOnPlace.on() || shift)) {
						mc.gui.setScreen(kz.alish.aurorahud.gui.MarkEditScreen.waypoint(null, wp, true));
					} else {
						mc.gui.hud.setOverlayMessage(Component.literal("✔ Метка «" + name + "» поставлена · Shift+B — с названием и иконкой"), false);
					}
				}
			}
			kz.alish.aurorahud.fx.AlertFx.tick(mc);
			kz.alish.aurorahud.fx.ZoomFx.tick(mc);
			kz.alish.aurorahud.extras.ExtrasFx.tick(mc);
			kz.alish.aurorahud.perf.Prof.end(2, tickT0);
			kz.alish.aurorahud.perf.Prof.tickDone();
			while (openConfig.consumeClick()) {
				if (mc.gui.screen() == null) mc.gui.setScreen(new ConfigScreen(null));
			}
			while (openEditor.consumeClick()) {
				if (mc.gui.screen() == null) mc.gui.setScreen(new EditorScreen(null));
			}
			while (toggleHud.consumeClick()) {
				hud.general.master.toggle();
				hud.save();
				if (mc.player != null) {
					mc.gui.hud.setOverlayMessage(Component.literal(hud.masterOn() ? "Aurora HUD включён" : "Aurora HUD выключен"), false);
				}
			}
		});
		LOGGER.info("Aurora HUD: {} модулей загружено", hud.modules().size());
	}
}
