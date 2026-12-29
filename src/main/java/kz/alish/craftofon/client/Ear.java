package kz.alish.craftofon.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

import java.util.Locale;

/** Во время звонка собеседник слышит, что происходит вокруг: шаги, удары, мобов. Передаются названия звуков, а не запись. */
final class Ear implements SoundEventListener {
	private static double budget = 20;
	private static long at;

	@Override
	public void onPlaySound(SoundInstance s, WeighedSoundEvents e, float range) {
		Minecraft mc = Minecraft.getInstance();
		if (!PhoneState.talking() || !Cfg.get().share || Snd.own(s) || mc.player == null || s.isLooping()) return;
		SoundSource c = s.getSource();
		if (c == SoundSource.MUSIC || c == SoundSource.UI || c == SoundSource.VOICE || c == SoundSource.RECORDS) return;
		float v = Math.min(1, s.getVolume());
		if (!s.isRelative()) {
			double dx = s.getX() - mc.player.getX(), dy = s.getY() - mc.player.getY(), dz = s.getZ() - mc.player.getZ();
			v *= (float) Math.max(0, 1 - Math.sqrt(dx * dx + dy * dy + dz * dz) / Math.max(1, range));
		}
		long now = System.currentTimeMillis();
		budget = Math.min(20, budget + (now - at) / 1000.0 * 20);
		at = now;
		if (v < 0.05f || budget < 1) return;
		budget--;
		PhoneState.net().sound(String.format(Locale.ROOT, "%s|%.2f|%.2f", s.getIdentifier(), v, s.getPitch()));
	}

	/** Звук от собеседника. Если он стоит рядом, всё и так слышно. */
	static void hear(String peer, String what) {
		Minecraft mc = Minecraft.getInstance();
		String[] a = what.split("\\|");
		float k = Cfg.get().around;
		if (a.length != 3 || k <= 0 || mc.level == null || mc.player == null || !PhoneState.talking()) return;
		String name = PhoneState.nameOf(peer);
		for (var p : mc.level.players()) if (p != mc.player && p.getGameProfile().name().equals(name) && p.distanceToSqr(mc.player) < 24 * 24) return;
		try {
			Identifier id = Identifier.tryParse(a[0]);
			float v = Float.parseFloat(a[1]), t = Float.parseFloat(a[2]);
			if (id == null || !(v > 0) || !(t > 0) || mc.getSoundManager().getSoundEvent(id) == null) return;
			Snd.raw(id, Math.min(1, v) * k, Math.max(0.5f, Math.min(2, t)));
		} catch (NumberFormatException ignored) {
		}
	}
}
