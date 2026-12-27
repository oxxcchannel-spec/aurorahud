package kz.alish.auroraphone.voice;

import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;
import de.maxhenkel.voicechat.api.packets.ConvertablePacket;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Плагин Simple Voice Chat: передаёт голос собеседникам и делает «телефонный» звук. */
public class PhoneVoice implements VoicechatPlugin {
	public static volatile VoicechatServerApi server;
	private static final Map<UUID, PhoneDsp> DSP = new ConcurrentHashMap<>();
	private static final ScheduledExecutorService ECHO = Executors.newSingleThreadScheduledExecutor(r -> {
		Thread t = new Thread(r, "aurora-phone-echo");
		t.setDaemon(true);
		return t;
	});

	@Override
	public String getPluginId() {
		return "auroraphone";
	}

	@Override
	public void registerEvents(EventRegistration r) {
		r.registerEvent(VoicechatServerStartedEvent.class, e -> {
			server = e.getVoicechat();
			server.registerVolumeCategory(server.volumeCategoryBuilder().setId("auroraphone").setName("Телефон").setDescription("Громкость собеседников в звонках").build());
			VoiceBridge.status = u -> {
				VoicechatServerApi a = server;
				VoicechatConnection c = a == null ? null : a.getConnectionOf(u);
				return c == null || !c.isConnected() ? 1 : c.isDisabled() ? 2 : 0;
			};
		});
		r.registerEvent(VoicechatServerStoppedEvent.class, e -> {
			server = null;
			VoiceBridge.status = null;
		});
		r.registerEvent(MicrophonePacketEvent.class, e -> {
			VoicechatConnection c = e.getSenderConnection();
			if (c != null) route(e.getVoicechat(), c.getPlayer().getUuid(), e.getPacket(), null);
		});
		r.registerEvent(ClientReceiveSoundEvent.StaticSound.class, e -> {
			UUID ch = e.getId();
			if (ch == null || !VoiceBridge.phoneChannels.contains(ch)) {
				VoiceBridge.OTHER.incrementAndGet();
				return;
			}
			VoiceBridge.GOT.incrementAndGet();
			short[] in = e.getRawAudio();
			if (in == null || in.length == 0) return;
			VoiceBridge.HEARD.put(ch, System.currentTimeMillis());
			e.setRawAudio(DSP.computeIfAbsent(ch, k -> new PhoneDsp()).process(in, VoiceBridge.phoneEffect, VoiceBridge.phoneVolume));
		});
	}

	/** Отправить голос всем, кто на линии. Вызывается на каждый кадр микрофона (20 мс). */
	public static void route(VoicechatServerApi api, UUID from, ConvertablePacket p, byte[] opus) {
		VoiceBridge.Route r = VoiceBridge.ROUTES.get(from);
		if (r == null || api == null) return;
		UUID ch = VoiceBridge.channel(from);
		for (UUID u : r.to()) send(api, u, ch, p, opus);
		for (VoiceBridge.Speaker s : r.speakers()) {
			UUID sc = UUID.nameUUIDFromBytes((ch + "@" + s.x()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
			for (UUID u : s.near()) {
				VoicechatConnection c = api.getConnectionOf(u);
				if (c == null || !c.isConnected()) continue;
				var b = p.locationalSoundPacketBuilder();
				if (opus != null) b.opusEncodedData(opus);
				b.channelId(sc);
				b.position(api.createPosition(s.x(), s.y(), s.z()));
				b.distance(10f);
				b.category("auroraphone");
				api.sendLocationalSoundPacketTo(c, b.build());
			}
		}
		if (r.echo()) {
			// тестовый абонент: через секунду возвращает твой же голос
			ECHO.schedule(() -> {
				if (server != null) send(server, from, VoiceBridge.channel(kz.alish.auroraphone.server.PhoneServer.HELPER), p, opus);
			}, 1200, TimeUnit.MILLISECONDS);
		}
	}

	private static void send(VoicechatServerApi api, UUID to, UUID channel, ConvertablePacket p, byte[] opus) {
		VoicechatConnection c = api.getConnectionOf(to);
		if (c == null || !c.isConnected() || c.isDisabled()) return;
		var b = p.staticSoundPacketBuilder();
		if (opus != null) b.opusEncodedData(opus);
		b.channelId(channel);
		b.category("auroraphone");
		api.sendStaticSoundPacketTo(c, b.build());
		VoiceBridge.SENT.incrementAndGet();
	}
}
