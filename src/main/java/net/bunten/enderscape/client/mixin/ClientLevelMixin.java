package net.bunten.enderscape.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.bunten.enderscape.registry.EnderscapeParticles;
import net.bunten.enderscape.registry.tag.EnderscapeFluidTags;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * 3.0.7 remapped rain particles over void lachryma in {@code ClientLevel.tickWeatherEffects}.
 * On 1.21.1 that weather-particle loop lives in {@link LevelRenderer#tickRain}.
 */
@OnlyIn(Dist.CLIENT)
@Mixin(LevelRenderer.class)
public abstract class ClientLevelMixin {

    @ModifyArg(
            method = "tickRain",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"
            )
    )
    private ParticleOptions Enderscape$changeParticleType(ParticleOptions particle, @Local FluidState fluidstate) {
        return fluidstate.is(EnderscapeFluidTags.VOID_LACHRYMA) ? EnderscapeParticles.SNOWFLAKE.get() : particle;
    }
}
