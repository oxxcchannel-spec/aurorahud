package kz.alish.aurorahud.map;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Перенос меток из папки xaero/minimap этой сборки. */
public final class XaeroImport {
	private XaeroImport() {
	}

	/** Цвета Xaero (индексы 0–15) в ARGB. */
	private static final int[] COLORS = {0xFF000000, 0xFF0000AA, 0xFF00AA00, 0xFF00AAAA, 0xFFAA0000, 0xFFAA00AA, 0xFFFFAA00, 0xFFAAAAAA,
			0xFF555555, 0xFF5555FF, 0xFF55FF55, 0xFF55FFFF, 0xFFFF5555, 0xFFFF55FF, 0xFFFFFF55, 0xFFFFFFFF};

	/** @return сколько меток добавлено, или -1 если папка для этого мира не найдена. */
	public static int run(Minecraft mc) {
		Path base = FabricLoader.getInstance().getGameDir().resolve("xaero").resolve("minimap");
		String folder;
		if (mc.getSingleplayerServer() != null) folder = mc.getSingleplayerServer().getWorldData().getLevelName();
		else if (mc.getCurrentServer() != null) folder = "Multiplayer_" + mc.getCurrentServer().ip.replace(':', '_');
		else return -1;
		Path dir = base.resolve(folder);
		if (!Files.isDirectory(dir)) return -1;
		int added = 0;
		try (var dims = Files.list(dir)) {
			for (Path d : dims.toList()) {
				if (!Files.isDirectory(d)) continue;
				String dn = d.getFileName().toString();
				String dim = dn.equals("dim%0") ? "minecraft:overworld" : dn.equals("dim%-1") ? "minecraft:the_nether"
						: dn.equals("dim%1") ? "minecraft:the_end" : null;
				if (dim == null) continue;
				try (var files = Files.list(d)) {
					for (Path f : files.toList()) {
						if (!f.getFileName().toString().endsWith(".txt")) continue;
						added += parse(Files.readAllLines(f, StandardCharsets.UTF_8), dim);
					}
				}
			}
		} catch (Exception e) {
			return added;
		}
		return added;
	}

	private static int parse(List<String> lines, String dim) {
		int n = 0;
		for (String line : lines) {
			if (!line.startsWith("waypoint:")) continue;
			// waypoint:name:initials:x:y:z:color:disabled:type:set:...
			String[] p = line.split(":");
			if (p.length < 8) continue;
			try {
				String name = p[1].replace("§§", ":");
				int x = Integer.parseInt(p[3]);
				int y = p[4].equals("~") ? 64 : Integer.parseInt(p[4]);
				int z = Integer.parseInt(p[5]);
				int ci = Integer.parseInt(p[6]);
				int color = COLORS[Math.max(0, Math.min(15, ci))];
				boolean exists = false;
				for (Waypoint w : Waypoints.get().all()) {
					if (w.x == x && w.z == z && dim.equals(w.dimension) && name.equals(w.name)) {
						exists = true;
						break;
					}
				}
				if (exists) continue;
				Waypoints.get().all().add(new Waypoint(name, x, y, z, color, dim));
				n++;
			} catch (Exception ignored) {
			}
		}
		if (n > 0) Waypoints.get().changed();
		return n;
	}
}
