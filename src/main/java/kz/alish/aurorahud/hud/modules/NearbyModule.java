package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.map.MapDraw;
import kz.alish.aurorahud.map.MapRadar;
import kz.alish.aurorahud.map.Projector;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Пока зажат Tab: список ближайших игроков и мобов с головами/иконками, расстоянием и направлением. */
public class NearbyModule extends HudModule {
	public static NearbyModule INSTANCE;

	final IntSetting range = add(new IntSetting("range", "Дальность", 64, 8, 256).suffix(" бл"));
	final IntSetting rows = add(new IntSetting("rows", "Строк максимум", 12, 3, 30));
	final BoolSetting players = add(new BoolSetting("players", "Игроки", true));
	final BoolSetting hostile = add(new BoolSetting("hostile", "Враждебные мобы", true));
	final BoolSetting passive = add(new BoolSetting("passive", "Мирные мобы и жители", true));
	final BoolSetting health = add(new BoolSetting("health", "Здоровье", true));
	final BoolSetting direction = add(new BoolSetting("direction", "Стрелка направления", true));
	final BoolSetting worldLabels = add(new BoolSetting("world_labels", "Подписи над головами в мире", true)
			.hint("Пока держишь Tab, над каждым существом рядом видно имя и расстояние."));
	final BoolSetting always = add(new BoolSetting("always", "Показывать всегда, а не только на Tab", false));

	private static final Map<EntityType<?>, ItemStack> EGGS = new HashMap<>();
	private final List<Entity> list = new ArrayList<>();
	private int players0, hostile0, passive0;
	private long lastScan;

	public NearbyModule() {
		super("nearby", "Кто рядом (Tab)", "Держи Tab: игроки и мобы рядом, расстояние и здоровье.",
				true, Anchor.CENTER_RIGHT, -4, 0);
		INSTANCE = this;
	}

	private boolean held(HudContext ctx) {
		return always.on() || ctx.mc.options.keyPlayerList.isDown();
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return ctx.mc.level != null && held(ctx);
	}

	@Override
	public int width(HudContext ctx) {
		return 160;
	}

	@Override
	public int height(HudContext ctx) {
		int n = ctx.editing ? 4 : Math.min(rows.i(), list.size());
		return 16 + Math.max(1, n) * 13 + 2;
	}

	private int kind(Entity e) {
		if (e instanceof Player) return 0;
		if (e instanceof Enemy) return 1;
		return 2;
	}

	private boolean wanted(Entity e, Minecraft mc) {
		if (e == mc.player || !e.isAlive() || !(e instanceof LivingEntity)) return false;
		if (e instanceof net.minecraft.world.entity.decoration.ArmorStand) return false;
		if (e.isInvisible() && !(e instanceof Player)) return false;
		return switch (kind(e)) {
			case 0 -> players.on() && !e.isSpectator();
			case 1 -> hostile.on();
			default -> passive.on() && (e instanceof Animal || e instanceof Npc || e instanceof net.minecraft.world.entity.Mob);
		};
	}

	private void scan(Minecraft mc) {
		long now = System.currentTimeMillis();
		if (now - lastScan < 200) return;
		lastScan = now;
		list.clear();
		players0 = hostile0 = passive0 = 0;
		if (mc.level == null || mc.player == null) return;
		double max = (double) range.i() * range.i();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!wanted(e, mc) || e.distanceToSqr(mc.player) > max) continue;
			list.add(e);
			switch (kind(e)) {
				case 0 -> players0++;
				case 1 -> hostile0++;
				default -> passive0++;
			}
		}
		// игроки первыми, дальше — по расстоянию
		list.sort((a, b) -> {
			int ka = a instanceof Player ? 0 : 1, kb = b instanceof Player ? 0 : 1;
			if (ka != kb) return ka - kb;
			return Double.compare(a.distanceToSqr(mc.player), b.distanceToSqr(mc.player));
		});
	}

	private static int color(Entity e) {
		if (e instanceof Player) return 0xFFFFFFFF;
		if (e instanceof Enemy) return 0xFFFF6B7A;
		if (e instanceof Npc) return 0xFF8EC5FF;
		return 0xFF8BE9A0;
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		Minecraft mc = ctx.mc;
		scan(mc);
		int w = width(ctx), h = height(ctx);
		Draw.panel(g, 0, 0, w, h);
		int acc = Theme.get(Theme.Slot.ACCENT);
		Draw.text(g, "Рядом", 5, 4, acc);
		String counts = "☺" + players0 + "  ☠" + hostile0 + "  ✿" + passive0;
		Draw.textScaled(g, counts, w - 5 - Draw.width(counts) * 0.75f, 5, 0.75f, Theme.get(Theme.Slot.TEXT_DIM), false);
		Draw.rect(g, 4, 14, w - 4, 15, Colors.withAlpha(acc, 90));
		if (list.isEmpty()) {
			Draw.textScaled(g, ctx.editing ? "Здесь будут игроки и мобы" : "Никого в радиусе " + range.i() + " бл", w / 2f, 19, 0.75f,
					Theme.get(Theme.Slot.TEXT_DIM), true);
			return;
		}
		float yaw = mc.player.getYRot();
		int y = 17;
		for (int i = 0; i < list.size() && i < rows.i(); i++) {
			Entity e = list.get(i);
			int c = color(e);
			if (i % 2 == 0) Draw.rect(g, 2, y - 1, w - 2, y + 12, 0x14FFFFFF);
			icon(g, e, 4, y);
			String name = e.getName().getString();
			if (name.length() > 16) name = name.substring(0, 15) + "…";
			if (e instanceof Player && kz.alish.aurorahud.cosmetics.CosmeticSync.isAuroraUser(e.getUUID())) name = "✦ " + name;
			Draw.text(g, name, 17, y + 2, c);
			double dist = Math.sqrt(e.distanceToSqr(mc.player));
			String ds = Math.round(dist) + "м";
			int right = w - 4;
			if (direction.on()) {
				double dx = e.getX() - mc.player.getX(), dz = e.getZ() - mc.player.getZ();
				float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz));
				MapDraw.arrow(g, right - 3, y + 5.5f, bearing - yaw + 180, 3, c, 0xA0000000);
				right -= 10;
			}
			Draw.textRight(g, ds, right, y + 2, dist < 8 ? Theme.get(Theme.Slot.WARN) : Theme.get(Theme.Slot.TEXT));
			right -= Draw.width(ds) + 4;
			if (health.on() && e instanceof LivingEntity le) {
				String hp = "❤" + Math.round(le.getHealth());
				Draw.textScaled(g, hp, right - Draw.width(hp) * 0.7f, y + 3, 0.7f, 0xFFFF6B7A, false);
			}
			y += 13;
		}
		if (list.size() > rows.i()) {
			Draw.textScaled(g, "и ещё " + (list.size() - rows.i()), w / 2f, h - 7, 0.6f, Theme.get(Theme.Slot.TEXT_DIM), true);
		}
	}

	private static void icon(GuiGraphicsExtractor g, Entity e, int x, int y) {
		if (e instanceof Player p) {
			MapRadar.head(g, p, x + 0.5f, y + 0.5f, 10);
			return;
		}
		ItemStack egg = EGGS.computeIfAbsent(e.getType(), t -> {
			try {
				SpawnEggItem it = SpawnEggItem.byId(t);
				return it == null ? ItemStack.EMPTY : new ItemStack(it);
			} catch (Throwable ex) {
				return ItemStack.EMPTY;
			}
		});
		if (egg.isEmpty()) {
			Draw.disc(g, x + 5.5f, y + 5.5f, 4, color(e));
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(x - 0.5f, y - 0.5f);
		g.pose().scale(0.75f, 0.75f);
		g.item(egg, 0, 0);
		g.pose().popMatrix();
	}

	/** Подписи над существами в мире, пока держишь Tab. Рисуется в абсолютных координатах экрана. */
	public static void renderLabels(GuiGraphicsExtractor g, Projector proj) {
		NearbyModule m = INSTANCE;
		Minecraft mc = Minecraft.getInstance();
		if (m == null || !m.enabled.on() || !m.worldLabels.on() || mc.player == null) return;
		if (!(m.always.on() ? mc.options.keyPlayerList.isDown() : mc.options.keyPlayerList.isDown())) return;
		m.scan(mc);
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		for (Entity e : m.list) {
			double x = net.minecraft.util.Mth.lerp(pt, e.xo, e.getX());
			double y = net.minecraft.util.Mth.lerp(pt, e.yo, e.getY()) + e.getBbHeight() + 0.6;
			double z = net.minecraft.util.Mth.lerp(pt, e.zo, e.getZ());
			double[] p = proj.project(x, y, z);
			if (p[2] < 0.1 || p[0] < 0 || p[0] > proj.w || p[1] < 0 || p[1] > proj.h) continue;
			double dist = Math.sqrt(e.distanceToSqr(mc.player));
			float s = (float) Math.max(0.55, Math.min(1, 12 / Math.max(1, dist) + 0.5));
			String t = Math.round(dist) + "м";
			int c = color(e);
			g.pose().pushMatrix();
			g.pose().translate((float) p[0], (float) p[1]);
			g.pose().scale(s, s);
			int tw = Draw.width(t) + 14;
			Draw.round(g, -tw / 2, -6, tw / 2, 6, 3, 0xA0000000);
			Draw.rect(g, -tw / 2, 5, tw / 2, 6, Colors.withAlpha(c, 200));
			icon(g, e, -tw / 2 + 1, -5);
			Draw.text(g, t, -tw / 2 + 12, -4, c);
			g.pose().popMatrix();
		}
	}
}
