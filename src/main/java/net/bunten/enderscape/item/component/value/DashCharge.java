package net.bunten.enderscape.item.component.value;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record DashCharge(
        ContextualValue duration,
        boolean depleteAfterCharging
) {

    public static final DashCharge DEFAULT = new DashCharge(new ContextualValue(1.0F, 2.0F), true);

    public static final Codec<DashCharge> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                    ContextualValue.CODEC.fieldOf("duration").forGetter(DashCharge::duration),
                    Codec.BOOL.fieldOf("deplete_after_charging").forGetter(DashCharge::depleteAfterCharging)
            ).apply(instance, DashCharge::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, DashCharge> STREAM_CODEC = StreamCodec.composite(
            ContextualValue.STREAM_CODEC,
            DashCharge::duration,
            ByteBufCodecs.BOOL,
            DashCharge::depleteAfterCharging,
            DashCharge::new
    );
}
