package dev.utilit.modules;

import dev.utilit.module.Module;
import dev.utilit.setting.ColorSetting;

public final class Theme extends Module {
	private final ColorSetting accent = this.add(new ColorSetting("Accent", 0xFF8B6CFF));

	public Theme() {
		super("Theme");
	}

	public int accent() {
		return this.accent.argb();
	}
}
