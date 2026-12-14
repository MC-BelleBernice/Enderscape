package net.bunten.enderscape.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.authlib.GameProfile;
import net.bunten.enderscape.EnderscapeConfig;
import net.bunten.enderscape.entity.DashJumpUser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@OnlyIn(Dist.CLIENT)
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin extends Player {

    public AbstractClientPlayerMixin(Level level, BlockPos blockPos, float f, GameProfile gameProfile) {
        super(level, blockPos, f, gameProfile);
    }

    @Unique
    private int Enderscape$elytraFlightTime = 0;

    @Unique
    private float Enderscape$getFovIntensity(int intensity) {
        float configIntensity = (float) intensity / 100.0F;
        return (float) (configIntensity * Minecraft.getInstance().options.fovEffectScale().get());
    }

    @Unique
    private float Enderscape$getElytraFovModifier() {
        EnderscapeConfig config = EnderscapeConfig.getInstance();
        if (!config.elytraAddFovEffects || config.elytraFovEffectIntensity <= 0) {
            return 1.0F;
        }

        float fovModifier = 1.0F;

        if (isFallFlying()) {
            Enderscape$elytraFlightTime++;

            if (isRemoved() || (Enderscape$elytraFlightTime > 20 && !isFallFlying())) return fovModifier;

            float speed = (float) getDeltaMovement().lengthSqr();
            float factor = Mth.clamp(speed / 20, 0, 1.5F) * Enderscape$getFovIntensity(config.elytraFovEffectIntensity);

            if (Enderscape$elytraFlightTime < 20) {
                return fovModifier;
            } else if (Enderscape$elytraFlightTime < 40) {
                fovModifier = 1.0F + ((float) (Enderscape$elytraFlightTime - 20) / 20.0F) * factor;
            } else {
                fovModifier = 1.0F + factor;
            }
        }

        return fovModifier;
    }

    @Unique
    private float Enderscape$getDashJumpFovModifier() {
        EnderscapeConfig config = EnderscapeConfig.getInstance();
        if (config.rubbleShieldFovEffectIntensity <= 0) {
            return 1.0F;
        }

        float fovModifier = 1.0F;

        if (DashJumpUser.dashed(this)) {
            if (isRemoved()) return fovModifier;

            float speed = (float) getDeltaMovement().lengthSqr();
            float factor = Mth.clamp(speed / 20, 0, 1.5F) * Enderscape$getFovIntensity(config.rubbleShieldFovEffectIntensity);

            fovModifier = 1.0F + factor;
        }

        return fovModifier;
    }

    @ModifyReturnValue(method = "getFieldOfViewModifier", at = @At("RETURN"))
    private float getFieldOfViewModifier(float original) {
        return original * Mth.clamp(
                Math.max(
                        Enderscape$getElytraFovModifier(),
                        Enderscape$getDashJumpFovModifier()
                ),
                1.0F,
                1.5F
        );
    }
}
