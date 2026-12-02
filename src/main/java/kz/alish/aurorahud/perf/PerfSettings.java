package kz.alish.aurorahud.perf;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

/** Оптимизация для слабого железа: лимиты FPS, частицы, дальность объектов, экономный HUD. */
public final class PerfSettings extends SettingsGroup {
	public final BoolSetting enabled = add(new BoolSetting("enabled", "Оптимизации включены", true));

	public final IntSetting fpsUnfocused = add(new IntSetting("fps_unfocused", "FPS, когда окно не активно", 10, 0, 60).suffix(" (0 — не ограничивать)")
			.hint("Пока ты в браузере или Discord, игра почти не грузит процессор и видеоядро. Ноутбук меньше греется."));
	public final IntSetting fpsMenu = add(new IntSetting("fps_menu", "FPS в меню и инвентаре", 0, 0, 120).suffix(" (0 — не ограничивать)"));

	public final IntSetting particleRange = add(new IntSetting("particle_range", "Частицы не дальше", 24, 4, 128).suffix(" бл")
			.hint("Дальние частицы всё равно почти не видно, а считаются они так же."));
	public final FloatSetting particleDensity = add(new FloatSetting("particle_density", "Плотность частиц", 1f, 0.1f, 1f, 0.05f).percent()
			.hint("50% — каждая вторая частица не создаётся. Взрывы, порталы и дождь перестают ронять FPS."));

	public final IntSetting itemRange = add(new IntSetting("item_range", "Выпавшие предметы не дальше", 32, 4, 128).suffix(" бл"));
	public final IntSetting orbRange = add(new IntSetting("orb_range", "Сферы опыта не дальше", 16, 4, 128).suffix(" бл"));
	public final IntSetting decorRange = add(new IntSetting("decor_range", "Рамки, картины, стойки для брони не дальше", 32, 4, 128).suffix(" бл"));
	public final IntSetting projectileRange = add(new IntSetting("projectile_range", "Стрелы и снаряды не дальше", 48, 8, 128).suffix(" бл"));
	public final IntSetting mobRange = add(new IntSetting("mob_range", "Мобы не дальше", 128, 16, 128).suffix(" бл")
			.hint("128 — без ограничения. Игроков не касается: их видно всегда."));

	public final BoolSetting ecoHud = add(new BoolSetting("eco_hud", "Экономный режим HUD", false)
			.hint("Отключает волны, пузырьки и искры в полосках Aurora HUD — меньше отрисовки каждый кадр."));

	public PerfSettings() {
		super("perf", "Оптимизация", "Для слабого железа и встроенной графики: лимит FPS в фоне, частицы, дальность прорисовки мелких объектов, экономный HUD.");
	}
}
