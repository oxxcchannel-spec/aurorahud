package kz.alish.auroraphone.client;

import com.google.gson.GsonBuilder;
import kz.alish.auroraphone.voice.Voice;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Настройки телефона: config/auroraphone.json. */
public final class Cfg {
	public int ringtone = 0;
	public float ringVolume = 0.8f, voiceVolume = 1f, micGain = 1f;
	public boolean phoneEffect = true, silent = false, overlay = true;
	/** Можно ли найти меня по нику. По номеру можно всегда. */
	public boolean findable = true;
	public String mic = "";
	/** 0 — экономно, 1 — средне, 2 — чётко. */
	public int video = 1;
	public int wallpaper = 0;

	private static Cfg inst;

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("auroraphone.json");
	}

	public static Cfg get() {
		if (inst == null) {
			try {
				inst = new GsonBuilder().create().fromJson(Files.readString(file()), Cfg.class);
			} catch (Exception ignored) {
			}
			if (inst == null) inst = new Cfg();
			inst.ringtone = Math.floorMod(inst.ringtone, 4);
			inst.wallpaper = Math.floorMod(inst.wallpaper, 4);
			inst.video = Math.max(0, Math.min(2, inst.video));
			if (inst.mic == null) inst.mic = "";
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
		Voice.phoneEffect = phoneEffect;
		Voice.volume = voiceVolume;
		Voice.micGain = micGain;
		Voice.micName = mic;
	}
}
