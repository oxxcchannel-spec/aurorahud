package kz.alish.craftofon.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

/** Звуки телефона: всё играют нотные блоки и другие звуки самой игры. Слышит только владелец. */
public final class Snd {
	private static final class One extends AbstractSoundInstance {
		One(Identifier name, float vol, float p) {
			super(name, SoundSource.UI, SoundInstance.createUnseededRandom());
			volume = vol;
			pitch = p;
			relative = true;
			attenuation = Attenuation.NONE;
		}
	}

	/** Мелодии по тактам (20 в секунду): цифра — клик нотного блока 0…24, точка — пауза; шаг — 3 такта. */
	private static final String[] TOOLS = {"bell", "harp", "bit", "chime"};
	private static final int[][] TUNES = {
			{12, 16, 19, 24, 19, 16, 12, -1, 14, 17, 21, 24, 21, 17, 14, -1, -1, -1, -1, -1},
			{7, 7, 14, 14, 16, 16, 14, -1, 12, 12, 11, 11, 9, 9, 7, -1, -1, -1, -1, -1},
			{0, 12, 7, 12, 3, 15, 10, 15, 5, 17, 12, 17, 7, 19, 14, 19, -1, -1, -1, -1},
			{24, 21, 17, 12, -1, 24, 21, 17, 12, -1, 22, 19, 15, 10, -1, -1, -1, -1, -1, -1}};

	private static String loop = "";
	private static float loopVol;
	private static int tick;

	private Snd() {
	}

	static boolean own(SoundInstance s) {
		return s instanceof One;
	}

	public static void raw(String name, float vol, float pitch) {
		raw(Identifier.withDefaultNamespace(name), vol, pitch);
	}

	static void raw(Identifier name, float vol, float pitch) {
		Minecraft.getInstance().getSoundManager().play(new One(name, vol, pitch));
	}

	private static void note(String tool, int n, float vol) {
		raw("block.note_block." + tool, vol, (float) Math.pow(2, (n - 12) / 12.0));
	}

	public static void play(String name, float vol) {
		switch (name) {
			case "message" -> raw("entity.experience_orb.pickup", vol * 0.6f, 1f);
			case "sent" -> raw("item.book.page_turn", vol, 1.2f);
			case "shutter" -> raw("item.spyglass.use", vol, 1.4f);
			case "connect" -> {
				note("chime", 12, vol);
				note("chime", 19, vol);
			}
			case "hangup" -> {
				note("bass", 12, vol);
				note("bass", 7, vol);
			}
			case "busy" -> note("didgeridoo", 6, vol);
			default -> raw(name, vol, 1f);
		}
	}

	public static void click() {
		raw("ui.button.click", 0.25f, 1f);
	}

	/** Повторяющийся звук: "ring1"…"ring4" или "dial"; null — тишина. */
	public static void loop(String name, float vol) {
		loopVol = vol;
		String want = name == null ? "" : name;
		if (want.equals(loop)) return;
		loop = want;
		tick = 0;
	}

	public static String current() {
		return loop;
	}

	/** Двадцать раз в секунду. */
	public static void tick() {
		if (loop.isEmpty()) return;
		int t = tick++;
		if (loop.equals("dial")) {
			if (t % 60 == 0 || t % 60 == 8) note("flute", 10, loopVol);
			return;
		}
		int i = loop.charAt(4) - '1';
		if (t % 3 != 0) return;
		int n = TUNES[i][t / 3 % TUNES[i].length];
		if (n >= 0) note(TOOLS[i], n, loopVol);
	}
}
