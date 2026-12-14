package net.bunten.enderscape.client.manager;

import net.bunten.enderscape.manager.VoidManager;
import net.bunten.enderscape.registry.EnderscapeMobEffects;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 1.21.1 adaptation of 3.0.7 ClientsideEntityManager tint helpers.
 * Uses the live entity instead of EntityRenderState / SubmitNodeCollection.
 */
@OnlyIn(Dist.CLIENT)
public class ClientsideEntityManager {

    private static final Map<Integer, Integer> STUN_DURATION_PEAK = new ConcurrentHashMap<>();

    public static int getTintColor(Entity entity, float partialTicks, int color) {
        if (entity instanceof LivingEntity living) {
            float stunPercentage = getStunTicksPercentage(living);
            if (stunPercentage > 0.0F) {
                color = mixColor(outQuint(stunPercentage), color, 0x7F7F7F);
            }
        }

        float voidPercentage = VoidManager.getVoidTicksPercentage(entity);
        if (voidPercentage > 0.0F) {
            float age = entity.tickCount + partialTicks;
            color = mixColor(voidPercentage, color, FastColor.ARGB32.lerp(
                    Mth.sin(age / 3.0F),
                    0x4A3456,
                    0x543860
            ));
        }

        return color;
    }

    private static float getStunTicksPercentage(LivingEntity entity) {
        if (!EnderscapeMobEffects.isStunned(entity)) {
            STUN_DURATION_PEAK.remove(entity.getId());
            return 0.0F;
        }

        MobEffectInstance effect = entity.getEffect(EnderscapeMobEffects.STUNNED);
        if (effect == null) {
            STUN_DURATION_PEAK.remove(entity.getId());
            return 0.0F;
        }

        int remaining = effect.getDuration();
        int peak = STUN_DURATION_PEAK.merge(entity.getId(), remaining, Math::max);
        if (peak <= 0) {
            return 0.0F;
        }
        return Mth.clamp(remaining / (float) peak, 0.0F, 1.0F);
    }

    private static float outQuint(float value) {
        float inverted = 1.0F - value;
        return 1.0F - inverted * inverted * inverted * inverted * inverted;
    }

    private static int mixColor(float alpha, int color, int multiplier) {
        return FastColor.ARGB32.lerp(
                alpha,
                color,
                FastColor.ARGB32.color(255, FastColor.ARGB32.multiply(color, multiplier))
        );
    }
}
