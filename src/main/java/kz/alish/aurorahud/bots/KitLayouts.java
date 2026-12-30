package kz.alish.aurorahud.bots;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Редактор наборов: игрок раскладывает выданный набор как удобно и сохраняет. В следующий раз набор выдаётся
 * в его раскладке. Хранится не сами предметы, а «какой предмет в каком слоте» — дюпа нет.
 */
public final class KitLayouts {
	private static final Map<UUID, String> LAST = new HashMap<>();
	private static JsonObject data;
	private static Path file;

	private KitLayouts() {
	}

	private static JsonObject data(MinecraftServer server) {
		Path f = server.getWorldPath(LevelResource.ROOT).resolve("aurora_kit_layouts.json");
		if (data == null || !f.equals(file)) {
			file = f;
			try {
				data = Files.exists(f) ? new Gson().fromJson(Files.readString(f, StandardCharsets.UTF_8), JsonObject.class) : new JsonObject();
			} catch (Exception e) {
				data = new JsonObject();
			}
			if (data == null) data = new JsonObject();
		}
		return data;
	}

	private static void save() {
		try {
			Files.writeString(file, new Gson().toJson(data), StandardCharsets.UTF_8);
		} catch (Exception ignored) {
		}
	}

	private static String id(ItemStack s) {
		return s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
	}

	public static String last(ServerPlayer p) {
		return LAST.get(p.getUUID());
	}

	/** Слоты 0–35 и левая рука (36). */
	public static boolean save(ServerPlayer p, String kit) {
		if (kit == null) return false;
		Inventory inv = p.getInventory();
		JsonArray arr = new JsonArray();
		for (int i = 0; i < 36; i++) arr.add(id(inv.getItem(i)));
		arr.add(id(p.getItemBySlot(EquipmentSlot.OFFHAND)));
		JsonObject all = data(p.level().getServer());
		String key = p.getUUID().toString();
		JsonObject mine = all.has(key) ? all.getAsJsonObject(key) : new JsonObject();
		mine.add(kit, arr);
		all.add(key, mine);
		save();
		return true;
	}

	public static boolean reset(ServerPlayer p, String kit) {
		JsonObject all = data(p.level().getServer());
		String key = p.getUUID().toString();
		if (!all.has(key) || !all.getAsJsonObject(key).has(kit)) return false;
		all.getAsJsonObject(key).remove(kit);
		save();
		return true;
	}

	/** Переложить уже выданный набор по сохранённой раскладке. */
	public static boolean apply(ServerPlayer p, String kit) {
		if (p instanceof AuroraBot) return false;
		LAST.put(p.getUUID(), kit);
		JsonObject all = data(p.level().getServer());
		String key = p.getUUID().toString();
		if (!all.has(key) || !all.getAsJsonObject(key).has(kit)) return false;
		JsonArray arr = all.getAsJsonObject(key).getAsJsonArray(kit);
		Inventory inv = p.getInventory();
		List<ItemStack> pool = new ArrayList<>();
		for (int i = 0; i < 36; i++) {
			if (!inv.getItem(i).isEmpty()) pool.add(inv.getItem(i).copy());
			inv.setItem(i, ItemStack.EMPTY);
		}
		ItemStack off = p.getItemBySlot(EquipmentSlot.OFFHAND).copy();
		if (!off.isEmpty()) pool.add(off);
		p.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		ItemStack[] out = new ItemStack[37];
		for (int i = 0; i < 37 && i < arr.size(); i++) {
			String want = arr.get(i).getAsString();
			if (want.isEmpty()) continue;
			for (int j = 0; j < pool.size(); j++) {
				if (id(pool.get(j)).equals(want)) {
					out[i] = pool.remove(j);
					break;
				}
			}
		}
		for (int i = 0; i < 36; i++) if (out[i] != null) inv.setItem(i, out[i]);
		if (out[36] != null) p.setItemSlot(EquipmentSlot.OFFHAND, out[36]);
		for (ItemStack rest : pool) {
			if (!inv.add(rest)) p.drop(rest, net.minecraft.world.entity.Prediction.SERVER_ONLY);
		}
		return true;
	}
}
