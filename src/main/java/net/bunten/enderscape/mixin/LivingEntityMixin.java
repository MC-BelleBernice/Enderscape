package net.bunten.enderscape.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.bunten.enderscape.EnderscapeConfig;
import net.bunten.enderscape.manager.DashJumpManager;
import net.bunten.enderscape.manager.ElytraManager;
import net.bunten.enderscape.manager.MiscEntityManager;
import net.bunten.enderscape.manager.VoidManager;
import net.bunten.enderscape.entity.DashJumpUser;
import net.bunten.enderscape.entity.EndTrialSpawnable;
import net.bunten.enderscape.entity.magnia.MagniaMoveable;
import net.bunten.enderscape.entity.magnia.MagniaProperties;
import net.bunten.enderscape.item.ItemStackContext;
import net.bunten.enderscape.item.component.EntityMagnet;
import net.bunten.enderscape.item.component.FueledTool;
import net.bunten.enderscape.item.component.StunAttack;
import net.bunten.enderscape.particle.DashJumpShockwaveParticleOptions;
import net.bunten.enderscape.registry.*;
import net.bunten.enderscape.registry.tag.EnderscapeDamageTypeTags;
import net.bunten.enderscape.registry.tag.EnderscapeEntityTags;
import net.bunten.enderscape.registry.tag.EnderscapeFluidTags;
import net.bunten.enderscape.registry.tag.EnderscapeItemTags;
import net.bunten.enderscape.registry.tag.EnderscapeMobEffectTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin extends Entity implements MagniaMoveable, DashJumpUser, EndTrialSpawnable {

    @Unique
    private Vec3 Enderscape$deltaMovementAtStartOfTravel;

    @Unique
    private boolean Enderscape$wasFallFlyingAtStartOfTravel;

    @Shadow public abstract boolean isFallFlying();

    @Shadow public abstract ItemStack getItemBySlot(EquipmentSlot equipmentSlot);

    @Shadow public abstract float getYHeadRot();

    public LivingEntityMixin(EntityType<?> type, Level world) {
        super(type, world);
    }

    @Unique
    private final LivingEntity mob = (LivingEntity) (Object) this;

    @Unique
    @Override
    public MagniaProperties createMagniaProperties() {
        return new MagniaProperties(
                entity -> true,
                entity -> entity instanceof IronGolem ? 0.075F : entity.getType().is(EnderscapeEntityTags.AFFECTED_BY_MAGNIA) ? 0.05F : 0.01F * MagniaMoveable.getMagnetismFactor(entity),
                entity -> entity instanceof IronGolem ? 0.075F : entity.getType().is(EnderscapeEntityTags.AFFECTED_BY_MAGNIA) ? 0.05F : 0.02F * MagniaMoveable.getMagnetismFactor(entity),
                entity -> entity.isAlive() && DEFAULT_MAGNIA_PREDICATE.test(entity) && !(entity instanceof Player player && player.getAbilities().flying),
                entity -> {
                    if (entity instanceof LivingEntity living && !(entity instanceof Player)) {
                        AttributeInstance gravity = living.getAttribute(Attributes.GRAVITY);
                        if (!gravity.hasModifier(MAGNIA_GRAVITY_MODIFIER.id())) gravity.addTransientModifier(MAGNIA_GRAVITY_MODIFIER);
                    }
                    entity.fallDistance = 0;
                },
                entity -> {
                    if (entity instanceof LivingEntity living && !(entity instanceof Player)) {
                        AttributeInstance gravity = living.getAttribute(Attributes.GRAVITY);
                        if (gravity.hasModifier(MAGNIA_GRAVITY_MODIFIER.id())) gravity.removeModifier(MAGNIA_GRAVITY_MODIFIER);
                    }
                    entity.fallDistance = 0;
                }
        );
    }

    @Unique
    private static final EntityDataAccessor<Integer> MAGNIA_COOLDOWN_DATA = SynchedEntityData.defineId(LivingEntity.class, EntityDataSerializers.INT);

    @Unique
    private static final EntityDataAccessor<Boolean> DASHED_DATA = SynchedEntityData.defineId(LivingEntity.class, EntityDataSerializers.BOOLEAN);

    @Unique
    private static final EntityDataAccessor<Integer> DASH_TICKS_DATA = SynchedEntityData.defineId(LivingEntity.class, EntityDataSerializers.INT);

    @Unique
    @Override
    public EntityDataAccessor<Integer> Enderscape$magniaCooldownData() {
        return MAGNIA_COOLDOWN_DATA;
    }

    @Unique
    @Override
    public EntityDataAccessor<Boolean> Enderscape$dashed() {
        return DASHED_DATA;
    }

    @Unique
    @Override
    public EntityDataAccessor<Integer> Enderscape$dashTicks() {
        return DASH_TICKS_DATA;
    }

    @Unique
    private static final EntityDataAccessor<Boolean> SPAWNED_FROM_END_TRIAL_SPAWNER_DATA = SynchedEntityData.defineId(LivingEntity.class, EntityDataSerializers.BOOLEAN);

    @Unique
    @Override
    public EntityDataAccessor<Boolean> Enderscape$spawnedFromEndTrialSpawner() {
        return SPAWNED_FROM_END_TRIAL_SPAWNER_DATA;
    }

    @Inject(at = @At("HEAD"), method = "canAttack(Lnet/minecraft/world/entity/LivingEntity;)Z", cancellable = true)
    public void Enderscape$canAttack(LivingEntity target, CallbackInfoReturnable<Boolean> info) {
        if (EnderscapeMobEffects.isStunned(mob)) info.setReturnValue(false);
    }

    @Inject(method = "isImmobile", at = @At("RETURN"), cancellable = true)
    public void Enderscape$isImmobile(CallbackInfoReturnable<Boolean> info) {
        if (EnderscapeMobEffects.isStunned(mob)) info.setReturnValue(true);
    }

    @Inject(method = "updatingUsingItem", at = @At("HEAD"))
    private void Enderscape$cancelItemUsing(CallbackInfo info) {
        if (EnderscapeMobEffects.isStunned(mob) && mob.isUsingItem()) {
            mob.stopUsingItem();
        }
    }

    @Inject(at = @At("TAIL"), method = "defineSynchedData")
    public void Enderscape$addAdditionalSaveData(SynchedEntityData.Builder builder, CallbackInfo ci) {
        defineMagniaData(builder);
        defineDashJumpData(builder);
        defineEndTrialSpawnableData(builder);
    }

    @Unique
    private Vec3 Enderscape$tryCancelMovementVec(Vec3 vec3) {
        if (EnderscapeMobEffects.isStunned(this)) return Vec3.ZERO;
        return vec3;
    }

    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
    private Vec3 Enderscape$cancelStunnedTravel(Vec3 vec3) {
        return Enderscape$tryCancelMovementVec(vec3);
    }

    @Inject(at = @At("TAIL"), method = "travel")
    public void Enderscape$travel(Vec3 vec3, CallbackInfo ci) {
        if (EnderscapeMobEffects.isStunned(this) && mob instanceof Mob m) {
            if (m.getNavigation().getPath() != null) m.getNavigation().stop();
        }
    }

    @Inject(at = @At("TAIL"), method = "canStandOnFluid", cancellable = true)
    public void Enderscape$canStandOnFluid(FluidState state, CallbackInfoReturnable<Boolean> info) {
        if (state.is(EnderscapeFluidTags.VOID_LACHRYMA) && mob.getType().is(EnderscapeEntityTags.VOID_LACHRYMA_WALKABLE_MOBS)) {
            info.setReturnValue(true);
        }
        if (ElytraManager.canReboundFromFluid(mob)) info.setReturnValue(true);
    }

    @ModifyReturnValue(method = "getJumpPower(F)F", at = @At("RETURN"))
    private float Enderscape$changeJumpStrength(float original, float multiplier) {
        return mob.isFallFlying() && ElytraManager.hasGlidingJumpStrength(mob)
                ? (float) EnderscapeAttributes.getBounceHeight(mob) * multiplier * getBlockJumpFactor() + mob.getJumpBoostPower()
                : original;
    }

    // Required for Rebound: 1.21.1 has no canGlide; updateFallFlying inlines onGround and would stop flight immediately.
    @WrapOperation(method = "updateFallFlying", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;onGround()Z"))
    private boolean Enderscape$updateFallFlyingOnGround(LivingEntity instance, Operation<Boolean> original) {
        return ElytraManager.shouldDisallowFallFlying(instance, original.call(instance));
    }

    @Inject(method = "updateFallFlying", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;canElytraFly(Lnet/minecraft/world/entity/LivingEntity;)Z", shift = At.Shift.BEFORE))
    private void Enderscape$updateFallFlying(CallbackInfo info) {
        ElytraManager.tickEntityOnGround(mob);
    }

    @Inject(method = "actuallyHurt", at = @At("HEAD"))
    private void Enderscape$applyStun(DamageSource source, float amount, CallbackInfo info) {
        if (amount > 0.0F && source.is(EnderscapeDamageTypes.STUN_ATTACK) && level() instanceof ServerLevel server) {
            StunAttack.applyStun(server, mob, source);
        }
    }

    @Inject(at = @At("HEAD"), method = "take")
    private void Enderscape$take(Entity entity, int i, CallbackInfo ci) {
        if (isAlive() && !isSpectator() && MagniaMoveable.wasMovedByMagnia(entity) && mob instanceof Player player) {
            ItemStack stack = EntityMagnet.getFirstUsableMagnet(player.getInventory());
            if (!stack.isEmpty() && EntityMagnet.is(stack)) {
                FueledTool.useFuelOrDamage(new ItemStackContext(stack, level(), mob), 1, mob.getEquipmentSlotForItem(stack));
            }
        }
    }

    @Inject(at = @At("HEAD"), method = "tick")
    private void Enderscape$headTick(CallbackInfo info) {
        if (DashJumpUser.dashed(mob) && (onGround() || getVehicle() != null || isInLiquid() || isSpectator())) DashJumpUser.setDashed(mob, false);
    }

    @Inject(at = @At("TAIL"), method = "tick")
    private void Enderscape$tailTick(CallbackInfo info) {
        MiscEntityManager.tickTail(mob);
        DashJumpManager.tickCharging(mob);
        ElytraManager.tickEntityAtTail(mob);
        MagniaMoveable.tickMagniaCooldown(mob);

        if (Enderscape$hasDriftPhysics() && !Enderscape$shouldCancelDriftPhysics()) {
            Vec3 vel = mob.getDeltaMovement();
            double maxSpeed = 2, frictionMod = Math.min(1, 0.96 + Math.max(0, (Math.hypot(vel.x, vel.z) - maxSpeed) / maxSpeed) * 0.5);
            mob.setDeltaMovement(vel.x / frictionMod, vel.y, vel.z / frictionMod);
        }

        if (DashJumpUser.dashed(mob)) {
            Vec3 vel = mob.position().subtract(new Vec3(xOld, yOld, zOld)).scale(-1.0F);

            if (mob.isShiftKeyDown()) {
                mob.setDeltaMovement(mob.getDeltaMovement().multiply(0.92, 1, 0.92));
            }

            int ticks = DashJumpUser.dashTicks(mob);
            double x = random.nextGaussian() * 0.02 + vel.x, y = random.nextGaussian() * 0.02 + vel.y, z = random.nextGaussian() * 0.02 + vel.z;

            if (ticks > 40 && ticks % 5 == 0 && ticks != 60) {
                level().addParticle(new DashJumpShockwaveParticleOptions(vel.toVector3f(), ((float) ticks / 60)), getX(), getY() + (getBbHeight() / 2), getZ(), vel.x, vel.y, vel.z);
            }

            level().addParticle(EnderscapeParticles.DASH_JUMP_SPARKS.get(), getRandomX(1.0) - (vel.x / 2), getRandomY() - (vel.y / 2), getRandomZ(1.0) - (vel.z / 2), x, y, z);

            DashJumpUser.setDashTicks(mob, ticks - 1);
            if (ticks <= 0 || (ticks < 50 && vel.lengthSqr() < 0.3)) DashJumpUser.setDashed(mob, false);
        }
    }

    @Inject(method = "createLivingAttributes", at = @At("RETURN"))
    private static void Enderscape$createLivingAttributes(CallbackInfoReturnable<AttributeSupplier.Builder> info) {
        info.getReturnValue().add(EnderscapeAttributes.BACKSTAB_DAMAGE).add(EnderscapeAttributes.BOUNCE_STRENGTH).add(EnderscapeAttributes.STEALTH);
    }

    @ModifyVariable(method = "getVisibilityPercent", at = @At(value = "STORE"), ordinal = 0)
    public double Enderscape$getVisibilityPercent(double original) {
        return original * EnderscapeAttributes.getStealthMultiplier(mob);
    }

    // 1.21.1 has no handleFallFlyingCollisions; mirror 3.0.7 by only firing on fall-fly land/collision
    // with the same pre/post horizontal-distance args vanilla uses for wall-impact severity.
    @Inject(method = "travel", at = @At(value = "HEAD"))
    private void Enderscape$travelHead(Vec3 vec3, CallbackInfo ci) {
        Enderscape$deltaMovementAtStartOfTravel = getDeltaMovement();
        Enderscape$wasFallFlyingAtStartOfTravel = isFallFlying();
    }

    @Inject(method = "travel", at = @At("TAIL"))
    private void Enderscape$travelShiftAfter(Vec3 vec3, CallbackInfo ci) {
        if (Enderscape$deltaMovementAtStartOfTravel != null
                && Enderscape$wasFallFlyingAtStartOfTravel
                && (horizontalCollision || onGround())) {
            ElytraManager.tryPlayLandingEffects(
                    mob,
                    Enderscape$deltaMovementAtStartOfTravel.horizontalDistance(),
                    getDeltaMovement().horizontalDistance()
            );
        }
    }

    @Inject(at = @At("HEAD"), method = "makePoofParticles", cancellable = true)
    public void Enderscape$makePoofParticles(CallbackInfo info) {
        if (EnderscapeConfig.getInstance().voidPoofParticlesUponDeath && mob.getType().is(EnderscapeEntityTags.CREATES_VOID_PARTICLES_UPON_DEATH)) {
            info.cancel();

            for (int i = 0; i < 20; i++) {
                double d = random.nextGaussian() * 0.02;
                double e = random.nextGaussian() * 0.02;
                double f = random.nextGaussian() * 0.02;

                level().addParticle(EnderscapeParticles.VOID_POOF.get(), getRandomX(1.0) - d * 10.0, getRandomY() - e * 10.0, getRandomZ(1.0) - f * 10.0, d, e, f);
            }
        }
    }

    @Unique
    protected boolean Enderscape$hasDriftPhysics() {
        return mob.getItemBySlot(EquipmentSlot.LEGS).is(EnderscapeItems.DRIFT_LEGGINGS.get()) || mob.hasEffect(EnderscapeMobEffects.LOW_GRAVITY);
    }

    @Unique
    protected boolean Enderscape$shouldCancelDriftPhysics() {
        if (mob.isSpectator()) return true;
        if (mob.isShiftKeyDown()) return true;
        if (mob.onGround()) return true;
        if (mob.isFallFlying()) return true;
        if (mob.isPassenger()) return true;
        // 3.0.7 LowGravityManager.isInLiquid(); also cancel in void lachryma (custom fluid).
        if (mob.isInLiquid() || mob.level().getFluidState(mob.blockPosition()).is(EnderscapeFluidTags.VOID_LACHRYMA)) return true;
        if (mob.hasEffect(MobEffects.LEVITATION)) return true;
        if (mob instanceof Player player && player.getAbilities().flying) return true;
        return false;
    }

    @Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
    private void Enderscape$blockVoidCorruptionOnImmune(MobEffectInstance newEffect, CallbackInfoReturnable<Boolean> cir) {
        if (newEffect.is(EnderscapeMobEffects.VOID_CORRUPTION) && mob.getType().is(EnderscapeEntityTags.VOID_IMMUNE)) {
            cir.setReturnValue(false);
        }
    }
}