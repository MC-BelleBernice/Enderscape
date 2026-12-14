package net.bunten.enderscape.block;

import com.mojang.serialization.MapCodec;
import net.bunten.enderscape.block.state.EndHavenCoreState;
import net.bunten.enderscape.block.state.StateProperties;
import net.bunten.enderscape.manager.EndHavenManager;
import net.bunten.enderscape.registry.EnderscapeBlockEntities;
import net.bunten.enderscape.registry.EnderscapeBlockSounds;
import net.bunten.enderscape.registry.EnderscapeParticles;
import net.bunten.enderscape.registry.tag.EnderscapeItemTags;
import net.bunten.enderscape.util.BlockUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public class EndHavenCoreBlock extends BaseEntityBlock {

    public static final MapCodec<EndHavenCoreBlock> CODEC = simpleCodec(EndHavenCoreBlock::new);
    public static final EnumProperty<EndHavenCoreState> STATE = StateProperties.END_HAVEN_CORE_STATE;

    public EndHavenCoreBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STATE, EndHavenCoreState.INACTIVE));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    public static boolean isInactive(BlockState state) {
        return state.getValue(STATE) == EndHavenCoreState.INACTIVE;
    }

    public static boolean isActive(BlockState state) {
        return state.getValue(STATE) == EndHavenCoreState.ACTIVE;
    }

    public static int lightLevel(BlockState state) {
        return isActive(state) ? 8 : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STATE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult result
    ) {
        if (isInactive(state) && stack.is(EnderscapeItemTags.END_HAVEN_CORE_FUELS)) {
            stack.consume(1, player);
            level.setBlock(pos, state.setValue(STATE, EndHavenCoreState.ACTIVE), Block.UPDATE_ALL);
            level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, EnderscapeBlockSounds.END_HAVEN_CORE_ACTIVATE, SoundSource.BLOCKS, 1.0F, 1.0F);
            return ItemInteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, result);
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult result) {
        if (isActive(state)) {
            if (EndHavenManager.endHavenCoreWorks(level)) {
                if (player instanceof ServerPlayer server) {
                    GlobalPos next = GlobalPos.of(level.dimension(), pos);
                    Optional<GlobalPos> current = EndHavenManager.havenRespawnPos(server);
                    if (current.isEmpty() || !current.get().equals(next)) {
                        server.sendSystemMessage(Component.translatable("block.enderscape.end_haven_core.set_respawn_point"));
                        EndHavenManager.setHavenRespawn(server, next);
                        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, EnderscapeBlockSounds.END_HAVEN_CORE_SET_SPAWN, SoundSource.BLOCKS, 1.0F, 1.0F);
                        return net.minecraft.world.InteractionResult.SUCCESS;
                    }
                }
            } else if (level instanceof ServerLevel server) {
                explode(server, pos);
                return net.minecraft.world.InteractionResult.SUCCESS;
            }
        }
        return super.useWithoutItem(state, level, pos, player, result);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!isActive(state)) {
            return;
        }
        if (random.nextInt(100) == 0) {
            level.playLocalSound(pos, EnderscapeBlockSounds.END_HAVEN_CORE_AMBIENT, SoundSource.BLOCKS, 1.0F, 1.0F, false);
        }
        int amount = Mth.nextInt(random, 1, 4);
        for (int i = 0; i < amount; i++) {
            BlockPos otherPos = BlockUtil.random(pos, random, 1, 0, 1);
            if (level.getBlockState(otherPos).isCollisionShapeFullBlock(level, otherPos)) {
                return;
            }
            Vec3 center = Vec3.atCenterOf(pos);
            Vec3 other = Vec3.atCenterOf(otherPos);
            double factor = 0.02;
            level.addParticle(
                    EnderscapeParticles.END_PORTAL_STARS.get(),
                    other.x(),
                    other.y() + Mth.nextDouble(random, -0.3, 0.3),
                    other.z(),
                    (center.x() - other.x()) * factor,
                    (center.y() - other.y()) * factor,
                    (center.z() - other.z()) * factor
            );
        }
    }

    private static boolean isWaterThatWouldFlow(BlockPos pos, Level level) {
        FluidState fluid = level.getFluidState(pos);
        if (!fluid.is(FluidTags.WATER)) {
            return false;
        }
        if (fluid.isSource()) {
            return true;
        }
        if (fluid.getAmount() < 2.0F) {
            return false;
        }
        return !level.getFluidState(pos.below()).is(FluidTags.WATER);
    }

    private void explode(ServerLevel level, BlockPos pos) {
        level.removeBlock(pos, false);
        boolean anyWaterNeighbors = Direction.Plane.HORIZONTAL.stream().map(pos::relative).anyMatch(neighbor -> isWaterThatWouldFlow(neighbor, level));
        boolean inWater = anyWaterNeighbors || level.getFluidState(pos.above()).is(FluidTags.WATER);
        Vec3 center = Vec3.atCenterOf(pos);
        level.explode(null, level.damageSources().badRespawnPointExplosion(center), explosionDamageCalculator(pos, inWater), center, 5.0F, true, Level.ExplosionInteraction.BLOCK);
    }

    private static ExplosionDamageCalculator explosionDamageCalculator(BlockPos pos, boolean inWater) {
        return new ExplosionDamageCalculator() {
            @Override
            public Optional<Float> getBlockExplosionResistance(Explosion explosion, BlockGetter levelx, BlockPos testPos, BlockState block, FluidState fluid) {
                return testPos.equals(pos) && inWater
                        ? Optional.of(Blocks.WATER.getExplosionResistance())
                        : super.getBlockExplosionResistance(explosion, levelx, testPos, block, fluid);
            }
        };
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EndHavenCoreBlockEntity(pos, state);
    }
}
