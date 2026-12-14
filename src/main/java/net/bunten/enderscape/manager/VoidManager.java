package net.bunten.enderscape.manager;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.fluid.VoidLachrymaFluid;
import net.bunten.enderscape.registry.EnderscapeBlocks;
import net.bunten.enderscape.registry.EnderscapeDamageTypes;
import net.bunten.enderscape.registry.EnderscapeDataAttachments;
import net.bunten.enderscape.registry.EnderscapeEntitySounds;
import net.bunten.enderscape.registry.EnderscapeGameRules;
import net.bunten.enderscape.registry.EnderscapeMobEffects;
import net.bunten.enderscape.registry.EnderscapeParticles;
import net.bunten.enderscape.registry.tag.EnderscapeBiomeTags;
import net.bunten.enderscape.registry.tag.EnderscapeDamageTypeTags;
import net.bunten.enderscape.registry.tag.EnderscapeEntityTags;
import net.bunten.enderscape.registry.tag.EnderscapeFluidTags;
import net.bunten.enderscape.registry.tag.EnderscapeItemTags;
import net.bunten.enderscape.registry.tag.EnderscapeMobEffectTags;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Arrays;
import java.util.Comparator;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * NeoForge 1.21.1 port of Enderscape 3.0.7 VoidManager.
 * Ambient voiding/purification use biome-tag and Overworld stand-ins (no environmentAttributes).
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

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity entity = event.getEntity();
        if (!allowLivingEntityDamage(entity, event.getSource(), event.getAmount())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        afterLivingEntityDamage(
                event.getEntity(),
                event.getSource(),
                event.getOriginalDamage(),
                event.getNewDamage(),
                event.getBlockedDamage() > 0.0F
        );
    }

    public static void tickTail(Entity entity) {
        tickVoidedParticles(entity);

        if (entity.level() instanceof ServerLevel server) {
            if (entity instanceof LivingEntity living) {
                removeSpeedModifier(living);
                tryAddSpeedModifier(living);

                tickVoidDamage(living, server);
                tickFullVoidedHealth(living, server);

                applyAmbientVoidPurification(server, living);
            } else {
                tickVoidedEntityDestruction(entity, server);
            }

            tickVoidRelatedValues(entity);
            VoidLachrymaItemConversionManager.tickConversion(entity, server);
        }
    }

    private static void tickVoidDamage(LivingEntity entity, ServerLevel level) {
        if (!hasMaximumVoidTicks(entity)) {
            return;
        }
        VoidDamageType type = VoidDamageType.get(entity);
        if (entity.tickCount % type.interval(entity) == 0) {
            entity.hurt(level.damageSources().source(type.damageType()), 1.0F);
        }
    }

    private static void tickFullVoidedHealth(LivingEntity entity, ServerLevel level) {
        if (!entity.isDeadOrDying() && hasVoidedHealth(entity) && hasFullyVoidedHealth(entity)) {
            entity.hurt(level.damageSources().source(EnderscapeDamageTypes.VOID), entity.getMaxHealth());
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
                    EnderscapeParticles.VOID_STARS.get(),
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

    private static void tickVoidedEntityDestruction(Entity entity, ServerLevel level) {
        if (shouldDestroyEntity(entity)) {
            Vec3 position = entity.position();
            RandomSource random = level.getRandom();
            if (random.nextFloat() <= 0.125F) {
                level.sendParticles(EnderscapeParticles.VOID_ENTITY_DESTRUCTION.get(), position.x, position.y + 0.5, position.z, 1, 0, 0, 0, 0);
                if (random.nextFloat() <= 0.05F) {
                    entity.playSound(EnderscapeEntitySounds.VOID_CORRUPTION_AMBIENT.get(), 1.0F, 1.0F);
                }
            }
            if (getVoidDestructionTicks(entity) >= TIME_UNTIL_VOID_DESTRUCTION) {
                tryDestroyEntity(entity, level, position);
            } else {
                modifyVoidDestructionTicks(entity, value -> value + 1);
            }
        } else {
            setVoidDestructionTicks(entity, 0);
        }
    }

    private static void tryDestroyEntity(Entity entity, ServerLevel level, Vec3 position) {
        if (entity.getRandom().nextFloat() <= ITEM_DESTRUCTION_CHANCE_EACH_TICK) {
            level.sendParticles(EnderscapeParticles.VOID_POOF.get(), position.x, position.y + 0.5, position.z, 8, 0, 0, 0, 0);
            entity.playSound(EnderscapeEntitySounds.VOID_CORRUPTION_DESTRUCTION.get(), 1.0F, 1.0F);
            entity.discard();
        }
    }

    private static boolean shouldDestroyEntity(Entity entity) {
        if (!hasMaximumVoidTicks(entity)) {
            return false;
        }
        if (entity instanceof ItemEntity item) {
            return !VoidLachrymaItemConversionManager.hasRecipe(item.getItem());
        }
        return true;
    }

    public static int getVoidDestructionTicks(Entity entity) {
        return entity.getData(EnderscapeDataAttachments.VOID_DESTRUCTION_TICKS.get());
    }

    public static void setVoidDestructionTicks(Entity entity, int value) {
        entity.setData(EnderscapeDataAttachments.VOID_DESTRUCTION_TICKS.get(), Math.max(0, value));
    }

    public static void modifyVoidDestructionTicks(Entity entity, UnaryOperator<Integer> operator) {
        setVoidDestructionTicks(entity, operator.apply(getVoidDestructionTicks(entity)));
    }

    private static void tickVoidRelatedValues(Entity entity) {
        if (inVoidLachryma(entity)) {
            VoidLachrymaFluid.applyEntityInsideEffects(entity);
        }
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
        tickAmbientVoiding(entity);
    }

    private static void applyAmbientVoidPurification(ServerLevel server, LivingEntity entity) {
        if (server.getGameTime() % 80L == 0 && hasVoidedHealth(entity) && canPurifyVoidAt(server, BlockPos.containing(entity.getEyePosition()))) {
            entity.addEffect(new MobEffectInstance(EnderscapeMobEffects.VOID_PURIFICATION, 11 * 20, 0, true, false, true));
        }
    }

    /**
     * 1.21.1 stand-in for PURIFIES_VOIDED_HEALTH environment attribute:
     * Overworld + sky visibility + not raining at the eye position.
     */
    private static boolean canPurifyVoidAt(ServerLevel level, BlockPos pos) {
        if (!level.dimension().equals(Level.OVERWORLD)) {
            return false;
        }
        return level.canSeeSky(pos) && !level.isRainingAt(pos);
    }

    private static void tickAmbientVoiding(Entity entity) {
        if (canBeVoided(entity) && !isAmbientVoidingImmune(entity)) {
            float rate = getAmbientVoidingRate(entity);
            if (rate > 0.0F && !hasVoidTickDownDelay(entity)) {
                modifyVoidTicks(entity, value -> value + 1);
                modifyVoidTickDownDelay(entity, value -> Math.max(value, (int) (20 / rate)));
            }
        }
    }

    /**
     * 1.21.1 stand-in for AMBIENT_ENTITY_VOIDING_RATE environment attribute:
     * 1.0F in {@link EnderscapeBiomeTags#VOID_BIOMES}, otherwise 0.
     */
    private static float getAmbientVoidingRate(Entity entity) {
        if (entity.level().getBiome(entity.blockPosition()).is(EnderscapeBiomeTags.VOID_BIOMES)) {
            return 1.0F;
        }
        return 0.0F;
    }

    /**
     * 1.21.1 stand-in for AMBIENT_VOID_DAMAGE_INTERVAL environment attribute
     * (3.0.7 default 5.0F; no biome override in upstream).
     */
    private static float getAmbientVoidDamageRate(Entity entity) {
        return 5.0F;
    }

    public static boolean allowLivingEntityDamage(LivingEntity entity, DamageSource source, float amount) {
        if (source.is(EnderscapeDamageTypeTags.IS_VOID) && !source.is(EnderscapeDamageTypes.OUTER_VOID) && entity.hasEffect(EnderscapeMobEffects.VOID_RESISTANCE)) {
            return false;
        }
        return true;
    }

    public static boolean canVoidHealth(LivingEntity entity) {
        if (hasVoidImmunityTicks(entity) || isVoidImmune(entity)) {
            return false;
        } else if (entity instanceof ServerPlayer player) {
            return player.level().getGameRules().getBoolean(EnderscapeGameRules.VOID_DAMAGE_OVERRIDES_HEALTH);
        } else {
            return true;
        }
    }

    public static boolean hasVoidedHealth(LivingEntity entity) {
        return getVoidedHealth(entity) > 0.0F;
    }

    public static boolean hasFullyVoidedHealth(LivingEntity entity) {
        return getVoidedHealth(entity) >= entity.getMaxHealth();
    }

    public static float getVoidedHealth(LivingEntity entity) {
        // getData() creates+syncs; during ServerPlayer ctor connection is null -> NPE on join.
        return entity.getExistingData(EnderscapeDataAttachments.VOIDED_HEALTH).orElse(0.0F);
    }

    public static void setVoidedHealth(LivingEntity entity, float value) {
        if (isVoidImmune(entity)) {
            return;
        }
        float clamped = Mth.clamp(value, 0.0F, entity.getMaxHealth());
        entity.setData(EnderscapeDataAttachments.VOIDED_HEALTH.get(), clamped);
    }

    public static void modifyVoidedHealth(LivingEntity entity, UnaryOperator<Float> operator) {
        setVoidedHealth(entity, operator.apply(getVoidedHealth(entity)));
    }

    private static boolean tryVoidHealth(LivingEntity entity, DamageSource source, float amount) {
        if (!source.is(EnderscapeDamageTypeTags.VOIDS_HEALTH) || source.is(EnderscapeDamageTypes.OUTER_VOID)) {
            return false;
        }
        if (!canVoidHealth(entity) || hasFullyVoidedHealth(entity)) {
            return false;
        }
        modifyVoidedHealth(entity, value -> value + amount);
        return true;
    }

    public static float convertVoidDamage(LivingEntity entity, DamageSource source, float health) {
        if (!tryVoidHealth(entity, source, entity.getHealth() - health)) {
            return health;
        }
        if (hasFullyVoidedHealth(entity)) {
            return 0.0F;
        }
        return entity.getHealth();
    }

    public static void afterLivingEntityDamage(LivingEntity entity, DamageSource source, float baseDamageTaken, float damageTaken, boolean blocked) {
        if (!source.is(EnderscapeDamageTypeTags.VOIDS_HEALTH)) {
            return;
        }

        if (source.is(EnderscapeDamageTypes.OUTER_VOID) && canVoidHealth(entity)) {
            modifyVoidedHealth(entity, value -> value + damageTaken);

            float health = entity.getHealth();
            float maxHealth = entity.getMaxHealth();
            float nonVoided = maxHealth - getVoidedHealth(entity);

            if (health < nonVoided) {
                entity.setHealth(Mth.clamp(health + damageTaken, 0.0F, maxHealth));
            }
        }

        if (hasVoidedHealth(entity)) {
            for (MobEffectInstance instance : entity.getActiveEffects()) {
                if (instance.getEffect().is(EnderscapeMobEffectTags.UNSUPPORTED_WITH_VOIDED_HEALTH)) {
                    entity.removeEffect(instance.getEffect());
                }
            }
        }
    }

    @FunctionalInterface
    public interface OuterVoidHurtCallback {
        void hurt(LivingEntity entity, DamageSource source, float amount);
    }

    public static void tickInOuterVoid(LivingEntity entity, OuterVoidHurtCallback hurt) {
        if (!entity.isDeadOrDying()) {
            if (hasMaxOuterVoidTicks(entity)) {
                hurt.hurt(entity, entity.level().damageSources().source(EnderscapeDamageTypes.OUTER_VOID), entity.getMaxHealth());
            } else {
                modifyOuterVoidTicks(entity, value -> value + 1);
                setOuterVoidTickRemovalDelay(entity, 20);
            }
        } else {
            entity.setData(EnderscapeDataAttachments.OUTER_VOID_TICKS.get(), 0);
        }
    }

    public static void setVoidImmunityTicks(Entity entity, int value) {
        int next = Math.max(0, value);
        entity.setData(EnderscapeDataAttachments.VOID_IMMUNITY_TICKS.get(), next);
    }

    public static int getOuterVoidTicks(Entity entity) {
        return entity.getExistingData(EnderscapeDataAttachments.OUTER_VOID_TICKS).orElse(0);
    }

    public static boolean hasMaxOuterVoidTicks(Entity entity) {
        return getOuterVoidTicks(entity) >= maxOuterVoidTicks(entity);
    }

    public static int maxOuterVoidTicks(Entity entity) {
        if (entity instanceof LivingEntity living) {
            return (int) (living.getMaxHealth() * OUTER_VOID_MAXIMUM_MODIFIER);
        }
        return DEFAULT_MAXIMUM_OUTER_VOID_TICKS;
    }

    public static void setOuterVoidTickRemovalDelay(Entity entity, int value) {
        if (isVoidImmune(entity)) {
            return;
        }
        entity.setData(EnderscapeDataAttachments.OUTER_VOID_TICK_REMOVAL_DELAY.get(), Math.max(0, value));
    }

    public static boolean hasVoidTicks(Entity entity) {
        return getVoidTicks(entity) > 0;
    }

    public static boolean hasMaximumVoidTicks(Entity entity) {
        return getVoidTicks(entity) >= MAXIMUM_VOID_TICKS;
    }

    public static int getVoidTicks(Entity entity) {
        return entity.getExistingData(EnderscapeDataAttachments.VOID_TICKS).orElse(0);
    }

    public static float getVoidTicksPercentage(Entity entity) {
        if (entity.isSpectator()) {
            return 0.0F;
        } else {
            return (float) Math.min(getVoidTicks(entity), MAXIMUM_VOID_TICKS) / MAXIMUM_VOID_TICKS;
        }
    }

    public static void modifyVoidTicks(Entity entity, UnaryOperator<Integer> operator) {
        if (!canBeVoided(entity)) {
            entity.setData(EnderscapeDataAttachments.VOID_TICKS.get(), 0);
            return;
        }
        int next = Mth.clamp(operator.apply(getVoidTicks(entity)), 0, MAXIMUM_VOID_TICKS);
        entity.setData(EnderscapeDataAttachments.VOID_TICKS.get(), next);
    }

    public static boolean hasVoidTickDownDelay(Entity entity) {
        return entity.getData(EnderscapeDataAttachments.VOID_TICK_DOWN_DELAY.get()) > 0;
    }

    public static void modifyVoidTickDownDelay(Entity entity, UnaryOperator<Integer> operator) {
        if (!canBeVoided(entity)) {
            entity.setData(EnderscapeDataAttachments.VOID_TICK_DOWN_DELAY.get(), 0);
            return;
        }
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

    public static boolean canBeVoided(Entity entity) {
        if (entity instanceof LivingEntity living) {
            return !isVoidImmune(living);
        }
        if (entity instanceof ItemEntity item) {
            return !item.getItem().is(EnderscapeItemTags.VOID_IMMUNE);
        }
        return false;
    }

    public static boolean inVoidLachryma(Entity entity) {
        if (entity.getInBlockState().is(EnderscapeBlocks.VOID_LACHRYMA_CAULDRON.get())) {
            return true;
        }
        if (entity.level().getFluidState(entity.blockPosition()).is(EnderscapeFluidTags.VOID_LACHRYMA)) {
            return true;
        }
        BlockPos eye = BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ());
        return entity.level().getFluidState(eye).is(EnderscapeFluidTags.VOID_LACHRYMA);
    }

    public static boolean standingOnVoidLachryma(Entity entity) {
        return entity.getType().is(EnderscapeEntityTags.VOID_LACHRYMA_WALKABLE_MOBS)
                && entity.level().getFluidState(entity.blockPosition()).is(EnderscapeFluidTags.VOID_LACHRYMA);
    }

    private enum VoidDamageType {
        VOID_LACHRYMA(
                EnderscapeDamageTypes.VOID_LACHRYMA,
                entity -> inVoidLachryma(entity),
                10
        ),
        VOID_CORRUPTION(
                EnderscapeDamageTypes.VOID,
                entity -> entity.hasEffect(EnderscapeMobEffects.VOID_CORRUPTION),
                entity -> {
                    MobEffectInstance effect = entity.getEffect(EnderscapeMobEffects.VOID_CORRUPTION);
                    int amplification = effect != null ? effect.getAmplifier() : 0;
                    return Math.max(10, 40 >> amplification);
                }
        ),
        VOID_BIOME(
                EnderscapeDamageTypes.VOID,
                entity -> getAmbientVoidingRate(entity) > 0.0F,
                entity -> (int) (getAmbientVoidDamageRate(entity) * 20.0F)
        ),
        DEFAULT(
                EnderscapeDamageTypes.VOID,
                LivingEntity::isAlive,
                40
        );

        private final Function<LivingEntity, Integer> interval;
        private final ResourceKey<DamageType> damageType;
        private final Predicate<LivingEntity> predicate;

        VoidDamageType(ResourceKey<DamageType> damageType, Predicate<LivingEntity> predicate, Function<LivingEntity, Integer> interval) {
            this.damageType = damageType;
            this.predicate = predicate;
            this.interval = interval;
        }

        VoidDamageType(ResourceKey<DamageType> damageType, Predicate<LivingEntity> predicate, int interval) {
            this(damageType, predicate, ignored -> interval);
        }

        public int interval(LivingEntity entity) {
            int baseInterval = interval.apply(entity);
            int value = baseInterval - (int) (entity.getPercentFrozen() * 20);
            return Math.max(10, value);
        }

        public ResourceKey<DamageType> damageType() {
            return damageType;
        }

        public static VoidDamageType get(LivingEntity entity) {
            return Arrays.stream(values())
                    .filter(type -> type != DEFAULT && type.predicate.test(entity))
                    .min(Comparator.comparingInt(type -> type.interval(entity)))
                    .orElse(DEFAULT);
        }
    }
}
