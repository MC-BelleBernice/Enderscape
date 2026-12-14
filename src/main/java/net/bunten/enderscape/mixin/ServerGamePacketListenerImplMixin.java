package net.bunten.enderscape.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.bunten.enderscape.entity.magnia.MagniaMoveable;
import net.bunten.enderscape.registry.EnderscapeMobEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public class ServerGamePacketListenerImplMixin {

    @Shadow public ServerPlayer player;

    @Shadow private int aboveGroundTickCount;

    @Inject(at = @At("TAIL"), method = "tick")
    private void Enderscape$tick(CallbackInfo info) {
        Entity entity = this.player.getRootVehicle();
        if (MagniaMoveable.is(entity) && MagniaMoveable.wasMovedByMagnia(entity)) {
            aboveGroundTickCount = 0;
        }
    }

    @Inject(at = @At(value = "HEAD"), method = "handleInteract", cancellable = true)
    private void Enderscape$handleInteract(CallbackInfo info) {
        if (EnderscapeMobEffects.isStunned(player)) info.cancel();
    }

    @Inject(at = @At(value = "HEAD"), method = "handlePlayerInput", cancellable = true)
    private void Enderscape$handlePlayerInput(CallbackInfo info) {
        if (EnderscapeMobEffects.isStunned(player)) info.cancel();
    }

    @WrapWithCondition(method = "handlePlayerCommand", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/HasCustomInventoryScreen;openCustomInventoryScreen(Lnet/minecraft/world/entity/player/Player;)V"))
    private boolean Enderscape$cancelCustomInventory(HasCustomInventoryScreen vehicle, Player rider) {
        return !EnderscapeMobEffects.isStunned(player);
    }

    @Inject(
            method = "handleContainerClick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V", shift = At.Shift.AFTER),
            cancellable = true
    )
    private void Enderscape$cancelContainerClick(CallbackInfo info) {
        if (EnderscapeMobEffects.isStunned(player)) {
            player.containerMenu.sendAllDataToRemote();
            info.cancel();
        }
    }
}
