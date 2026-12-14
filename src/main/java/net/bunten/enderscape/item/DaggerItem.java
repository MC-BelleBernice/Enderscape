package net.bunten.enderscape.item;

import net.bunten.enderscape.item.component.StunAttack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class DaggerItem extends EnchantableItem {
    public DaggerItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof Player player) player.getCooldowns().addCooldown(this, 20 * 5);

        return super.finishUsingItem(stack, level, user);
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return !player.isCreative();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel server) {
            StunAttack.miss(server, player, hand);
        }
        return InteractionResultHolder.success(player.getItemInHand(hand));
    }

    // Left-click never applies stun (3.0.7): stun is right-click interactLivingEntity -> doMeleeStun -> player.attack.
    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity victim, LivingEntity attacker) {
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity mob, LivingEntity mob2) {
        stack.hurtAndBreak(1, mob2, EquipmentSlot.MAINHAND);
    }
}
