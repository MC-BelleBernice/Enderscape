package net.bunten.enderscape.effect;

import net.bunten.enderscape.manager.VoidManager;
import net.bunten.enderscape.network.ClientboundHealthVoidPurifySoundPayload;
import net.bunten.enderscape.registry.EnderscapeDamageTypes;
import net.bunten.enderscape.registry.tag.EnderscapeEntityTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

public class VoidPurificationEffect extends MobEffect {
    public VoidPurificationEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xFFD559);
    }

    @Override
    public void onEffectStarted(LivingEntity entity, int amplifier) {
        super.onEffectStarted(entity, amplifier);
        if (VoidManager.hasVoidedHealth(entity)) {
            VoidManager.modifyVoidedHealth(entity, value -> value - (value % 2));
        }
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplification) {
        if (entity.getType().is(EnderscapeEntityTags.HURT_BY_VOID_PURIFICATION) && !entity.level().isClientSide()) {
            entity.hurt(entity.damageSources().source(EnderscapeDamageTypes.VOID_PURIFICATION), 4.0F);
            return true;
        }

        if (VoidManager.hasVoidedHealth(entity)) {
            VoidManager.modifyVoidedHealth(entity, value -> value - 2);
            if (entity instanceof ServerPlayer player) {
                player.connection.send(new ClientboundHealthVoidPurifySoundPayload());
            }
        } else if (entity.getType().is(EnderscapeEntityTags.HEALED_BY_VOID_PURIFICATION)) {
            entity.heal(1);
        }
        return true;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
        int interval = 80 >> amplification;
        return interval <= 0 || tickCount % interval == 0;
    }
}
