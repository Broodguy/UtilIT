package dev.utilit.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jspecify.annotations.Nullable;

/**
 * Where a HUD element sits. Null means its automatic place; otherwise an anchor per axis (0, 0.5 or 1
 * of the free screen space) plus an offset, so elements keep their corner when the window is resized.
 * Never shown as a menu row; the HUD editor sets it.
 */
public final class PositionSetting extends Setting<PositionSetting.@Nullable Pos> {
	public record Pos(float ax, float ay, float dx, float dy) {}

	public PositionSetting(String name) {
		super(name, null);
	}

	@Override
	public boolean visible() {
		return false;
	}

	@Override
	public @Nullable JsonElement save() {
		if (this.value == null) {
			return null;
		}
		JsonObject o = new JsonObject();
		o.addProperty("ax", this.value.ax());
		o.addProperty("ay", this.value.ay());
		o.addProperty("dx", this.value.dx());
		o.addProperty("dy", this.value.dy());
		return o;
	}

	@Override
	public void load(JsonElement json) {
		if (!json.isJsonObject()) {
			return;
		}
		JsonObject o = json.getAsJsonObject();
		if (o.has("ax") && o.has("ay") && o.has("dx") && o.has("dy")) {
			this.set(new Pos(o.get("ax").getAsFloat(), o.get("ay").getAsFloat(), o.get("dx").getAsFloat(), o.get("dy").getAsFloat()));
		}
	}
}
