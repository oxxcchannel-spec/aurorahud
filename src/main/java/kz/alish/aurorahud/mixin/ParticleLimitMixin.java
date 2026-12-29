package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.perf.PerfFx;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
public class ParticleLimitMixin {
	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
	private void aurora$limit(ParticleOptions options, double x, double y, double z, double vx, double vy, double vz,
							  CallbackInfoReturnable<Particle> cir) {
		// искры фейерверка игра настраивает сразу после создания: без них она вылетает
		if (options.getType() == ParticleTypes.FIREWORK) return;
		if (PerfFx.skipParticle(x, y, z)) cir.setReturnValue(null);
	}
}
