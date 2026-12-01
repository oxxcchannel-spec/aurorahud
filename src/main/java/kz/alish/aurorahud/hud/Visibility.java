package kz.alish.aurorahud.hud;

import kz.alish.aurorahud.config.Labeled;

public enum Visibility implements Labeled {
	ALWAYS("Всегда"),
	FADE_IDLE("Затухать в покое"),
	COMBAT("Только в бою"),
	CHANGES("Только при изменениях"),
	NOT_COMBAT("Прятать в бою");

	private final String label;

	Visibility(String l) {
		this.label = l;
	}

	@Override
	public String label() {
		return label;
	}
}
