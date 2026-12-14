package net.bunten.enderscape.client.mixin;

import net.bunten.enderscape.EnderscapeConfig;
import net.bunten.enderscape.client.entity.EndermanEyesLayer;
import net.minecraft.client.model.EndermanModel;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.monster.EnderMan;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@OnlyIn(Dist.CLIENT)
@Mixin(EndermanRenderer.class)
public abstract class EndermanRendererMixin extends MobRenderer<EnderMan, EndermanModel<EnderMan>> {

    public EndermanRendererMixin(EntityRendererProvider.Context context, EndermanModel<EnderMan> model, float shadow) {
        super(context, model, shadow);
    }

    @ModifyArg(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EndermanRenderer;addLayer(Lnet/minecraft/client/renderer/entity/layers/RenderLayer;)Z",
                    ordinal = 0
            )
    )
    private RenderLayer<EnderMan, EndermanModel<EnderMan>> Enderscape$changeEyesLayer(RenderLayer<EnderMan, EndermanModel<EnderMan>> original) {
        if (EnderscapeConfig.getInstance().endermanLightSensitiveEyes) {
            return new EndermanEyesLayer(this);
        }
        return original;
    }
}
