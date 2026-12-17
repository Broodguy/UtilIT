package dev.utilit.module;

import dev.utilit.render.HudContext;
import dev.utilit.render.HudElement;
import dev.utilit.setting.BoolSetting;
import dev.utilit.setting.PositionSetting;
import dev.utilit.setting.Setting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * Base class for everything in the menu. A module owns its settings; the menu and the config file
 * are built from them, so adding a module is: subclass, add settings, list it in {@link Modules}.
 */
public abstract class Module {
	private final String name;
	private final boolean toggleable;
	private final boolean defaultEnabled;
	private boolean enabled;
	private final List<Setting<?>> settings = new ArrayList<>();
	/** Menu layout: cards of rows; a row is a Setting or a Chips line. */
	private final List<List<Object>> cards = new ArrayList<>(List.of(new ArrayList<>()));
	private final List<HudElement> elements = new ArrayList<>();

	/** A row of small on/off chips, for related switches that would otherwise take a row each. */
	public record Chips(List<Chip> chips) {}

	/** color 0 means the theme accent. */
	public record Chip(BoolSetting setting, int color) {}

	/** A module with an on/off switch. */
	protected Module(String name, boolean enabledByDefault) {
		this.name = name;
		this.toggleable = true;
		this.defaultEnabled = enabledByDefault;
		this.enabled = enabledByDefault;
	}

	/** A settings-only entry without a switch (always on). */
	protected Module(String name) {
		this.name = name;
		this.toggleable = false;
		this.defaultEnabled = true;
		this.enabled = true;
	}

	/** Registers a setting and shows it as its own row in the current card. */
	protected final <S extends Setting<?>> S add(S setting) {
		this.settings.add(setting);
		this.cards.getLast().add(setting);
		return setting;
	}

	/** Registers a switch that is shown inside a {@link #chips} row instead of its own row. */
	protected final BoolSetting chip(String name, boolean defaultValue) {
		BoolSetting s = new BoolSetting(name, defaultValue);
		this.settings.add(s);
		return s;
	}

	/** Registers a block of the HUD that can be moved in the HUD editor; its place is saved as a setting. */
	protected final HudElement element(HudElement.Auto auto, HudElement.Size hint) {
		return this.element("", null, auto, hint);
	}

	/**
	 * A movable block with its own name and on/off switch (one of the module's settings), for modules
	 * made of several independent pieces.
	 */
	protected final HudElement element(String name, @Nullable BoolSetting toggle, HudElement.Auto auto, HudElement.Size hint) {
		PositionSetting pos = new PositionSetting(name.isEmpty() ? "Place" : "Place " + name);
		this.settings.add(pos);
		HudElement e = new HudElement(this, name, toggle, pos, auto, hint);
		this.elements.add(e);
		return e;
	}

	public final List<HudElement> elements() {
		return Collections.unmodifiableList(this.elements);
	}

	protected final void chips(Chip... chips) {
		this.cards.getLast().add(new Chips(List.of(chips)));
	}

	/** Starts a new card in the menu; rows added after this are grouped separately. */
	protected final void card() {
		if (!this.cards.getLast().isEmpty()) {
			this.cards.add(new ArrayList<>());
		}
	}

	public final List<List<Object>> cards() {
		return this.cards;
	}

	public final String name() {
		return this.name;
	}

	public final boolean toggleable() {
		return this.toggleable;
	}

	public final boolean enabled() {
		return this.enabled;
	}

	public final boolean defaultEnabled() {
		return this.defaultEnabled;
	}

	public final void setEnabled(boolean on) {
		if (!this.toggleable || on == this.enabled) {
			return;
		}
		this.enabled = on;
		if (on) {
			this.onEnable();
		} else {
			this.onDisable();
		}
	}

	public final void toggle() {
		this.setEnabled(!this.enabled);
	}

	public final List<Setting<?>> settings() {
		return Collections.unmodifiableList(this.settings);
	}

	protected void onEnable() {}

	protected void onDisable() {}

	/** Called every client tick while enabled. */
	public void tick(Minecraft mc) {}

	/** Called every frame while enabled and a world is loaded. */
	public void hud(HudContext ctx) {}
}
