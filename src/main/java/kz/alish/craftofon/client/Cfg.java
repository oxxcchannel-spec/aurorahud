package kz.alish.craftofon.client;

import com.google.gson.GsonBuilder;
import kz.alish.craftofon.voice.Voice;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Настройки телефона: config/craftofon.json. */
public final class Cfg {
	public int ringtone = 0;
	public float ringVolume = 0.8f, voice = 1.3f, micGain = 1f, around = 0.6f;
	/** trubka — глухой звук как из трубки, auto — выравнивать громкость, share — собеседник слышит звуки вокруг меня. */
	public boolean trubka = false, auto = true, share = true, denoise = true, silent = false, overlay = true;
	/** Можно ли найти меня по нику с другого сервера. По номеру можно всегда. */
	public boolean findable = true;
	public String mic = "";
	/** 0 — экономно, 1 — средне, 2 — чётко. */
	public int video = 1;
	/** 0–3 — блоки, 4–7 — живые обои. */
	public int wallpaper = 4;
	/** Цвет корпуса и цвет темы. */
	public int body = 0, theme = 0;
	/** Какой вид уже показывали: 2 — новый, с живыми обоями. */
	public int look = 0;
	/** Насколько далеко камера в селфи, кружках и видеозвонке, в блоках. */
	public float dist = 2.4f;
	/** Размер телефона: 0 — мелкий, 1 — средний, 2 — крупный. */
	public int size = 1;
	/** Снимок из альбома вместо обоев, пустая строка — обычные обои. */
	public String photo = "";
	/** Рекорды остальных игр. */
	public java.util.Map<String, Integer> records = new java.util.HashMap<>();
	/** Игра «Блоки»: рекорд и незаконченная партия. */
	public int best = 0;
	public String blocks = "";

	private static Cfg inst;

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("craftofon.json");
	}

	public static Cfg get() {
		if (inst == null) {
			try {
				inst = new GsonBuilder().create().fromJson(Files.readString(file()), Cfg.class);
			} catch (Exception ignored) {
			}
			if (inst == null) inst = new Cfg();
			inst.ringtone = Math.floorMod(inst.ringtone, 4);
			if (inst.look < 2) {   // первый запуск с новым видом: обычный серый фон меняем на живой, своё фото и выбранные обои не трогаем
				inst.look = 2;
				if (inst.wallpaper == 0) inst.wallpaper = 4;
			}
			inst.wallpaper = Math.floorMod(inst.wallpaper, 8);
			inst.body = Math.floorMod(inst.body, Look.BODY_NAMES.length);
			inst.theme = Math.floorMod(inst.theme, Look.THEME_NAMES.length);
			inst.video = Math.max(0, Math.min(2, inst.video));
			inst.size = Math.max(0, Math.min(2, inst.size));
			if (inst.records == null) inst.records = new java.util.HashMap<>();
			if (inst.photo == null) inst.photo = "";
			if (inst.mic == null) inst.mic = "";
			if (inst.blocks == null) inst.blocks = "";
		}
		return inst;
	}

	public void save() {
		try {
			Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(this));
		} catch (Exception ignored) {
		}
		apply();
	}

	public void apply() {
		Voice.phoneEffect = trubka;
		Voice.auto = auto;
		Voice.denoise = denoise;
		Cam.dist = Math.max(1, Math.min(6, dist));
		Voice.volume = voice;
		Voice.micGain = micGain;
		Voice.micName = mic;
	}
}
