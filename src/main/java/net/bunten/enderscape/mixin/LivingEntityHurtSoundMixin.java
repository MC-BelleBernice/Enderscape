package net.bunten.enderscape.mixin;

import net.bunten.enderscape.registry.EnderscapeEntitySounds;
import net.bunten.enderscape.registry.tag.EnderscapeDamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityHurtSoundMixin {

    /**
     * 3.0.7 uses {@code playSecondaryHurtSound}; that method does not exist on 1.21.1.
     * NeoForm mappings expose {@code playHurtSound(DamageSource)} instead — inject at TAIL
     * to play the extra void hurt sound for non-players.
     */
    @Inject(method = "playHurtSound", at = @At("TAIL"))
    private void Enderscape$playVoidHurt(DamageSource source, CallbackInfo info) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (source.is(EnderscapeDamageTypeTags.VOIDS_HEALTH) && !(entity instanceof Player)) {
            entity.level().playSound(
                    null,
                    entity.getX(),
                    entity.getY(),
                    entity.getZ(),
                    EnderscapeEntitySounds.VOID_HURT.get(),
                    entity.getSoundSource(),
                    1.0F,
                    1.0F
            );
        }
    }
}
