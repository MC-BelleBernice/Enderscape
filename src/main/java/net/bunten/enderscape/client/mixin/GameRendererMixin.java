package net.bunten.enderscape.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.bunten.enderscape.client.EnderscapeClient;
import net.bunten.enderscape.client.manager.ClientsideVoidManager;
import net.bunten.enderscape.network.ServerboundSpawnTotemParticlesPayload;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@OnlyIn(Dist.CLIENT)
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private int itemActivationTicks;

    @Unique
    private Vector3f previousTranslation = new Vector3f();

    @Unique
    private final Quaternionf previousTotemRotationY = new Quaternionf();

    @Unique
    private final Quaternionf previousTotemRotationX = new Quaternionf();

    @Unique
    private final Quaternionf previousTotemRotationZ = new Quaternionf();

    @Unique
    private static final int TOTEM_GLITCH_TIMESTAMP = 20;

    @Unique
    private static final int TOTEM_SHATTER_TIMESTAMP = 12;

    @Unique
    private float glitchTime;

    @Unique
    private final RandomSource voidedTotemRandom = RandomSource.create();

    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private double Enderscape$modifyFovInsideVoidLachryma(double original, Camera camera, float partialTick, boolean useFovSetting) {
        if (ClientsideVoidManager.cameraInVoidLachryma()) {
            float effectScale = minecraft.options.fovEffectScale().get().floatValue();
            return original * Mth.lerp(effectScale, 1.0F, 0.85714287F);
        }
        return original;
    }

    @WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0))
    private void Enderscape$changeTotemTranslation(PoseStack pose, float x, float y, float z, Operation<Void> original, GuiGraphics guiGraphics, float partialTicks) {
        glitchTime += partialTicks;
        if (EnderscapeClient.displayVoidedTotemEffect) {
            if (itemActivationTicks <= TOTEM_SHATTER_TIMESTAMP) {
                original.call(pose, 0.0F, 0.0F, -9999.0F);
                if (itemActivationTicks == TOTEM_SHATTER_TIMESTAMP && minecraft.getConnection() != null) {
                    minecraft.getConnection().send(new ServerboundSpawnTotemParticlesPayload());
                }
                return;
            }
            if (itemActivationTicks <= TOTEM_GLITCH_TIMESTAMP) {
                if (glitchTime > 0.1F) {
                    glitchTime = 0.0F;
                    original.call(pose, previousTranslation.x + Mth.nextFloat(voidedTotemRandom, -0.05F, 0.05F), previousTranslation.y + Mth.nextFloat(voidedTotemRandom, -0.025F, 0.025F), previousTranslation.z);
                } else {
                    original.call(pose, previousTranslation.x, previousTranslation.y, previousTranslation.z);
                }
                return;
            }
        }
        original.call(pose, x, y, z);
        previousTranslation.set(x, y, z);
    }

    @WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V", ordinal = 0))
    private void Enderscape$changeTotemRotationY(PoseStack pose, Quaternionf rotation, Operation<Void> original) {
        boolean voided = EnderscapeClient.displayVoidedTotemEffect && itemActivationTicks <= TOTEM_GLITCH_TIMESTAMP;
        if (!voided) previousTotemRotationY.set(rotation);
        original.call(pose, voided ? previousTotemRotationY : rotation);
    }

    @WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V", ordinal = 1))
    private void Enderscape$changeTotemRotationX(PoseStack pose, Quaternionf rotation, Operation<Void> original) {
        boolean voided = EnderscapeClient.displayVoidedTotemEffect && itemActivationTicks <= TOTEM_GLITCH_TIMESTAMP;
        if (!voided) previousTotemRotationX.set(rotation);
        original.call(pose, voided ? previousTotemRotationX : rotation);
    }

    @WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V", ordinal = 2))
    private void Enderscape$changeTotemRotationZ(PoseStack pose, Quaternionf rotation, Operation<Void> original) {
        boolean voided = EnderscapeClient.displayVoidedTotemEffect && itemActivationTicks <= TOTEM_GLITCH_TIMESTAMP;
        if (!voided) previousTotemRotationZ.set(rotation);
        original.call(pose, voided ? previousTotemRotationZ : rotation);
    }
}
