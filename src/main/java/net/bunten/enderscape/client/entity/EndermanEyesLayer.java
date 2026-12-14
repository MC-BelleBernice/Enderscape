package net.bunten.enderscape.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.bunten.enderscape.Enderscape;
import net.minecraft.client.model.EndermanModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.EnderMan;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class EndermanEyesLayer extends RenderLayer<EnderMan, EndermanModel<EnderMan>> {

    private static final RenderType DARK = RenderType.eyes(Enderscape.id("textures/entity/enderman/enderman_eyes_dark.png"));
    private static final RenderType BRIGHT = RenderType.eyes(Enderscape.id("textures/entity/enderman/enderman_eyes_bright.png"));

    public EndermanEyesLayer(RenderLayerParent<EnderMan, EndermanModel<EnderMan>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource source, int packedLight, EnderMan mob, float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        float brightness = brightness(packedLight);
        getParentModel().renderToBuffer(pose, source.getBuffer(DARK), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) ((1.0F - brightness) * 255.0F), 255, 255, 255));
        getParentModel().renderToBuffer(pose, source.getBuffer(BRIGHT), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (brightness * 255.0F), 255, 255, 255));
    }

    private static float brightness(int packedLight) {
        int block = LightTexture.block(packedLight);
        int sky = LightTexture.sky(packedLight);
        return Mth.clamp(Math.max(block, sky) / 15.0F, 0.0F, 1.0F);
    }
}
