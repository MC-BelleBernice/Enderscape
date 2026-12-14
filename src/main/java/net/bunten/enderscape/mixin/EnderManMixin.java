package net.bunten.enderscape.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.bunten.enderscape.EnderscapeConfig;
import net.bunten.enderscape.registry.EnderscapeMobEffects;
import net.bunten.enderscape.registry.EnderscapeParticles;
import net.bunten.enderscape.registry.EnderscapeServerNetworking;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnderMan.class)
public abstract class EnderManMixin extends Monster {

    @Unique
    private final EnderMan enderman = (EnderMan) (Object) this;

    protected EnderManMixin(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void Enderscape$voidPathMaluses(CallbackInfo info) {
        setPathfindingMalus(PathType.DAMAGE_FIRE, 2.0F);
        setPathfindingMalus(PathType.DANGER_OTHER, 16.0F);
    }

    @Inject(method = "playStareSound", at = @At("HEAD"), cancellable = true)
    public void Enderscape$playStareSound(CallbackInfo info) {
        if (EnderscapeConfig.getInstance().endermanStereoStareSound) info.cancel();
    }

    @Inject(method = "setTarget", at = @At("TAIL"))
    public void Enderscape$setTarget(LivingEntity target, CallbackInfo ci) {
        if (target instanceof ServerPlayer server && enderman.canAttack(server)) {
            EnderscapeServerNetworking.sendStareOverlayPayload(server);
            if (EnderscapeConfig.getInstance().endermanStereoStareSound) {
                EnderscapeServerNetworking.sendStareSoundPayload(server, getId());
            }
        }
    }

    @Inject(method = "teleport(DDD)Z", at = @At("HEAD"), cancellable = true)
    public void Enderscape$cancelTeleport(double x, double y, double z, CallbackInfoReturnable<Boolean> info) {
        if (EnderscapeMobEffects.isStunned(enderman)) info.setReturnValue(false);
    }

    @WrapOperation(
            method = "aiStep",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V",
                    ordinal = 0
            )
    )
    public void Enderscape$changeParticleOptions(Level level, ParticleOptions particle, double x, double y, double z, double xd, double yd, double zd, Operation<Void> original) {
        if (EnderscapeConfig.getInstance().entityUpdatePortalParticles) {
            original.call(level, EnderscapeParticles.VOID_STARS.get(), x, y, z, xd, yd, zd);
        } else {
            original.call(level, particle, x, y, z, xd, yd, zd);
        }
    }
}