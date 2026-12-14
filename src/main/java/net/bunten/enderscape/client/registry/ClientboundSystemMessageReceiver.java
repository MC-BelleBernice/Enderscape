package net.bunten.enderscape.client.registry;

import net.bunten.enderscape.network.ClientboundSystemMessagePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class ClientboundSystemMessageReceiver {

    public static void receiveSystemMessagePayload(ClientboundSystemMessagePayload payload, IPayloadContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;

        minecraft.execute(() -> {
            if (player != null) {
                player.sendSystemMessage(Component.translatable(payload.translationKey()));
            }
        });
    }
}
