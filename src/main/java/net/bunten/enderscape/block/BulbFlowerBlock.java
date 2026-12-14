package net.bunten.enderscape.block;

import com.mojang.serialization.MapCodec;
import net.bunten.enderscape.block.properties.DirectionSet;
import net.bunten.enderscape.block.state.PurifyingPhase;
import net.bunten.enderscape.registry.tag.EnderscapeBlockTags;
import net.bunten.enderscape.util.BlockUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SuspiciousEffectHolder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

import static net.bunten.enderscape.block.state.PurifyingPhase.POWERLESS;

public class BulbFlowerBlock extends DirectionalPlantBlock implements SuspiciousEffectHolder, RandomlyPurifiesEntities {
    public BulbFlowerBlock(Properties settings) {
        super(DirectionSet.create().up(), settings);
        registerDefaultState(PurifyingPhase.set(defaultBlockState(), POWERLESS));
    }

    public static final MapCodec<BulbFlowerBlock> CODEC = simpleCodec(BulbFlowerBlock::new);

    @Override
    public MapCodec<BulbFlowerBlock> codec() {
        return CODEC;
    }

    public static int lightLevel(BlockState state) {
        if (!state.hasProperty(PHASE)) {
            return 7;
        }
        return switch (state.getValue(PHASE)) {
            case ACTIVE -> 11;
            case CHARGING -> 9;
            default -> 7;
        };
    }

    private boolean hasPower(LevelReader level, BlockPos pos, BlockState state) {
        Direction facing = getFacing(state);
        return level.getBlockState(pos.relative(facing.getOpposite())).is(EnderscapeBlockTags.POWERS_BULB_FLOWER);
    }

    private PurifyingPhase pickDormantPhase(LevelReader level, BlockPos pos, BlockState state) {
        return hasPower(level, pos, state) ? PurifyingPhase.INACTIVE : POWERLESS;
    }

    @Override
    public boolean canPlantOn(BlockState state, BlockState floor, BlockGetter level, BlockPos pos, Direction facing) {
        return floor.is(EnderscapeBlockTags.SUPPORTS_BULB_FLOWER) && floor.isFaceSturdy(level, pos, facing);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext ctx) {
        return BlockUtil.createRotatedShape(2, 0, 2, 14, 15, 14, getFacing(state));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PHASE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state != null) {
            return PurifyingPhase.set(state, pickDormantPhase(context.getLevel(), context.getClickedPos(), state));
        }
        return null;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (!canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return PurifyingPhase.powerlessOrInactive(state) ? PurifyingPhase.set(state, pickDormantPhase(level, pos, state)) : state;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return PurifyingPhase.inactive(state);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        purifyRandomTick(state, level, pos, random);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        purifyScheduledTick(state, level, pos, random);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        purifyAnimateTick(state, level, pos, random);
    }

    @Override
    public SuspiciousStewEffects getSuspiciousEffects() {
        return new SuspiciousStewEffects(List.of(new SuspiciousStewEffects.Entry(MobEffects.GLOWING, Mth.floor(7 * 20))));
    }
}
