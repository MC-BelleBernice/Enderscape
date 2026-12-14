package net.bunten.enderscape.block;

import net.bunten.enderscape.registry.EnderscapeBlockEntities;
import net.bunten.enderscape.registry.EnderscapeDamageTypes;
import net.bunten.enderscape.registry.EnderscapeParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class VoidCampfireBlock extends CampfireBlock {
    public VoidCampfireBlock(Properties properties) {
        super(false, 0, properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VoidCampfireBlockEntity(pos, state);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (state.getValue(LIT) && entity instanceof LivingEntity) {
            entity.hurt(level.damageSources().source(EnderscapeDamageTypes.VOID_CAMPFIRE), 1.0F);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }

        if (random.nextInt(10) == 0) {
            level.playLocalSound(
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    SoundEvents.CAMPFIRE_CRACKLE,
                    SoundSource.BLOCKS,
                    0.5F + random.nextFloat(),
                    random.nextFloat() * 0.7F + 0.6F,
                    false
            );
        }

        for (int i = 0; i < 2; i++) {
            Vec3 center = Vec3.atCenterOf(pos);
            double xx = center.x() + Mth.nextDouble(random, -0.3, 0.3);
            double yy = center.y() + Mth.nextDouble(random, -0.15, 0.15);
            double zz = center.z() + Mth.nextDouble(random, -0.3, 0.3);
            level.addParticle(EnderscapeParticles.VOID_STARS.get(), xx, yy, zz, 0.0, Mth.nextDouble(random, 0.04, 0.06), 0.0);
        }
    }

    @Override
    public void onProjectileHit(Level level, BlockState state, BlockHitResult blockHit, Projectile projectile) {
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult
    ) {
        // 3.0.7 parity: void campfires do not accept cookable items
        // 1.21.1 has no TRY_WITH_EMPTY_HAND; PASS skips CampfireBlock food placement
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return state.getValue(LIT) ? createTickerHelper(type, EnderscapeBlockEntities.VOID_CAMPFIRE.get(), VoidCampfireBlockEntity::particleTick) : null;
        }
        // No cookTick — void campfires never cook food
        return state.getValue(LIT)
                ? null
                : createTickerHelper(type, EnderscapeBlockEntities.VOID_CAMPFIRE.get(), VoidCampfireBlockEntity::cooldownTick);
    }
}
