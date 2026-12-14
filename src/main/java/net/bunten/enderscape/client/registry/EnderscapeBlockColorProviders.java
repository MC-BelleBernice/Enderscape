package net.bunten.enderscape.client.registry;

import net.bunten.enderscape.client.block.BlinklightColorProvider;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

import static net.bunten.enderscape.registry.EnderscapeBlocks.*;

public class EnderscapeBlockColorProviders {

    /** Flat stand-in for 3.0.7 {@code EnderscapeColors.VOID_LACHRYMA_LIGHT_BLUE} (no NoiseBasedTintSource). */
    public static final int VOID_LACHRYMA_LIGHT_BLUE = 0xADADCC;

    @SubscribeEvent
    public static void registerBlockColorHandlers(RegisterColorHandlersEvent.Block event) {
        event.register(new BlinklightColorProvider(), BLINKLAMP.get(), BLINKLIGHT_VINES_BODY.get(), BLINKLIGHT_VINES_HEAD.get());
        event.register(
                (state, level, pos, tintIndex) -> VOID_LACHRYMA_LIGHT_BLUE,
                VOID_LACHRYMA.get(),
                VOID_LACHRYMA_CAULDRON.get()
        );
    }
}