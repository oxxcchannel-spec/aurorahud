package kz.alish.auroraphone.net;

/** Почта для установки связи: положить данные в ящик и получать из своих ящиков. */
public interface Bus {
	interface Handler {
		void on(String topic, byte[] data);
	}

	void start(Handler h, Runnable changed);

	void subscribe(String topic);

	void unsubscribe(String topic);

	void publish(String topic, byte[] data);

	boolean online();

	void close();
}
