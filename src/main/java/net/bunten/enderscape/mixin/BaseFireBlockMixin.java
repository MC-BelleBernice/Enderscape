package net.bunten.enderscape.mixin;

import net.bunten.enderscape.block.VoidFireBlock;
import net.bunten.enderscape.registry.EnderscapeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BaseFireBlock.class)
public abstract class BaseFireBlockMixin extends Block {

    public BaseFireBlockMixin(Properties properties) {
        super(properties);
    }

    @Inject(method = "getState", at = @At("HEAD"), cancellable = true)
    private static void Enderscape$voidFire(BlockGetter level, BlockPos pos, CallbackInfoReturnable<BlockState> info) {
        if (VoidFireBlock.canSurviveOnBlock(level.getBlockState(pos.below()))) {
            info.setReturnValue(EnderscapeBlocks.VOID_FIRE.get().defaultBlockState());
        }
    }
}
