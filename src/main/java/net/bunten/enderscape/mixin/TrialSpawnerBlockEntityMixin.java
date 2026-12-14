package net.bunten.enderscape.mixin;

import net.bunten.enderscape.registry.EnderscapeBlocks;
import net.bunten.enderscape.registry.EnderscapeTrialSpawnerConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TrialSpawnerBlockEntity.class)
public abstract class TrialSpawnerBlockEntityMixin {

    @Shadow
    public abstract TrialSpawner getTrialSpawner();

    @Inject(method = "<init>", at = @At("RETURN"))
    private void Enderscape$applyEndTrialSpawnerConfigsOnCreate(BlockPos pos, BlockState state, CallbackInfo info) {
        if (state.is(EnderscapeBlocks.END_TRIAL_SPAWNER.get())) {
            Enderscape$applyEndCityDefaultsIfNeeded(getTrialSpawner());
        }
    }

    @Inject(method = "loadAdditional", at = @At("RETURN"))
    private void Enderscape$applyEndTrialSpawnerConfigsOnLoad(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo info) {
        BlockState state = ((BlockEntity) (Object) this).getBlockState();
        if (state.is(EnderscapeBlocks.END_TRIAL_SPAWNER.get())) {
            Enderscape$applyEndCityDefaultsIfNeeded(getTrialSpawner());
        }
    }

    /**
     * Structure pieces already serialize inline configs (including ship). Only fill vanilla
     * {@link TrialSpawnerConfig#DEFAULT} — creative-placed end trial spawners.
     */
    @Unique
    private static void Enderscape$applyEndCityDefaultsIfNeeded(TrialSpawner spawner) {
        if (!spawner.getNormalConfig().equals(TrialSpawnerConfig.DEFAULT)) {
            return;
        }

        TrialSpawnerAccessor accessor = (TrialSpawnerAccessor) (Object) spawner;
        accessor.setNormalConfig(EnderscapeTrialSpawnerConfigs.END_CITY_NORMAL);
        accessor.setOminousConfig(EnderscapeTrialSpawnerConfigs.END_CITY_OMINOUS);
    }
}
