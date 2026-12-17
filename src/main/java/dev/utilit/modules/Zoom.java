package dev.utilit.modules;

import dev.utilit.Keys;
import dev.utilit.module.Module;
import dev.utilit.setting.BoolSetting;
import dev.utilit.setting.NumberSetting;
import net.minecraft.client.Minecraft;

/** Hold the zoom key to zoom in; scroll while holding to change how far. */
public final class Zoom extends Module {
	private final NumberSetting amount = this.add(new NumberSetting("Zoom", 4f, 1.5f, 10f, 0.5f, "x"));
	private final BoolSetting smooth = this.add(new BoolSetting("Smooth", true));
	private final BoolSetting scroll = this.add(new BoolSetting("Scroll to adjust", true));
	private final BoolSetting sensitivity = this.add(new BoolSetting("Slower mouse", true));

	private float current = 1f;
	private float scrollFactor = 1f;
	private long last = System.nanoTime();

	public Zoom() {
		super("Zoom", true);
	}

	private boolean held() {
		Minecraft mc = Minecraft.getInstance();
		return this.enabled() && mc.player != null && mc.gui.screen() == null && Keys.zoom.isDown();
	}

	/** Divisor for the field of view this frame (1 = no zoom). */
	public float fovDivisor() {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - this.last) / 1e9f);
		this.last = now;
		boolean on = this.held();
		if (!on) {
			this.scrollFactor = 1f;
		}
		float target = on ? Math.clamp(this.amount.floatValue() * this.scrollFactor, 1f, 50f) : 1f;
		this.current = this.smooth.on() ? this.current + (target - this.current) * (1f - (float) Math.exp(-14f * dt)) : target;
		return this.current;
	}

	/** True while the view is zoomed in at all (hand is hidden then). */
	public boolean zoomed() {
		return this.current > 1.01f;
	}

	/** Mouse sensitivity multiplier (vanilla cubes the slider, so the slider value is scaled by the cube root). */
	public double sensitivityScale() {
		return this.sensitivity.on() && this.current > 1.01f ? 1.0 / Math.cbrt(this.current) : 1.0;
	}

	/** Returns true if the scroll was used for zooming. */
	public boolean onScroll(double amount) {
		if (!this.held() || !this.scroll.on() || amount == 0) {
			return false;
		}
		this.scrollFactor = Math.clamp(this.scrollFactor * (amount > 0 ? 1.25f : 0.8f), 0.2f, 6f);
		return true;
	}
}
