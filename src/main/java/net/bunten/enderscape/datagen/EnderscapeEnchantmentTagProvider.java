package net.bunten.enderscape.datagen;

import net.bunten.enderscape.Enderscape;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.tags.EnchantmentTagsProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import static net.bunten.enderscape.registry.EnderscapeEnchantments.*;
import static net.bunten.enderscape.registry.tag.EnderscapeEnchantmentTags.PREVENTS_DRIFTER_STOMP_DAMAGE;
import static net.minecraft.tags.EnchantmentTags.*;
import static net.minecraft.world.item.enchantment.Enchantments.FEATHER_FALLING;

public class EnderscapeEnchantmentTagProvider extends EnchantmentTagsProvider {

    public EnderscapeEnchantmentTagProvider(GatherDataEvent event) {
        super(event.getGenerator().getPackOutput(), event.getLookupProvider(), Enderscape.MOD_ID, event.getExistingFileHelper());
    }

    @Override
    protected void addTags(HolderLookup.Provider lookup) {
        tag(PREVENTS_DRIFTER_STOMP_DAMAGE).add(FEATHER_FALLING);

        tag(TOOLTIP_ORDER).add(
                REBOUND,
                TRANSDIMENSIONAL,
                BUNDLING,
                STUN_BURST,
                RESONANCE
        );
        tag(IN_ENCHANTING_TABLE).add(BUNDLING, RESONANCE, STUN_BURST);
        tag(NON_TREASURE).add(BUNDLING, RESONANCE, STUN_BURST);
        tag(TREASURE).add(REBOUND, TRANSDIMENSIONAL);
    }
}