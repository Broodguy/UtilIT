package dev.client.modules;

import dev.client.module.Module;
import dev.client.setting.TextSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** Connects to a server once, the first time the title screen shows after launch. */
public final class AutoJoin extends Module {
	private final TextSetting address = this.add(new TextSetting("Address", "192.168.0.168"));
	private boolean done;

	public AutoJoin() {
		super("Auto Join", false);
	}

	@Override
	public void tick(Minecraft mc) {
		if (this.done || this.address.get().isEmpty() || !(mc.gui.screen() instanceof TitleScreen title) || mc.gui.overlay() != null) {
			return;
		}
		this.done = true;
		String addr = this.address.get();
		ConnectScreen.startConnecting(title, mc, ServerAddress.parseString(addr), new ServerData(addr, addr, ServerData.Type.OTHER), false, null);
	}
}
