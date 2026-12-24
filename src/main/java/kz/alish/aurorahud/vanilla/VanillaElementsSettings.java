package kz.alish.aurorahud.vanilla;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.hud.SettingsGroup;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Сдвиг, масштаб и скрытие ванильных элементов: строка над хотбаром, титулы, боссбар, скорборд, Tab, субтитры. */
public final class VanillaElementsSettings extends SettingsGroup {
	public static final class Element {
		public final Identifier id;
		public final String name;
		public final float pivotX, pivotY;
		public final BoolSetting hide;
		public final IntSetting dx, dy;
		public final FloatSetting scale;

		Element(VanillaElementsSettings g, Identifier id, String key, String name, float px, float py) {
			this.id = id;
			this.name = name;
			this.pivotX = px;
			this.pivotY = py;
			hide = g.add(new BoolSetting(key + "_hide", name + ": скрыть", false));
			dx = g.add(new IntSetting(key + "_dx", name + ": сдвиг X", 0, -400, 400).suffix("px"));
			dy = g.add(new IntSetting(key + "_dy", name + ": сдвиг Y", 0, -300, 300).suffix("px"));
			scale = g.add(new FloatSetting(key + "_scale", name + ": масштаб", 1f, 0.5f, 2f, 0.05f).suffix("×"));
			dx.showIf(() -> !hide.on());
			dy.showIf(() -> !hide.on());
			scale.showIf(() -> !hide.on());
		}

		public boolean changed() {
			return hide.on() || dx.i() != 0 || dy.i() != 0 || Math.abs(scale.f() - 1f) > 0.001f;
		}
	}

	/** Насколько опустить полосу босса, чтобы её не закрывал компас. */
	public static int underCompass(HudManager hud) {
		for (HudModule m : hud.modules()) {
			if (!m.id.equals("compass") || !m.enabled.on() || m.anchor.get() != Anchor.TOP_CENTER || m.offY.i() > 14 || Math.abs(m.offX.i()) > 150) continue;
			return Math.round(m.offY.i() + m.scaledH(hud.ctx)) + 1;
		}
		return 0;
	}

	public final List<Element> elements = new ArrayList<>();

	public VanillaElementsSettings() {
		super("vanilla_ui", "Ванильный интерфейс", "Переставь или спрячь то, что рисует сама игра и сервер: строку над хотбаром, большие титулы, боссбар, скорборд, Tab, субтитры.");
		elements.add(new Element(this, VanillaHudElements.OVERLAY_MESSAGE, "actionbar", "Строка над хотбаром", 0.5f, 1f));
		elements.add(new Element(this, VanillaHudElements.TITLE_AND_SUBTITLE, "title", "Большие титулы", 0.5f, 0.5f));
		elements.add(new Element(this, VanillaHudElements.BOSS_BAR, "bossbar", "Боссбар", 0.5f, 0f));
		elements.add(new Element(this, VanillaHudElements.SCOREBOARD, "scoreboard", "Скорборд", 1f, 0.5f));
		elements.add(new Element(this, VanillaHudElements.PLAYER_LIST, "tab", "Список игроков (Tab)", 0.5f, 0f));
		elements.add(new Element(this, VanillaHudElements.SUBTITLES, "subtitles", "Субтитры звуков", 1f, 1f));
	}
}
