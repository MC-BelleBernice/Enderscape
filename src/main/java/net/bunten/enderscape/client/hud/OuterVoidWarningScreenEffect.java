package net.bunten.enderscape.client.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.client.manager.ClientsideVariables;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class OuterVoidWarningScreenEffect extends HudElement {

    public static final ResourceLocation OUTER_VOID_WARNING_VIGNETTE = Enderscape.id("textures/misc/outer_void_warning_vignette.png");

    private static final float WARNING_RED = 0x29 / 255.0F;
    private static final float WARNING_GREEN = 0x10 / 255.0F;
    private static final float WARNING_BLUE = 0x35 / 255.0F;

    private float alpha = 0, previousAlpha = 0;

    public OuterVoidWarningScreenEffect() {
        super(Enderscape.id("outer_void_warning_screen"), RenderPhase.BEFORE_HUD);
    }

    @Override
    public void render(GuiGraphics graphics, DeltaTracker tracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.player.isSpectator() || alpha <= 0.0F) {
            return;
        }

        graphics.pose().pushPose();

        float lerpedAlpha = Mth.lerp(tracker.getGameTimeDeltaPartialTick(false), previousAlpha, alpha);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO
        );

        graphics.setColor(WARNING_RED * lerpedAlpha, WARNING_GREEN * lerpedAlpha, WARNING_BLUE * lerpedAlpha, 1.0F);
        graphics.blit(OUTER_VOID_WARNING_VIGNETTE, 0, 0, 0, 0, graphics.guiWidth(), graphics.guiHeight(), 64, 64);

        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();

        graphics.pose().popPose();
    }

    @Override
    public void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientsideVariables variables = ClientsideVariables.INSTANCE;

        if (minecraft.player == null || minecraft.level == null) {
            reset();
            return;
        }

        if (minecraft.isPaused() || variables.outerVoidIntensity <= 0.0F && alpha <= 0.0F) {
            return;
        }

        previousAlpha = alpha;
        variables.outerVoidIntensity = Mth.lerp(0.1F, variables.outerVoidIntensity, 0.0F);
        alpha = Mth.clamp(variables.outerVoidIntensity, 0.0F, 1.0F);
    }

    @Override
    public void reset() {
        alpha = 0.0F;
        previousAlpha = 0.0F;
        ClientsideVariables.INSTANCE.outerVoidIntensity = 0.0F;
    }
}
