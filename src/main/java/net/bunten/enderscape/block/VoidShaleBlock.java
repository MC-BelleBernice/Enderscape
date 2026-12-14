package net.bunten.enderscape.block;

import net.bunten.enderscape.registry.EnderscapeBlockSounds;
import net.bunten.enderscape.registry.EnderscapeBlocks;
import net.bunten.enderscape.registry.tag.EnderscapeEntityTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;

public class VoidShaleBlock extends Block {

    public static final int MAX_ITERATIONS = 60;
    public static final int MAX_STRESS = 4;

    public static final BooleanProperty COOLDOWN = BooleanProperty.create("cooldown");
    public static final BooleanProperty NATURAL = BooleanProperty.create("natural");
    public static final IntegerProperty ITERATION = IntegerProperty.create("iteration", 0, MAX_ITERATIONS);
    public static final IntegerProperty STRESS = IntegerProperty.create("stress", 0, MAX_STRESS);

    private static final Predicate<LivingEntity> ENTITY_CAN_SHATTER = entity ->
            !entity.getType().is(EnderscapeEntityTags.VOID_SHALE_WALKABLE_MOBS) && !entity.hasEffect(MobEffects.SLOW_FALLING);

    private static final Function<LivingEntity, Integer> ENTITY_IDLE_SHATTER_INTERVAL = entity -> entity.isCrouching() ? 24 : 12;
    private static final BiPredicate<LivingEntity, Integer> ENTITY_IS_IDLING = (entity, ticks) -> {
        int interval = ENTITY_IDLE_SHATTER_INTERVAL.apply(entity);
        return ticks >= interval && ticks % interval == 0;
    };

    private static final SoundEvent[] SHATTER_SOUNDS = {
            EnderscapeBlockSounds.VOID_SHALE_SHATTER_LOW,
            EnderscapeBlockSounds.VOID_SHALE_SHATTER_MEDIUM,
            EnderscapeBlockSounds.VOID_SHALE_SHATTER_HIGH
    };

    public VoidShaleBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(COOLDOWN, false).setValue(NATURAL, true).setValue(ITERATION, 0).setValue(STRESS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COOLDOWN, NATURAL, ITERATION, STRESS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(NATURAL, false);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        triggerBreakReaction(level, state, pos);
    }

    public static void onEntityIdle(ServerLevel level, LivingEntity entity, int idleTicks) {
        BlockPos pos = entity.getOnPos();
        if (ENTITY_CAN_SHATTER.test(entity) && ENTITY_IS_IDLING.test(entity, idleTicks) && !attachedToBlock(level, pos)) {
            BlockState state = entity.getBlockStateOn();
            if (!(state.getBlock() instanceof VoidShaleBlock)) {
                return;
            }
            if (getStress(state) == MAX_STRESS) {
                triggerBreakReaction(level, state, pos);
            } else {
                progressShattering(level, state, pos);
            }
        }
    }

    private static void progressShattering(ServerLevel level, BlockState state, BlockPos pos) {
        int stress = getStress(state);
        level.playSound(null, pos, SHATTER_SOUNDS[Math.min(SHATTER_SOUNDS.length - 1, stress)], SoundSource.BLOCKS, 1, 1);

        Vec3 top = Vec3.atCenterOf(pos).add(0, 0.5125, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), top.x(), top.y(), top.z(), 6, 0.1F, 0.1F, 0.1F, 0);

        level.setBlock(pos, state.cycle(STRESS).setValue(ITERATION, 0), 2);
    }

    private static void triggerBreakReaction(ServerLevel level, BlockState state, BlockPos pos) {
        boolean shouldDestroy = true;

        for (Direction direction : Direction.values()) {
            BlockPos relative = pos.relative(direction);
            BlockState other = level.getBlockState(relative);
            int iteration = getIteration(state) + 1 + level.getRandom().nextInt(2);

            if (canAttach(level, direction.getOpposite(), state, other, relative)) {
                shouldDestroy = false;
                break;
            }

            if (other.is(state.getBlock()) && iteration < MAX_ITERATIONS && !attachedToBlock(level, relative)) {
                level.setBlock(relative, other.setValue(STRESS, MAX_STRESS).setValue(ITERATION, iteration), 2);
                level.scheduleTick(relative, state.getBlock(), 1);
            }
        }

        if (shouldDestroy) {
            level.destroyBlock(pos, true);
        }
    }

    private static boolean attachedToBlock(Level level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos relative = pos.relative(direction);
            BlockState other = level.getBlockState(relative);
            if (canAttach(level, direction.getOpposite(), level.getBlockState(pos), other, relative)) {
                return true;
            }
        }
        return false;
    }

    private static boolean canAttach(Level level, Direction direction, BlockState state, BlockState other, BlockPos relative) {
        return (other.isFaceSturdy(level, relative, direction) || other.is(EnderscapeBlocks.VOID_LACHRYMA.get()))
                && !other.isAir()
                && !other.is(state.getBlock());
    }

    private static int getStress(BlockState state) {
        return state.getValue(STRESS);
    }

    private static int getIteration(BlockState state) {
        return state.getValue(ITERATION);
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.DANGER_OTHER;
    }
}
