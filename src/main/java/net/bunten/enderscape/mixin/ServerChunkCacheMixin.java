package net.bunten.enderscape.mixin;

import com.google.common.collect.Iterables;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.bunten.enderscape.entity.EnderscapeMobCapCalculator;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LocalMobCapCalculator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheMixin {

    @Shadow
    @Final
    ServerLevel level;

    /**
     * 1.21.1 NeoForge {@code tickChunks()} still constructs {@link LocalMobCapCalculator} inline
     * before {@link net.minecraft.world.level.NaturalSpawner#createState}.
     */
    @WrapOperation(
            method = "tickChunks",
            at = @At(
                    value = "NEW",
                    target = "(Lnet/minecraft/server/level/ChunkMap;)Lnet/minecraft/world/level/LocalMobCapCalculator;"
            )
    )
    private LocalMobCapCalculator Enderscape$replaceMobCapCalculator(ChunkMap chunkMap, Operation<LocalMobCapCalculator> original) {
        return EnderscapeMobCapCalculator.isEnd(level) ? new EnderscapeMobCapCalculator(chunkMap, level) : original.call(chunkMap);
    }

    /**
     * 1.21.1 calls {@code level.getAllEntities()} in {@code tickChunks} and passes the iterable into
     * {@code NaturalSpawner.createState} (createState itself no longer invokes getAllEntities).
     */
    @WrapOperation(
            method = "tickChunks",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;getAllEntities()Ljava/lang/Iterable;"
            )
    )
    private Iterable<Entity> Enderscape$onlyUseTickingEntities(ServerLevel serverLevel, Operation<Iterable<Entity>> original) {
        Iterable<Entity> entities = original.call(serverLevel);
        if (EnderscapeMobCapCalculator.isEnd(serverLevel)) {
            return Iterables.filter(entities, entity ->
                    ((ServerChunkCacheAccessor) (Object) this).Enderscape$getDistanceManager()
                            .inEntityTickingRange(entity.chunkPosition().toLong()));
        }
        return entities;
    }
}
