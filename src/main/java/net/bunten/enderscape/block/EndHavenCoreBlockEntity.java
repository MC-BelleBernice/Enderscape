package net.bunten.enderscape.block;

import net.bunten.enderscape.registry.EnderscapeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class EndHavenCoreBlockEntity extends BlockEntity {

    public EndHavenCoreBlockEntity(BlockPos pos, BlockState state) {
        super(EnderscapeBlockEntities.END_HAVEN_CORE.get(), pos, state);
    }

    public boolean shouldRenderFace(Direction direction) {
        if (level == null) {
            return true;
        }
        return Block.shouldRenderFace(getBlockState(), level, getBlockPos(), direction, getBlockPos().relative(direction));
    }
}
