package net.bunten.enderscape.client.mixin;

import net.bunten.enderscape.registry.EnderscapeMobEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@OnlyIn(Dist.CLIENT)
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    @Inject(
            method = "onScroll",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;swapPaint(D)V"),
            cancellable = true
    )
    private void Enderscape$cancelHotbarScroll(long windowPointer, double xOffset, double yOffset, CallbackInfo info) {
        if (EnderscapeMobEffects.isStunned(Minecraft.getInstance().player)) info.cancel();
    }
}
