package kz.alish.aurorahud.hud;

import kz.alish.aurorahud.config.Labeled;

/** Точка экрана, от которой отсчитывается позиция модуля. Удобно при смене разрешения. */
public enum Anchor implements Labeled {
	TOP_LEFT("Вверху слева", 0, 0), TOP_CENTER("Вверху по центру", 0.5f, 0), TOP_RIGHT("Вверху справа", 1, 0),
	CENTER_LEFT("Слева по центру", 0, 0.5f), CENTER("Центр", 0.5f, 0.5f), CENTER_RIGHT("Справа по центру", 1, 0.5f),
	BOTTOM_LEFT("Внизу слева", 0, 1), BOTTOM_CENTER("Внизу по центру", 0.5f, 1), BOTTOM_RIGHT("Внизу справа", 1, 1);

	private final String label;
	public final float fx, fy;

	Anchor(String label, float fx, float fy) {
		this.label = label;
		this.fx = fx;
		this.fy = fy;
	}

	@Override
	public String label() {
		return label;
	}

	/** Ближайший якорь для точки (центр модуля) на экране sw×sh. */
	public static Anchor nearest(float cx, float cy, int sw, int sh) {
		int col = cx < sw / 3f ? 0 : (cx < sw * 2 / 3f ? 1 : 2);
		int row = cy < sh / 3f ? 0 : (cy < sh * 2 / 3f ? 1 : 2);
		return values()[row * 3 + col];
	}
}
