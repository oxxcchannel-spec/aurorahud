package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;

/** Панели с вопросами и подарками, которые парят в мире. */
public final class PanelSettings extends SettingsGroup {
	public enum Spot implements Labeled {
		FRONT("Прямо передо мной", 0), LEFT("Чуть слева", -30), RIGHT("Чуть справа", 30);
		private final String l;
		final int yaw;

		Spot(String l, int yaw) {
			this.l = l;
			this.yaw = yaw;
		}

		@Override
		public String label() {
			return l;
		}
	}

	public enum Follow implements Labeled {
		STAY("Стоят на месте"), AUTO("Летят за мной, когда я еду или лечу"), ALWAYS("Всегда рядом со мной");
		private final String l;

		Follow(String l) {
			this.l = l;
		}

		@Override
		public String label() {
			return l;
		}
	}

	public final BoolSetting questions = add(new BoolSetting("questions", "Вопросы появляются в мире", true)
			.hint("Панель парит на месте. Наведи прицел на «Перетащить», зажми кнопку мыши и веди. Колёсико — ближе и дальше."));
	public final BoolSetting onlyMark = add(new BoolSetting("only_mark", "Только сообщения со знаком «?»", true)
			.hint("Выключи — тогда вопросы без «?» («как дела») тоже станут панелями.").showIf(questions::on));
	public final BoolSetting gifts = add(new BoolSetting("gifts", "Подарки тоже появляются в мире", true));
	public final IntSetting giftSeconds = add(new IntSetting("gift_seconds", "Сколько секунд висит подарок", 12, 3, 120).suffix(" с").showIf(gifts::on));
	public final EnumSetting<Follow> follow = add(new EnumSetting<>("follow", "Следовать за мной", Follow.AUTO)
			.hint("Еду или лечу — это лодка, вагонетка, лошадь, элитры и полёт в креативе. Переключать в игре — клавиша X."));
	public final EnumSetting<Spot> spot = add(new EnumSetting<>("spot", "Где появляется новая панель", Spot.FRONT));
	public final FloatSetting distance = add(new FloatSetting("distance", "На каком расстоянии", 3.2f, 1.5f, 10f, 0.1f).suffix(" бл."));
	public final FloatSetting height = add(new FloatSetting("height", "Насколько выше глаз", 0.7f, -1f, 3f, 0.1f).suffix(" бл."));
	public final IntSetting max = add(new IntSetting("max", "Сколько панелей сразу", 4, 1, 10).hint("Остальные ждут: уберёшь одну — появится следующая."));
	public final IntSetting life = add(new IntSetting("life", "Убирать вопрос самому через", 0, 0, 900).suffix(" с").hint("0 — вопрос висит, пока сам не уберёшь."));
	public final FloatSetting size = add(new FloatSetting("size", "Размер", 1f, 0.5f, 2.5f, 0.05f).percent());
	public final FloatSetting opacity = add(new FloatSetting("opacity", "Плотность фона", 0.92f, 0.2f, 1f, 0.05f).percent());
	public final FloatSetting levitate = add(new FloatSetting("levitate", "Сила левитации", 1f, 0f, 3f, 0.1f).percent().hint("0 — панель висит неподвижно."));
	public final BoolSetting turn = add(new BoolSetting("turn", "Поворачивается ко мне лицом", true).hint("С места не двигается, только поворачивается."));
	public final IntSetting leash = add(new IntSetting("leash", "Возвращать ко мне, если ушёл дальше", 24, 0, 200).suffix(" бл.").hint("0 — остаётся там, где висела. Позвать все панели к себе — клавиша →."));
	public final BoolSetting answerButton = add(new BoolSetting("answer_button", "Кнопка «Ответить» рядом с «Убрать»", true));
	public final IntSetting answerSeconds = add(new IntSetting("answer_seconds", "Сколько секунд висит мой ответ", 12, 3, 60).suffix(" с"));
	public final BoolSetting obs = add(new BoolSetting("obs_questions", "Мой ответ виден и на сцене «Разговоры»", true)
			.hint("На этой сцене OBS игры не видно, поэтому вопрос и ответ появятся в накладке."));
	public final ColorSetting questionColor = add(new ColorSetting("question_color", "Цвет вопросов", 0xFFFFC94D));
	public final ColorSetting giftColor = add(new ColorSetting("gift_color", "Цвет подарков", 0xFFFF7AB8));

	public PanelSettings() {
		super("stream_panels", "Вопросы и подарки в мире", "Парящие панели: можно таскать прицелом, отвечать и убирать.");
	}
}
