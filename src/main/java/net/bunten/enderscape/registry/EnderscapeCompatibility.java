package net.bunten.enderscape.registry;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.EnderscapeConfig;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

@EventBusSubscriber(modid = Enderscape.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class EnderscapeCompatibility {

    private static final EnderscapeConfig CONFIG = EnderscapeConfig.getInstance();

    static {
        registerAliases();
    }

    private static void addLootTableInjection(boolean allowed, ResourceKey<LootTable> original, ResourceKey<LootTable> injection, ResourceKey<LootTable> key, LootTable.Builder builder) {
        if (allowed && key.equals(original)) {
            builder.withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1.0F)).add(NestedLootTable.lootTableReference(injection).setWeight(1)));
        }
    }

    private static void registerAliases() {
        // Builtin registry aliases (same lifecycle as Fabric BuiltInRegistries.addAlias).
        BuiltInRegistries.DATA_COMPONENT_TYPE.addAlias(Enderscape.id("current_nebulite_fuel"), Enderscape.id("current_fuel"));

        BuiltInRegistries.ENTITY_TYPE.addAlias(Enderscape.id("driftlet"), Enderscape.id("drifter"));

        blockAndItemAlias("celestial_path_block", "celestial_path");
        blockAndItemAlias("corrupt_path_block", "corrupt_path");

        blockAndItemAlias("murublight_shelf", "murublight_bracket");
    }

    /**
     * Datapack registries (biome / enchantment) are rebuilt per world load and clear aliases on reload.
     * NeoForge has no Fabric DynamicRegistrySetupCallback; TagsUpdatedEvent is the safe point where
     * {@link RegistryAccess} is available on both sides and {@link Registry#addAlias} applies via IRegistryExtension.
     */
    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        registerDatapackAliases(event.getRegistryAccess());
    }

    private static void registerDatapackAliases(RegistryAccess access) {
        datapackRegistryAlias(access, Registries.BIOME, "magnia_crags", EnderscapeBiomes.MAGNIA_FIELDS.location());
        datapackRegistryAlias(access, Registries.ENCHANTMENT, "lightspeed", EnderscapeEnchantments.RESONANCE.location());
    }

    private static <T> void datapackRegistryAlias(RegistryAccess access, ResourceKey<Registry<T>> registryKey, String oldName, ResourceLocation newId) {
        access.registry(registryKey).ifPresent(registry ->
                registry.addAlias(Enderscape.id(oldName), newId));
    }

    private static void blockAndItemAlias(String previous, String current) {
        BuiltInRegistries.BLOCK.addAlias(Enderscape.id(previous), Enderscape.id(current));
        BuiltInRegistries.ITEM.addAlias(Enderscape.id(previous), Enderscape.id(current));
    }
}
