package net.bunten.enderscape.mixin;

import net.bunten.enderscape.fluid.VoidLachrymaFluid;
import net.bunten.enderscape.registry.EnderscapeBlocks;
import net.bunten.enderscape.registry.tag.EnderscapeBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LiquidBlock.class)
public abstract class LiquidBlockMixin extends Block {

    public LiquidBlockMixin(Properties properties) {
        super(properties);
    }

    @Shadow
    @Final
    private FlowingFluid fluid;

    @Inject(method = "shouldSpreadLiquid", at = @At("TAIL"))
    private void Enderscape$voidLachrymaSpreadTail(Level level, BlockPos pos, BlockState state, CallbackInfoReturnable<Boolean> info) {
        VoidLachrymaFluid.shouldSpreadLiquidTail(level, pos, fluid);
    }

    @Inject(method = "randomTick", at = @At("TAIL"))
    private void Enderscape$voidLachrymaRandomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (!state.is(EnderscapeBlocks.VOID_LACHRYMA.get())) {
            return;
        }
        BlockPos below = pos.below();
        if (level.getBlockState(below).is(EnderscapeBlockTags.VOID_LACHRYMA_TURNS_TO_VOID_SHALE)) {
            level.setBlock(below, EnderscapeBlocks.VOID_SHALE.get().defaultBlockState(), 2);
        }
    }
}