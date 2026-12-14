package net.bunten.enderscape.item.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.bunten.enderscape.item.component.value.LodestoneTeleportationRules;
import net.bunten.enderscape.item.component.value.LodestoneTeleportationSounds;
import net.bunten.enderscape.item.component.value.LodestoneTeleportationVisuals;
import net.bunten.enderscape.registry.EnderscapeDataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

public record LodestoneTeleportation(
        boolean nameHasPrefix,
        LodestoneTeleportationRules rules,
        LodestoneTeleportationVisuals visuals,
        LodestoneTeleportationSounds sounds
) {

    private static final boolean DEFAULT_NAME_HAS_PREFIX = false;

    public static final Codec<LodestoneTeleportation> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                    Codec.BOOL.optionalFieldOf("name_has_prefix", DEFAULT_NAME_HAS_PREFIX).forGetter(LodestoneTeleportation::nameHasPrefix),
                    LodestoneTeleportationRules.CODEC.optionalFieldOf("rules", LodestoneTeleportationRules.DEFAULT).forGetter(LodestoneTeleportation::rules),
                    LodestoneTeleportationVisuals.CODEC.optionalFieldOf("visuals", LodestoneTeleportationVisuals.DEFAULT).forGetter(LodestoneTeleportation::visuals),
                    LodestoneTeleportationSounds.CODEC.optionalFieldOf("sounds", LodestoneTeleportationSounds.DEFAULT).forGetter(LodestoneTeleportation::sounds)
            ).apply(instance, LodestoneTeleportation::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, LodestoneTeleportation> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL,
            LodestoneTeleportation::nameHasPrefix,
            LodestoneTeleportationRules.STREAM_CODEC,
            LodestoneTeleportation::rules,
            LodestoneTeleportationVisuals.STREAM_CODEC,
            LodestoneTeleportation::visuals,
            LodestoneTeleportationSounds.STREAM_CODEC,
            LodestoneTeleportation::sounds,
            LodestoneTeleportation::new
    );

    public static final LodestoneTeleportation DEFAULT = new LodestoneTeleportation(
            DEFAULT_NAME_HAS_PREFIX,
            LodestoneTeleportationRules.DEFAULT,
            LodestoneTeleportationVisuals.DEFAULT,
            LodestoneTeleportationSounds.DEFAULT
    );

    public static LodestoneTeleportation get(ItemStack stack) {
        LodestoneTeleportation value = stack.get(EnderscapeDataComponents.LODESTONE_TELEPORTATION);
        return value != null ? value : DEFAULT;
    }
}
