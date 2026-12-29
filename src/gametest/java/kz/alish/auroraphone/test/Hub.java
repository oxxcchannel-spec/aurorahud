package kz.alish.auroraphone.test;

import kz.alish.auroraphone.client.PhoneClient;
import kz.alish.auroraphone.net.Bus;
import kz.alish.auroraphone.net.Link;
import net.fabricmc.api.ClientModInitializer;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Почта внутри одной игры: проверка не выходит в интернет. */
public class Hub implements ClientModInitializer {
	static final Map<String, Set<Box>> TOPICS = new ConcurrentHashMap<>();
	static final ExecutorService EX = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "test-hub");
		t.setDaemon(true);
		return t;
	});

	static class Box implements Bus {
		Handler h;

		public void start(Handler h, Runnable c) {
			this.h = h;
			EX.execute(c);
		}

		public void subscribe(String t) {
			TOPICS.computeIfAbsent(t, k -> ConcurrentHashMap.newKeySet()).add(this);
		}

		public void unsubscribe(String t) {
			TOPICS.getOrDefault(t, Set.of()).remove(this);
		}

		public void publish(String t, byte[] d) {
			EX.execute(() -> TOPICS.getOrDefault(t, Set.of()).forEach(b -> b.h.on(t, d)));
		}

		public boolean online() {
			return true;
		}

		public void close() {
			TOPICS.values().forEach(s -> s.remove(this));
		}
	}

	@Override
	public void onInitializeClient() {
		Link.loopback = true;
		PhoneClient.testBus = new Box();
	}
}
