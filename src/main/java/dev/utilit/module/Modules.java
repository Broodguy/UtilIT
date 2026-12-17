package dev.utilit.module;

import dev.utilit.modules.ArmorHud;
import dev.utilit.modules.AutoSprint;
import dev.utilit.modules.AutoTool;
import dev.utilit.modules.InfoHud;
import dev.utilit.modules.Minimap;
import dev.utilit.modules.Theme;
import dev.utilit.modules.Waypoints;
import dev.utilit.modules.Zoom;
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

	/** Draw order matters: waypoint markers under panels, minimap before the info panel below it. */
	public static final List<Module> ALL = List.of(WAYPOINTS, MINIMAP, INFO, ARMOR, ZOOM, AUTO_TOOL, AUTO_SPRINT, THEME);

	private Modules() {}
}
