package net.bunten.enderscape.item;

import net.bunten.enderscape.registry.tag.EnderscapeItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.Level;

public class RubbleShieldItem extends ShieldItem {
    /** Matches 3.0.7 {@code Properties.useCooldown(3)} seconds (unavailable on 1.21.1 Item.Properties). */
    private static final int USE_COOLDOWN_TICKS = 20 * 3;

    public RubbleShieldItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof Player player) {
            player.getCooldowns().addCooldown(this, USE_COOLDOWN_TICKS);
        }
        return super.finishUsingItem(stack, level, user);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack stack2) {
        return stack2.is(EnderscapeItemTags.REPAIRS_RUBBLE_SHIELDS);
    }
}
