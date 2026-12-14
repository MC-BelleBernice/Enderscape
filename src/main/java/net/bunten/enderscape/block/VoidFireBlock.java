package net.bunten.enderscape.block;

import com.mojang.serialization.MapCodec;
import net.bunten.enderscape.manager.VoidManager;
import net.bunten.enderscape.registry.EnderscapeBlockSounds;
import net.bunten.enderscape.registry.EnderscapeDamageTypes;
import net.bunten.enderscape.registry.EnderscapeParticles;
import net.bunten.enderscape.registry.tag.EnderscapeBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import org.jetbrains.annotations.Nullable;

public class VoidFireBlock extends BaseFireBlock {

    public static final MapCodec<VoidFireBlock> CODEC = simpleCodec(VoidFireBlock::new);

    public VoidFireBlock(BlockBehaviour.Properties properties) {
        super(properties, 1.0F);
    }

    @Override
    protected MapCodec<? extends BaseFireBlock> codec() {
        return CODEC;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return canSurvive(state, level, pos) ? defaultBlockState() : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return canSurviveOnBlock(below) && below.isFaceSturdy(level, pos.below(), Direction.UP);
    }

    public static boolean canSurviveOnBlock(BlockState state) {
        return state.is(EnderscapeBlockTags.VOID_FIRE_BASE_BLOCKS);
    }

    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.DAMAGE_FIRE;
    }

    @Override
    protected boolean canBurn(BlockState state) {
        return false;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        entity.clearFire();
        if (!level.isClientSide()) {
            VoidManager.modifyVoidTicks(entity, value -> Math.max(value, VoidManager.MAXIMUM_VOID_TICKS));
            VoidManager.modifyVoidTickDownDelay(entity, value -> Math.max(value, VoidManager.MAXIMUM_VOID_TICKS));
            if (entity instanceof LivingEntity) {
                entity.hurt(level.damageSources().source(EnderscapeDamageTypes.IN_VOID_FIRE), 1.0F);
            }
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(24) == 0) {
            level.playLocalSound(
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    EnderscapeBlockSounds.VOID_FIRE_AMBIENT,
                    SoundSource.BLOCKS,
                    Mth.nextFloat(random, 0.15F, 0.65F),
                    Mth.nextFloat(random, 0.8F, 1.2F),
                    false
            );
        }
        for (int i = 0; i < 3; i++) {
            double xx = pos.getX() + random.nextDouble();
            double yy = pos.getY() + Mth.nextDouble(random, -0.15, 0.15) + 0.5;
            double zz = pos.getZ() + random.nextDouble();
            level.addParticle(EnderscapeParticles.VOID_STARS.get(), xx, yy, zz, 0.0, Mth.nextDouble(random, 0.04, 0.06), 0.0);
        }
    }
}
