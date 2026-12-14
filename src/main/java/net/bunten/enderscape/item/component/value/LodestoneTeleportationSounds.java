package net.bunten.enderscape.item.component.value;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.bunten.enderscape.registry.EnderscapeItemSounds;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvent;

public record LodestoneTeleportationSounds(
        Holder<SoundEvent> link,
        Holder<SoundEvent> teleportFailure,
        Holder<SoundEvent> teleportSuccess,
        Holder<SoundEvent> transdimensionalTravel
) {

    private static final Holder<SoundEvent> DEFAULT_LINK_SOUND = EnderscapeItemSounds.MIRROR_LINK;
    private static final Holder<SoundEvent> DEFAULT_TELEPORT_FAILURE = EnderscapeItemSounds.MIRROR_FAILURE;
    private static final Holder<SoundEvent> DEFAULT_TELEPORT_SUCCESS = EnderscapeItemSounds.MIRROR_TELEPORT;
    private static final Holder<SoundEvent> DEFAULT_TRANSDIMENSIONAL_TRAVEL = EnderscapeItemSounds.MIRROR_TRANSDIMENSIONAL_TRAVEL;

    public static final Codec<LodestoneTeleportationSounds> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                    SoundEvent.CODEC.optionalFieldOf("link", DEFAULT_LINK_SOUND).forGetter(LodestoneTeleportationSounds::link),
                    SoundEvent.CODEC.optionalFieldOf("teleport_failure", DEFAULT_TELEPORT_FAILURE).forGetter(LodestoneTeleportationSounds::teleportFailure),
                    SoundEvent.CODEC.optionalFieldOf("teleport_success", DEFAULT_TELEPORT_SUCCESS).forGetter(LodestoneTeleportationSounds::teleportSuccess),
                    SoundEvent.CODEC.optionalFieldOf("transdimensional_travel", DEFAULT_TRANSDIMENSIONAL_TRAVEL).forGetter(LodestoneTeleportationSounds::transdimensionalTravel)
            ).apply(instance, LodestoneTeleportationSounds::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, LodestoneTeleportationSounds> STREAM_CODEC = StreamCodec.composite(
            SoundEvent.STREAM_CODEC,
            LodestoneTeleportationSounds::link,
            SoundEvent.STREAM_CODEC,
            LodestoneTeleportationSounds::teleportFailure,
            SoundEvent.STREAM_CODEC,
            LodestoneTeleportationSounds::teleportSuccess,
            SoundEvent.STREAM_CODEC,
            LodestoneTeleportationSounds::transdimensionalTravel,
            LodestoneTeleportationSounds::new
    );

    public static final LodestoneTeleportationSounds DEFAULT = new LodestoneTeleportationSounds(
            DEFAULT_LINK_SOUND,
            DEFAULT_TELEPORT_FAILURE,
            DEFAULT_TELEPORT_SUCCESS,
            DEFAULT_TRANSDIMENSIONAL_TRAVEL
    );
}
