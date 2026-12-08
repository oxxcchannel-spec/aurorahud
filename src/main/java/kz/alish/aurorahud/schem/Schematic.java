package kz.alish.aurorahud.schem;

import kz.alish.aurorahud.hud.HudManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Схема постройки: размер, палитра состояний блоков и индексы ячеек (0 — воздух). Файл .aschem (gzip). */
public final class Schematic {
	private static final int MAGIC = 0x41534348; // «ASCH»
	public static final int MAX_VOLUME = 2_000_000;

	public final String name;
	public final int sx, sy, sz;
	public final List<BlockState> palette;
	public final short[] cells;

	Schematic(String name, int sx, int sy, int sz, List<BlockState> palette, short[] cells) {
		this.name = name;
		this.sx = sx;
		this.sy = sy;
		this.sz = sz;
		this.palette = palette;
		this.cells = cells;
	}

	public BlockState at(int x, int y, int z) {
		return palette.get(cells[(y * sz + z) * sx + x]);
	}

	public int nonAir() {
		int n = 0;
		for (short c : cells) if (c != 0) n++;
		return n;
	}

	public static Path dir() {
		return HudManager.get().dataDir().resolve("schematics");
	}

	/** Снять область из мира (в одиночке видно всё загруженное). */
	public static Schematic capture(Level level, BlockPos a, BlockPos b, String name) {
		int x0 = Math.min(a.getX(), b.getX()), y0 = Math.min(a.getY(), b.getY()), z0 = Math.min(a.getZ(), b.getZ());
		int sx = Math.abs(a.getX() - b.getX()) + 1, sy = Math.abs(a.getY() - b.getY()) + 1, sz = Math.abs(a.getZ() - b.getZ()) + 1;
		if ((long) sx * sy * sz > MAX_VOLUME) throw new IllegalArgumentException("Слишком большая область (больше 2 млн блоков)");
		List<BlockState> pal = new ArrayList<>();
		Map<BlockState, Short> idx = new HashMap<>();
		pal.add(Blocks.AIR.defaultBlockState());
		idx.put(Blocks.AIR.defaultBlockState(), (short) 0);
		short[] cells = new short[sx * sy * sz];
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int y = 0; y < sy; y++) {
			for (int z = 0; z < sz; z++) {
				for (int x = 0; x < sx; x++) {
					p.set(x0 + x, y0 + y, z0 + z);
					BlockState st = level.getBlockState(p);
					if (st.isAir()) continue;
					Short i = idx.get(st);
					if (i == null) {
						if (pal.size() >= Short.MAX_VALUE) throw new IllegalArgumentException("Слишком много разных блоков");
						i = (short) pal.size();
						pal.add(st);
						idx.put(st, i);
					}
					cells[(y * sz + z) * sx + x] = i;
				}
			}
		}
		return new Schematic(name, sx, sy, sz, pal, cells);
	}

	public Path save() throws IOException {
		Files.createDirectories(dir());
		String safe = name.replaceAll("[\\\\/:*?\"<>|]", "_");
		Path f = dir().resolve(safe + ".aschem");
		try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(f)))) {
			out.writeInt(MAGIC);
			out.writeInt(1);
			out.writeUTF(name);
			out.writeInt(sx);
			out.writeInt(sy);
			out.writeInt(sz);
			out.writeInt(palette.size());
			for (BlockState s : palette) out.writeUTF(BlockStates.write(s));
			for (short c : cells) out.writeShort(c);
		}
		return f;
	}

	public static Schematic load(Path f) throws IOException {
		try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(new GZIPInputStream(Files.newInputStream(f)), 65536))) {
			if (in.readInt() != MAGIC) throw new IOException("Не схема Aurora");
			in.readInt();
			String name = in.readUTF();
			int sx = in.readInt(), sy = in.readInt(), sz = in.readInt();
			if (sx <= 0 || sy <= 0 || sz <= 0 || (long) sx * sy * sz > MAX_VOLUME) throw new IOException("Неверный размер");
			int n = in.readInt();
			List<BlockState> pal = new ArrayList<>(n);
			for (int i = 0; i < n; i++) pal.add(BlockStates.read(in.readUTF()));
			short[] cells = new short[sx * sy * sz];
			for (int i = 0; i < cells.length; i++) {
				short c = in.readShort();
				cells[i] = c >= 0 && c < n ? c : 0;
			}
			return new Schematic(name, sx, sy, sz, pal, cells);
		}
	}

	public static List<Path> list() {
		List<Path> l = new ArrayList<>();
		try {
			Files.createDirectories(dir());
			try (var s = Files.list(dir())) {
				s.filter(p -> p.toString().endsWith(".aschem")).sorted().forEach(l::add);
			}
		} catch (IOException ignored) {
		}
		return l;
	}
}
