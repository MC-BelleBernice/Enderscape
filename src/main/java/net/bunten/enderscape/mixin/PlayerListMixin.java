package net.bunten.enderscape.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.bunten.enderscape.manager.EndHavenManager;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.21.1 {@link PlayerList#respawn} no longer calls {@code getRespawnDimension}/{@code getRespawnPosition}
 * or the old static {@code Player.findRespawnPositionAndUseSpawnBlock}. Haven redirect lives on
 * {@link EndHavenManager} via {@code PlayerRespawnPositionEvent}.
 */
@Mixin(PlayerList.class)
public class PlayerListMixin {

    @WrapOperation(
            method = "respawn",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V",
                    ordinal = 0
            )
    )
    private void Enderscape$sendEndHavenInvalidSpawnpoint(ServerGamePacketListenerImpl instance, Packet<?> packet, Operation<Void> original) {
        EndHavenManager.sendInvalidRespawnPayload(instance, packet, original);
    }

    @Inject(method = "respawn", at = @At("RETURN"))
    private void Enderscape$finishRespawn(ServerPlayer player, boolean keepAllPlayerData, Entity.RemovalReason removalReason, CallbackInfoReturnable<ServerPlayer> info) {
        EndHavenManager.clearPendingRespawn(player);
    }
}
