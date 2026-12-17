package dev.utilit.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;

/** One of a fixed list of options, saved by option name. */
public final class ChoiceSetting extends Setting<String> {
	private final List<String> options;

	public ChoiceSetting(String name, String defaultValue, String... options) {
		super(name, defaultValue);
		this.options = List.of(options);
	}

	public int index() {
		return Math.max(0, this.options.indexOf(this.value));
	}

	public boolean is(String option) {
		return this.value.equals(option);
	}

	public void cycle() {
		this.set(this.options.get((this.index() + 1) % this.options.size()));
	}

	@Override
	public JsonElement save() {
		return new JsonPrimitive(this.value);
	}

	@Override
	public void load(JsonElement json) {
		if (json.isJsonPrimitive() && this.options.contains(json.getAsString())) {
			this.set(json.getAsString());
		}
	}
}
