package net.bunten.enderscape.registry;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.EnderscapeConfig;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;

@EventBusSubscriber(modid = Enderscape.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class EnderscapeVanillaCompat {

    @SubscribeEvent
    public static void onUseTotem(LivingUseTotemEvent event) {
        event.getEntity().addEffect(new MobEffectInstance(EnderscapeMobEffects.VOID_RESISTANCE, 10 * 20));
    }

    @SubscribeEvent
    public static void onLootTableLoad(LootTableLoadEvent event) {
        if (!EnderscapeConfig.getInstance().supplementVanillaStrongholdLibraryLoot) {
            return;
        }
        if (!BuiltInLootTables.STRONGHOLD_LIBRARY.location().equals(event.getName())) {
            return;
        }
        event.getTable().addPool(
                LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1))
                        .add(NestedLootTable.lootTableReference(EnderscapeLootTables.STRONGHOLD_LIBRARY_CHEST_SUPPLEMENTS))
                        .build()
        );
    }
}
