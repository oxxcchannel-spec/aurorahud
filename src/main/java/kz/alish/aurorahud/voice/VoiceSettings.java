package kz.alish.aurorahud.voice;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class VoiceSettings extends SettingsGroup {
	public enum Effect implements Labeled {
		OFF("Без эффекта"), DEEP("Низкий голос"), HIGH("Бурундук"), ROBOT("Робот"), RADIO("Рация"), PHONE("Телефон"),
		ECHO("Эхо"), CAVE("Пещера"), DEMON("Демон"), ALIEN("Пришелец"), UNDERWATER("Под водой"), GIANT("Великан");
		private final String label;

		Effect(String l) {
			label = l;
		}

		@Override
		public String label() {
			return label;
		}
	}

	public final EnumSetting<Effect> effect = add(new EnumSetting<>("effect", "Изменение голоса", Effect.OFF)
			.hint("Меняет твой голос для всех, кто тебя слышит. Нужен Simple Voice Chat. Сменить быстро — клавишей «Сменить эффект голоса»."));
	public final FloatSetting mix = add(new FloatSetting("mix", "Сила эффекта", 1f, 0.2f, 1f, 0.05f).percent().showIf(() -> effect.e() != Effect.OFF));
	public final FloatSetting gain = add(new FloatSetting("gain", "Усиление микрофона", 0f, -12f, 18f, 1f).suffix(" дБ")
			.hint("Тише или громче твой голос. Мягкий ограничитель не даст хрипеть."));
	public final BoolSetting gate = add(new BoolSetting("gate", "Шумодав (тишина между фразами)", false));
	public final IntSetting gateLevel = add(new IntSetting("gate_level", "Порог шумодава", -45, -70, -20).suffix(" дБ").showIf(gate::on));
	public final EnumSetting<Effect> others = add(new EnumSetting<>("others", "Эффект на чужие голоса (слышишь только ты)", Effect.OFF)
			.hint("Шутка для себя: все вокруг говорят как роботы или бурундуки. Другие ничего не замечают."));
	public final FloatSetting soundboardVolume = add(new FloatSetting("sb_volume", "Громкость саундборда", 0.8f, 0.1f, 1.5f, 0.05f).percent()
			.hint("MP3 и WAV из папки config/aurorahud/sounds проигрываются в голосовой чат (до конца, любой длины). Окно саундборда — клавишей «Саундборд»."));
	public final BoolSetting sbHearSelf = add(new BoolSetting("sb_hear_self", "Слышать саундборд самому", true)
			.hint("Звук саундборда играет и у тебя в наушниках (на устройстве вывода Windows по умолчанию). Другие слышат его через голосовой чат."));
	public final FloatSetting sbLocalVolume = add(new FloatSetting("sb_local_volume", "Громкость саундборда для себя", 0.6f, 0.05f, 1.5f, 0.05f).percent()
			.showIf(sbHearSelf::on).hint("Меняет только то, как громко слышишь ты. Для других — «Громкость саундборда»."));
	public final BoolSetting talkingHud = add(new BoolSetting("talking_hud", "Показывать, кто говорит (модуль «Голос»)", true));

	public VoiceSettings() {
		super("voice", "Голосовой чат", "Плюшки для Simple Voice Chat: изменение голоса, усиление и шумодав, саундборд и панель «кто говорит».");
	}
}
