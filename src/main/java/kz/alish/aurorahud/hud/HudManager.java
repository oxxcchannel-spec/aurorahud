package kz.alish.aurorahud.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Draw;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Сердце мода: список модулей, их отрисовка, тик, сохранение. */
public final class HudManager {
	private static final HudManager INSTANCE = new HudManager();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	public static final int PROFILE_SLOTS = 6;

	public final GeneralSettings general = new GeneralSettings();
	public final ThemeSettings theme = new ThemeSettings();
	private final List<HudModule> modules = new ArrayList<>();
	private final List<SettingsGroup> extraGroups = new ArrayList<>();
	public final HudContext ctx = new HudContext();

	private long lastFrame = -1;
	private float clock;
	private float lastActivity;
	private float combatUntil = -1;
	public boolean editing;

	public static HudManager get() {
		return INSTANCE;
	}

	public void register(HudModule m) {
		modules.add(m);
	}

	/** Группа настроек без отрисовки на HUD (мир, инвентарь). */
	public <G extends SettingsGroup> G registerGroup(G g) {
		extraGroups.add(g);
		return g;
	}

	public List<HudModule> modules() {
		return Collections.unmodifiableList(modules);
	}

	/** Все группы настроек для экрана конфигурации. */
	public List<SettingsGroup> groups() {
		List<SettingsGroup> l = new ArrayList<>();
		l.add(general);
		l.add(theme);
		l.addAll(extraGroups);
		l.addAll(modules);
		return l;
	}

	public boolean masterOn() {
		return general.master.on();
	}

	// ---------------- события ----------------

	public void activity(HudContext c) {
		lastActivity = c.time;
	}

	public void combat(HudContext c) {
		combatUntil = c.time + general.combatTime.i();
		activity(c);
	}

	public boolean inCombat() {
		return clock < combatUntil;
	}

	// ---------------- тик ----------------

	public void tick(Minecraft mc) {
		if (mc.player == null) return;
		ctx.mc = mc;
		ctx.player = mc.player;
		ctx.time = clock;
		for (HudModule m : modules) {
			if (m.enabled.on()) m.tick(mc, ctx);
		}
	}

	// ---------------- отрисовка ----------------

	public void render(GuiGraphicsExtractor g, DeltaTracker tracker) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (!masterOn() && !editing) return;

		long now = System.nanoTime();
		float dt = lastFrame < 0 ? 0 : (now - lastFrame) / 1_000_000_000f;
		lastFrame = now;
		dt = Math.min(dt, 0.1f);
		clock += dt;

		ctx.mc = mc;
		ctx.player = mc.player;
		ctx.dt = dt;
		ctx.time = clock;
		ctx.animSpeed = general.animSpeed.f();
		ctx.editing = editing;
		ctx.screenW = g.guiWidth();
		ctx.screenH = g.guiHeight();
		general.applyToDraw();
		var beat = kz.alish.aurorahud.music.Beat.settings;
		float glow = beat != null && beat.hud.on() ? kz.alish.aurorahud.music.Beat.pulse() : 0;
		Draw.panelGlow = glow > 0.02f ? kz.alish.aurorahud.render.Colors.withAlpha(kz.alish.aurorahud.music.Music.color(), Math.round(Math.min(1, glow) * 120)) : 0;

		boolean idle = clock - lastActivity > general.idleDelay.i();
		boolean screenHide = !editing && general.hideInScreens.on() && mc.gui.screen() != null
				&& !(mc.gui.screen() instanceof kz.alish.aurorahud.gui.UiScreen);
		boolean f3Hide = !editing && general.hideInF3.on() && mc.getDebugOverlay().showDebugScreen();
		for (HudModule m : modules) {
			if (kz.alish.aurorahud.stream.Filming.hides(m.id) && !editing || kz.alish.aurorahud.perf.FpsCheck.hideHud) {
				m.shown = 0;
				continue;
			}
			if (!m.enabled.on()) {
				m.shown = 0;
				continue;
			}
			float target;
			if (editing) target = 1f;
			else if (screenHide || (f3Hide && m.positionable())) target = 0f;
			else if (kz.alish.aurorahud.fx.ZoomFx.hidesHud()) target = 0f;
			else if (!m.isActive(ctx)) target = 0f;
			else target = switch (m.visibility.e()) {
				case ALWAYS -> 1f;
				case FADE_IDLE -> idle ? general.idleOpacity.f() : 1f;
				case COMBAT -> inCombat() ? 1f : 0f;
				case NOT_COMBAT -> inCombat() ? 0f : 1f;
				case CHANGES -> clock - m.lastChange < general.changesTime.i() ? 1f : 0f;
			};
			m.shown = Anim.approach(m.shown, target, 8f * ctx.animSpeed, dt);
			if (m.shown < 0.01f) continue;

			m.layout(ctx);
			float s = m.effScale();
			g.pose().pushMatrix();
			if (m.positionable()) {
				g.pose().translate(m.screenX, m.screenY);
				float k = m.shown;
				switch (general.appear.e()) {
					case SLIDE -> {
						// модули у нижнего края выезжают снизу, остальные — сверху
						float dir = m.anchor.e().fy > 0.6f ? 1f : -1f;
						g.pose().translate(0, (1f - kz.alish.aurorahud.render.Anim.easeOutCubic(k)) * 12f * dir);
					}
					case SCALE -> {
						float sc = 0.8f + 0.2f * kz.alish.aurorahud.render.Anim.easeOutBack(k);
						float w = m.scaledW(ctx), h = m.scaledH(ctx);
						g.pose().translate(w / 2f, h / 2f);
						g.pose().scale(sc, sc);
						g.pose().translate(-w / 2f, -h / 2f);
					}
					default -> {
					}
				}
				g.pose().scale(s, s);
			}
			float vis = general.appear.is(GeneralSettings.Appear.NONE) ? (m.shown > 0.5f ? 1f : 0f) : m.shown;
			Draw.alpha = Math.max(0f, Math.min(1f, vis * m.opacity.f()));
			try {
				m.render(g, ctx);
			} catch (Exception e) {
				AuroraHud.LOGGER.error("Модуль {} упал при отрисовке", m.id, e);
				m.enabled.set(false);
			}
			g.pose().popMatrix();
		}
		Draw.alpha = 1f;
		Draw.panelGlow = 0;
		kz.alish.aurorahud.music.MusicToast.render(g, dt);
		kz.alish.aurorahud.fx.ZoomFx.renderOverlay(g);
		if (!editing) kz.alish.aurorahud.map.Markers.renderHud(g);
	}

	// ---------------- сохранение ----------------

	private Path dir() {
		return FabricLoader.getInstance().getConfigDir().resolve("aurorahud");
	}

	private Path mainFile() {
		return FabricLoader.getInstance().getConfigDir().resolve("aurorahud.json");
	}

	public Path profileFile(int slot) {
		return dir().resolve("profiles").resolve("slot_" + slot + ".json");
	}

	public Path dataDir() {
		return dir();
	}

	public JsonObject toJson() {
		JsonObject root = new JsonObject();
		root.addProperty("format", 3);
		JsonObject gs = new JsonObject();
		for (SettingsGroup g : groups()) gs.add(g.id, g.toJson());
		root.add("groups", gs);
		return root;
	}

	public void fromJson(JsonObject root) {
		if (root.has("groups")) {
			JsonObject gs = root.getAsJsonObject("groups");
			for (SettingsGroup g : groups()) {
				if (gs.has(g.id) && gs.get(g.id).isJsonObject()) g.fromJson(gs.getAsJsonObject(g.id));
			}
		}
		for (SettingsGroup g : groups()) g.afterLoad();
		// формат 1 → 2: переход на фиолетовую тему по умолчанию
		int format = root.has("format") ? root.get("format").getAsInt() : 1;
		// формат 3: Aurora 2.0 — «Тёмное стекло». Свою палитру, если её меняли, не трогаем
		if (format < 2 || (format < 3 && (theme.untouched(kz.alish.aurorahud.render.Theme.Preset.AMETHYST) || theme.untouched(kz.alish.aurorahud.render.Theme.Preset.VIOLET_NIGHT)))) {
			theme.preset.set(kz.alish.aurorahud.render.Theme.Preset.GLASS);
			theme.applyPreset();
		}
		if (format < 3 && general.radius.i() == 2) general.radius.set(5);
	}

	public String exportString() {
		return GSON.toJson(toJson());
	}

	/** @return true, если строку удалось разобрать. */
	public boolean importString(String s) {
		JsonObject o;
		try {
			o = JsonParser.parseString(s).getAsJsonObject();
		} catch (Exception e) {
			return false;
		}
		if (!o.has("groups")) return false;
		// чужой набор или профиль не должен посреди стрима открыть координаты
		var film = kz.alish.aurorahud.stream.Filming.settings;
		boolean filming = film != null && film.active.on();
		fromJson(o);
		if (film != null) film.active.set(filming);
		try {
			save();
		} catch (Exception e) {
			AuroraHud.LOGGER.error("Не удалось сохранить импортированные настройки", e);
		}
		return true;
	}

	public void load() {
		Path f = mainFile();
		if (Files.exists(f)) {
			try {
				JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
				if (!o.has("format") || o.get("format").getAsInt() < 3) {
					// перед обновлением до 2.0 сохраняем прежние настройки
					Path old = dir().resolve("backup-1.x.json");
					Files.createDirectories(dir());
					if (!Files.exists(old)) Files.copy(f, old);
				}
				fromJson(o);
				return;
			} catch (Exception e) {
				AuroraHud.LOGGER.warn("Не удалось прочитать конфиг, будут настройки по умолчанию", e);
			}
		}
		theme.applyPreset();
		for (SettingsGroup g : groups()) g.afterLoad();
	}

	public void save() {
		try {
			Files.createDirectories(mainFile().getParent());
			Files.writeString(mainFile(), exportString(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			AuroraHud.LOGGER.error("Не удалось сохранить конфиг", e);
		}
	}

	public boolean saveProfile(int slot) {
		try {
			Path p = profileFile(slot);
			Files.createDirectories(p.getParent());
			Files.writeString(p, exportString(), StandardCharsets.UTF_8);
			return true;
		} catch (IOException e) {
			AuroraHud.LOGGER.error("Не удалось сохранить профиль", e);
			return false;
		}
	}

	public boolean loadProfile(int slot) {
		Path p = profileFile(slot);
		if (!Files.exists(p)) return false;
		try {
			return importString(Files.readString(p, StandardCharsets.UTF_8));
		} catch (IOException e) {
			return false;
		}
	}

	// ---------------- переключение профилей ----------------

	/** 0 — обычный набор, которым пользовались до первого переключения. */
	private int activeProfile = -1;
	private final java.util.Map<Integer, String> profileNames = new java.util.TreeMap<>();

	private Path profileState() {
		return dir().resolve("profiles").resolve("state.json");
	}

	private void readState() {
		if (activeProfile >= 0) return;
		activeProfile = 0;
		try {
			if (!Files.exists(profileState())) return;
			JsonObject o = JsonParser.parseString(Files.readString(profileState(), StandardCharsets.UTF_8)).getAsJsonObject();
			activeProfile = o.get("active").getAsInt();
			for (var e : o.getAsJsonObject("names").entrySet()) profileNames.put(Integer.parseInt(e.getKey()), e.getValue().getAsString());
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Не удалось прочитать состояние профилей", e);
		}
	}

	private void writeState() {
		JsonObject o = new JsonObject(), n = new JsonObject();
		o.addProperty("active", activeProfile);
		for (var e : profileNames.entrySet()) n.addProperty(e.getKey().toString(), e.getValue());
		o.add("names", n);
		try {
			Files.createDirectories(profileState().getParent());
			Files.writeString(profileState(), GSON.toJson(o), StandardCharsets.UTF_8);
		} catch (IOException e) {
			AuroraHud.LOGGER.error("Не удалось сохранить состояние профилей", e);
		}
	}

	public int activeProfile() {
		readState();
		return activeProfile;
	}

	public String profileName(int slot) {
		readState();
		return profileNames.getOrDefault(slot, slot == 0 ? "Обычный" : "Профиль " + slot);
	}

	public void renameProfile(int slot, String name) {
		readState();
		if (name == null || name.isBlank()) profileNames.remove(slot);
		else profileNames.put(slot, name.trim());
		writeState();
	}

	/** Текущие настройки остаются в профиле, из которого уходим, поэтому ничего не теряется. */
	public boolean switchProfile(int slot) {
		readState();
		if (slot == activeProfile) return true;
		if (!Files.exists(profileFile(slot)) || !saveProfile(activeProfile) || !loadProfile(slot)) return false;
		activeProfile = slot;
		writeState();
		return true;
	}

	/** Следующий по кругу. Возвращает текст для подсказки. */
	public String nextProfile() {
		readState();
		for (int i = 1; i <= PROFILE_SLOTS; i++) {
			int s = (activeProfile + i) % (PROFILE_SLOTS + 1);
			if (s != activeProfile && Files.exists(profileFile(s))) return switchProfile(s) ? "Профиль: " + profileName(s) : "Профиль не загрузился";
		}
		return "Других профилей нет: Right Shift → Профили → «Готовые наборы»";
	}

	/** Готовые наборы на основе текущих настроек: отличаются тем, какие модули включены. */
	public void readyProfiles() {
		readState();
		String now = exportString();
		String[][] sets = {
				{"PvP", "target combat_hud combo damage_dir keystrokes consumables equipment effects crosshair", "session nearby music_hud biome_title pickup_feed block_info clock server flight build_hud"},
				{"Стройка", "block_info build_hud info minimap compass", "target combat_hud combo damage_dir keystrokes consumables session nearby"},
				{"Стрим", "keystrokes music_hud", "performance session nearby server info minimap block_info clock"}};
		int slot = 1;
		for (String[] set : sets) {
			while (slot <= PROFILE_SLOTS && Files.exists(profileFile(slot))) slot++;
			if (slot > PROFILE_SLOTS) break;
			List<String> on = List.of(set[1].split(" ")), off = List.of(set[2].split(" "));
			JsonObject o = JsonParser.parseString(now).getAsJsonObject(), gs = o.getAsJsonObject("groups");
			for (HudModule m : modules) {
				if (!gs.has(m.id) || !on.contains(m.id) && !off.contains(m.id)) continue;
				gs.getAsJsonObject(m.id).addProperty(m.enabled.key, on.contains(m.id));
			}
			try {
				Files.createDirectories(profileFile(slot).getParent());
				Files.writeString(profileFile(slot), GSON.toJson(o), StandardCharsets.UTF_8);
				profileNames.put(slot, set[0]);
			} catch (IOException e) {
				AuroraHud.LOGGER.error("Не удалось сохранить профиль", e);
			}
		}
		writeState();
	}

	public void resetEverything() {
		for (SettingsGroup g : groups()) g.resetAll();
		for (SettingsGroup g : groups()) g.afterLoad();
		save();
	}
}
