package kz.alish.aurorahud.bots;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.function.Predicate;

/** Какие вещи бот узнаёт в инвентаре. */
final class Gear {
	private Gear() {
	}

	static int ench(ItemStack s, ResourceKey<Enchantment> key) {
		for (var e : s.getEnchantments().entrySet()) if (e.getKey().is(key)) return e.getIntValue();
		return 0;
	}

	static final Predicate<ItemStack> SWORD = s -> s.is(ItemTags.SWORDS);
	/** Обычный меч (без отдачи) и меч с отдачей — разные инструменты. */
	static final Predicate<ItemStack> PLAIN_SWORD = s -> SWORD.test(s) && ench(s, Enchantments.KNOCKBACK) == 0;
	static final Predicate<ItemStack> KB_SWORD = s -> SWORD.test(s) && ench(s, Enchantments.KNOCKBACK) > 0;
	static final Predicate<ItemStack> AXE = s -> s.is(ItemTags.AXES);
	static final Predicate<ItemStack> SPEAR = s -> s.is(ItemTags.SPEARS);
	static final Predicate<ItemStack> LUNGE = s -> SPEAR.test(s) && ench(s, Enchantments.LUNGE) > 0;
	static final Predicate<ItemStack> MACE = s -> s.is(Items.MACE);
	static final Predicate<ItemStack> BREACH = s -> MACE.test(s) && ench(s, Enchantments.BREACH) > 0;
	static final Predicate<ItemStack> SMASH = s -> MACE.test(s) && ench(s, Enchantments.BREACH) == 0;
	static final Predicate<ItemStack> PICKAXE = s -> s.is(ItemTags.PICKAXES);
	static final Predicate<ItemStack> BOW = s -> s.is(Items.BOW);
	static final Predicate<ItemStack> CROSSBOW = s -> s.is(Items.CROSSBOW);
	static final Predicate<ItemStack> ARROW = s -> s.is(ItemTags.ARROWS);
	static final Predicate<ItemStack> SHIELD = s -> s.is(Items.SHIELD);
	static final Predicate<ItemStack> TOTEM = s -> s.is(Items.TOTEM_OF_UNDYING);
	static final Predicate<ItemStack> PEARL = s -> s.is(Items.ENDER_PEARL);
	static final Predicate<ItemStack> WIND = s -> s.is(Items.WIND_CHARGE);
	static final Predicate<ItemStack> GAPPLE = s -> s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE);
	static final Predicate<ItemStack> FOOD = s -> !GAPPLE.test(s) && s.get(DataComponents.FOOD) != null;
	static final Predicate<ItemStack> XP = s -> s.is(Items.EXPERIENCE_BOTTLE);
	static final Predicate<ItemStack> CRYSTAL = s -> s.is(Items.END_CRYSTAL);
	static final Predicate<ItemStack> OBSIDIAN = s -> s.is(Items.OBSIDIAN);
	static final Predicate<ItemStack> ANCHOR = s -> s.is(Items.RESPAWN_ANCHOR);
	static final Predicate<ItemStack> GLOWSTONE = s -> s.is(Items.GLOWSTONE);
	static final Predicate<ItemStack> RAIL = s -> s.is(Items.RAIL);
	static final Predicate<ItemStack> TNT_CART = s -> s.is(Items.TNT_MINECART);
	static final Predicate<ItemStack> LAVA = s -> s.is(Items.LAVA_BUCKET);
	static final Predicate<ItemStack> WATER = s -> s.is(Items.WATER_BUCKET);
	static final Predicate<ItemStack> BUCKET = s -> s.is(Items.BUCKET);
	static final Predicate<ItemStack> WEB = s -> s.is(Items.COBWEB);
	static final Predicate<ItemStack> BLOCKS = s -> s.is(Items.COBBLESTONE) || s.is(ItemTags.PLANKS);
	static final Predicate<ItemStack> ROCKET = s -> s.is(Items.FIREWORK_ROCKET);
	static final Predicate<ItemStack> ELYTRA = s -> s.is(Items.ELYTRA);
	static final Predicate<ItemStack> HEAL = splash(Potions.STRONG_HEALING).or(splash(Potions.HEALING));
	static final Predicate<ItemStack> STRENGTH = splash(Potions.STRONG_STRENGTH).or(splash(Potions.STRENGTH)).or(splash(Potions.LONG_STRENGTH));
	static final Predicate<ItemStack> SPEED = splash(Potions.STRONG_SWIFTNESS).or(splash(Potions.SWIFTNESS)).or(splash(Potions.LONG_SWIFTNESS));
	static final Predicate<ItemStack> REGEN = splash(Potions.LONG_REGENERATION).or(splash(Potions.REGENERATION)).or(splash(Potions.STRONG_REGENERATION));
	static final Predicate<ItemStack> FIRE_RES = splash(Potions.FIRE_RESISTANCE).or(splash(Potions.LONG_FIRE_RESISTANCE));

	static Predicate<ItemStack> splash(Holder<Potion> p) {
		return s -> {
			if (!s.is(Items.SPLASH_POTION)) return false;
			var pc = s.get(DataComponents.POTION_CONTENTS);
			return pc != null && pc.is(p);
		};
	}

	/** То, что нельзя вытеснять из хотбара, когда бот достаёт вещь из инвентаря. */
	static boolean keep(ItemStack s) {
		return SWORD.test(s) || AXE.test(s) || SPEAR.test(s) || MACE.test(s) || BOW.test(s) || WIND.test(s) || PEARL.test(s)
				|| CRYSTAL.test(s) || GAPPLE.test(s) || OBSIDIAN.test(s) || ANCHOR.test(s) || GLOWSTONE.test(s) || RAIL.test(s);
	}
}
