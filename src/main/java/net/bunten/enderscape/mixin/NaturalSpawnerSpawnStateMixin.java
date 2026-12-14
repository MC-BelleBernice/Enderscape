package net.bunten.enderscape.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.bunten.enderscape.entity.EnderscapeMobCapCalculator;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 1.21.1 removed {@code NaturalSpawner.getFilteredSpawningCategories}; global category caps are
 * checked in {@link NaturalSpawner.SpawnState#canSpawnForCategory} via
 * {@link MobCategory#getMaxInstancesPerChunk()}. When Enderscape replaced the local calculator
 * (The End only), raise the global monster cap to match.
 */
@Mixin(NaturalSpawner.SpawnState.class)
public abstract class NaturalSpawnerSpawnStateMixin {

    @Shadow
    @Final
    private LocalMobCapCalculator localMobCapCalculator;

    @WrapOperation(
            method = "canSpawnForCategory",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/MobCategory;getMaxInstancesPerChunk()I"
            )
    )
    private int Enderscape$useEnderscapeMobCap(MobCategory category, Operation<Integer> original) {
        if (category == MobCategory.MONSTER && localMobCapCalculator instanceof EnderscapeMobCapCalculator) {
            return EnderscapeMobCapCalculator.END_MONSTER_SPAWN_CAP;
        }
        return original.call(category);
    }
}
