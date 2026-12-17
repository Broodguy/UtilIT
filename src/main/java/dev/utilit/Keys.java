package dev.utilit;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** Key bindings, rebindable in the vanilla Controls screen under "UtilIT". */
public final class Keys {
	public static KeyMapping menu;
	public static KeyMapping zoom;
	public static KeyMapping waypoint;
	public static KeyMapping waypoints;
	public static KeyMapping waypointToggle;
	public static KeyMapping hud;

	private Keys() {}

	static void register() {
		KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("utilit", "main"));
		menu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.utilit.menu", InputConstants.KEY_RBRACKET, cat));
		zoom = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.utilit.zoom", InputConstants.KEY_C, cat));
		waypoint = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.utilit.waypoint", InputConstants.KEY_B, cat));
		waypoints = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.utilit.waypoints", InputConstants.KEY_U, cat));
		waypointToggle = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.utilit.waypoint_toggle", InputConstants.KEY_H, cat));
		hud = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.utilit.hud", InputConstants.UNKNOWN.getValue(), cat));
	}
}
