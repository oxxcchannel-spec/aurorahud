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
		if (mc.player == null) return;
		PlayerSkin s = cir.getReturnValue();
		if (s == null) return;
		PlayerSkin m;
		if (getProfile().id().equals(mc.player.getUUID())) {
			m = CosmeticsFx.modifySkin(s);
		} else {
			// плащ другого игрока с Aurora
			kz.alish.aurorahud.cosmetics.Look l = kz.alish.aurorahud.cosmetics.CosmeticSync.lookFor(getProfile().id(), getProfile().name());
			if (l == null || CosmeticsFx.settings == null || !kz.alish.aurorahud.hud.HudManager.get().masterOn()) return;
			m = CosmeticsFx.capeSkin(s, l.cape);
		}
		if (m != s) cir.setReturnValue(m);
	}
}
