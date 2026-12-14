package net.bunten.enderscape.client.mixin;

import net.bunten.enderscape.client.EnderscapeEntityTintCapture;
import net.bunten.enderscape.client.manager.ClientsideEntityManager;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Applies void/stun tint to dyed armor model color (Model.renderToBuffer color int).
 * Uses LivingEntityRendererMixin capture ThreadLocals set for the same render pass.
 */
@OnlyIn(Dist.CLIENT)
@Mixin(HumanoidArmorLayer.class)
public class HumanoidArmorLayerMixin {

    @ModifyArg(
            method = "renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/Model;ILnet/minecraft/resources/ResourceLocation;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/Model;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"
            ),
            index = 4
    )
    private int Enderscape$applyVoidStunArmorTint(int color) {
        LivingEntity entity = EnderscapeEntityTintCapture.ENTITY.get();
        Float partialTicks = EnderscapeEntityTintCapture.PARTIAL.get();
        if (entity == null || partialTicks == null) {
            return color;
        }
        return ClientsideEntityManager.getTintColor(entity, partialTicks, color);
    }
}
