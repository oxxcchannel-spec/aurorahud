package kz.alish.craftofon.mixin;

import net.minecraft.world.level.biome.BiomeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Метка мира, одинаковая у всех игроков на нём: по ней узнаём друг друга, даже если адрес сервера записан по-разному. */
@Mixin(BiomeManager.class)
public interface BiomeManagerAccess {
	@Accessor("biomeZoomSeed")
	long craftofon$seed();
}
