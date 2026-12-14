package net.bunten.enderscape.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.bunten.enderscape.EnderscapeConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 3.0.7 mixes {@code voidDarknessOnsetRange} (returns block range, default 32).
 * On 1.21.1 that API is {@link ClientLevel.ClientLevelData#getClearColorScale()}
 * (returns {@code 1 / range}, default {@code 0.03125F}), used by FogRenderer void darkness.
 */
@OnlyIn(Dist.CLIENT)
@Mixin(ClientLevel.ClientLevelData.class)
public abstract class ClientLevelDataMixin {

    @Shadow
    @Final
    private boolean isFlat;

    @ModifyReturnValue(method = "getClearColorScale", at = @At("RETURN"))
    private float Enderscape$changeVoidDarknessOnsetRange(float original) {
        if (this.isFlat) {
            return original;
        }

        float range = -EnderscapeConfig.getInstance().outerVoidHeightTreshold;
        return range > 0.0F ? 1.0F / range : original;
    }
}
