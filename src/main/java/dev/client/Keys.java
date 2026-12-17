package dev.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** Key bindings, rebindable in the vanilla Controls screen under "Client". */
public final class Keys {
	public static KeyMapping menu;
	public static KeyMapping zoom;
	public static KeyMapping waypoint;

	private Keys() {}

	static void register() {
		KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("client", "main"));
		menu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.client.menu", InputConstants.KEY_RBRACKET, cat));
		zoom = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.client.zoom", InputConstants.KEY_C, cat));
		waypoint = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.client.waypoint", InputConstants.KEY_B, cat));
	}
}
