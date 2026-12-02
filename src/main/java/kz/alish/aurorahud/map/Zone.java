package kz.alish.aurorahud.map;

/** Выделенная территория на карте: прямоугольник с названием, цветом и иконкой. */
public final class Zone {
	public String name;
	public String icon;
	public int color;
	public int x1, z1, x2, z2;
	public String dimension;
	public boolean fill = true;

	public Zone() {
	}

	public Zone(String name, int ax, int az, int bx, int bz, int color, String dimension) {
		this.name = name;
		this.x1 = Math.min(ax, bx);
		this.z1 = Math.min(az, bz);
		this.x2 = Math.max(ax, bx);
		this.z2 = Math.max(az, bz);
		this.color = color;
		this.dimension = dimension;
		this.icon = "⌂";
	}

	public String icon() {
		return icon == null || icon.isBlank() ? "⌂" : icon;
	}

	public String label() {
		return icon() + " " + (name == null ? "" : name);
	}

	public boolean contains(double x, double z) {
		return x >= x1 && x < x2 + 1 && z >= z1 && z < z2 + 1;
	}

	public int sizeX() {
		return x2 - x1 + 1;
	}

	public int sizeZ() {
		return z2 - z1 + 1;
	}
}
