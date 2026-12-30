package kz.alish.aurorahud.sort;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

/** Категории склада. Порядок = порядок сундуков. */
public enum Category {
	VALUABLE("Ценное", "★", 0xFFFFD166),
	ORES("Руды и ресурсы", "◆", 0xFFB0BEC5),
	BUILDING("Строительные блоки", "▦", 0xFFC9A27E),
	DECOR("Цветные блоки и декор", "✿", 0xFFFF8FC8),
	NATURAL("Природные блоки", "⛰", 0xFF8D6E63),
	FARM("Растения и фермерство", "❦", 0xFF8BC34A),
	FOOD("Еда", "☕", 0xFFFFA45C),
	FUNCTIONAL("Функциональные блоки", "⌂", 0xFF90A4AE),
	REDSTONE("Редстоун", "⚡", 0xFFFF5252),
	TRANSPORT("Транспорт", "⛵", 0xFF4FC3F7),
	TOOLS("Инструменты", "⛏", 0xFF81D4FA),
	COMBAT("Оружие и броня", "⚔", 0xFFE57373),
	POTIONS("Зелья и зельеварение", "⚗", 0xFFCE93D8),
	MAGIC("Зачарования и книги", "✦", 0xFFB388FF),
	MOB_DROPS("Дроп с мобов", "☠", 0xFFA5D6A7),
	MISC("Разное", "…", 0xFFBDBDBD);

	public final String label, icon;
	public final int color;

	Category(String label, String icon, int color) {
		this.label = label;
		this.icon = icon;
		this.color = color;
	}

	private static final Set<String> VALUABLE_IDS = Set.of("diamond", "diamond_block", "emerald", "emerald_block", "netherite_ingot",
			"netherite_scrap", "netherite_block", "ancient_debris", "gold_ingot", "gold_block", "iron_block", "totem_of_undying", "nether_star",
			"beacon", "enchanted_golden_apple", "golden_apple", "heart_of_the_sea", "conduit", "echo_shard", "shulker_shell", "dragon_egg",
			"elytra", "trial_key", "ominous_trial_key", "heavy_core", "dragon_head", "sniffer_egg");
	private static final Set<String> ORE_IDS = Set.of("coal", "charcoal", "coal_block", "iron_ingot", "copper_ingot", "copper_block",
			"iron_nugget", "gold_nugget", "copper_nugget", "lapis_lazuli", "lapis_block", "quartz", "amethyst_shard", "flint", "clay_ball", "brick",
			"nether_brick", "glowstone_dust", "prismarine_shard", "prismarine_crystals", "raw_iron", "raw_gold", "raw_copper", "raw_iron_block",
			"raw_gold_block", "raw_copper_block", "resin_clump", "stick", "paper", "leather");
	private static final Set<String> TRANSPORT_IDS = Set.of("saddle", "carrot_on_a_stick", "warped_fungus_on_a_stick", "firework_rocket",
			"rail", "powered_rail", "detector_rail", "activator_rail", "lead", "happy_ghast_spawn_egg");
	private static final Set<String> TOOL_IDS = Set.of("shears", "fishing_rod", "flint_and_steel", "brush", "spyglass", "compass",
			"recovery_compass", "clock", "name_tag", "bucket", "water_bucket", "lava_bucket", "milk_bucket", "powder_snow_bucket", "map",
			"filled_map", "bundle", "goat_horn");
	private static final Set<String> COMBAT_IDS = Set.of("bow", "crossbow", "trident", "mace", "shield", "arrow", "tipped_arrow",
			"spectral_arrow", "wind_charge", "turtle_helmet", "wolf_armor");
	private static final Set<String> POTION_IDS = Set.of("potion", "splash_potion", "lingering_potion", "glass_bottle", "dragon_breath",
			"blaze_rod", "blaze_powder", "nether_wart", "ghast_tear", "glistering_melon_slice", "fermented_spider_eye", "magma_cream",
			"rabbit_foot", "brewing_stand", "cauldron", "breeze_rod", "phantom_membrane", "sugar");
	private static final Set<String> MAGIC_IDS = Set.of("enchanted_book", "experience_bottle", "book", "writable_book", "written_book",
			"bookshelf", "chiseled_bookshelf", "enchanting_table", "lectern", "knowledge_book", "ominous_bottle");
	private static final Set<String> MOB_IDS = Set.of("string", "bone", "bone_block", "gunpowder", "rotten_flesh", "spider_eye", "slime_ball",
			"ender_pearl", "ender_eye", "feather", "rabbit_hide", "ink_sac", "glow_ink_sac", "armadillo_scute", "turtle_scute", "honeycomb",
			"egg", "blue_egg", "brown_egg", "nautilus_shell", "slime_block");
	private static final Set<String> FARM_IDS = Set.of("wheat", "wheat_seeds", "beetroot_seeds", "melon_seeds", "pumpkin_seeds",
			"torchflower_seeds", "pitcher_pod", "sugar_cane", "bamboo", "cactus", "cocoa_beans", "bone_meal", "hay_block", "pumpkin", "melon",
			"carved_pumpkin", "vine", "kelp", "seagrass", "lily_pad", "moss_block", "moss_carpet", "azalea", "flowering_azalea", "big_dripleaf",
			"small_dripleaf", "spore_blossom", "glow_lichen", "hanging_roots", "brown_mushroom", "red_mushroom", "crimson_fungus",
			"warped_fungus", "sweet_berries", "glow_berries", "nether_sprouts", "short_grass", "tall_grass", "fern", "large_fern", "dead_bush",
			"twisting_vines", "weeping_vines", "composter", "farmland", "sea_pickle", "pale_moss_block", "pale_moss_carpet", "pale_hanging_moss",
			"cactus_flower", "bush", "firefly_bush", "leaf_litter", "short_dry_grass", "tall_dry_grass", "wildflowers");

	/** Определить категорию предмета. tab — путь вкладки творческого режима (или null). */
	public static Category of(Item item, String tab) {
		String p = BuiltInRegistries.ITEM.getKey(item).getPath();
		ItemStack st = new ItemStack(item);
		if (p.endsWith("_helmet") || p.endsWith("_chestplate") || p.endsWith("_leggings") || p.endsWith("_boots")
				|| p.endsWith("_sword") || p.endsWith("_spear") || COMBAT_IDS.contains(p)) return COMBAT;
		if (p.endsWith("_pickaxe") || p.endsWith("_shovel") || p.endsWith("_hoe") || p.endsWith("_axe") || TOOL_IDS.contains(p)
				|| p.endsWith("_bundle") || p.endsWith("_bucket")) return TOOLS;
		if (p.endsWith("_smithing_template")) return VALUABLE;
		if (VALUABLE_IDS.contains(p)) return VALUABLE;
		if (p.endsWith("boat") || p.endsWith("_raft") || p.contains("minecart") || TRANSPORT_IDS.contains(p) || p.endsWith("_horse_armor")
				|| p.endsWith("_harness")) return TRANSPORT;
		if (MAGIC_IDS.contains(p)) return MAGIC;
		if (POTION_IDS.contains(p)) return POTIONS;
		if (MOB_IDS.contains(p) || p.endsWith("_head") || p.endsWith("_skull")) return p.endsWith("_head") || p.endsWith("_skull") ? DECOR : MOB_DROPS;
		if (p.contains("_ore") || ORE_IDS.contains(p)) return ORES;
		if (FARM_IDS.contains(p) || p.endsWith("_seeds") || p.endsWith("_sapling") || p.endsWith("_propagule") || st.is(ItemTags.SAPLINGS)
				|| st.is(ItemTags.LEAVES) || st.is(net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags.SMALL_FLOWERS) || p.endsWith("_tulip") || p.endsWith("_orchid")) return FARM;
		if (p.endsWith("_dye") || p.endsWith("_banner") || p.endsWith("_carpet") || p.endsWith("_candle") || p.equals("candle")) return DECOR;
		if (p.startsWith("music_disc") || p.endsWith("_spawn_egg") || p.endsWith("_pottery_sherd") || p.endsWith("_banner_pattern")) return MISC;
		if (tab != null) {
			switch (tab) {
				case "redstone_blocks" -> {
					return REDSTONE;
				}
				case "food_and_drinks" -> {
					return FOOD;
				}
				case "building_blocks" -> {
					return BUILDING;
				}
				case "colored_blocks" -> {
					return DECOR;
				}
				case "natural_blocks" -> {
					return st.is(ItemTags.LOGS) ? BUILDING : NATURAL;
				}
				case "functional_blocks" -> {
					return FUNCTIONAL;
				}
				case "tools_and_utilities" -> {
					return TOOLS;
				}
				case "combat" -> {
					return COMBAT;
				}
				case "ingredients" -> {
					return ORES;
				}
				default -> {
				}
			}
		}
		if (st.has(DataComponents.FOOD)) return FOOD;
		if (p.contains("redstone") || p.contains("piston") || p.contains("repeater") || p.contains("comparator")) return REDSTONE;
		return MISC;
	}

	static Category parse(String s) {
		try {
			return s == null ? null : valueOf(s);
		} catch (Exception e) {
			return null;
		}
	}
}
