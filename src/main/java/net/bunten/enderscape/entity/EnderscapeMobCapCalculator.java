package net.bunten.enderscape.entity;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 3.0.7 End monster cap is an environmentAttribute (200). 1.21.1 has no dimension attributes, so THE_END is hardcoded to 200.
 */
public class EnderscapeMobCapCalculator extends LocalMobCapCalculator {

    public static final int END_MONSTER_SPAWN_CAP = 200;
    private static final int MAGIC_NUMBER = (int) Math.pow(17.0, 2.0);

    private final ServerLevel level;
    private final ChunkMap chunkMap;

    private final Long2ObjectMap<List<ServerPlayer>> playersNearChunk = new Long2ObjectOpenHashMap<>();
    private final Map<ServerPlayer, Object2IntMap<MobCategory>> playerMobCounts = new HashMap<>();

    public EnderscapeMobCapCalculator(ChunkMap chunkMap, ServerLevel level) {
        super(chunkMap);
        this.chunkMap = chunkMap;
        this.level = level;
    }

    public static boolean isEnd(ServerLevel level) {
        return level.dimension() == Level.END;
    }

    public static int getMonsterSpawnCap(ServerLevel level) {
        return isEnd(level) ? END_MONSTER_SPAWN_CAP : MobCategory.MONSTER.getMaxInstancesPerChunk();
    }

    public static boolean shouldSpawnMoreMonsters(ServerLevel level, NaturalSpawner.SpawnState state) {
        int maxCount = getMonsterSpawnCap(level) * state.getSpawnableChunkCount() / MAGIC_NUMBER;
        return state.getMobCategoryCounts().getInt(MobCategory.MONSTER) < maxCount;
    }

    private List<ServerPlayer> getPlayersNear(final ChunkPos pos) {
        return this.playersNearChunk.computeIfAbsent(pos.toLong(), unused -> this.chunkMap.getPlayersCloseForSpawning(pos));
    }

    private int chooseMobCap(MobCategory category) {
        if (category == MobCategory.MONSTER) {
            return getMonsterSpawnCap(level);
        }
        return category.getMaxInstancesPerChunk();
    }

    @Override
    public void addMob(ChunkPos pos, MobCategory category) {
        for (ServerPlayer player : getPlayersNear(pos)) {
            playerMobCounts.computeIfAbsent(player, unused -> new Object2IntOpenHashMap<>()).mergeInt(category, 1, Integer::sum);
        }
    }

    @Override
    public boolean canSpawn(MobCategory category, ChunkPos pos) {
        for (ServerPlayer player : getPlayersNear(pos)) {
            Object2IntMap<MobCategory> counts = playerMobCounts.get(player);
            if (counts == null || counts.getInt(category) < chooseMobCap(category)) {
                return true;
            }
        }
        return false;
    }
}
