package net.bunten.enderscape.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.bunten.enderscape.registry.EnderscapeMobEffects;
import net.minecraft.world.entity.animal.Pufferfish;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Pufferfish.class)
public abstract class PufferfishMixin {

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Pufferfish;isEffectiveAi()Z"))
    private boolean Enderscape$cancelPuffing(boolean original) {
        return original && !EnderscapeMobEffects.isStunned((Pufferfish) (Object) this);
    }
}
