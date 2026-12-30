package kz.alish.aurorahud.gui;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.config.TextSetting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Окно ввода текста для настроек-строк. */
public class TextInputScreen extends Screen {
	private final Screen parent;
	private final TextSetting setting;
	private final java.util.function.Consumer<String> result;
	private EditBox box;

	/** Просто спросить строку, без настройки. */
	public TextInputScreen(Screen parent, String label, String value, int max, java.util.function.Consumer<String> result) {
		super(Component.literal(label));
		this.parent = parent;
		this.setting = new TextSetting("", label, value, max);
		this.result = result;
	}

	public TextInputScreen(Screen parent, TextSetting setting) {
		super(Component.literal(setting.label));
		this.parent = parent;
		this.setting = setting;
		this.result = setting::set;
	}

	@Override
	protected void init() {
		int w = 240, x = (width - w) / 2, y = height / 2 - 20;
		box = new EditBox(font, x, y, w, 20, Component.literal(setting.label));
		box.setMaxLength(setting.maxLength);
		box.setValue(setting.s());
		addRenderableWidget(box);
		addRenderableWidget(Button.builder(Component.literal("Готово"), b -> done()).bounds(x, y + 28, w / 2 - 2, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Отмена"), b -> onClose()).bounds(x + w / 2 + 2, y + 28, w / 2 - 2, 20).build());
		setInitialFocus(box);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent e) {
		if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) {
			done();
			return true;
		}
		return super.keyPressed(e);
	}

	private void done() {
		result.accept(box.getValue());
		onClose();
	}

	@Override
	public void onClose() {
		if (minecraft != null) minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		super.extractRenderState(g, mx, my, pt);
		g.centeredText(font, setting.label, width / 2, height / 2 - 40, 0xFFFFFFFF);
		if (!setting.key.isEmpty()) g.centeredText(font, "Цвета: &d, &b, &l (жирный) — как в чате", width / 2, height / 2 + 56, 0xFFAAAAAA);
	}
}
