package kz.alish.auroraphone.client;

import kz.alish.auroraphone.AuroraPhone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** Звуки телефона: слышит только владелец, громкость — «Интерфейс» × настройка. */
public final class Snd {
	private static final class One extends AbstractSoundInstance {
		One(String name, float vol, boolean loop) {
			super(AuroraPhone.id(name), SoundSource.UI, SoundInstance.createUnseededRandom());
			volume = vol;
			looping = loop;
			relative = true;
			attenuation = Attenuation.NONE;
		}
	}

	private static SoundInstance loop;
	private static String loopName = "";

	private Snd() {
	}

	public static void play(String name, float vol) {
		Minecraft.getInstance().getSoundManager().play(new One(name, vol, false));
	}

	public static void click() {
		play("key", 0.5f);
	}

	/** Повторяющийся звук: мелодия или гудки. null — тишина. */
	public static void loop(String name, float vol) {
		String want = name == null ? "" : name;
		if (want.equals(loopName)) return;
		stop();
		loopName = want;
		if (name == null) return;
		loop = new One(name, vol, true);
		Minecraft.getInstance().getSoundManager().play(loop);
	}

	public static String current() {
		return loopName;
	}

	private static void stop() {
		if (loop != null) Minecraft.getInstance().getSoundManager().stop(loop);
		loop = null;
		loopName = "";
	}
}
