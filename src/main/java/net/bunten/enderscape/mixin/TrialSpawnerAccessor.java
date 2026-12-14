package net.bunten.enderscape.mixin;

import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(TrialSpawner.class)
public interface TrialSpawnerAccessor {

    @Mutable
    @Accessor("normalConfig")
    void setNormalConfig(TrialSpawnerConfig config);

    @Mutable
    @Accessor("ominousConfig")
    void setOminousConfig(TrialSpawnerConfig config);
}
