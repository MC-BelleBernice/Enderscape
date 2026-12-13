package net.bunten.enderscape.manager;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.registry.EnderscapeDamageTypes;
import net.bunten.enderscape.registry.EnderscapeDataAttachments;
import net.bunten.enderscape.registry.EnderscapeMobEffects;
import net.bunten.enderscape.registry.tag.EnderscapeDamageTypeTags;
import net.bunten.enderscape.registry.tag.EnderscapeEntityTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.function.UnaryOperator;

/**
 * NeoForge 1.21.1 port of Enderscape 3.0.7 VoidManager.
 * Ambient voiding via environmentAttributes (MC 26.x) is stubbed until biome/datapack substitute lands.
 */
@EventBusSubscriber(modid = Enderscape.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class VoidManager {

    public static final int MAXIMUM_VOID_TICKS = 90;
    public static final float OUTER_VOID_MAXIMUM_MODIFIER = 2.5F;
    public static final int DEFAULT_MAXIMUM_OUTER_VOID_TICKS = 20;
    public static final int TIME_UNTIL_VOID_DESTRUCTION = 60 * 20;
    public static final float ITEM_DESTRUCTION_CHANCE_EACH_TICK = 0.125F;

    private static final ResourceLocation SPEED_MODIFIER_VOID_ID = Enderscape.id("void");

    @SubscribeEvent
    public static void onEntityTickPost(EntityTickEvent.Post event) {
        tickTail(event.getEntity());
    }

    public static void tickTail(Entity entity) {
        tickVoidedParticles(entity);

        if (!entity.level().isClientSide()) {
            if (entity instanceof LivingEntity living) {
                removeSpeedModifier(living);
                tryAddSpeedModifier(living);
            }
            tickVoidRelatedValues(entity);
        }
    }

    private static void tickVoidedParticles(Entity entity) {
        if (!hasVoidTicks(entity) || entity.isSpectator()) {
            return;
        }

        RandomSource random = entity.getRandom();
        double size = entity.getBoundingBox().getSize() / 1.5;
        double chance = Math.min(1.0, getVoidTicksPercentage(entity) * size);
        if (random.nextFloat() < chance) {
            Vec3 pos = new Vec3(
                    entity.getRandomX(0.85),
                    entity.getRandomY() - 0.25,
                    entity.getRandomZ(0.85)
            );
            // Particle registry port follows with void content assets.
            entity.level().addParticle(
                    net.minecraft.core.particles.ParticleTypes.PORTAL,
                    pos.x(),
                    pos.y(),
                    pos.z(),
                    0.0,
                    Mth.nextDouble(random, 0.01, 0.03),
                    0.0
            );
        }
    }

    private static void removeSpeedModifier(LivingEntity entity) {
        AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(SPEED_MODIFIER_VOID_ID) != null) {
            speed.removeModifier(SPEED_MODIFIER_VOID_ID);
        }
    }

    private static void tryAddSpeedModifier(LivingEntity entity) {
        if (entity.level().getBlockState(entity.getOnPosLegacy()).isAir()) {
            return;
        }
        if (getVoidTicks(entity) <= 0) {
            return;
        }
        AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        float slowAmount = -0.05F * getVoidTicksPercentage(entity);
        speed.addTransientModifier(new AttributeModifier(SPEED_MODIFIER_VOID_ID, slowAmount, AttributeModifier.Operation.ADD_VALUE));
    }

    private static void tickVoidRelatedValues(Entity entity) {
        if (hasVoidImmunityTicks(entity)) {
            modifyVoidImmunityTicks(entity, value -> value - 1);
        }
        if (hasOuterVoidTickRemovalDelay(entity)) {
            modifyOuterVoidTickRemovalDelay(entity, value -> value - 1);
        } else if (hasOuterVoidTicks(entity)) {
            entity.setData(EnderscapeDataAttachments.OUTER_VOID_TICKS.get(), 0);
        }
        if (hasVoidTickDownDelay(entity)) {
            modifyVoidTickDownDelay(entity, value -> value - 1);
        } else if (hasVoidTicks(entity)) {
            modifyVoidTicks(entity, value -> value - 1);
        }
        // Ambient voiding rate from environmentAttributes is 26.x-only; stubbed at 0.
    }

    public static boolean allowLivingEntityDamage(LivingEntity entity, DamageSource source, float amount) {
        if (source.is(EnderscapeDamageTypeTags.IS_VOID) && !source.is(EnderscapeDamageTypes.OUTER_VOID) && entity.hasEffect(EnderscapeMobEffects.VOID_RESISTANCE)) {
            return false;
        }
        return true;
    }

    public static boolean hasVoidedHealth(LivingEntity entity) {
        return getVoidedHealth(entity) > 0.0F;
    }

    public static boolean hasFullyVoidedHealth(LivingEntity entity) {
        return getVoidedHealth(entity) >= entity.getMaxHealth();
    }

    public static float getVoidedHealth(LivingEntity entity) {
        return entity.getData(EnderscapeDataAttachments.VOIDED_HEALTH.get());
    }

    public static void modifyVoidedHealth(LivingEntity entity, UnaryOperator<Float> operator) {
        float next = Math.max(0.0F, operator.apply(getVoidedHealth(entity)));
        entity.setData(EnderscapeDataAttachments.VOIDED_HEALTH.get(), next);
    }

    public static boolean hasVoidTicks(Entity entity) {
        return getVoidTicks(entity) > 0;
    }

    public static boolean hasMaximumVoidTicks(Entity entity) {
        return getVoidTicks(entity) >= MAXIMUM_VOID_TICKS;
    }

    public static int getVoidTicks(Entity entity) {
        return entity.getData(EnderscapeDataAttachments.VOID_TICKS.get());
    }

    public static float getVoidTicksPercentage(Entity entity) {
        return getVoidTicks(entity) / (float) MAXIMUM_VOID_TICKS;
    }

    public static void modifyVoidTicks(Entity entity, UnaryOperator<Integer> operator) {
        int next = Mth.clamp(operator.apply(getVoidTicks(entity)), 0, MAXIMUM_VOID_TICKS);
        entity.setData(EnderscapeDataAttachments.VOID_TICKS.get(), next);
    }

    public static boolean hasVoidTickDownDelay(Entity entity) {
        return entity.getData(EnderscapeDataAttachments.VOID_TICK_DOWN_DELAY.get()) > 0;
    }

    public static void modifyVoidTickDownDelay(Entity entity, UnaryOperator<Integer> operator) {
        int next = Math.max(0, operator.apply(entity.getData(EnderscapeDataAttachments.VOID_TICK_DOWN_DELAY.get())));
        entity.setData(EnderscapeDataAttachments.VOID_TICK_DOWN_DELAY.get(), next);
    }

    public static boolean hasVoidImmunityTicks(Entity entity) {
        return entity.getData(EnderscapeDataAttachments.VOID_IMMUNITY_TICKS.get()) > 0;
    }

    public static void modifyVoidImmunityTicks(Entity entity, UnaryOperator<Integer> operator) {
        int next = Math.max(0, operator.apply(entity.getData(EnderscapeDataAttachments.VOID_IMMUNITY_TICKS.get())));
        entity.setData(EnderscapeDataAttachments.VOID_IMMUNITY_TICKS.get(), next);
    }

    public static boolean hasOuterVoidTicks(Entity entity) {
        return entity.getData(EnderscapeDataAttachments.OUTER_VOID_TICKS.get()) > 0;
    }

    public static void modifyOuterVoidTicks(Entity entity, UnaryOperator<Integer> operator) {
        int next = Math.max(0, operator.apply(entity.getData(EnderscapeDataAttachments.OUTER_VOID_TICKS.get())));
        entity.setData(EnderscapeDataAttachments.OUTER_VOID_TICKS.get(), next);
    }

    public static boolean hasOuterVoidTickRemovalDelay(Entity entity) {
        return entity.getData(EnderscapeDataAttachments.OUTER_VOID_TICK_REMOVAL_DELAY.get()) > 0;
    }

    public static void modifyOuterVoidTickRemovalDelay(Entity entity, UnaryOperator<Integer> operator) {
        int next = Math.max(0, operator.apply(entity.getData(EnderscapeDataAttachments.OUTER_VOID_TICK_REMOVAL_DELAY.get())));
        entity.setData(EnderscapeDataAttachments.OUTER_VOID_TICK_REMOVAL_DELAY.get(), next);
    }

    public static boolean isAmbientVoidingImmune(Entity entity) {
        return entity.getType().is(EnderscapeEntityTags.AMBIENT_VOIDING_IMMUNE);
    }

    public static boolean isVoidImmune(Entity entity) {
        return entity.getType().is(EnderscapeEntityTags.VOID_IMMUNE);
    }
}
