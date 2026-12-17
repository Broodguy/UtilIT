package dev.client.render;

import dev.client.gui.Toast;
import dev.client.module.Module;
import dev.client.module.Modules;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** The single HUD element of the client; hands each frame to the enabled modules. */
public final class HudLayer {
	public static final int MARGIN = 6;
	private static long lastNanos = System.nanoTime();

	private HudLayer() {}

	public static void register() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("client", "hud"), HudLayer::extract);
	}

	private static void extract(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - lastNanos) / 1e9f);
		lastNanos = now;
		if (mc.level == null || mc.player == null || mc.debugEntries.isOverlayVisible()) {
			return;
		}
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Projection.update(mc, g.guiWidth(), g.guiHeight());
		HudContext ctx = new HudContext(g, mc, pt, dt);
		for (Module m : Modules.ALL) {
			if (m.enabled()) {
				m.hud(ctx);
			}
		}
		Toast.draw(ctx);
	}
}
