package kz.alish.aurorahud.schem;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Optional;

/** Состояние блока ↔ строка «minecraft:oak_stairs[facing=north,half=bottom]». */
final class BlockStates {
	private BlockStates() {
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	static String write(BlockState s) {
		StringBuilder sb = new StringBuilder(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
		boolean first = true;
		for (Property p : s.getProperties()) {
			sb.append(first ? '[' : ',').append(p.getName()).append('=').append(p.getName(s.getValue(p)));
			first = false;
		}
		if (!first) sb.append(']');
		return sb.toString();
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	static BlockState read(String str) {
		try {
			int b = str.indexOf('[');
			String id = b < 0 ? str : str.substring(0, b);
			Block block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
			BlockState st = block.defaultBlockState();
			if (b >= 0 && str.endsWith("]")) {
				for (String kv : str.substring(b + 1, str.length() - 1).split(",")) {
					int e = kv.indexOf('=');
					if (e < 0) continue;
					Property p = block.getStateDefinition().getProperty(kv.substring(0, e));
					if (p == null) continue;
					Optional v = p.getValue(kv.substring(e + 1));
					if (v.isPresent()) st = st.setValue(p, (Comparable) v.get());
				}
			}
			return st;
		} catch (Exception ex) {
			return Blocks.AIR.defaultBlockState();
		}
	}
}
