package kz.alish.aurorahud.voice;

import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.map.MapRadar;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Кто сейчас говорит в голосовом чате: голова, ник, уровень громкости. Плюс свой микрофон и эффект. */
public class VoiceModule extends HudModule {
	public VoiceModule() {
		super("voice_hud", "Голос: кто говорит", "Головы говорящих игроков с уровнем громкости, твой микрофон и текущий эффект голоса (Simple Voice Chat).",
				true, Anchor.CENTER_LEFT, 4, -40);
	}

	private record Row(String name, UUID id, Player p, float db, boolean self) {
	}

	private List<Row> rows(HudContext ctx) {
		List<Row> l = new ArrayList<>();
		long now = System.currentTimeMillis();
		if (now - VoiceFx.selfAt < 350) l.add(new Row("Ты", null, ctx.mc.player, VoiceFx.selfDb, true));
		for (Map.Entry<UUID, VoiceFx.Talk> e : VoiceFx.TALKING.entrySet()) {
			if (now - e.getValue().at() > 350) continue;
			UUID id = e.getKey();
			Player p = ctx.mc.level == null ? null : ctx.mc.level.getPlayerByUUID(id);
			String name;
			if (p != null) name = p.getName().getString();
			else {
				PlayerInfo pi = ctx.mc.getConnection() == null ? null : ctx.mc.getConnection().getPlayerInfo(id);
				name = pi != null ? pi.getProfile().name() : "Игрок";
			}
			l.add(new Row(name, id, p, e.getValue().db(), false));
		}
		return l;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		if (ctx.editing) return true;
		if (VoiceFx.settings == null || !VoiceFx.settings.talkingHud.on() || !VoiceFx.available) return false;
		return !rows(ctx).isEmpty() || VoiceFx.playingName != null;
	}

	@Override
	public int width(HudContext ctx) {
		return 120;
	}

	@Override
	public int height(HudContext ctx) {
		int n = ctx.editing ? 2 : rows(ctx).size();
		if (VoiceFx.playingName != null) n++;
		return 4 + Math.max(1, n) * 13;
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		int w = width(ctx), h = height(ctx);
		Draw.panel(g, 0, 0, w, h);
		int acc = Theme.get(Theme.Slot.ACCENT), good = Theme.get(Theme.Slot.GOOD);
		int y = 3;
		List<Row> rows = ctx.editing ? List.of(new Row("Ты", null, ctx.mc.player, -18, true), new Row("Друг", null, null, -26, false)) : rows(ctx);
		for (Row r : rows) {
			if (r.p != null) MapRadar.head(g, r.p, 4, y + 1, 10);
			else Draw.disc(g, 9, y + 6, 4.5f, Colors.withAlpha(acc, 160));
			Draw.text(g, r.self ? "Ты" : (r.name.length() > 12 ? r.name.substring(0, 11) + "…" : r.name), 18, y + 2, r.self ? acc : Theme.get(Theme.Slot.TEXT));
			// уровень громкости: 5 столбиков
			float lv = Math.max(0, Math.min(1, (r.db + 55) / 45f));
			for (int i = 0; i < 5; i++) {
				int bx = w - 26 + i * 4, bh = 2 + i * 2;
				boolean on = lv * 5 > i;
				Draw.rect(g, bx, y + 10 - bh, bx + 3, y + 10, on ? (i >= 4 ? Theme.get(Theme.Slot.WARN) : good) : 0x40FFFFFF);
			}
			if (r.self && VoiceFx.settings != null && VoiceFx.settings.effect.e() != VoiceSettings.Effect.OFF) {
				String fx = VoiceFx.settings.effect.e().label();
				Draw.textScaled(g, fx, w - 30 - Draw.width(fx) * 0.6f, y + 3, 0.6f, acc, false);
			}
			y += 13;
		}
		if (VoiceFx.playingName != null) {
			Draw.text(g, "♫", 5, y + 2, acc);
			String n = VoiceFx.playingName.length() > 16 ? VoiceFx.playingName.substring(0, 15) + "…" : VoiceFx.playingName;
			Draw.text(g, n, 18, y + 2, Theme.get(Theme.Slot.TEXT_DIM));
		}
	}
}
