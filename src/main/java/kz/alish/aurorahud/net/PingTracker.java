package kz.alish.aurorahud.net;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.util.Util;

/**
 * Свой замер пинга: раз в секунду шлём серверу ping-запрос и ждём ответ (как график пинга в F3).
 * Пинг из таба сервер обновляет редко и усредняет — отсюда «неправильные» цифры. Если ответа нет дольше
 * 3 секунд — связи нет (пропал интернет или сервер завис).
 */
public final class PingTracker {
	private static long sentAt = -1, lastPong = -1;
	private static int ping = -1;
	private static float smooth = -1;
	private static Object lastConnection;

	private PingTracker() {
	}

	public static void tick(Minecraft mc) {
		var conn = mc.getConnection();
		if (conn == null || mc.getSingleplayerServer() != null) {
			reset(null);
			return;
		}
		if (conn != lastConnection) reset(conn);
		long now = Util.getMillis();
		boolean waiting = sentAt >= 0 && lastPong < sentAt;
		if (!waiting) {
			if (sentAt < 0 || now - sentAt >= 1000) {
				sentAt = now;
				send(conn, now);
			}
		} else if (now - sentAt > 4000 && now - lastResend > 2000) {
			// ответ мог потеряться — переспросить, но время ожидания считаем от первого запроса
			lastResend = now;
			send(conn, now);
		}
	}

	private static long lastResend;

	private static void send(net.minecraft.client.multiplayer.ClientPacketListener conn, long t) {
		try {
			conn.send(new ServerboundPingRequestPacket(t));
		} catch (Exception ignored) {
		}
	}

	private static void reset(Object conn) {
		lastConnection = conn;
		sentAt = -1;
		lastPong = -1;
		ping = -1;
		smooth = -1;
	}

	public static void onPong(long time) {
		long now = Util.getMillis();
		int rtt = (int) Math.max(0, now - time);
		lastPong = now;
		ping = rtt;
		smooth = smooth < 0 ? rtt : smooth * 0.6f + rtt * 0.4f;
	}

	/** Сколько мс ждём ответа (если ответа нет больше 3 с — связи нет). */
	public static long waitingMs() {
		if (sentAt < 0 || lastPong >= sentAt) return 0;
		return Util.getMillis() - sentAt;
	}

	public static boolean offline() {
		return waitingMs() > 3000;
	}

	/** Пинг в мс: свой замер, а пока его нет — из таба. -1 — неизвестно. */
	public static int ping(Minecraft mc) {
		if (smooth >= 0) {
			// пока ждём ответ дольше текущего пинга — показываем растущее ожидание (видно лаг сразу)
			long w = waitingMs();
			return (int) Math.max(Math.round(smooth), w > smooth + 150 ? w : 0);
		}
		if (mc.getConnection() == null || mc.player == null) return -1;
		PlayerInfo i = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return i == null ? -1 : i.getLatency();
	}
}
