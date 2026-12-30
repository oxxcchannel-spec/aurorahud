package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.compat.Access;
import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Что за блок под прицелом (как Jade/WAILA): иконка, название, мод, можно ли добыть, рост, прогресс ломания. */
public class BlockInfoModule extends HudModule {
	final BoolSetting icon = add(new BoolSetting("icon", "Иконка блока", true));
	final BoolSetting mod = add(new BoolSetting("mod", "Мод / пространство имён", true));
	final BoolSetting harvest = add(new BoolSetting("harvest", "Можно ли добыть текущим инструментом", true));
	final BoolSetting growth = add(new BoolSetting("growth", "Рост посевов", true));
	final BoolSetting progress = add(new BoolSetting("progress", "Полоска ломания", true));
	final BoolSetting coords = add(new BoolSetting("coords", "Координаты блока", false));
	final ColorSetting progressColor = add(new ColorSetting("progress_color", "Цвет полоски ломания", Theme.Slot.ACCENT));

	private BlockPos pos;
	private BlockState state;

	public BlockInfoModule() {
		super("block_info", "Инфо о блоке", "Блок под прицелом: название, мод, можно ли добыть, рост посевов, прогресс ломания.",
				true, Anchor.TOP_CENTER, 0, 34);
		progressColor.showIf(progress::on);
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		pos = null;
		state = null;
		if (mc.level == null || !(mc.hitResult instanceof BlockHitResult bh) || bh.getType() != HitResult.Type.BLOCK) return;
		if (mc.crosshairPickEntity != null) return;
		BlockState s = mc.level.getBlockState(bh.getBlockPos());
		if (s.isAir()) return;
		pos = bh.getBlockPos();
		state = s;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return state != null;
	}

	@Override
	public int width(HudContext ctx) {
		int w = Draw.width(name()) + (icon.on() ? 22 : 6) + 6;
		if (harvest.on()) w += 12;
		return Math.max(90, w);
	}

	@Override
	public int height(HudContext ctx) {
		int lines = 1 + (mod.on() ? 1 : 0) + (coords.on() ? 1 : 0) + (growth.on() && cropAge() != null ? 1 : 0);
		return Math.max(icon.on() ? 22 : 0, 4 + lines * 10) + (progress.on() ? 4 : 0);
	}

	private String name() {
		if (state == null) return "Вишнёвые листья";
		return state.getBlock().getName().getString();
	}

	private int[] cropAge() {
		if (state != null && state.getBlock() instanceof CropBlock crop) return new int[]{crop.getAge(state), crop.getMaxAge()};
		return null;
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		int w = width(ctx), h = height(ctx);
		Draw.panel(g, 0, 0, w, h);
		int tx = 5;
		if (icon.on()) {
			ItemStack st = state == null ? new ItemStack(Items.CHERRY_LEAVES) : new ItemStack(state.getBlock().asItem());
			if (!st.isEmpty() && Draw.alpha > 0.5f) Draw.item(g, st, 3, 3);
			tx = 23;
		}
		int y = 4;
		Draw.text(g, name(), tx, y, Theme.get(Theme.Slot.TEXT));
		if (harvest.on() && state != null && ctx.player != null) {
			boolean ok = ctx.player.hasCorrectToolForDrops(state);
			Draw.textRight(g, ok ? "✔" : "✖", w - 4, y, ok ? Theme.get(Theme.Slot.GOOD) : Theme.get(Theme.Slot.BAD));
		}
		y += 10;
		if (mod.on()) {
			String ns = state == null ? "minecraft" : BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace();
			Draw.textScaled(g, ns, tx, y + 1, 0.75f, Theme.get(Theme.Slot.ACCENT), false);
			y += 10;
		}
		int[] age = cropAge();
		if (growth.on() && age != null) {
			boolean ripe = age[0] >= age[1];
			Draw.textScaled(g, ripe ? "Созрело" : "Рост " + age[0] + "/" + age[1], tx, y + 1, 0.75f, ripe ? Theme.get(Theme.Slot.GOOD) : Theme.get(Theme.Slot.TEXT_DIM), false);
			y += 10;
		}
		if (coords.on() && pos != null) {
			Draw.textScaled(g, pos.getX() + " " + pos.getY() + " " + pos.getZ(), tx, y + 1, 0.75f, Theme.get(Theme.Slot.TEXT_DIM), false);
		}
		if (progress.on()) {
			float p = ctx.editing && state == null ? 0.4f : Access.breakProgress();
			BlockPos bp = Access.breakPos();
			if (p > 0 && (ctx.editing || (bp != null && bp.equals(pos)))) {
				Draw.rect(g, 2, h - 3, w - 2, h - 1, 0x55000000);
				Draw.rect(g, 2, h - 3, 2 + Math.round((w - 4) * Math.min(1, p)), h - 1,
						Colors.lerp(progressColor.c(), Theme.get(Theme.Slot.BAD), p));
			}
		}
	}

	@SuppressWarnings("unused")
	private static String id(Block b) {
		return BuiltInRegistries.BLOCK.getKey(b).toString();
	}
}
