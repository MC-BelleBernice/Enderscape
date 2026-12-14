package net.bunten.enderscape.network;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.manager.EndHavenManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ServerboundRespawnFromEndHavenPayload() implements CustomPacketPayload {

    public static final Type<ServerboundRespawnFromEndHavenPayload> TYPE = new Type<>(Enderscape.id("respawn_from_end_haven"));
    public static final StreamCodec<FriendlyByteBuf, ServerboundRespawnFromEndHavenPayload> STREAM_CODEC = CustomPacketPayload.codec(
            ServerboundRespawnFromEndHavenPayload::write,
            ServerboundRespawnFromEndHavenPayload::new
    );

    private ServerboundRespawnFromEndHavenPayload(FriendlyByteBuf buf) {
        this();
    }

    public void write(FriendlyByteBuf buf) {
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ServerboundRespawnFromEndHavenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            EndHavenManager.setPendingRespawn(player);
        });
    }
}
