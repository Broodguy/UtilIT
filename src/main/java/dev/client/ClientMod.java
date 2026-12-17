package dev.client;

import dev.client.config.ConfigStore;
import dev.client.gui.ClickGui;
import dev.client.module.Module;
import dev.client.module.Modules;
import dev.client.render.HudLayer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ClientMod implements ClientModInitializer {
	public static final Logger LOG = LoggerFactory.getLogger("client");

	@Override
	public void onInitializeClient() {
		ConfigStore.load();
		Keys.register();
		HudLayer.register();
		ClientTickEvents.END_CLIENT_TICK.register(ClientMod::tick);
	}

	private static void tick(Minecraft mc) {
		while (Keys.menu.consumeClick()) {
			if (mc.gui.screen() == null) {
				mc.gui.setScreen(new ClickGui());
			}
		}
		for (Module m : Modules.ALL) {
			if (m.enabled()) {
				m.tick(mc);
			}
		}
	}
}
