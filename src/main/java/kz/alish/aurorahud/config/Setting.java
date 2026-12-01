package kz.alish.aurorahud.config;

import com.google.gson.JsonElement;

import java.util.function.BooleanSupplier;

/**
 * Одна настройка модуля. Из списка настроек экран конфигурации строит интерфейс сам,
 * поэтому новый параметр = одна строка в модуле, без правки GUI.
 */
public abstract class Setting<T> {
	public final String key;
	public final String label;
	public final T defaultValue;
	protected T value;
	/** Подсказка под строкой в настройках (может быть null). */
	public String hint;
	/** Показывать строку в GUI только если условие истинно. */
	public BooleanSupplier visibleIf = () -> true;
	/** Скрыта из списка (например, позиция — её меняют мышью в редакторе). */
	public boolean hidden;
	public Runnable onChange;

	protected Setting(String key, String label, T defaultValue) {
		this.key = key;
		this.label = label;
		this.defaultValue = defaultValue;
		this.value = defaultValue;
	}

	public T get() {
		return value;
	}

	public void set(T v) {
		if (v == null) v = defaultValue;
		boolean changed = !v.equals(value);
		value = v;
		if (changed && onChange != null) onChange.run();
	}

	public void reset() {
		set(defaultValue);
	}

	@SuppressWarnings("unchecked")
	public <S extends Setting<T>> S hint(String h) {
		this.hint = h;
		return (S) this;
	}

	@SuppressWarnings("unchecked")
	public <S extends Setting<T>> S showIf(BooleanSupplier s) {
		this.visibleIf = s;
		return (S) this;
	}

	@SuppressWarnings("unchecked")
	public <S extends Setting<T>> S hide() {
		this.hidden = true;
		return (S) this;
	}

	@SuppressWarnings("unchecked")
	public <S extends Setting<T>> S onChange(Runnable r) {
		this.onChange = r;
		return (S) this;
	}

	public abstract JsonElement toJson();

	public abstract void fromJson(JsonElement e);
}
