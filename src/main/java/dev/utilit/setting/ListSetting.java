package dev.utilit.setting;

import com.google.gson.JsonElement;
import java.util.List;
import java.util.function.Supplier;

/** A live list of entries shown in the menu (each can be hidden or removed). Saved by its owner, not here. */
public final class ListSetting extends Setting<Void> {
	public interface Entry {
		String label();

		String detail();

		int color();

		boolean shown();

		void toggleShown();

		void remove();
	}

	private final Supplier<List<? extends Entry>> entries;

	public ListSetting(String name, Supplier<List<? extends Entry>> entries) {
		super(name, null);
		this.entries = entries;
	}

	public List<? extends Entry> entries() {
		return this.entries.get();
	}

	@Override
	public JsonElement save() {
		return null;
	}

	@Override
	public void load(JsonElement json) {}
}
