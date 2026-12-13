package net.bunten.enderscape.effect;

import net.bunten.enderscape.manager.VoidManager;
import net.bunten.enderscape.registry.tag.EnderscapeEntityTags;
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
        if (entity.getType().is(EnderscapeEntityTags.HURT_BY_VOID_PURIFICATION)) {
            // Full void purification damage type lands with damage-type datapack port.
            entity.hurt(entity.damageSources().magic(), 4.0F);
            return true;
        }

        if (VoidManager.hasVoidedHealth(entity)) {
            VoidManager.modifyVoidedHealth(entity, value -> value - 2);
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
