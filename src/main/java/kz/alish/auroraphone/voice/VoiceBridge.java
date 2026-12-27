package kz.alish.auroraphone.voice;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Связь телефона с голосовым чатом без прямых ссылок на его API: мод работает и без Simple Voice Chat,
 * просто без голоса. Маршруты обновляет поток сервера, читает поток голосового чата.
 */
public final class VoiceBridge {
	/** Кому уходит голос: на линию и — через громкую связь — людям рядом с собеседником. */
	public record Speaker(double x, double y, double z, List<UUID> near) {
	}

	public record Route(List<UUID> to, List<Speaker> speakers, boolean echo) {
	}

	public interface Status {
		/** 0 — всё хорошо, 1 — голосового чата нет у игрока, 2 — выключен звук. */
		int of(UUID player);
	}

	public static final Map<UUID, Route> ROUTES = new ConcurrentHashMap<>();
	/** null — на сервере нет Simple Voice Chat. */
	public static volatile Status status;

	/** Для клиента: чей голос пришёл по телефону и когда (канал → время). */
	public static final Map<UUID, Long> HEARD = new ConcurrentHashMap<>();
	public static volatile Set<UUID> phoneChannels = Set.of();
	public static volatile boolean phoneEffect = true;
	public static volatile float phoneVolume = 1f;

	/** Счётчики для диагностики: отправлено собеседникам, получено этим клиентом, получено не по телефону. */
	public static final java.util.concurrent.atomic.AtomicInteger SENT = new java.util.concurrent.atomic.AtomicInteger(), GOT = new java.util.concurrent.atomic.AtomicInteger(), OTHER = new java.util.concurrent.atomic.AtomicInteger();

	private VoiceBridge() {
	}

	public static UUID channel(UUID sender) {
		return UUID.nameUUIDFromBytes(("auroraphone:" + sender).getBytes(java.nio.charset.StandardCharsets.UTF_8));
	}

	public static boolean talking(UUID sender) {
		Long t = HEARD.get(channel(sender));
		return t != null && System.currentTimeMillis() - t < 250;
	}
}
