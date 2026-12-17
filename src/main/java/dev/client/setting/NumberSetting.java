package dev.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class NumberSetting extends Setting<Float> {
	private final float min;
	private final float max;
	private final float step;
	private final String unit;

	public NumberSetting(String name, float defaultValue, float min, float max, float step, String unit) {
		super(name, defaultValue);
		this.min = min;
		this.max = max;
		this.step = step;
		this.unit = unit;
	}

	public NumberSetting(String name, float defaultValue, float min, float max, float step) {
		this(name, defaultValue, min, max, step, "");
	}

	public float min() {
		return this.min;
	}

	public float max() {
		return this.max;
	}

	public float floatValue() {
		return this.value;
	}

	public int intValue() {
		return Math.round(this.value);
	}

	@Override
	public void set(Float v) {
		float snapped = Math.round(v / this.step) * this.step;
		super.set(Math.clamp(snapped, this.min, this.max));
	}

	/** Value as shown in the menu. */
	public String display() {
		boolean whole = this.step >= 1f || Math.abs(this.value - Math.round(this.value)) < 1e-4f;
		String n = whole ? String.valueOf(Math.round(this.value)) : String.format("%.1f", this.value);
		return n + this.unit;
	}

	@Override
	public JsonElement save() {
		return new JsonPrimitive(this.value);
	}

	@Override
	public void load(JsonElement json) {
		if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
			this.set(json.getAsFloat());
		}
	}
}
