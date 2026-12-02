package kz.alish.aurorahud.map;

public final class Waypoint {
	public String name;
	public int x, y, z;
	public int color;
	public String dimension;
	public boolean visible = true;
	/** Символ-иконка рядом с названием (★ ⌂ ⚔ …). */
	public String icon;

	public Waypoint() {
	}

	public Waypoint(String name, int x, int y, int z, int color, String dimension) {
		this.name = name;
		this.x = x;
		this.y = y;
		this.z = z;
		this.color = color;
		this.dimension = dimension;
	}

	public String icon() {
		return icon == null || icon.isBlank() ? Icons.DEFAULT : icon;
	}

	/** «⌂ База» — иконка и название вместе. */
	public String label() {
		return icon() + " " + (name == null ? "" : name);
	}

	public String initials() {
		if (name == null || name.isEmpty()) return "?";
		return name.substring(0, Math.min(2, name.length())).toUpperCase();
	}
}
