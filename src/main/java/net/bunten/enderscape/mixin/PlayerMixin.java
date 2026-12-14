package net.bunten.enderscape.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.bunten.enderscape.EnderscapeConfig;
import net.bunten.enderscape.entity.magnia.MagniaMoveable;
import net.bunten.enderscape.manager.ElytraManager;
import net.bunten.enderscape.manager.VoidManager;
import net.bunten.enderscape.item.ItemStackContext;
import net.bunten.enderscape.item.component.*;
import net.bunten.enderscape.particle.MagniaParticleOptions;
import net.bunten.enderscape.registry.EnderscapeCriteria;
import net.bunten.enderscape.registry.EnderscapeDamageTypes;
import net.bunten.enderscape.registry.EnderscapeDataAttachments;
import net.bunten.enderscape.registry.EnderscapeDataComponents;
import net.bunten.enderscape.registry.EnderscapeEntitySounds;
import net.bunten.enderscape.registry.EnderscapeItemSounds;
import net.bunten.enderscape.registry.EnderscapeMobEffects;
import net.bunten.enderscape.registry.tag.EnderscapeDamageTypeTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

@Mixin(Player.class)
public abstract class PlayerMixin extends LivingEntity {

    @Shadow public abstract Inventory getInventory();

    @Shadow public abstract @NotNull ItemStack getWeaponItem();

    protected PlayerMixin(EntityType<? extends LivingEntity> type, Level world) {
        super(type, world);
    }

    @ModifyArg(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"), index = 0)
    private DamageSource Enderscape$stunAttackSource(DamageSource original) {
        Player player = (Player) (Object) this;
        if (player.hasData(EnderscapeDataAttachments.PERFORMING_STUN_ATTACK.get())) {
            return level().damageSources().source(EnderscapeDamageTypes.STUN_ATTACK, player);
        }
        return original;
    }

    /**
     * Player overrides {@code actuallyHurt}; LivingEntityVoidMixin never runs for players.
     * Match Fabric 3.0.7: convert void damage into voided_health here.
     */
    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
    private void Enderscape$convertVoidDamage(Player instance, float health, Operation<Void> original, @Local(argsOnly = true) DamageSource source) {
        original.call(instance, VoidManager.convertVoidDamage(instance, source, health));
    }

    @ModifyReturnValue(method = "wantsToStopRiding", at = @At("RETURN"))
    public boolean Enderscape$cancelDismount(boolean original) {
        return original && !EnderscapeMobEffects.isStunned((Player) (Object) this);
    }

    @WrapOperation(method = "interactOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;interact(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"))
    public InteractionResult Enderscape$overrideEntityInteract(Entity entity, Player user, InteractionHand hand, Operation<InteractionResult> original) {
        if (entity instanceof LivingEntity && StunAttack.is(user.getItemInHand(hand))) {
            return InteractionResult.PASS;
        }
        return original.call(entity, user, hand);
    }

    @Inject(at = @At("HEAD"), method = "tick")
    public void Enderscape$tick(CallbackInfo info) {
        Enderscape$tickMagniaAttractorItemMovement();
        ElytraManager.tickPlayerAtTail((Player) (Object) this);
    }

    @Inject(at = @At("RETURN"), method = "getHurtSound", cancellable = true)
    public void Enderscape$getHurtSound(DamageSource source, CallbackInfoReturnable<SoundEvent> info) {
        if (source.is(EnderscapeDamageTypeTags.VOIDS_HEALTH)) {
            info.setReturnValue(EnderscapeEntitySounds.PLAYER_HURT_VOID.get());
        }
    }

    @Unique
    private final Map<Entity, Integer> Enderscape$magniaTrackedEntities = new HashMap<>();

    @Unique
    private final Map<Entity, Integer> Enderscape$pullTickCounters = new HashMap<>();

    @ModifyArg(
            method = "attack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
                    ordinal = 0
            ),
            index = 4
    )
    public SoundEvent Enderscape$changeKnockbackSound(SoundEvent original) {
        ItemStack stack = getWeaponItem();
        return (!stack.isEmpty() && AttackSounds.is(stack)) ? AttackSounds.get(stack).knockback().value() : original;
    }

    @ModifyArg(
            method = "attack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
                    ordinal = 1
            ),
            index = 4
    )
    public SoundEvent Enderscape$changeSweepSound(SoundEvent original) {
        ItemStack stack = getWeaponItem();
        return (!stack.isEmpty() && AttackSounds.is(stack)) ? AttackSounds.get(stack).sweep().value() : original;
    }

    @ModifyArg(
            method = "attack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
                    ordinal = 2
            ),
            index = 4
    )
    public SoundEvent Enderscape$changeCritSound(SoundEvent original) {
        ItemStack stack = getWeaponItem();
        return (!stack.isEmpty() && AttackSounds.is(stack)) ? AttackSounds.get(stack).crit().value() : original;
    }

    @ModifyArg(
            method = "attack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
                    ordinal = 3
            ),
            index = 4
    )
    public SoundEvent Enderscape$changeStrongSound(SoundEvent original) {
        ItemStack stack = getWeaponItem();
        return (!stack.isEmpty() && AttackSounds.is(stack)) ? AttackSounds.get(stack).strong().value() : original;
    }

    @ModifyArg(
            method = "attack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
                    ordinal = 4
            ),
            index = 4
    )
    public SoundEvent Enderscape$changeWeakSound(SoundEvent original) {
        ItemStack stack = getWeaponItem();
        return (!stack.isEmpty() && AttackSounds.is(stack)) ? AttackSounds.get(stack).weak().value() : original;
    }

    @ModifyArg(
            method = "attack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
                    ordinal = 5
            ),
            index = 4
    )
    public SoundEvent Enderscape$changeNoDamageSound(SoundEvent original) {
        ItemStack stack = getWeaponItem();
        return (!stack.isEmpty() && AttackSounds.is(stack)) ? AttackSounds.get(stack).noDamage().value() : original;
    }

    @Unique
    private void Enderscape$tickMagniaAttractorItemMovement() {
        if (isAlive() && !isSpectator() && !level().isClientSide()) {
            ItemStack stack = EntityMagnet.getFirstUsableMagnet(getInventory());

            if (!stack.isEmpty() && Enabled.get(stack)) {
                EntityMagnet magnet = EntityMagnet.get(stack);

                AABB totalRange = getBoundingBox().inflate(magnet.pullRange().x, magnet.pullRange().y, magnet.pullRange().x);
                ItemStackContext context = new ItemStackContext(stack, level(), (Player) (Object) this);

                level().getEntitiesOfClass(Entity.class, totalRange, entity -> EntityMagnet.CAN_PULL_ENTITY.test(entity, magnet)).forEach(entity -> Enderscape$pullEntity(context, entity, magnet, EntityMagnet.abuseCost(entity, magnet)));

                Enderscape$magniaTrackedEntities.entrySet().removeIf(entry -> {
                    Entity item = entry.getKey();
                    int cooldown = entry.getValue();

                    if (item.isRemoved()) return true;

                    if (!totalRange.contains(item.position())) {
                        if (cooldown >= 20) {
                            MagniaMoveable.setMovedByMagnia(item, false);
                            return true;
                        }
                        entry.setValue(cooldown + 1);
                    } else {
                        entry.setValue(0);
                    }

                    return false;
                });
            } else {
                Enderscape$magniaTrackedEntities.keySet().forEach(item -> MagniaMoveable.setMovedByMagnia(item, false));
                Enderscape$magniaTrackedEntities.clear();
            }

            Enderscape$pullTickCounters.entrySet().removeIf(entry -> !MagniaMoveable.wasMovedByMagnia(entry.getKey()));
        }
    }

    @Unique
    private void Enderscape$pullEntity(ItemStackContext context, Entity entity, EntityMagnet magnet, int abuseCost) {
        ItemStack stack = context.stack();

        if (!Enderscape$magniaTrackedEntities.containsKey(entity)) {
            if (!MagniaMoveable.wasMovedByMagnia(entity)) {
                level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), magnet.pullEntitySound().value(), entity.getSoundSource(), 1.0F, 1.0F);
            }
            Enderscape$magniaTrackedEntities.put(entity, 0);
        }

        Vec3 speed = position().subtract(entity.position()).normalize().scale(entity.isUnderWater() ? 0.04 : 0.2);
        entity.setDeltaMovement(entity.getDeltaMovement().add(speed));
        MagniaMoveable.setMovedByMagnia(entity, true);
        if (level() instanceof ServerLevel server) MagniaMoveable.sendEntityEffectParticles(server, entity, MagniaParticleOptions.MAGNIA_ATTRACTOR, 0.25F);

        if (abuseCost > 0) {
            if (MagniaMoveable.wasMovedByMagnia(entity)) {
                int ticks = Enderscape$pullTickCounters.getOrDefault(entity, 0) + 1;

                if (ticks >= 40) {
                    FueledTool.useFuelOrDamage(context, 1, getEquipmentSlotForItem(stack));
                    ticks = 0;
                }

                Enderscape$pullTickCounters.put(entity, ticks);
            } else {
                Enderscape$pullTickCounters.remove(entity);
            }
        }

        if (context.user() instanceof ServerPlayer server) EnderscapeCriteria.PULL_ENTITY.trigger(server, entity);
    }

    // 1.21.1 stand-in for 3.0.7 LivingEntity.canGlide onGround wrap: Rebound ground window.
    @WrapOperation(method = "tryToStartFallFlying", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;onGround()Z"))
    private boolean Enderscape$tryToStartFallFlyingOnGround(Player instance, Operation<Boolean> original) {
        return ElytraManager.shouldDisallowFallFlying(instance, original.call(instance));
    }

    @Inject(at = @At("TAIL"), method = "startFallFlying")
    public void Enderscape$startFallFlying(CallbackInfo info) {
        ElytraManager.onStartFallFlying((Player) (Object) this);
    }

    @Inject(at = @At("TAIL"), method = "stopFallFlying")
    public void Enderscape$stopFallFlying(CallbackInfo info) {
        ElytraManager.onStopFallFlying((Player) (Object) this);
    }


    @Inject(at = @At("HEAD"), method = "jumpFromGround")
    public void Enderscape$jumpFromGround(CallbackInfo info) {
        ItemStack stack = getUseItem();
        if (level() instanceof ServerLevel level && ((Player) (Object) this) instanceof ServerPlayer player && isUsingItem() && stack.has(EnderscapeDataComponents.DASH_JUMP)) {
            DashJump.apply(level, player, stack);
        }
    }
}