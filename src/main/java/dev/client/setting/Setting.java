package dev.client.setting;

import com.google.gson.JsonElement;
import java.util.function.BooleanSupplier;

/** One configurable value of a module. Settings are saved by name, so renaming one resets it. */
public abstract class Setting<T> {
	private final String name;
	private final T defaultValue;
	protected T value;
	private BooleanSupplier visible = () -> true;

	protected Setting(String name, T defaultValue) {
		this.name = name;
		this.defaultValue = defaultValue;
		this.value = defaultValue;
	}

	public String name() {
		return this.name;
	}

	public T get() {
		return this.value;
	}

	public void set(T value) {
		this.value = value;
	}

	public void reset() {
		this.set(this.defaultValue);
	}

	/** Hides the setting in the menu while the condition is false. */
	@SuppressWarnings("unchecked")
	public <S extends Setting<T>> S visibleWhen(BooleanSupplier condition) {
		this.visible = condition;
		return (S) this;
	}

	public boolean visible() {
		return this.visible.getAsBoolean();
	}

	/** Null for settings that are not saved. */
	public abstract JsonElement save();

	public abstract void load(JsonElement json);
}
