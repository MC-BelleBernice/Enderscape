package net.bunten.enderscape.network;

import net.bunten.enderscape.Enderscape;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ServerboundSpawnTotemParticlesPayload() implements CustomPacketPayload {
    public static final Type<ServerboundSpawnTotemParticlesPayload> TYPE = new Type<>(Enderscape.id("spawn_totem_particles"));
    public static final StreamCodec<FriendlyByteBuf, ServerboundSpawnTotemParticlesPayload> STREAM_CODEC = CustomPacketPayload.codec(ServerboundSpawnTotemParticlesPayload::write, ServerboundSpawnTotemParticlesPayload::new);

    private ServerboundSpawnTotemParticlesPayload(FriendlyByteBuf buf) {
        this();
    }

    public void write(FriendlyByteBuf buf) {
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ServerboundSpawnTotemParticlesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                player.serverLevel().sendParticles(
                        new ItemParticleOption(ParticleTypes.ITEM, Items.TOTEM_OF_UNDYING.getDefaultInstance()),
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        8,
                        0.2,
                        0.1,
                        0.2,
                        0.1
                );
            }
        });
    }
}
