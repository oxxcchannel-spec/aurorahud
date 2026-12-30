package kz.alish.aurorahud.render;

import kz.alish.aurorahud.AuroraHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Векторные иконки (Lucide), белые, красятся любым цветом. */
public final class Icons {
	private static final Map<String, Identifier> IDS = new HashMap<>();

	private Icons() {
	}

	/** Квадрат size×size с левым верхним углом (x, y). */
	public static void draw(GuiGraphicsExtractor g, String name, float x, float y, float size, int color) {
		int c = Draw.col(color);
		if (Colors.a(c) < 4) return;
		Identifier id = IDS.computeIfAbsent(name, n -> AuroraHud.id("textures/icon/" + n + ".png"));
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 48f, size / 48f);
		g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, 48, 48, 48, 48, 48, 48, c);
		g.pose().popMatrix();
	}

	public static void center(GuiGraphicsExtractor g, String name, float cx, float cy, float size, int color) {
		draw(g, name, cx - size / 2, cy - size / 2, size, color);
	}
}
