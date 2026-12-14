package net.bunten.enderscape.mixin;

import net.bunten.enderscape.registry.EnderscapeFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BucketItem.class)
public abstract class BucketItemMixin extends Item {

    @Shadow
    @Final
    private Fluid content;

    public BucketItemMixin(Properties properties) {
        super(properties);
    }

    @Inject(
            method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void Enderscape$lachrymaEvaporatesInNether(Player player, Level level, BlockPos pos, BlockHitResult hit, CallbackInfoReturnable<Boolean> info) {
        if (level.dimensionType().ultraWarm() && content == EnderscapeFluids.VOID_LACHRYMA_SOURCE.get()) {
            level.levelEvent(1501, pos, 0);
            info.setReturnValue(true);
        }
    }
}
