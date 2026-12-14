package net.bunten.enderscape.manager;

import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.bunten.enderscape.block.EndHavenCoreBlock;
import net.bunten.enderscape.network.ClientboundSystemMessagePayload;
import net.bunten.enderscape.registry.EnderscapeDataAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.bunten.enderscape.Enderscape;

import java.util.Optional;

/**
 * 1.21.1 substitute: End Haven cores work in {@link Level#END} only (MC 26.x used environmentAttributes).
 */
@EventBusSubscriber(modid = Enderscape.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class EndHavenManager {

    private static final ImmutableList<Vec3i> RESPAWN_HORIZONTAL_OFFSETS = ImmutableList.of(
            new Vec3i(0, 0, -1),
            new Vec3i(-1, 0, 0),
            new Vec3i(0, 0, 1),
            new Vec3i(1, 0, 0),
            new Vec3i(-1, 0, -1),
            new Vec3i(1, 0, -1),
            new Vec3i(-1, 0, 1),
            new Vec3i(1, 0, 1)
    );

    private static final ImmutableList<Vec3i> RESPAWN_OFFSETS = new ImmutableList.Builder<Vec3i>()
            .addAll(RESPAWN_HORIZONTAL_OFFSETS)
            .addAll(RESPAWN_HORIZONTAL_OFFSETS.stream().map(Vec3i::below).iterator())
            .addAll(RESPAWN_HORIZONTAL_OFFSETS.stream().map(Vec3i::above).iterator())
            .add(new Vec3i(0, 1, 0))
            .build();

    public static boolean endHavenCoreWorks(Level level) {
        return level.dimension() == Level.END;
    }

    public static boolean promptHavenRespawnChoice(Player player) {
        return hasHavenRespawn(player) && endHavenCoreWorks(player.level());
    }

    public static void setPendingRespawn(Player player) {
        player.setData(EnderscapeDataAttachments.PENDING_END_HAVEN_RESPAWN.get(), true);
    }

    public static boolean shouldRespawnFromHaven(Player player) {
        return player.getData(EnderscapeDataAttachments.PENDING_END_HAVEN_RESPAWN.get()) && hasHavenRespawn(player);
    }

    public static void clearPendingRespawn(Player player) {
        player.setData(EnderscapeDataAttachments.PENDING_END_HAVEN_RESPAWN.get(), false);
    }

    public static void setHavenRespawn(Player player, GlobalPos pos) {
        player.setData(EnderscapeDataAttachments.END_HAVEN_RESPAWN.get(), Optional.of(pos));
    }

    public static void clearHavenRespawn(Player player) {
        player.setData(EnderscapeDataAttachments.END_HAVEN_RESPAWN.get(), Optional.empty());
        clearPendingRespawn(player);
    }

    public static Optional<GlobalPos> havenRespawnPos(Player player) {
        return player.getData(EnderscapeDataAttachments.END_HAVEN_RESPAWN.get());
    }

    public static boolean hasHavenRespawn(Player player) {
        return havenRespawnPos(player).isPresent();
    }

    public static Optional<ResourceKey<Level>> pendingDimension(Player player) {
        return shouldRespawnFromHaven(player) ? havenRespawnPos(player).map(GlobalPos::dimension) : Optional.empty();
    }

    public static Optional<BlockPos> pendingBlockPos(Player player) {
        return shouldRespawnFromHaven(player) ? havenRespawnPos(player).map(GlobalPos::pos) : Optional.empty();
    }

    public static Optional<Vec3> findHavenStandPos(ServerLevel level, BlockPos corePos) {
        BlockState state = level.getBlockState(corePos);
        if (!(state.getBlock() instanceof EndHavenCoreBlock) || !EndHavenCoreBlock.isActive(state) || !endHavenCoreWorks(level)) {
            return Optional.empty();
        }
        return findRespawnPosition(EntityType.PLAYER, level, corePos);
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        Player player = event.getEntity();
        if (player instanceof ServerPlayer server && hasHavenRespawn(server) && !endHavenCoreWorks(server.level())) {
            clearHavenRespawn(server);
            server.connection.send(new ClientboundSystemMessagePayload("block.enderscape.end_haven_core.severed_respawn_point"));
        }
    }

    public static void sendInvalidRespawnPayload(ServerGamePacketListenerImpl instance, Packet<?> packet, Operation<Void> original) {
        ServerPlayer player = instance.getPlayer();
        if (shouldRespawnFromHaven(player)) {
            player.connection.send(new ClientboundSystemMessagePayload("block.enderscape.end_haven_core.invalid_respawn_point"));
        } else {
            original.call(instance, packet);
        }
    }

    @SubscribeEvent
    public static void onRespawnPosition(PlayerRespawnPositionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!shouldRespawnFromHaven(player)) {
            return;
        }

        Optional<GlobalPos> haven = havenRespawnPos(player);
        if (haven.isEmpty()) {
            return;
        }

        GlobalPos pos = haven.get();
        ServerLevel level = player.server.getLevel(pos.dimension());
        if (level == null) {
            return;
        }

        Optional<Vec3> stand = findHavenStandPos(level, pos.pos());
        if (stand.isPresent()) {
            event.setDimensionTransition(new DimensionTransition(
                    level,
                    stand.get(),
                    Vec3.ZERO,
                    player.getYRot(),
                    player.getXRot(),
                    DimensionTransition.DO_NOTHING
            ));
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        clearPendingRespawn(event.getEntity());
    }

    private static Optional<Vec3> findRespawnPosition(EntityType<?> type, CollisionGetter level, BlockPos pos) {
        Optional<Vec3> safe = findRespawnPosition(type, level, pos, true);
        return safe.isPresent() ? safe : findRespawnPosition(type, level, pos, false);
    }

    private static Optional<Vec3> findRespawnPosition(EntityType<?> type, CollisionGetter level, BlockPos pos, boolean checkDangerous) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (Vec3i offset : RESPAWN_OFFSETS) {
            cursor.set(pos).move(offset);
            Vec3 position = DismountHelper.findSafeDismountLocation(type, level, cursor, checkDangerous);
            if (position != null) {
                return Optional.of(position);
            }
        }
        return Optional.empty();
    }
}
