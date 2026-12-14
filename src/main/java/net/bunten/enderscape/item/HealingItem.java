package net.bunten.enderscape.item;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.manager.VoidManager;
import net.bunten.enderscape.mixin.ItemCooldownsAccessor;
import net.bunten.enderscape.registry.EnderscapeUiSounds;
import net.minecraft.core.Holder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public class HealingItem extends Item {
    /** Matches 3.0.7 {@code Properties.useCooldown(0.25F)} seconds (unavailable on 1.21.1 Item.Properties). */
    private static final int USE_COOLDOWN_TICKS = 5;

    public HealingItem(Properties settings) {
        super(settings.stacksTo(1).rarity(Rarity.EPIC).attributes(ItemAttributeModifiers.builder().add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Enderscape.id("healing_attack_damage"), 999, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build()));
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        applyEffects(target);
        player.getCooldowns().addCooldown(this, USE_COOLDOWN_TICKS);
        return InteractionResult.SUCCESS;
    }

    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!player.getCooldowns().isOnCooldown(stack.getItem())) {
            applyEffects(player);
            // Re-apply after applyEffects clears all cooldowns (1.21.1 stand-in for useCooldown(0.25F)).
            player.getCooldowns().addCooldown(this, USE_COOLDOWN_TICKS);
            return InteractionResultHolder.success(stack);
        }

        return InteractionResultHolder.pass(stack);
    }

    private static void applyEffects(LivingEntity entity) {
        if (VoidManager.hasVoidedHealth(entity)) {
            VoidManager.setVoidedHealth(entity, 0.0F);
            entity.playSound(EnderscapeUiSounds.HEALTH_VOID_PURIFY, 1.0F, 1.0F);
        }

        if (entity instanceof Player player) {
            player.getFoodData().eat(5000, 5000);
            ((ItemCooldownsAccessor) player.getCooldowns()).getCooldowns().clear();
        }

        entity.heal(5000);
        entity.extinguishFire();
        entity.setTicksFrozen(0);

        VoidManager.modifyVoidTicks(entity, value -> 0);
        VoidManager.modifyVoidTickDownDelay(entity, value -> 0);

        List<Holder<MobEffect>> toRemove = new ArrayList<>();
        entity.getActiveEffects().forEach(instance -> {
            if (instance.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                toRemove.add(instance.getEffect());
            }
        });
        toRemove.forEach(entity::removeEffect);
    }
}