package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.net.PingTracker;
import net.minecraft.client.multiplayer.PingDebugMonitor;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PingDebugMonitor.class)
public class PingMonitorMixin {
	@Inject(method = "onPongReceived", at = @At("HEAD"), require = 0)
	private void aurora$pong(ClientboundPongResponsePacket p, CallbackInfo ci) {
		PingTracker.onPong(p.time());
	}
}
