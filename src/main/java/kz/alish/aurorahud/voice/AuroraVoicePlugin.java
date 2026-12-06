package kz.alish.aurorahud.voice;

import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MergeClientSoundEvent;

/** Плагин для Simple Voice Chat (загружается им самим через точку входа «voicechat»). */
public class AuroraVoicePlugin implements VoicechatPlugin {
	@Override
	public String getPluginId() {
		return "aurorahud";
	}

	@Override
	public void initialize(VoicechatApi api) {
		VoiceFx.available = true;
	}

	@Override
	public void registerEvents(EventRegistration r) {
		r.registerEvent(ClientSoundEvent.class, e -> {
			short[] out = VoiceFx.processMic(e.getRawAudio());
			if (out != null) e.setRawAudio(out);
		});
		r.registerEvent(MergeClientSoundEvent.class, e -> {
			short[] s = VoiceFx.soundboardFrame();
			if (s != null) e.mergeAudio(s);
		});
		r.registerEvent(ClientReceiveSoundEvent.EntitySound.class, this::incoming);
		r.registerEvent(ClientReceiveSoundEvent.LocationalSound.class, this::incoming);
		r.registerEvent(ClientReceiveSoundEvent.StaticSound.class, this::incoming);
	}

	private void incoming(ClientReceiveSoundEvent e) {
		short[] in = e.getRawAudio();
		if (in == null || in.length == 0 || e.getId() == null) return;
		short[] out = VoiceFx.processIncoming(e.getId(), in);
		if (out != null && out.length == in.length) e.setRawAudio(out);
	}
}
