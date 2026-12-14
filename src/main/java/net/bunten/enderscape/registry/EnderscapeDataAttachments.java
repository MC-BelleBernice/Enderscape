package net.bunten.enderscape.registry;

import com.mojang.serialization.Codec;
import net.bunten.enderscape.Enderscape;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.Unit;
import net.minecraft.world.phys.Vec3;
import net.bunten.enderscape.entity.DashJumpUser;
import net.bunten.enderscape.entity.DashJumpUserData;
import net.bunten.enderscape.entity.EndTrialSpawnable;
import net.bunten.enderscape.entity.EndTrialSpawnableData;
import net.bunten.enderscape.entity.magnia.MagniaMoveable;
import net.bunten.enderscape.entity.magnia.MagniaMovingData;
import net.bunten.enderscape.network.ClientboundDashJumpDataPayload;
import net.bunten.enderscape.network.ClientboundEndTrialSpawnableDataPayload;
import net.bunten.enderscape.network.ClientboundMagniaDataPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

@EventBusSubscriber(modid = Enderscape.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class EnderscapeDataAttachments {
    public static final Supplier<AttachmentType<MagniaMovingData>> MAGNIA_MOVING_DATA = register("magnia_moving_data", () -> AttachmentType
            .builder(() -> new MagniaMovingData(0))
            .serialize(MagniaMovingData.CODEC)
            .build()
    );
    public static final Supplier<AttachmentType<DashJumpUserData>> DASH_JUMP_USER_DATA = register("dash_jump_user_data", () -> AttachmentType
            .builder(() -> new DashJumpUserData(false, 0))
            .serialize(DashJumpUserData.CODEC)
            .build()
    );
    public static final Supplier<AttachmentType<EndTrialSpawnableData>> END_TRIAL_SPAWNABLE_DATA = register("end_trial_spawnable_data", () -> AttachmentType
            .builder(() -> new EndTrialSpawnableData(false))
            .serialize(EndTrialSpawnableData.CODEC)
            .build()
    );

    public static final Supplier<AttachmentType<Float>> VOIDED_HEALTH = register("voided_health", () -> AttachmentType
            .builder(() -> 0.0F)
            .serialize(Codec.FLOAT)
            .sync(ByteBufCodecs.FLOAT)
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> VOID_TICKS = register("void_ticks", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .sync(ByteBufCodecs.VAR_INT)
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> VOID_TICK_DOWN_DELAY = register("void_tick_down_delay", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> VOID_IMMUNITY_TICKS = register("void_immunity_ticks", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> OUTER_VOID_TICKS = register("outer_void_ticks", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .sync(ByteBufCodecs.VAR_INT)
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> OUTER_VOID_TICK_REMOVAL_DELAY = register("outer_void_tick_removal_delay", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> VOID_DESTRUCTION_TICKS = register("void_destruction_ticks", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .build()
    );
    public static final Supplier<AttachmentType<java.util.Optional<GlobalPos>>> END_HAVEN_RESPAWN = register("end_haven_respawn", () -> AttachmentType
            .<java.util.Optional<GlobalPos>>builder(() -> java.util.Optional.empty())
            .serialize(GlobalPos.CODEC.listOf().xmap(
                    list -> list.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(list.getFirst()),
                    opt -> opt.map(java.util.List::of).orElseGet(java.util.List::of)
            ))
            .copyOnDeath()
            .sync(net.minecraft.network.codec.ByteBufCodecs.optional(GlobalPos.STREAM_CODEC))
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> IDLE_TICKS = register("idle_ticks", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .build()
    );
    public static final Supplier<AttachmentType<Vec3>> LAST_POSITION = register("last_position", () -> AttachmentType
            .builder(() -> Vec3.ZERO)
            .serialize(Vec3.CODEC)
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> ELYTRA_GROUND_TICKS = register("elytra_ground_ticks", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> MIDAIR_TICKS = register("midair_ticks", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .sync(ByteBufCodecs.VAR_INT)
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> START_GLIDING_SOUND_COOLDOWN = register("start_gliding_sound_cooldown", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> STOP_GLIDING_SOUND_COOLDOWN = register("stop_gliding_sound_cooldown", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> DASH_JUMP_CHARGING_TICKS = register("dash_jump_charging_ticks", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .sync(ByteBufCodecs.VAR_INT)
            .build()
    );
    public static final Supplier<AttachmentType<Integer>> STUN_TICKS = register("stun_ticks", () -> AttachmentType
            .builder(() -> 0)
            .serialize(Codec.INT)
            .sync(ByteBufCodecs.VAR_INT)
            .build()
    );

    /** Transient flag while right-click melee stun runs player.attack (3.0.7 PERFORMING_STUN_ATTACK). */
    public static final Supplier<AttachmentType<Unit>> PERFORMING_STUN_ATTACK = register("performing_stun_attack", () -> AttachmentType
            .builder(() -> Unit.INSTANCE)
            .build()
    );

    public static final Supplier<AttachmentType<Boolean>> PENDING_END_HAVEN_RESPAWN = register("pending_end_haven_respawn", () -> AttachmentType
            .builder(() -> false)
            .serialize(Codec.BOOL)
            .build()
    );
    
    @SubscribeEvent
    public static void onEntityStartTracking(PlayerEvent.StartTracking event) {
        var player = event.getEntity();
        var target = event.getTarget();
        if (!player.level().isClientSide()) {
            var serverPlayer = (ServerPlayer) player;
            if (target instanceof DashJumpUser) {
                var data = target.getData(DASH_JUMP_USER_DATA.get());
                serverPlayer.connection.send(new ClientboundDashJumpDataPayload(target.getId(), data));
            }
            if (target instanceof MagniaMoveable) {
                var data = target.getData(MAGNIA_MOVING_DATA.get());
                serverPlayer.connection.send(new ClientboundMagniaDataPayload(target.getId(), data));
            }
            if (target instanceof EndTrialSpawnable) {
                var data = target.getData(END_TRIAL_SPAWNABLE_DATA.get());
                serverPlayer.connection.send(new ClientboundEndTrialSpawnableDataPayload(target.getId(), data));
            }
        }
    }
    
    private static <T> Supplier<AttachmentType<T>> register(String name, Supplier<AttachmentType<T>> entry) {
        return RegistryHelper.register(NeoForgeRegistries.ATTACHMENT_TYPES, Enderscape.id(name), entry);
    }
}
