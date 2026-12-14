package net.bunten.enderscape.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.valueproviders.FloatProvider;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

public record VoidLakeConfig(
        BlockStateProvider fluid,
        BlockStateProvider barrier,
        IntProvider size,
        IntProvider barrierRadius,
        IntProvider barrierPillarHeight,
        FloatProvider barrierPlacementChance
) implements FeatureConfiguration {
    public static final Codec<VoidLakeConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockStateProvider.CODEC.fieldOf("fluid").forGetter(VoidLakeConfig::fluid),
            BlockStateProvider.CODEC.fieldOf("barrier").forGetter(VoidLakeConfig::barrier),
            IntProvider.CODEC.fieldOf("size").forGetter(VoidLakeConfig::size),
            IntProvider.CODEC.fieldOf("barrier_radius").forGetter(VoidLakeConfig::barrierRadius),
            IntProvider.CODEC.fieldOf("barrier_pillar_height").forGetter(VoidLakeConfig::barrierPillarHeight),
            FloatProvider.CODEC.fieldOf("barrier_placement_chance").forGetter(VoidLakeConfig::barrierPlacementChance)
    ).apply(instance, VoidLakeConfig::new));
}
