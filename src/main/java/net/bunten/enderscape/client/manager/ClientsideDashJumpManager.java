package net.bunten.enderscape.client.manager;

import net.bunten.enderscape.manager.DashJumpManager;
import net.bunten.enderscape.registry.EnderscapeDataComponents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public class ClientsideDashJumpManager {

    private static final Minecraft MINECRAFT = Minecraft.getInstance();

    private static final ResourceLocation JUMP_BAR_BACKGROUND_SPRITE = ResourceLocation.withDefaultNamespace("hud/jump_bar_background");
    private static final ResourceLocation JUMP_BAR_COOLDOWN_SPRITE = ResourceLocation.withDefaultNamespace("hud/jump_bar_cooldown");
    private static final ResourceLocation JUMP_BAR_PROGRESS_SPRITE = ResourceLocation.withDefaultNamespace("hud/jump_bar_progress");

    public static boolean skipRenderingDashJumpBar() {
        LocalPlayer player = MINECRAFT.player;
        return player == null
                || MINECRAFT.options.hideGui
                || player.isSpectator()
                || player.getVehicle() != null
                || DashJumpManager.dashJumpChargedDuration(player) <= 0
                || !player.isUsingItem()
                || !player.getUseItem().has(EnderscapeDataComponents.DASH_JUMP);
    }

    public static void renderDashJumpChargeBar(GuiGraphics graphics) {
        LocalPlayer player = MINECRAFT.player;
        if (player == null || skipRenderingDashJumpBar()) {
            return;
        }

        ItemStack useItem = player.getUseItem();
        int left = (MINECRAFT.getWindow().getGuiScaledWidth() - 182) / 2;
        // Match vanilla jump meter: above hotbar, clear of experience digits when hidden.
        int top = MINECRAFT.getWindow().getGuiScaledHeight() - 32;

        graphics.blitSprite(JUMP_BAR_BACKGROUND_SPRITE, left, top, 182, 5);

        if (player.getCooldowns().isOnCooldown(useItem.getItem()) || !DashJumpManager.hasFoodOrIsCreative(player)) {
            graphics.blitSprite(JUMP_BAR_COOLDOWN_SPRITE, left, top, 182, 5);
            return;
        }

        int progress = Mth.lerpDiscrete(DashJumpManager.getChargeProgress(player), 0, 182);
        if (progress > 0) {
            graphics.blitSprite(JUMP_BAR_PROGRESS_SPRITE, 182, 5, 0, 0, left, top, progress, 5);
        }
    }
}
