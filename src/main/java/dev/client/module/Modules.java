package dev.client.module;

import dev.client.modules.ArmorHud;
import dev.client.modules.AutoJoin;
import dev.client.modules.AutoSprint;
import dev.client.modules.AutoTool;
import dev.client.modules.InfoHud;
import dev.client.modules.Minimap;
import dev.client.modules.Theme;
import dev.client.modules.Waypoints;
import dev.client.modules.Zoom;
import java.util.List;

/** Every module, in menu and draw order. Modules that others talk to are fields. */
public final class Modules {
	public static final Theme THEME = new Theme();
	public static final Minimap MINIMAP = new Minimap();
	public static final Waypoints WAYPOINTS = new Waypoints();
	public static final InfoHud INFO = new InfoHud();
	public static final ArmorHud ARMOR = new ArmorHud();
	public static final Zoom ZOOM = new Zoom();
	public static final AutoTool AUTO_TOOL = new AutoTool();
	public static final AutoSprint AUTO_SPRINT = new AutoSprint();
	public static final AutoJoin AUTO_JOIN = new AutoJoin();

	/** Draw order matters: waypoint markers under panels, minimap before the info panel below it. */
	public static final List<Module> ALL = List.of(WAYPOINTS, MINIMAP, INFO, ARMOR, ZOOM, AUTO_TOOL, AUTO_SPRINT, AUTO_JOIN, THEME);

	private Modules() {}
}
