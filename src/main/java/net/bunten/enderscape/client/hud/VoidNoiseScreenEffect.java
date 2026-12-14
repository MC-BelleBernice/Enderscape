package net.bunten.enderscape.client.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.client.EnderscapeClient;
import net.bunten.enderscape.client.sound.VoidedLoopSoundInstance;
import net.bunten.enderscape.manager.VoidManager;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public class VoidNoiseScreenEffect extends HudElement {

    public static final ResourceLocation VOID_VIGNETTE_INVERTED = Enderscape.id("textures/misc/void_vignette_inverted.png");
    public static final ResourceLocation VOID_NOISE_OVERLAY_INVERTED = Enderscape.id("overlay/void_noise_overlay_inverted");

    private static final int NOISE_TILE = 64;

    private float alpha = 0, previousAlpha = 0;

    public Optional<VoidedLoopSoundInstance> soundInstance = Optional.empty();

    public VoidNoiseScreenEffect() {
        super(Enderscape.id("void_noise_screen"), RenderPhase.BEFORE_HUD);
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
                GlStateManager.SourceFactor.ZERO,
                GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO
        );

        graphics.setColor(lerpedAlpha, lerpedAlpha, lerpedAlpha, 1.0F);
        graphics.blit(VOID_VIGNETTE_INVERTED, 0, 0, 0, 0, graphics.guiWidth(), graphics.guiHeight(), 64, 64);

        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        for (int x = 0; x < width; x += NOISE_TILE) {
            for (int y = 0; y < height; y += NOISE_TILE) {
                int tileWidth = Math.min(NOISE_TILE, width - x);
                int tileHeight = Math.min(NOISE_TILE, height - y);
                graphics.blitSprite(VOID_NOISE_OVERLAY_INVERTED, NOISE_TILE, NOISE_TILE, 0, 0, x, y, tileWidth, tileHeight);
            }
        }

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

        if (minecraft.player == null || minecraft.level == null) {
            reset();
            return;
        }

        if (minecraft.isPaused()) {
            return;
        }

        previousAlpha = alpha;

        float stareTicksPercentage = EnderscapeClient.stareTicks > 0
                ? EnderscapeClient.stareTicks / (float) EnderscapeClient.MAX_STARE_STICKS
                : 0.0F;
        float voidTicksPercentage = VoidManager.hasVoidTicks(minecraft.player)
                ? VoidManager.getVoidTicksPercentage(minecraft.player)
                : 0.0F;
        float target = Math.min(stareTicksPercentage, 0.65F) + voidTicksPercentage;

        float clampedTarget = Mth.clamp(target, 0.0F, 1.0F);
        alpha = Mth.clamp(Mth.lerp(0.5F, alpha, clampedTarget), 0.0F, 1.0F);

        soundInstance.filter(minecraft.getSoundManager()::isActive).ifPresentOrElse(
                instance -> instance.setTarget(target),
                () -> {
                    if (target > 0.0F) {
                        soundInstance = Optional.of(new VoidedLoopSoundInstance(minecraft, target, instance -> {
                            soundInstance = Optional.empty();
                            instance.remove();
                        }));
                        minecraft.getSoundManager().play(soundInstance.get());
                    }
                }
        );
    }

    @Override
    public void reset() {
        alpha = 0.0F;
        previousAlpha = 0.0F;
        soundInstance.ifPresent(VoidedLoopSoundInstance::onRemove);
        soundInstance = Optional.empty();
    }
}
