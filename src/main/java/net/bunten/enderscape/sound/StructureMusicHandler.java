package net.bunten.enderscape.sound;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.network.ClientboundStructureChangedPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/*
    Credit to FusionSwarly for developing the original functionality
    https://github.com/FusionSwarly/structure-music
 */
@EventBusSubscriber(modid = Enderscape.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class StructureMusicHandler {

    private static final ResourceLocation NONE = ResourceLocation.withDefaultNamespace("none");
    private static final int PLAYER_TIMER_DELAY = 60 * 20;
    private static final int STRUCTURE_CHANGE_TIMER_DELAY = 60;

    public static final Map<ServerPlayer, Integer> playerTimers = new HashMap<>();
    public static final Map<ServerPlayer, ResourceLocation> playerStructures = new HashMap<>();

    public static int structureChangeTimer = 0;

    private static void tryStructureChange(ServerPlayer player, ResourceLocation structure) {
        ResourceLocation currentStructure = playerStructures.get(player);
        if (currentStructure == null || !currentStructure.equals(structure)) {
            playerStructures.put(player, structure);
            playerTimers.put(player, PLAYER_TIMER_DELAY);
        }
    }

    private static ResourceLocation getStructure(ServerLevel level, ServerPlayer player) {
        if (level != null && player != null) {
            StructureStart start = level.structureManager().getStructureWithPieceAt(BlockPos.containing(player.position()), structure -> true);
            if (start != null && start.isValid()) {
                ResourceLocation key = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure());
                if (key != null) {
                    return key;
                }
            }
        }
        return NONE;
    }

    private static void sendStructureToClient(ServerPlayer player, ResourceLocation structure) {
        if (player != null) {
            player.connection.send(new ClientboundStructureChangedPayload(structure));
        }
    }

    private static void removeFromAll(ServerPlayer player) {
        sendStructureToClient(player, NONE);
        playerStructures.remove(player);
        playerTimers.remove(player);
    }

    @SubscribeEvent
    public static void onServerUnload(ServerStoppedEvent event) {
        playerStructures.clear();
        playerTimers.clear();
        structureChangeTimer = 0;
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            removeFromAll(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerDisconnect(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            removeFromAll(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer original) {
            removeFromAll(original);
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            sendStructureToClient(player, NONE);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            removeFromAll(player);
            sendStructureToClient(player, NONE);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            removeFromAll(player);
        }
    }

    @SubscribeEvent
    public static void onServerTickStart(ServerTickEvent.Pre event) {
        if (!playerTimers.isEmpty()) {
            Iterator<Map.Entry<ServerPlayer, Integer>> iterator = playerTimers.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<ServerPlayer, Integer> entry = iterator.next();
                int newTimer = entry.getValue() - 1;
                if (newTimer <= 0) {
                    ServerPlayer player = entry.getKey();
                    ResourceLocation queued = playerStructures.get(player);
                    if (player.isAlive() && queued != null && getStructure(player.serverLevel(), player).equals(queued)) {
                        sendStructureToClient(player, queued);
                    }
                    iterator.remove();
                } else {
                    entry.setValue(newTimer);
                }
            }
        }

        if (structureChangeTimer-- <= 0) {
            event.getServer().getAllLevels().forEach(level -> {
                for (ServerPlayer player : level.getPlayers(LivingEntity::isAlive)) {
                    tryStructureChange(player, getStructure(level, player));
                }
            });
            structureChangeTimer = STRUCTURE_CHANGE_TIMER_DELAY;
        }
    }
}
