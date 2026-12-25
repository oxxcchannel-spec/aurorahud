package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.combat.CombatFx;
import kz.alish.aurorahud.stream.Moments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Тотем (событие 35) игра обрабатывает прямо при получении пакета, до самого существа он не доходит. */
@Mixin(ClientPacketListener.class)
public abstract class TotemMixin {
	@Inject(method = "handleEntityEvent", at = @At("TAIL"), require = 0)
	private void aurora$totem(ClientboundEntityEventPacket p, CallbackInfo ci) {
		var level = Minecraft.getInstance().level;
		if (p.getEventId() != 35 || level == null || !(p.getEntity(level) instanceof LivingEntity e)) return;
		Moments.totem(e);
		CombatFx.onTotem(e);
	}
}
