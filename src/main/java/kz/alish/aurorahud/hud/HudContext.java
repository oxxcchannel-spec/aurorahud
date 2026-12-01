package kz.alish.aurorahud.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Данные текущего кадра, общие для всех модулей. */
public final class HudContext {
	public Minecraft mc;
	public LocalPlayer player;
	/** Секунд с прошлого кадра (с ограничением сверху). */
	public float dt;
	/** Секунд с запуска мода — для волн, пульсаций и т.п. */
	public float time;
	/** Множитель скорости анимаций из общих настроек. */
	public float animSpeed = 1;
	/** Открыт редактор раскладки — показывать превью даже без данных. */
	public boolean editing;
	public int screenW, screenH;

	public boolean survivalLike() {
		return mc.gameMode != null && mc.gameMode.canHurtPlayer();
	}
}
