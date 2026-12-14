package net.bunten.enderscape.registry;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.client.registry.ClientboundSystemMessageReceiver;
import net.bunten.enderscape.network.ClientboundSystemMessagePayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = Enderscape.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public class EnderscapeSystemMessageNetworking {

    @SuppressWarnings("Convert2MethodRef")
    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(ClientboundSystemMessagePayload.TYPE, ClientboundSystemMessagePayload.STREAM_CODEC, (payload, ctx) -> ClientboundSystemMessageReceiver.receiveSystemMessagePayload(payload, ctx));
    }
}
