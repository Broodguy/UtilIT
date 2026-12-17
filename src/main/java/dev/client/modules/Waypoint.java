package dev.client.modules;

import dev.client.module.Modules;
import dev.client.setting.ListSetting;

/** A saved point. Plain fields so Gson can store it. */
public final class Waypoint implements ListSetting.Entry {
	public String name = "";
	public int x;
	public int y;
	public int z;
	public String dimension = "minecraft:overworld";
	public int color = 0xFF8B6CFF;
	public boolean death;
	public boolean shown = true;

	public Waypoint() {}

	public Waypoint(String name, int x, int y, int z, String dimension, int color, boolean death) {
		this.name = name;
		this.x = x;
		this.y = y;
		this.z = z;
		this.dimension = dimension;
		this.color = color;
		this.death = death;
	}

	@Override
	public String label() {
		return this.name;
	}

	@Override
	public String detail() {
		return this.x + " " + this.y + " " + this.z;
	}

	@Override
	public int color() {
		return this.color;
	}

	@Override
	public boolean shown() {
		return this.shown;
	}

	@Override
	public void toggleShown() {
		this.shown = !this.shown;
		Modules.WAYPOINTS.save();
	}

	@Override
	public void remove() {
		Modules.WAYPOINTS.remove(this);
	}
}
