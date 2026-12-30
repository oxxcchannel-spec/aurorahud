package kz.alish.aurorahud.combat;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Панель PvP: дистанция последнего удара, CPS, тотемы, кулдауны жемчуга/щита/хоруса, тотемы соперников. */
public class CombatModule extends HudModule {
	final BoolSetting reach = add(new BoolSetting("reach", "Дистанция удара", true));
	final BoolSetting cps = add(new BoolSetting("cps", "CPS (клики в секунду)", true));
	final BoolSetting totems = add(new BoolSetting("totems", "Тотемы в инвентаре", true));
	final BoolSetting cooldowns = add(new BoolSetting("cooldowns", "Кулдауны: жемчуг, хорус, щит, ветрозаряд", true));
	final BoolSetting pops = add(new BoolSetting("pops", "Сработавшие тотемы соперников", true));
	final BoolSetting hideIdle = add(new BoolSetting("hide_idle", "Прятать вне боя", false)
			.hint("Панель появляется после удара и исчезает через 10 секунд."));

	/** Предметы можно создавать только после запуска игры, поэтому отдельный класс. */
	private static final class Icons {
		private static final ItemStack PEARL = new ItemStack(Items.ENDER_PEARL), CHORUS = new ItemStack(Items.CHORUS_FRUIT),
				SHIELD = new ItemStack(Items.SHIELD), WIND = new ItemStack(Items.WIND_CHARGE), TOTEM = new ItemStack(Items.TOTEM_OF_UNDYING);
	}

	public CombatModule() {
		super("combat_hud", "Панель боя", "Дистанция удара, CPS, тотемы и перезарядка — всё в одной панели.",
				false, Anchor.CENTER_LEFT, 4, 30);
	}

	@Override
	public boolean isActive(HudContext ctx) {
		if (ctx.editing) return true;
		if (hideIdle.on() && System.currentTimeMillis() - CombatFx.lastHitAt > 10_000 && CombatFx.pops.isEmpty()) return false;
		return ctx.mc.player != null;
	}

	@Override
	public int width(HudContext ctx) {
		return 112;
	}

	private int lines(HudContext ctx) {
		int n = 0;
		if (reach.on()) n++;
		if (cps.on()) n++;
		if (totems.on()) n++;
		if (cooldowns.on()) n += activeCooldowns(ctx.mc);
		if (pops.on()) n += CombatFx.pops.size();
		return Math.max(1, n);
	}

	private int activeCooldowns(Minecraft mc) {
		if (mc.player == null) return 0;
		int n = 0;
		for (ItemStack s : new ItemStack[]{Icons.PEARL, Icons.CHORUS, Icons.SHIELD, Icons.WIND}) if (mc.player.getCooldowns().getCooldownPercent(s, 0) > 0) n++;
		return n;
	}

	@Override
	public int height(HudContext ctx) {
		return 6 + lines(ctx) * 11;
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		Minecraft mc = ctx.mc;
		int w = width(ctx), h = height(ctx);
		Draw.panel(g, 0, 0, w, h);
		int acc = Theme.get(Theme.Slot.ACCENT), dim = Theme.get(Theme.Slot.TEXT_DIM), txt = Theme.get(Theme.Slot.TEXT);
		int y = 4;
		long now = System.currentTimeMillis();
		if (reach.on()) {
			Draw.text(g, "Дистанция", 5, y, dim);
			boolean fresh = now - CombatFx.lastHitAt < 4000 && CombatFx.lastReach >= 0;
			String v = fresh ? String.format("%.2f", CombatFx.lastReach) + (CombatFx.lastCrit ? " ✦" : "") : "—";
			int c = !fresh ? dim : CombatFx.lastReach >= 3 ? Theme.get(Theme.Slot.WARN) : acc;
			Draw.textRight(g, v, w - 5, y, c);
			y += 11;
		}
		if (cps.on()) {
			Draw.text(g, "CPS", 5, y, dim);
			Draw.textRight(g, CombatFx.cpsL() + " · " + CombatFx.cpsR(), w - 5, y, txt);
			y += 11;
		}
		if (totems.on()) {
			int n = 0;
			if (mc.player != null) {
				var inv = mc.player.getInventory();
				for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) n += inv.getItem(i).getCount();
			}
			icon(g, Icons.TOTEM, 3, y - 2);
			Draw.text(g, "Тотемы", 15, y, dim);
			Draw.textRight(g, "×" + n, w - 5, y, n == 0 ? Theme.get(Theme.Slot.BAD) : txt);
			y += 11;
		}
		if (cooldowns.on() && mc.player != null) {
			String[] names = {"Жемчуг", "Хорус", "Щит", "Ветрозаряд"};
			ItemStack[] st = {Icons.PEARL, Icons.CHORUS, Icons.SHIELD, Icons.WIND};
			for (int i = 0; i < st.length; i++) {
				float p = mc.player.getCooldowns().getCooldownPercent(st[i], mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
				if (p <= 0) continue;
				icon(g, st[i], 3, y - 2);
				Draw.text(g, names[i], 15, y, dim);
				int bx = w - 46;
				Draw.round(g, bx, y + 2, w - 5, y + 6, 2, 0x50000000);
				Draw.round(g, bx, y + 2, bx + Math.round((w - 5 - bx) * p), y + 6, 2, Colors.withAlpha(acc, 230));
				y += 11;
			}
		}
		if (pops.on()) {
			for (CombatFx.Pop p : CombatFx.pops) {
				float a = Math.min(1, (7000 - (now - p.at())) / 1000f);
				float old = Draw.alpha;
				Draw.alpha = old * Math.max(0, a);
				icon(g, Icons.TOTEM, 3, y - 2);
				String n = p.name().length() > 11 ? p.name().substring(0, 10) + "…" : p.name();
				Draw.text(g, n, 15, y, Theme.get(Theme.Slot.WARN));
				Draw.textRight(g, "−1 (" + p.total() + ")", w - 5, y, txt);
				Draw.alpha = old;
				y += 11;
			}
		}
		if (y == 4) Draw.text(g, "Комбат", 5, y, dim);
	}

	private static void icon(GuiGraphicsExtractor g, ItemStack s, int x, int y) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(0.625f, 0.625f);
		g.item(s, 0, 0);
		g.pose().popMatrix();
	}
}
