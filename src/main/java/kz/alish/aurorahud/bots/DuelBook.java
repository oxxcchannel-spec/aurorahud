package kz.alish.aurorahud.bots;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Победы и поражения по наборам и уровень «умного» бота. Лежит в папке мира. */
final class DuelBook {
	private static JsonObject data;
	private static Path file;

	private DuelBook() {
	}

	private static JsonObject kit(ServerPlayer p, String kit) {
		Path f = p.level().getServer().getWorldPath(LevelResource.ROOT).resolve("aurora_duels.json");
		if (data == null || !f.equals(file)) {
			file = f;
			data = null;
			try {
				if (Files.exists(f)) data = new Gson().fromJson(Files.readString(f, StandardCharsets.UTF_8), JsonObject.class);
			} catch (Exception ignored) {
				// файл испорчен — начнём заново
			}
			if (data == null) data = new JsonObject();
		}
		String id = p.getUUID().toString();
		if (!data.has(id)) data.add(id, new JsonObject());
		JsonObject mine = data.getAsJsonObject(id);
		if (!mine.has(kit)) mine.add(kit, new JsonObject());
		return mine.getAsJsonObject(kit);
	}

	private static double num(JsonObject o, String k, double def) {
		return o.has(k) ? o.get(k).getAsDouble() : def;
	}

	static double level(ServerPlayer p, String kit) {
		return Mth.clamp(num(kit(p, kit), "level", 0.7), 0, 3);
	}

	/** left — сколько здоровья осталось у победителя: разгром двигает уровень сильнее. */
	static void record(ServerPlayer p, String kit, boolean win, boolean smart, float left) {
		JsonObject o = kit(p, kit);
		o.addProperty(win ? "wins" : "losses", (int) num(o, win ? "wins" : "losses", 0) + 1);
		if (smart) {
			double step = 0.12 + 0.2 * Mth.clamp(left / 20f, 0, 1);
			o.addProperty("level", Mth.clamp(level(p, kit) + (win ? step : -step), 0, 3));
		}
		try {
			Files.writeString(file, new Gson().toJson(data), StandardCharsets.UTF_8);
		} catch (Exception ignored) {
			// не сохранилось — не страшно
		}
	}

	static int[] score(ServerPlayer p, String kit) {
		JsonObject o = kit(p, kit);
		return new int[]{(int) num(o, "wins", 0), (int) num(o, "losses", 0)};
	}
}
