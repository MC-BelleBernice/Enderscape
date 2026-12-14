package net.bunten.enderscape.mixin;

import net.bunten.enderscape.manager.VoidManager;
import net.bunten.enderscape.registry.EnderscapeDamageTypes;
import net.bunten.enderscape.registry.tag.EnderscapeDamageTypeTags;
import net.bunten.enderscape.registry.tag.EnderscapeEntityTags;
import net.bunten.enderscape.registry.tag.EnderscapeMobEffectTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityVoidMixin {

    @Unique
    private DamageSource Enderscape$actuallyHurtSource;

    @Inject(method = "actuallyHurt", at = @At("HEAD"))
    private void Enderscape$captureHurtSource(DamageSource source, float amount, CallbackInfo info) {
        Enderscape$actuallyHurtSource = source;
    }

    @ModifyArg(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private float Enderscape$convertVoidDamage(float health) {
        LivingEntity mob = (LivingEntity) (Object) this;
        DamageSource source = Enderscape$actuallyHurtSource;
        return source == null ? health : VoidManager.convertVoidDamage(mob, source, health);
    }

    @ModifyArg(method = "setHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(FFF)F"), index = 2)
    private float Enderscape$setHealthLimit(float original) {
        LivingEntity mob = (LivingEntity) (Object) this;
        // ServerPlayer.connection is null during ctor / early place; voided-health sync must not run yet.
        if (mob instanceof ServerPlayer serverPlayer && serverPlayer.connection == null) {
            return original;
        }
        return Math.max(1.0F, original - VoidManager.getVoidedHealth(mob));
    }

    @Inject(method = "onBelowWorld", at = @At("HEAD"), cancellable = true)
    private void Enderscape$onBelowWorld(CallbackInfo info) {
        LivingEntity mob = (LivingEntity) (Object) this;
        VoidManager.tickInOuterVoid(mob, LivingEntity::hurt);
        info.cancel();
    }

    @Inject(method = "canBeAffected", at = @At(value = "RETURN"), cancellable = true)
    private void Enderscape$cancelAddingUnsupportedEffects(MobEffectInstance instance, CallbackInfoReturnable<Boolean> info) {
        LivingEntity mob = (LivingEntity) (Object) this;
        if (VoidManager.hasVoidedHealth(mob) && instance.getEffect().is(EnderscapeMobEffectTags.UNSUPPORTED_WITH_VOIDED_HEALTH)) {
            info.setReturnValue(false);
        }
    }

    @Inject(
            method = "checkTotemDeathProtection",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V",
                    shift = At.Shift.BEFORE
            )
    )
    private void Enderscape$healVoidHeartsWithDeathProtection(DamageSource source, CallbackInfoReturnable<Boolean> info) {
        LivingEntity mob = (LivingEntity) (Object) this;
        VoidManager.modifyVoidedHealth(mob, value -> Math.min(value, 10.0F));
        VoidManager.setVoidImmunityTicks(mob, 10);
    }

    @Inject(at = @At("RETURN"), method = "isInvulnerableTo", cancellable = true)
    private void Enderscape$setInvulnerableToVoid(DamageSource source, CallbackInfoReturnable<Boolean> info) {
        LivingEntity mob = (LivingEntity) (Object) this;
        if (mob.getType().is(EnderscapeEntityTags.VOID_IMMUNE)
                && source.is(EnderscapeDamageTypeTags.IS_VOID)
                && !source.is(EnderscapeDamageTypes.OUTER_VOID)) {
            info.setReturnValue(true);
        }
    }
}
