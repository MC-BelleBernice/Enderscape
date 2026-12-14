package net.bunten.enderscape.item.crafting.value;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.bunten.enderscape.registry.EnderscapeEntitySounds;
import net.bunten.enderscape.registry.EnderscapeParticles;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvent;

public record RustleRecipeEffects(
        int swellDuration,
        float swellSoundPitch,
        Holder<SoundEvent> swellSound,
        Holder<SoundEvent> spitSound,
        ParticleOptions convertParticle
) {

    public static final int MAX_SWELL_DURATION = 200;

    public static final Codec<RustleRecipeEffects> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                    Codec.INT.optionalFieldOf("swell_duration", 20).forGetter(RustleRecipeEffects::swellDuration),
                    Codec.FLOAT.optionalFieldOf("swell_sound_pitch", 1.0F).forGetter(RustleRecipeEffects::swellSoundPitch),
                    SoundEvent.CODEC.optionalFieldOf("swell_sound").forGetter(effects -> java.util.Optional.of(effects.swellSound)),
                    SoundEvent.CODEC.optionalFieldOf("spit_sound").forGetter(effects -> java.util.Optional.of(effects.spitSound)),
                    ParticleTypes.CODEC.optionalFieldOf("convert_particle").forGetter(effects -> java.util.Optional.of(effects.convertParticle))
            ).apply(instance, RustleRecipeEffects::decode)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, RustleRecipeEffects> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT,
            RustleRecipeEffects::swellDuration,
            ByteBufCodecs.FLOAT,
            RustleRecipeEffects::swellSoundPitch,
            SoundEvent.STREAM_CODEC,
            RustleRecipeEffects::swellSound,
            SoundEvent.STREAM_CODEC,
            RustleRecipeEffects::spitSound,
            ParticleTypes.STREAM_CODEC,
            RustleRecipeEffects::convertParticle,
            RustleRecipeEffects::new
    );

    private static RustleRecipeEffects decode(
            int swellDuration,
            float swellSoundPitch,
            java.util.Optional<Holder<SoundEvent>> swellSound,
            java.util.Optional<Holder<SoundEvent>> spitSound,
            java.util.Optional<ParticleOptions> convertParticle
    ) {
        return new RustleRecipeEffects(
                Math.min(Math.max(swellDuration, 0), MAX_SWELL_DURATION),
                swellSoundPitch,
                swellSound.orElse(EnderscapeEntitySounds.RUSTLE_SWELL),
                spitSound.orElse(EnderscapeEntitySounds.RUSTLE_SPIT),
                convertParticle.orElseGet(() -> EnderscapeParticles.RUSTLE_CONVERTING.get())
        );
    }

    public static RustleRecipeEffects defaults() {
        return decode(20, 1.0F, java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty());
    }
}
