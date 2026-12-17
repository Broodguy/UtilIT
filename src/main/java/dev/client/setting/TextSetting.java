package dev.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** A saved string. Not editable in the menu (edit config/client.json). */
public final class TextSetting extends Setting<String> {
	public TextSetting(String name, String defaultValue) {
		super(name, defaultValue);
		this.visibleWhen(() -> false);
	}

	@Override
	public JsonElement save() {
		return new JsonPrimitive(this.value);
	}

	@Override
	public void load(JsonElement json) {
		if (json.isJsonPrimitive()) {
			this.set(json.getAsString().trim());
		}
	}
}
