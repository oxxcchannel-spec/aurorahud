package kz.alish.aurorahud.perf;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** «Максимальный FPS» одной кнопкой для слабого ноутбука и встроенной графики — с возможностью вернуть всё как было. */
public final class VanillaPreset {
	private VanillaPreset() {
	}

	private static Map<String, OptionInstance<?>> options(Options o) {
		Map<String, OptionInstance<?>> m = new LinkedHashMap<>();
		m.put("render", o.renderDistance());
		m.put("simulation", o.simulationDistance());
		m.put("entity_scale", o.entityDistanceScaling());
		m.put("clouds", o.cloudStatus());
		m.put("particles", o.particles());
		m.put("shadows", o.entityShadows());
		m.put("biome_blend", o.biomeBlendRadius());
		m.put("ao", o.ambientOcclusion());
		m.put("vsync", o.enableVsync());
		m.put("blur", o.menuBackgroundBlurriness());
		m.put("bob", o.bobView());
		return m;
	}

	private static Path file() {
		return HudManager.get().dataDir().resolve("vanilla_backup.json");
	}

	public static boolean hasBackup() {
		return Files.exists(file());
	}

	/** Применить. Возвращает текст для подсказки. */
	public static String apply(Minecraft mc, boolean hard) {
		Options o = mc.options;
		try {
			if (!hasBackup()) {
				JsonObject b = new JsonObject();
				for (var e : options(o).entrySet()) {
					Object v = e.getValue().get();
					b.addProperty(e.getKey(), v instanceof Enum<?> en ? en.name() : String.valueOf(v));
				}
				Files.createDirectories(file().getParent());
				Files.writeString(file(), new Gson().toJson(b), StandardCharsets.UTF_8);
			}
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Не удалось сохранить настройки для отката", e);
		}
		int rd = hard ? 6 : 8;
		if (o.renderDistance().get() > rd) o.renderDistance().set(rd);
		if (o.simulationDistance().get() > 5) o.simulationDistance().set(5);
		if (o.entityDistanceScaling().get() > (hard ? 0.5 : 0.75)) o.entityDistanceScaling().set(hard ? 0.5 : 0.75);
		o.cloudStatus().set(CloudStatus.OFF);
		o.particles().set(hard ? ParticleStatus.MINIMAL : ParticleStatus.DECREASED);
		o.entityShadows().set(false);
		o.biomeBlendRadius().set(0);
		if (hard) o.ambientOcclusion().set(false);
		o.enableVsync().set(false);
		o.menuBackgroundBlurriness().set(0);
		o.save();
		if (mc.levelRenderer != null) mc.levelExtractor.allChanged();
		return (hard ? "Жёсткий" : "Сбалансированный") + " пресет применён: прорисовка " + o.renderDistance().get() + ", облака и тени выкл.";
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static String restore(Minecraft mc) {
		if (!hasBackup()) return "Нечего возвращать";
		try {
			JsonObject b = new Gson().fromJson(Files.readString(file(), StandardCharsets.UTF_8), JsonObject.class);
			for (var e : options(mc.options).entrySet()) {
				if (!b.has(e.getKey())) continue;
				String s = b.get(e.getKey()).getAsString();
				OptionInstance opt = e.getValue();
				Object cur = opt.get();
				Object v;
				if (cur instanceof Integer) v = Integer.parseInt(s);
				else if (cur instanceof Double) v = Double.parseDouble(s);
				else if (cur instanceof Boolean) v = Boolean.parseBoolean(s);
				else if (cur instanceof Enum<?> en) v = Enum.valueOf(en.getDeclaringClass(), s);
				else continue;
				try {
					opt.set(v);
				} catch (Exception ignored) {
				}
			}
			mc.options.save();
			Files.deleteIfExists(file());
			if (mc.levelRenderer != null) mc.levelExtractor.allChanged();
			return "Настройки графики возвращены как были";
		} catch (Exception e) {
			return "Не удалось вернуть: " + e.getMessage();
		}
	}
}
