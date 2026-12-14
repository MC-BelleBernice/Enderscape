package net.bunten.enderscape.mixin;

import net.bunten.enderscape.registry.EnderscapeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WalkNodeEvaluator.class)
public abstract class WalkNodeEvaluatorMixin {

    @Inject(
            method = "getPathTypeStatic(Lnet/minecraft/world/level/pathfinder/PathfindingContext;Lnet/minecraft/core/BlockPos$MutableBlockPos;)Lnet/minecraft/world/level/pathfinder/PathType;",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void Enderscape$getPathTypeStatic(PathfindingContext context, BlockPos.MutableBlockPos pos, CallbackInfoReturnable<PathType> info) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();

        PathType type = context.getPathTypeFromState(x, y, z);

        if (type == PathType.OPEN && y >= context.level().getMinBuildHeight() + 1) {
            BlockState below = context.level().getBlockState(pos.set(x, y - 1, z));
            if (below.is(EnderscapeBlocks.VOID_FIRE.get())) {
                info.setReturnValue(PathType.DAMAGE_FIRE);
            } else if (below.is(EnderscapeBlocks.VOID_LACHRYMA.get())) {
                info.setReturnValue(PathType.WATER);
            } else if (below.is(EnderscapeBlocks.VOID_SHALE.get())) {
                info.setReturnValue(PathType.DANGER_OTHER);
            }
            pos.set(x, y, z);
        }
    }
}
