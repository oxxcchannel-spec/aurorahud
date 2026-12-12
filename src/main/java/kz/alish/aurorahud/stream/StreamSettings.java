package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.config.TextSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class StreamSettings extends SettingsGroup {
	public enum Place implements Labeled {
		WORLD("В мире рядом со мной"), SCREEN("На экране слева"), BOTH("И там, и там");
		private final String l;

		Place(String l) {
			this.l = l;
		}

		@Override
		public String label() {
			return l;
		}
	}

	public enum Side implements Labeled {
		RIGHT("Справа"), LEFT("Слева");
		private final String l;

		Side(String l) {
			this.l = l;
		}

		@Override
		public String label() {
			return l;
		}
	}

	public final TextSetting channel = add(new TextSetting("channel", "Твой канал Twitch (ник)", "finioxx", 40)
			.hint("Например: finioxx. Вход не нужен — чат читается как у гостя."));
	public final BoolSetting chat = add(new BoolSetting("chat_world", "Показывать чат Twitch в игре", true));
	public final BoolSetting commands = add(new BoolSetting("viewer_commands", "Команды зрителей: !снег !салют !сердечки !тотем", true)
			.hint("Зрители пишут команду в чат — у тебя в игре появляется эффект (видишь только ты и стрим, на сервер не влияет)."));
	public final IntSetting commandCooldown = add(new IntSetting("command_cooldown", "Пауза между одинаковыми командами", 30, 5, 300).suffix(" с").showIf(commands::on));
	public final EnumSetting<Place> place = add(new EnumSetting<>("place", "Где показывать", Place.WORLD).showIf(chat::on));
	public final EnumSetting<Side> side = add(new EnumSetting<>("side", "С какой стороны от тебя", Side.RIGHT).showIf(chat::on));
	public final IntSetting count = add(new IntSetting("count", "Сколько сообщений сразу", 4, 1, 8).showIf(chat::on));
	public final IntSetting seconds = add(new IntSetting("seconds", "Сколько секунд висит сообщение", 14, 4, 60).suffix(" с").showIf(chat::on));
	public final FloatSetting scale = add(new FloatSetting("scale", "Размер", 1f, 0.6f, 1.8f, 0.05f).percent().showIf(chat::on));
	public final BoolSetting sound = add(new BoolSetting("sound", "Тихий звук при новом сообщении", true).showIf(chat::on));

	public final BoolSetting tts = add(new BoolSetting("tts", "Озвучивать сообщения чата в игре", false)
			.hint("Голос Windows. Звук идёт в динамики — слышишь ты, и его захватывает OBS («Звук рабочего стола»)."));
	public final BoolSetting ttsNick = add(new BoolSetting("tts_nick", "Читать ник («Вася пишет: …»)", true).showIf(tts::on));
	public final IntSetting ttsVolume = add(new IntSetting("tts_volume", "Громкость озвучки", 80, 5, 100).suffix("%").showIf(tts::on));
	public final IntSetting ttsRate = add(new IntSetting("tts_rate", "Скорость речи", 0, -5, 8).showIf(tts::on));
	public final IntSetting ttsMaxLen = add(new IntSetting("tts_max", "Не читать длиннее (символов)", 200, 20, 500).showIf(tts::on));
	public final IntSetting ttsQueue = add(new IntSetting("tts_queue", "Очередь не больше (сообщений)", 6, 1, 30)
			.hint("Если чат пишет быстрее, чем голос читает, старые сообщения пропускаются.").showIf(tts::on));
	public final BoolSetting ttsLinks = add(new BoolSetting("tts_links", "Не читать ссылки", true).showIf(tts::on));
	public final BoolSetting ttsCommands = add(new BoolSetting("tts_commands", "Не читать команды (начинаются с !)", true).showIf(tts::on));
	public final TextSetting ttsIgnore = add(new TextSetting("tts_ignore", "Не читать этих (через запятую)", "nightbot, streamelements, moobot, wizebot", 200)
			.showIf(tts::on));
	public final TextSetting ttsVoice = add(new TextSetting("tts_voice", "Голос (часть названия, пусто — русский)", "", 60)
			.hint("Например «Pavel» или «Irina». Список голосов — кнопка «Проверить озвучку».").showIf(tts::on));

	public final BoolSetting avatarInput = add(new BoolSetting("avatar_input", "Аватар в OBS повторяет клавиатуру и мышь", true)
			.hint("Мод отдаёт нажатия и движение мыши только на этот компьютер (127.0.0.1:4457), аватар в OBS их читает."));

	public StreamSettings() {
		super("stream", "Стрим: Twitch", "Чат Twitch рядом с тобой в мире и озвучка сообщений. Впиши ник своего канала.");
	}
}
