package net.bunten.enderscape.registry;

import net.bunten.enderscape.Enderscape;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.Optional;

/**
 * 1.21.1 port of Fabric 3.0.7 {@code EnderscapeTrialSpawnerConfigs}.
 * <p>
 * 1.21.2+ registers these as a datapack registry; here configs are plain
 * {@link TrialSpawnerConfig} records. Structure NBTs already embed inline configs;
 * creative-placed spawners get {@link #END_CITY_NORMAL} via {@code TrialSpawnerBlockEntityMixin}.
 */
public final class EnderscapeTrialSpawnerConfigs {

    public static final TrialSpawnerConfig END_CITY_NORMAL = new TrialSpawnerConfig(
            4,
            18.0F,
            4.0F,
            2.0F,
            1.5F,
            20,
            SimpleWeightedRandomList.<SpawnData>builder()
                    .add(spawnData(ResourceLocation.withDefaultNamespace("endermite")), 4)
                    .add(spawnData(Enderscape.id("rubblemite")), 1)
                    .build(),
            SimpleWeightedRandomList.<ResourceKey<LootTable>>builder()
                    .add(EnderscapeLootTables.END_CITY_SPAWNER_KEY, 2)
                    .add(EnderscapeLootTables.END_CITY_SPAWNER_BASIC, 1)
                    .build(),
            BuiltInLootTables.SPAWNER_TRIAL_ITEMS_TO_DROP_WHEN_OMINOUS
    );

    public static final TrialSpawnerConfig END_CITY_SHIP_NORMAL = new TrialSpawnerConfig(
            4,
            18.0F,
            4.0F,
            2.0F,
            1.5F,
            10,
            SimpleWeightedRandomList.<SpawnData>builder()
                    .add(spawnData(ResourceLocation.withDefaultNamespace("endermite")), 2)
                    .add(spawnData(Enderscape.id("rubblemite")), 1)
                    .build(),
            SimpleWeightedRandomList.<ResourceKey<LootTable>>builder()
                    .add(EnderscapeLootTables.END_CITY_SPAWNER_KEY)
                    .build(),
            BuiltInLootTables.SPAWNER_TRIAL_ITEMS_TO_DROP_WHEN_OMINOUS
    );

    /** Ominous configs are unused for end trial spawners ({@code applyOminous} is cancelled). */
    public static final TrialSpawnerConfig END_CITY_OMINOUS = TrialSpawnerConfig.DEFAULT;
    public static final TrialSpawnerConfig END_CITY_SHIP_OMINOUS = TrialSpawnerConfig.DEFAULT;

    private EnderscapeTrialSpawnerConfigs() {
    }

    private static SpawnData spawnData(ResourceLocation entityId) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", entityId.toString());
        return new SpawnData(tag, Optional.empty(), Optional.empty());
    }
}

