package kz.alish.aurorahud.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ошибка самой игры 26.3: головы игроков в чате ищутся в списке игроков из другого потока,
 * и если в этот миг кто-то вошёл или вышел — игра вылетает (ConcurrentModificationException).
 */
@Mixin(ClientPacketListener.class)
public abstract class PlayerListRaceMixin {
	@Shadow
	@Final
	@Mutable
	private Map<UUID, PlayerInfo> playerInfoMap;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void aurora$safe(CallbackInfo ci) {
		playerInfoMap = new ConcurrentHashMap<>(playerInfoMap);
	}
}
