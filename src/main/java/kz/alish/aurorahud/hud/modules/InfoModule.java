package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Информационная панель: координаты, направление, биом, FPS, пинг, время, скорость. */
public class InfoModule extends HudModule {
	public enum Layout implements Labeled {
		COLUMN("Столбиком"), ROW("В одну строку");
		private final String l;
		Layout(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	final EnumSetting<Layout> layout = add(new EnumSetting<>("layout", "Расположение", Layout.COLUMN));
	final BoolSetting labels = add(new BoolSetting("labels", "Подписи", true));
	final BoolSetting panel = add(new BoolSetting("panel", "Фон", true));
	final BoolSetting coords = add(new BoolSetting("coords", "Координаты", true));
	final BoolSetting netherCoords = add(new BoolSetting("nether_coords", "Координаты другого мира (Незер ↔ Верхний)", false));
	final BoolSetting facing = add(new BoolSetting("facing", "Направление взгляда", true));
	final BoolSetting biome = add(new BoolSetting("biome", "Биом", false));
	final BoolSetting fps = add(new BoolSetting("fps", "FPS", true));
	final BoolSetting ping = add(new BoolSetting("ping", "Пинг", false));
	final BoolSetting gameTime = add(new BoolSetting("game_time", "Игровое время", false));
	final BoolSetting day = add(new BoolSetting("day", "Номер дня", false));
	final BoolSetting realTime = add(new BoolSetting("real_time", "Реальное время", false));
	final BoolSetting speed = add(new BoolSetting("speed", "Скорость", false));
	final ColorSetting labelColor = add(new ColorSetting("label_color", "Цвет подписей", Theme.Slot.ACCENT));
	final ColorSetting valueColor = add(new ColorSetting("value_color", "Цвет значений", Theme.Slot.TEXT));

	private double lastX, lastZ;
	private float curSpeed;
	private boolean hasLast;

	public InfoModule() {
		super("info", "Координаты, FPS и пинг", "Координаты, направление, FPS, пинг, время — что включишь, то и видно.",
				true, Anchor.TOP_LEFT, 4, 4);
		labelColor.showIf(labels::on);
	}

	private record Line(String label, String value) {
	}

	private List<Line> lines(HudContext ctx) {
		List<Line> l = new ArrayList<>();
		Player p = ctx.player;
		Minecraft mc = ctx.mc;
		if (coords.on() && !kz.alish.aurorahud.stream.Filming.coords()) l.add(new Line("XYZ", p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ()));
		if (netherCoords.on() && !kz.alish.aurorahud.stream.Filming.coords() && mc.level != null) {
			String dim = mc.level.dimension().identifier().toString();
			if (dim.equals("minecraft:the_nether")) l.add(new Line("Верх", (p.getBlockX() * 8) + " " + (p.getBlockZ() * 8)));
			else if (dim.equals("minecraft:overworld")) l.add(new Line("Незер", Math.floorDiv(p.getBlockX(), 8) + " " + Math.floorDiv(p.getBlockZ(), 8)));
		}
		if (facing.on()) l.add(new Line("Взгляд", switch (p.getDirection()) {
			case NORTH -> "Север (−Z)";
			case SOUTH -> "Юг (+Z)";
			case EAST -> "Восток (+X)";
			case WEST -> "Запад (−X)";
			default -> p.getDirection().getName();
		}));
		if (biome.on() && mc.level != null) {
			var key = mc.level.getBiome(p.blockPosition()).unwrapKey();
			if (key.isPresent()) {
				Identifier id = key.get().identifier();
				l.add(new Line("Биом", Component.translatable("biome." + id.getNamespace() + "." + id.getPath()).getString()));
			}
		}
		if (fps.on()) l.add(new Line("FPS", Integer.toString(mc.getFps())));
		if (ping.on() && mc.getConnection() != null) {
			PlayerInfo info = mc.getConnection().getPlayerInfo(p.getUUID());
			if (kz.alish.aurorahud.net.PingTracker.offline()) l.add(new Line("Пинг", "нет связи " + kz.alish.aurorahud.net.PingTracker.waitingMs() / 1000 + "с"));
			else if (info != null) l.add(new Line("Пинг", Math.max(0, kz.alish.aurorahud.net.PingTracker.ping(mc)) + " мс"));
		}
		if ((gameTime.on() || day.on()) && mc.level != null) {
			long t = mc.level.getOverworldClockTime();
			if (gameTime.on()) {
				long dt = Math.floorMod(t, 24000L);
				int h = (int) ((dt / 1000 + 6) % 24), m = (int) (dt % 1000 * 60 / 1000);
				l.add(new Line("Время", String.format("%02d:%02d", h, m)));
			}
			if (day.on()) l.add(new Line("День", Long.toString(t / 24000L + 1)));
		}
		if (realTime.on()) l.add(new Line("Часы", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))));
		if (speed.on()) l.add(new Line("Скорость", Draw.num(curSpeed) + " бл/с"));
		return l;
	}

	private String text(Line ln) {
		return labels.on() ? ln.label + " " + ln.value : ln.value;
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		Player p = ctx.player;
		if (hasLast) {
			double dx = p.getX() - lastX, dz = p.getZ() - lastZ;
			float s = (float) Math.sqrt(dx * dx + dz * dz) * 20f;
			curSpeed = curSpeed * 0.6f + s * 0.4f;
		}
		lastX = p.getX();
		lastZ = p.getZ();
		hasLast = true;
	}

	@Override
	public int width(HudContext ctx) {
		List<Line> l = lines(ctx);
		int pad = panel.on() ? 8 : 0;
		if (layout.is(Layout.ROW)) {
			int w = 0;
			for (Line ln : l) w += Draw.width(text(ln)) + 10;
			return Math.max(20, w - 10 + pad);
		}
		int w = 20;
		for (Line ln : l) w = Math.max(w, Draw.width(text(ln)));
		return w + pad;
	}

	@Override
	public int height(HudContext ctx) {
		int pad = panel.on() ? 6 : 0;
		if (layout.is(Layout.ROW)) return 9 + pad;
		return Math.max(1, lines(ctx).size()) * 10 - 1 + pad;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return !lines(ctx).isEmpty();
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		List<Line> l = lines(ctx);
		if (panel.on()) Draw.panel(g, 0, 0, width(ctx), height(ctx));
		int x = panel.on() ? 4 : 0, y = panel.on() ? 3 : 0;
		for (int i = 0; i < l.size(); i++) {
			Line ln = l.get(i);
			int cx = x;
			if (labels.on()) {
				Draw.text(g, ln.label, cx, y, labelColor.c());
				cx += Draw.width(ln.label + " ");
			}
			Draw.text(g, ln.value, cx, y, valueColor.c());
			if (layout.is(Layout.ROW)) {
				x += Draw.width(text(ln)) + 10;
				if (i < l.size() - 1) Draw.rect(g, x - 6, y + 3, x - 4, y + 5, labelColor.c());
			} else {
				y += 10;
			}
		}
	}
}
