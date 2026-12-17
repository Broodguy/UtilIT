package dev.utilit.modules;

/** A saved point. Plain fields so Gson can store it. */
public final class Waypoint {
	public String name = "";
	public int x;
	public int y;
	public int z;
	public String dimension = "minecraft:overworld";
	public int color = 0xFF8B6CFF;
	public boolean death;
	/** Marker in the world. */
	public boolean shown = true;
	/** Marker on the minimap. */
	public boolean map = true;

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

	public String coords() {
		return this.x + " " + this.y + " " + this.z;
	}
}
