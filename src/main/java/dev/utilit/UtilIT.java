package dev.utilit;

import dev.utilit.config.ConfigStore;
import dev.utilit.gui.ClickGui;
import dev.utilit.gui.HudEditor;
import dev.utilit.module.Module;
import dev.utilit.module.Modules;
import dev.utilit.render.HudLayer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class UtilIT implements ClientModInitializer {
	public static final Logger LOG = LoggerFactory.getLogger("utilit");

	@Override
	public void onInitializeClient() {
		ConfigStore.load();
		Keys.register();
		HudLayer.register();
		ClientTickEvents.END_CLIENT_TICK.register(UtilIT::tick);
	}

	private static void tick(Minecraft mc) {
		while (Keys.menu.consumeClick()) {
			if (mc.gui.screen() == null) {
				mc.gui.setScreen(new ClickGui());
			}
		}
		while (Keys.hud.consumeClick()) {
			if (mc.gui.screen() == null) {
				mc.gui.setScreen(new HudEditor(null));
			}
		}
		for (Module m : Modules.ALL) {
			if (m.enabled()) {
				m.tick(mc);
			}
		}
	}
}
