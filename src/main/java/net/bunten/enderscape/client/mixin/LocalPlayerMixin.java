package net.bunten.enderscape.client.mixin;

import com.mojang.authlib.GameProfile;
import net.bunten.enderscape.manager.EndHavenManager;
import net.bunten.enderscape.network.ServerboundRespawnFromEndHavenPayload;
import net.bunten.enderscape.registry.EnderscapeDamageTypes;
import net.bunten.enderscape.registry.EnderscapeUiSounds;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin extends AbstractClientPlayer {

    @Shadow
    public abstract boolean shouldShowDeathScreen();

    public LocalPlayerMixin(ClientLevel clientLevel, GameProfile gameProfile) {
        super(clientLevel, gameProfile);
    }

    @Inject(method = "respawn", at = @At("HEAD"))
    public void Enderscape$setSpawnFromHaven(CallbackInfo info) {
        if (EndHavenManager.promptHavenRespawnChoice(this) && !shouldShowDeathScreen()) {
            PacketDistributor.sendToServer(new ServerboundRespawnFromEndHavenPayload());
        }
    }

    @Inject(method = "tickDeath", at = @At("HEAD"))
    public void Enderscape$playVoidDeathSound(CallbackInfo info) {
        if (deathTime == 1 && getLastDamageSource() != null && getLastDamageSource().is(EnderscapeDamageTypes.OUTER_VOID) && !getAbilities().instabuild && !isSpectator()) {
            playSound(EnderscapeUiSounds.HEALTH_OUTER_VOID_DEATH, 1.0F, 1.0F);
        }
    }
}
