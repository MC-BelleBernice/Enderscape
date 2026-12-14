package net.bunten.enderscape.client.mixin;

import net.bunten.enderscape.client.manager.ClientsideDashJumpManager;
import net.bunten.enderscape.client.manager.ClientsideVariables;
import net.bunten.enderscape.client.manager.ClientsideVoidManager;
import net.bunten.enderscape.manager.VoidManager;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Vector2i;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@OnlyIn(Dist.CLIENT)
@Mixin(Gui.class)
public abstract class GuiMixin {

    @Unique
    private static final ResourceLocation VEHICLE_CONTAINER_HEART = ResourceLocation.withDefaultNamespace("hud/heart/container_vehicle");

    @Shadow
    @Nullable
    protected abstract LivingEntity getPlayerVehicleWithHealth();

    @Shadow
    protected abstract int getVehicleMaxHearts(@Nullable LivingEntity vehicle);

    @Shadow
    @Nullable
    protected abstract Player getCameraPlayer();

    @Shadow
    private long lastHealthTime;

    @Shadow
    private long healthBlinkTime;

    @Shadow
    private int tickCount;

    @Unique
    private final ClientsideVariables variables = ClientsideVariables.INSTANCE;

    @Unique
    private float lastVoidHealth;

    @Inject(method = "renderJumpMeter", at = @At("HEAD"), cancellable = true)
    private void Enderscape$renderDashJumpChargeBar(PlayerRideableJumping jumping, GuiGraphics graphics, int x, CallbackInfo info) {
        if (!ClientsideDashJumpManager.skipRenderingDashJumpBar()) {
            ClientsideDashJumpManager.renderDashJumpChargeBar(graphics);
            info.cancel();
        }
    }

  /*
   * On foot, vanilla never calls renderJumpMeter; Fabric 3.0.7 hooks ContextualBar instead.
   * Draw the dash charge bar above the hotbar when charging a dash-jump item.
   */
    @Inject(method = "renderHotbarAndDecorations", at = @At("TAIL"))
    private void Enderscape$renderDashJumpChargeBarAboveHotbar(GuiGraphics graphics, DeltaTracker delta, CallbackInfo info) {
        if (!ClientsideDashJumpManager.skipRenderingDashJumpBar()) {
            ClientsideDashJumpManager.renderDashJumpChargeBar(graphics);
        }
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void Enderscape$hideExperienceBarForDashJump(GuiGraphics graphics, int x, CallbackInfo info) {
        if (!ClientsideDashJumpManager.skipRenderingDashJumpBar()) {
            info.cancel();
        }
    }

    @Inject(method = "renderExperienceLevel", at = @At("HEAD"), cancellable = true)
    private void Enderscape$hideExperienceLevelForDashJump(GuiGraphics graphics, net.minecraft.client.DeltaTracker delta, CallbackInfo info) {
        if (!ClientsideDashJumpManager.skipRenderingDashJumpBar()) {
            info.cancel();
        }
    }

    @Inject(method = "renderHeart", at = @At("TAIL"))
    private void Enderscape$copyPlayerHeartPoints(GuiGraphics graphics, Gui.HeartType type, int x, int y, boolean hardcore, boolean blinking, boolean half, CallbackInfo info) {
        if (type == Gui.HeartType.CONTAINER) {
            variables.playerHearts.add(new Vector2i(x, y));
        }
    }

    @ModifyArgs(method = "renderVehicleHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V", ordinal = 0))
    private void Enderscape$copyVehicleHeartPoints(Args args) {
        if (VEHICLE_CONTAINER_HEART.equals(args.get(0))) {
            variables.vehicleHearts.add(new Vector2i((int) args.get(1), (int) args.get(2)));
        }
    }

    @Inject(method = "tick()V", at = @At("TAIL"))
    private void Enderscape$setLastVoidHealth(CallbackInfo ci) {
        Player player = getCameraPlayer();

        if (player != null) {
            float current = VoidManager.getVoidedHealth(player);

            if (current != lastVoidHealth) {
                lastHealthTime = Util.getMillis();
                healthBlinkTime = tickCount + (current < lastVoidHealth ? 20 : 10);
            }

            lastVoidHealth = current;
        }
    }

    @Inject(method = "renderHearts", at = @At("HEAD"))
    private void Enderscape$clearPlayerHeartPoints(GuiGraphics graphics, Player player, int x, int y, int height, int offsetHeartIndex, float maxHealth, int currentHealth, int displayHealth, int absorptionAmount, boolean renderHighlight, CallbackInfo info) {
        variables.playerHearts.clear();
    }

    @Inject(method = "renderHearts", at = @At("TAIL"))
    private void Enderscape$renderPlayerVoidedHealth(GuiGraphics graphics, Player player, int x, int y, int height, int offsetHeartIndex, float maxHealth, int currentHealth, int displayHealth, int absorptionAmount, boolean renderHighlight, CallbackInfo info) {
        if (player != null) {
            boolean hardcore = player.level().getLevelData().isHardcore();

            ClientsideVoidManager.renderVoidedHealthOverlay(graphics, player, variables.playerHearts, false, hardcore, renderHighlight);
            ClientsideVoidManager.renderOuterVoidWarningOverlay(graphics, player, variables.playerHearts, maxHealth * 2, false, variables.playerOuterVoidWarning);
        }
    }

    @Inject(method = "renderVehicleHealth", at = @At("HEAD"))
    private void Enderscape$clearVehicleHeartPoints(GuiGraphics graphics, CallbackInfo info) {
        variables.vehicleHearts.clear();
    }

    @Inject(method = "renderVehicleHealth", at = @At("TAIL"))
    private void Enderscape$renderVehicleVoidedHealth(GuiGraphics graphics, CallbackInfo info) {
        LivingEntity vehicle = getPlayerVehicleWithHealth();

        if (vehicle != null) {
            ClientsideVoidManager.renderVoidedHealthOverlay(graphics, vehicle, variables.vehicleHearts, true, false, false);
            ClientsideVoidManager.renderOuterVoidWarningOverlay(graphics, vehicle, variables.vehicleHearts, getVehicleMaxHearts(vehicle) * 2, true, variables.vehicleOuterVoidWarning);
        }
    }
}
