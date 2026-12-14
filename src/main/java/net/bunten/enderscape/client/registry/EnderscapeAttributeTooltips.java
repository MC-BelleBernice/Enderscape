package net.bunten.enderscape.client.registry;

import com.google.common.collect.Multimap;
import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.registry.EnderscapeAttributes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddAttributeTooltipsEvent;
import net.neoforged.neoforge.client.event.GatherSkippedAttributeTooltipsEvent;
import net.neoforged.neoforge.common.util.AttributeTooltipContext;
import net.neoforged.neoforge.common.util.AttributeUtil;
import org.jetbrains.annotations.Nullable;

/**
 * NeoForge 1.21.1 replacement for Fabric 3.0.7 {@code ItemAttributeModifiers.Display.Default} mixin.
 * That Display API does not exist here; AttributeUtil + these events are the tooltip path.
 * Shows base backstab as attack damage + backstab total (same as 3.0.7).
 */
@EventBusSubscriber(modid = Enderscape.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class EnderscapeAttributeTooltips {

    @SubscribeEvent
    public static void skipDefaultBackstabTooltip(GatherSkippedAttributeTooltipsEvent event) {
        if (findBaseBackstabModifier(event.getStack()) != null) {
            event.skipId(EnderscapeAttributes.BASE_BACKSTAB_DAMAGE_ID);
        }
    }

    @SubscribeEvent
    public static void addCombinedBackstabTooltip(AddAttributeTooltipsEvent event) {
        if (!event.shouldShow()) {
            return;
        }

        ItemStack stack = event.getStack();
        AttributeModifier backstabModifier = findBaseBackstabModifier(stack);
        if (backstabModifier == null) {
            return;
        }

        AttributeTooltipContext ctx = event.getContext();
        Player player = ctx.player();
        double cachedAttackDamage = findCachedBaseAttackDamage(stack, player);
        double entityBackstabBase = player != null ? player.getAttributeBaseValue(EnderscapeAttributes.BACKSTAB_DAMAGE) : 0.0;
        double total = backstabModifier.amount() + entityBackstabBase + cachedAttackDamage;

        MutableComponent text = EnderscapeAttributes.BACKSTAB_DAMAGE.value()
                .toBaseComponent(total, entityBackstabBase, false, ctx.flag());
        event.addTooltipLines(Component.literal(" ").append(text).withStyle(ChatFormatting.DARK_GREEN));
    }

    @Nullable
    private static AttributeModifier findBaseBackstabModifier(ItemStack stack) {
        for (EquipmentSlotGroup group : EquipmentSlotGroup.values()) {
            Multimap<Holder<Attribute>, AttributeModifier> modifiers = AttributeUtil.getSortedModifiers(stack, group);
            for (AttributeModifier modifier : modifiers.get(EnderscapeAttributes.BACKSTAB_DAMAGE)) {
                if (modifier.is(EnderscapeAttributes.BASE_BACKSTAB_DAMAGE_ID)) {
                    return modifier;
                }
            }
        }
        return null;
    }

    private static double findCachedBaseAttackDamage(ItemStack stack, @Nullable Player player) {
        for (EquipmentSlotGroup group : EquipmentSlotGroup.values()) {
            Multimap<Holder<Attribute>, AttributeModifier> modifiers = AttributeUtil.getSortedModifiers(stack, group);
            for (AttributeModifier modifier : modifiers.get(Attributes.ATTACK_DAMAGE)) {
                if (modifier.is(Item.BASE_ATTACK_DAMAGE_ID)) {
                    return modifier.amount() + (player != null ? player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) : 0.0);
                }
            }
        }
        return 0.0;
    }
}
