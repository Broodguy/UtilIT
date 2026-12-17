package dev.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Everything a module needs to draw one HUD frame. */
public final class HudContext {
	public final GuiGraphicsExtractor g;
	public final Minecraft mc;
	public final Font font;
	public final float partialTick;
	/** Seconds since the last frame, for animations. */
	public final float dt;
	public final int width;
	public final int height;
	/** Next free y in the top-left panel column; panels stacked there advance it. */
	public float leftColumnY = HudLayer.MARGIN;

	HudContext(GuiGraphicsExtractor g, Minecraft mc, float partialTick, float dt) {
		this.g = g;
		this.mc = mc;
		this.font = mc.font;
		this.partialTick = partialTick;
		this.dt = dt;
		this.width = g.guiWidth();
		this.height = g.guiHeight();
	}
}
