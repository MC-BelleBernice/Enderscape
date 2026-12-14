package net.bunten.enderscape.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.bunten.enderscape.client.EnderscapeEntityTintCapture;
import net.bunten.enderscape.client.manager.ClientsideEntityManager;
import net.bunten.enderscape.registry.EnderscapeMobEffects;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@OnlyIn(Dist.CLIENT)
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {

    @Inject(method = "isShaking", at = @At("HEAD"), cancellable = true)
    private void Enderscape$isShaking(LivingEntity entity, CallbackInfoReturnable<Boolean> info) {
        if (EnderscapeMobEffects.isStunned(entity)) {
            info.setReturnValue(true);
        }
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD")
    )
    private void Enderscape$captureTintContext(
            LivingEntity entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        EnderscapeEntityTintCapture.ENTITY.set(entity);
        EnderscapeEntityTintCapture.PARTIAL.set(partialTicks);
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN")
    )
    private void Enderscape$clearTintContext(
            LivingEntity entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        EnderscapeEntityTintCapture.ENTITY.remove();
        EnderscapeEntityTintCapture.PARTIAL.remove();
    }

    @ModifyArg(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"
            ),
            index = 4
    )
    private int Enderscape$applyVoidStunTint(int color) {
        LivingEntity entity = EnderscapeEntityTintCapture.ENTITY.get();
        Float partialTicks = EnderscapeEntityTintCapture.PARTIAL.get();
        if (entity == null || partialTicks == null) {
            return color;
        }
        return ClientsideEntityManager.getTintColor(entity, partialTicks, color);
    }
}
