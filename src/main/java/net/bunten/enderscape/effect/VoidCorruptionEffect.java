package net.bunten.enderscape.effect;

import net.bunten.enderscape.manager.VoidManager;
import net.bunten.enderscape.registry.tag.EnderscapeEntityTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

public class VoidCorruptionEffect extends MobEffect {
    public VoidCorruptionEffect() {
        super(MobEffectCategory.HARMFUL, 0x472D60);
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplification) {
        if (entity.getType().is(EnderscapeEntityTags.HEALED_BY_VOID_CORRUPTION) && isHealingInterval(entity.tickCount, amplification)) {
            entity.heal(1);
        } else {
            VoidManager.modifyVoidTicks(entity, value -> value + (VoidManager.MAXIMUM_VOID_TICKS / 60) * (1 << amplification));
            VoidManager.modifyVoidTickDownDelay(entity, value -> Math.max(value, VoidManager.MAXIMUM_VOID_TICKS));
        }
        return true;
    }

    private static boolean isHealingInterval(int tickCount, int amplification) {
        int interval = 50 >> amplification;
        return interval == 0 || tickCount % interval == 0;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
        return true;
    }
}
