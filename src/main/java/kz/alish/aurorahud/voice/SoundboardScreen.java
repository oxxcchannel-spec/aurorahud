package kz.alish.aurorahud.voice;

import kz.alish.aurorahud.gui.UiScreen;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;

/** Окно саундборда: кнопки со звуками из config/aurorahud/sounds, проигрываются в микрофон. */
public class SoundboardScreen extends UiScreen {
	private List<Path> files;
	private long refreshed;

	public SoundboardScreen() {
		super(Component.literal("Саундборд"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void draw(GuiGraphics g) {
		if (files == null || System.currentTimeMillis() - refreshed > 2000) {
			files = VoiceFx.soundFiles();
			refreshed = System.currentTimeMillis();
		}
		int cols = 3, bw = 110, bh = 22, gap = 6;
		int rows = Math.max(1, (files.size() + cols - 1) / cols);
		int ww = cols * bw + (cols - 1) * gap + 20, wh = 46 + rows * (bh + gap) + 30;
		int x = (width - ww) / 2, y = (height - wh) / 2;
		Draw.round(g, x, y, x + ww, y + wh, 6, UI_BG);
		Draw.outline(g, x, y, x + ww, y + wh, 6, Colors.withAlpha(accent(), 160));
		Draw.textScaled(g, "♫ Саундборд", x + 10, y + 9, 1.3f, UI_TEXT, false);
		Draw.textScaled(g, VoiceFx.available ? (VoiceFx.settings != null && VoiceFx.settings.sbHearSelf.on() ? "слышат все рядом — и ты сам" : "слышат все рядом (себе выключено)") : "нужен Simple Voice Chat", x + 10, y + 23, 0.7f,
				VoiceFx.available ? UI_DIM : 0xFFFF6A6A, false);
		int by = y + 38;
		if (files.isEmpty()) {
			wrappedText(g, "Положи WAV-файлы (16 бит) в папку config/aurorahud/sounds — они появятся здесь.", x + 10, by, ww - 20, UI_DIM);
		}
		for (int i = 0; i < files.size(); i++) {
			Path f = files.get(i);
			String n = f.getFileName().toString().replaceAll("(?i)\\.wav$", "");
			if (n.length() > 16) n = n.substring(0, 15) + "…";
			boolean now = n.equals(VoiceFx.playingName);
			int bx = x + 10 + (i % cols) * (bw + gap), yy = by + (i / cols) * (bh + gap);
			button(g, bx, yy, bw, bh, (now ? "♫ " : "▶ ") + n, now, () -> VoiceFx.play(f));
		}
		int fy = y + wh - 24;
		button(g, x + 10, fy, 90, 16, "■ Стоп", false, VoiceFx::stop);
		button(g, x + 104, fy, 120, 16, "Открыть папку", false, () -> Util.getPlatform().openPath(VoiceFx.folder()));
		button(g, x + ww - 70, fy, 60, 16, "Закрыть", true, this::onClose);
	}
}
