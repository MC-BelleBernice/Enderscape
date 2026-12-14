package net.bunten.enderscape.manager;

import net.bunten.enderscape.item.component.DashJump;
import net.bunten.enderscape.item.component.value.ContextualValue;
import net.bunten.enderscape.registry.EnderscapeDataAttachments;
import net.bunten.enderscape.registry.EnderscapeDataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class DashJumpManager {

    public static int dashJumpChargedDuration(LivingEntity entity) {
        return entity.getData(EnderscapeDataAttachments.DASH_JUMP_CHARGING_TICKS.get());
    }

    public static boolean hasFoodOrIsCreative(Player player) {
        return player.getAbilities().instabuild || player.getFoodData().getFoodLevel() > 6.0F;
    }

    public static float getChargeDuration(LivingEntity entity) {
        ItemStack useItem = entity.getUseItem();
        if (!useItem.isEmpty() && useItem.has(EnderscapeDataComponents.DASH_JUMP)) {
            ContextualValue chargeDuration = useItem.get(EnderscapeDataComponents.DASH_JUMP).charge().duration();
            return chargeDuration.calculate(entity).asFloat() * 20.0F;
        }
        return 0.0F;
    }

    public static float getChargeProgress(LivingEntity entity) {
        float value = 1.0F;
        float elapsed = dashJumpChargedDuration(entity);
        float duration = getChargeDuration(entity);

        if (duration > 0.0F) {
            if (elapsed > duration) {
                if (entity.getUseItem().get(EnderscapeDataComponents.DASH_JUMP).charge().depleteAfterCharging()) {
                    float excess = Math.min((elapsed - duration) / duration, 1.0F);
                    value = 1.0F - inOutQuart(excess) * 0.2F;
                }
            } else {
                value = outQuart(elapsed / duration);
            }
        }

        return Mth.clamp(value, 0.0F, 1.0F);
    }

    public static void tickCharging(LivingEntity entity) {
        if (entity.level().isClientSide()) {
            return;
        }
        if (entity.isUsingItem() && entity.getUseItem().has(EnderscapeDataComponents.DASH_JUMP)) {
            entity.setData(EnderscapeDataAttachments.DASH_JUMP_CHARGING_TICKS.get(), dashJumpChargedDuration(entity) + 1);
        } else {
            entity.removeData(EnderscapeDataAttachments.DASH_JUMP_CHARGING_TICKS.get());
        }
    }

    public static void tryApply(ServerPlayer player) {
        ItemStack item = player.getUseItem();
        if (player.isUsingItem() && item.has(EnderscapeDataComponents.DASH_JUMP)) {
            DashJump.apply(player.serverLevel(), player, item);
        }
    }

    private static float outQuart(float t) {
        float f = 1.0F - t;
        return 1.0F - f * f * f * f;
    }

    private static float inOutQuart(float t) {
        if (t < 0.5F) {
            return 8.0F * t * t * t * t;
        }
        float f = -2.0F * t + 2.0F;
        return 1.0F - f * f * f * f / 2.0F;
    }
}
