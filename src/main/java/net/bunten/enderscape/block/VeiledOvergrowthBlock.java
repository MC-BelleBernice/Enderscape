package net.bunten.enderscape.block;

import com.mojang.serialization.MapCodec;
import net.bunten.enderscape.block.properties.DirectionSet;
import net.bunten.enderscape.registry.EnderscapeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class VeiledOvergrowthBlock extends AbstractOvergrowthBlock {

    public static final MapCodec<VeiledOvergrowthBlock> CODEC = simpleCodec(VeiledOvergrowthBlock::new);

    private static final UniformInt MAXIMUM_VEGETATION_GENERATED = UniformInt.of(2, 4);
    private static final UniformInt BONE_MEAL_VEGETATION_RADIUS = UniformInt.of(2, 4);

    public VeiledOvergrowthBlock(Properties settings) {
        super(true, Blocks.END_STONE, null, null, false, DirectionSet.create().up(), settings);

        horizontalBonemealRange = 4;
    }

    @Override
    protected MapCodec<VeiledOvergrowthBlock> codec() {
        return CODEC;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos origin, BlockState state) {
        super.performBonemeal(level, random, origin, state);
        generateVegetation(level, random, origin);
    }

    public static void generateVegetation(WorldGenLevel level, RandomSource random, BlockPos origin) {
        int generated = 0;

        int maximum = MAXIMUM_VEGETATION_GENERATED.sample(random);
        int radius = BONE_MEAL_VEGETATION_RADIUS.sample(random);

        for (BlockPos pos : BlockPos.randomInCube(random, 15, origin, radius)) {
            if (generated >= maximum) break;

            BlockState plant = EnderscapeBlocks.VEILED_OVERGROWTH_BONEMEAL_PROVIDER.get().getState(random, pos);

            if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).is(EnderscapeBlocks.VEILED_END_STONE.get())) {
                level.setBlock(pos, plant, 2);
                generated++;
            }
        }
    }
}
