package dev.utilit.render;

import dev.utilit.gui.HudEditor;
import dev.utilit.gui.Toast;
import dev.utilit.module.Module;
import dev.utilit.module.Modules;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** The single HUD element of the client; hands each frame to the enabled modules. */
public final class HudLayer {
	public static final int MARGIN = 6;
	private static long lastNanos = System.nanoTime();
	private static long frame;

	private HudLayer() {}

	/** Counts HUD frames, so elements know whether they were drawn in the latest one. */
	public static long frame() {
		return frame;
	}

	public static void register() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("utilit", "hud"), HudLayer::extract);
	}

	private static void extract(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - lastNanos) / 1e9f);
		lastNanos = now;
		frame++;
		if (mc.level == null || mc.player == null || mc.debugEntries.isOverlayVisible()) {
			return;
		}
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Projection.update(mc, g.guiWidth(), g.guiHeight());
		HudContext ctx = new HudContext(g, mc, pt, dt);
		boolean editing = HudEditor.open();
		for (Module m : Modules.ALL) {
			if (m.enabled()) {
				m.hud(ctx);
			}
			if (editing) {
				// switched-off or empty elements are not drawn; they only hold a place so the editor can move them
				for (HudElement e : m.elements()) {
					if (!e.drawn()) {
						e.placeGhost(ctx);
					}
				}
			}
		}
		Toast.draw(ctx);
	}
}
