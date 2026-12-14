package net.bunten.enderscape.feature;

import com.google.common.base.Predicate;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;

import java.util.ArrayList;
import java.util.List;

public class VoidLakeFeature extends Feature<VoidLakeConfig> {

    private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();

    public VoidLakeFeature(Codec<VoidLakeConfig> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<VoidLakeConfig> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        VoidLakeConfig config = context.config();

        if (origin.getY() <= level.getMinBuildHeight() + 4) {
            return false;
        }

        BlockPos newOrigin = origin.offset(-8, -4, -8);
        boolean[] grid = makeGrid(random, config);

        if (!canPlace(origin, level, random, config, grid)) {
            return false;
        }
        placeFluidOrAir(newOrigin, level, random, config, grid);
        placeBarrier(newOrigin, level, random, config, grid);
        return true;
    }

    private boolean[] makeGrid(RandomSource random, VoidLakeConfig config) {
        boolean[] grid = new boolean[2048];
        int size = config.size().sample(random);

        for (int i = 0; i < size; i++) {
            double xr = random.nextDouble() * 6.0 + 3.0;
            double yr = random.nextDouble() * 4.0 + 2.0;
            double zr = random.nextDouble() * 6.0 + 3.0;
            double xp = random.nextDouble() * (16.0 - xr - 2.0) + 1.0 + xr / 2.0;
            double yp = random.nextDouble() * (8.0 - yr - 4.0) + 2.0 + yr / 2.0;
            double zp = random.nextDouble() * (16.0 - zr - 2.0) + 1.0 + zr / 2.0;

            for (int x = 1; x < 15; x++) {
                for (int z = 1; z < 15; z++) {
                    for (int y = 1; y < 7; y++) {
                        double xd = (x - xp) / (xr / 2.0);
                        double yd = (y - yp) / (yr / 2.0);
                        double zd = (z - zp) / (zr / 2.0);
                        if (xd * xd + yd * yd + zd * zd < 1.0) {
                            grid[(x * 16 + z) * 8 + y] = true;
                        }
                    }
                }
            }
        }
        return grid;
    }

    private boolean canPlace(BlockPos origin, WorldGenLevel level, RandomSource random, VoidLakeConfig config, boolean[] grid) {
        BlockState fluid = config.fluid().getState(random, origin);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 8; y++) {
                    boolean check = !grid[(x * 16 + z) * 8 + y] && (
                            x < 15 && grid[((x + 1) * 16 + z) * 8 + y]
                                    || x > 0 && grid[((x - 1) * 16 + z) * 8 + y]
                                    || z < 15 && grid[(x * 16 + z + 1) * 8 + y]
                                    || z > 0 && grid[(x * 16 + (z - 1)) * 8 + y]
                                    || y < 7 && grid[(x * 16 + z) * 8 + y + 1]
                                    || y > 0 && grid[(x * 16 + z) * 8 + (y - 1)]
                    );
                    if (check) {
                        BlockState state = level.getBlockState(origin.offset(x, y, z));
                        if (y >= 4 && state.liquid()) {
                            return false;
                        }
                        if (y < 4 && !state.isSolid() && state != fluid) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    private void placeFluidOrAir(BlockPos origin, WorldGenLevel level, RandomSource random, VoidLakeConfig config, boolean[] grid) {
        BlockState fluid = config.fluid().getState(random, origin);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 8; y++) {
                    if (!grid[(x * 16 + z) * 8 + y]) {
                        continue;
                    }
                    BlockPos placePos = origin.offset(x, y, z);
                    if (!canReplaceBlock(level.getBlockState(placePos))) {
                        continue;
                    }
                    boolean placeAir = y >= 4;
                    level.setBlock(placePos, placeAir ? AIR : fluid, 2);
                    if (placeAir) {
                        level.scheduleTick(placePos, AIR.getBlock(), 0);
                        markAboveForPostProcessing(level, placePos);
                    }
                }
            }
        }
    }

    private void placeBarrier(BlockPos origin, WorldGenLevel level, RandomSource random, VoidLakeConfig config, boolean[] grid) {
        List<BarrierPart> parts = new ArrayList<>();

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 8; y++) {
                    boolean check = !grid[(x * 16 + z) * 8 + y] && (
                            x < 15 && grid[((x + 1) * 16 + z) * 8 + y]
                                    || x > 0 && grid[((x - 1) * 16 + z) * 8 + y]
                                    || z < 15 && grid[(x * 16 + z + 1) * 8 + y]
                                    || z > 0 && grid[(x * 16 + (z - 1)) * 8 + y]
                                    || y < 7 && grid[(x * 16 + z) * 8 + y + 1]
                                    || y > 0 && grid[(x * 16 + z) * 8 + (y - 1)]
                    );
                    if (check && (y < 4 || random.nextInt(2) != 0)) {
                        int radius = config.barrierRadius().sample(random);
                        for (int xr = -radius; xr <= radius; xr++) {
                            for (int zr = -radius; zr <= radius; zr++) {
                                BlockPos offset = origin.offset(x + xr, y, z + zr);
                                float distance = Mth.sqrt(xr * xr + zr * zr);
                                if (distance <= radius
                                        && random.nextFloat() <= config.barrierPlacementChance().sample(random)
                                        && placeBarrierBlock(level, offset, config.barrier().getState(random, origin), BlockState::isSolid)) {
                                    parts.add(new BarrierPart(offset, radius, distance));
                                }
                            }
                        }
                    }
                }
            }
        }

        parts.forEach(part -> {
            double normalized = part.distance() / (part.radius() * Mth.sqrt(2));
            double multiplier = Mth.cos((float) (normalized * Mth.HALF_PI));
            int rimHeight = (int) (config.barrierPillarHeight().sample(random) * multiplier);
            for (int i = 1; i < rimHeight; i++) {
                BlockPos above = part.position().above(i);
                if (!placeBarrierBlock(level, above, config.barrier().getState(random, above), state -> !state.isSolid())) {
                    break;
                }
            }
        });
    }

    private boolean placeBarrierBlock(WorldGenLevel level, BlockPos offset, BlockState barrier, Predicate<BlockState> predicate) {
        BlockState offsetState = level.getBlockState(offset);
        if (predicate.test(offsetState) && level.getFluidState(offset).isEmpty() && !offsetState.is(BlockTags.LAVA_POOL_STONE_CANNOT_REPLACE)) {
            level.setBlock(offset, barrier, 2);
            markAboveForPostProcessing(level, offset);
            return true;
        }
        return false;
    }

    private boolean canReplaceBlock(BlockState state) {
        return !state.is(BlockTags.FEATURES_CANNOT_REPLACE);
    }

    private record BarrierPart(BlockPos position, int radius, float distance) {
    }
}
