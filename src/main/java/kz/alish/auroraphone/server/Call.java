package kz.alish.auroraphone.server;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.UUID;

/** Один разговор: от двух до восьми человек. */
final class Call {
	static final int MAX = 8;

	static final class Member {
		/** false — ещё звонит, true — на линии. */
		boolean in;
		/** 0 — без видео, 1 — фронтальная камера, 2 — основная (то, что видит игрок). */
		int video;
		boolean muted, speaker;
		int ringTicks;
	}

	final UUID id = UUID.randomUUID();
	final UUID from;
	final boolean videoCall;
	final LinkedHashMap<UUID, Member> members = new LinkedHashMap<>();
	/** Когда ответили; 0 — ещё никто. */
	long started;

	Call(UUID from, boolean video) {
		this.from = from;
		this.videoCall = video;
	}

	int inCount() {
		int n = 0;
		for (Member m : members.values()) if (m.in) n++;
		return n;
	}
}
