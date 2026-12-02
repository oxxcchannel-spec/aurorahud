package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.cosmetics.CosmeticsFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Свой плащ для своего игрока. */
@Mixin(PlayerInfo.class)
public abstract class PlayerInfoSkinMixin {
	@Shadow
	public abstract com.mojang.authlib.GameProfile getProfile();

	@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
	private void aurora$cape(CallbackInfoReturnable<PlayerSkin> cir) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !getProfile().id().equals(mc.player.getUUID())) return;
		PlayerSkin s = cir.getReturnValue();
		if (s == null) return;
		PlayerSkin m = CosmeticsFx.modifySkin(s);
		if (m != s) cir.setReturnValue(m);
	}
}
