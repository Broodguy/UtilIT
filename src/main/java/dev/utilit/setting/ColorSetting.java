package dev.utilit.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** An opaque ARGB colour, saved as #RRGGBB. */
public final class ColorSetting extends Setting<Integer> {
	public ColorSetting(String name, int defaultValue) {
		super(name, defaultValue);
	}

	public int argb() {
		return this.value;
	}

	@Override
	public JsonElement save() {
		return new JsonPrimitive(String.format("#%06X", this.value & 0xFFFFFF));
	}

	@Override
	public void load(JsonElement json) {
		if (json.isJsonPrimitive()) {
			try {
				this.set(0xFF000000 | Integer.parseInt(json.getAsString().replace("#", ""), 16));
			} catch (NumberFormatException ignored) {
				// keep the current colour
			}
		}
	}
}
