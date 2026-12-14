package net.bunten.enderscape.item.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.bunten.enderscape.entity.DashJumpUser;
import net.bunten.enderscape.item.ItemStackContext;
import net.bunten.enderscape.item.component.value.ContextualValue;
import net.bunten.enderscape.item.component.value.DashCharge;
import net.bunten.enderscape.manager.DashJumpManager;
import net.bunten.enderscape.network.ClientboundDashJumpPayload;
import net.bunten.enderscape.network.ClientboundDashJumpSoundPayload;
import net.bunten.enderscape.registry.EnderscapeCriteria;
import net.bunten.enderscape.registry.EnderscapeGameEvents;
import net.bunten.enderscape.registry.EnderscapeItemSounds;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.stats.Stats;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import static net.bunten.enderscape.registry.EnderscapeDataComponents.DASH_JUMP;

public record DashJump(
        DashPower power,
        DashCharge charge,
        ContextualValue durabilityDamage,
        ContextualValue foodExhaustion,
        Holder<SoundEvent> sound,
        float particleDuration,
        boolean stopUsingAfterwards
) {

    public static final DashPower DEFAULT_DASH_POWER = new DashPower(
            new Vec2(2.35F, 0.35F),
            0.7F
    );

    public static final ContextualValue DEFAULT_DURABILITY_DAMAGE = new ContextualValue(5.0F, 2.0F);
    public static final ContextualValue DEFAULT_FOOD_EXHAUSTION = new ContextualValue(4.0F, 4.0F);
    public static final Holder<SoundEvent> DEFAULT_DASH_SOUND = EnderscapeItemSounds.RUBBLE_SHIELD_DASH;

    public static final float DEFAULT_PARTICLE_DURATION = 3.0F;
    public static final boolean DEFAULT_STOP_USING_AFTERWARDS = true;

    public static final Codec<DashJump> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                    DashPower.CODEC.optionalFieldOf("power", DEFAULT_DASH_POWER).forGetter(DashJump::power),
                    DashCharge.CODEC.optionalFieldOf("charge", DashCharge.DEFAULT).forGetter(DashJump::charge),
                    ContextualValue.CODEC.optionalFieldOf("durability_damage", DEFAULT_DURABILITY_DAMAGE).forGetter(DashJump::durabilityDamage),
                    ContextualValue.CODEC.optionalFieldOf("food_exhaustion", DEFAULT_DURABILITY_DAMAGE).forGetter(DashJump::foodExhaustion),
                    SoundEvent.CODEC.optionalFieldOf("sound", DEFAULT_DASH_SOUND).forGetter(DashJump::sound),
                    ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("particle_duration", DEFAULT_PARTICLE_DURATION).forGetter(DashJump::particleDuration),
                    Codec.BOOL.optionalFieldOf("stop_using_afterwards", DEFAULT_STOP_USING_AFTERWARDS).forGetter(DashJump::stopUsingAfterwards)
            ).apply(instance, DashJump::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, DashJump> STREAM_CODEC = StreamCodec.of(
            (buf, value) -> {
                DashPower.STREAM_CODEC.encode(buf, value.power());
                DashCharge.STREAM_CODEC.encode(buf, value.charge());
                ContextualValue.STREAM_CODEC.encode(buf, value.durabilityDamage());
                ContextualValue.STREAM_CODEC.encode(buf, value.foodExhaustion());
                SoundEvent.STREAM_CODEC.encode(buf, value.sound());
                ByteBufCodecs.FLOAT.encode(buf, value.particleDuration());
                ByteBufCodecs.BOOL.encode(buf, value.stopUsingAfterwards());
            },
            buf -> new DashJump(
                    DashPower.STREAM_CODEC.decode(buf),
                    DashCharge.STREAM_CODEC.decode(buf),
                    ContextualValue.STREAM_CODEC.decode(buf),
                    ContextualValue.STREAM_CODEC.decode(buf),
                    SoundEvent.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf)
            )
    );

    public static final DashJump DEFAULT = new DashJump(
            DEFAULT_DASH_POWER,
            DashCharge.DEFAULT,
            DEFAULT_DURABILITY_DAMAGE,
            DEFAULT_FOOD_EXHAUSTION,
            DEFAULT_DASH_SOUND,
            DEFAULT_PARTICLE_DURATION,
            DEFAULT_STOP_USING_AFTERWARDS
    );

    public static boolean apply(ServerLevel level, ServerPlayer player, ItemStack stack) {
        ItemStackContext context = new ItemStackContext(stack, level, player);
        DashJump dash = stack.get(DASH_JUMP);

        if (DashJumpManager.getChargeProgress(player) >= 0.875F && DashJumpManager.hasFoodOrIsCreative(player) && player.onGround() && !player.isInLiquid() && (!FueledTool.is(stack) || FueledTool.fuelExceedsCost(context))) {
            Vec3 pos = player.position();
            level.sendParticles(ParticleTypes.POOF, pos.x, pos.y + 0.5, pos.z, 5, 0, 0, 0, 0.1);

            level.players().stream().filter(other -> other.distanceToSqr(pos) < 4096).forEach(other -> other.connection.send(new ClientboundDashJumpSoundPayload(player.getId(), dash.sound().value().getLocation())));

            DashJumpUser.setDashed(player, true);
            DashJumpUser.setDashTicks(player, (int) (dash.particleDuration() * 20));

            if (dash.stopUsingAfterwards()) {
                player.stopUsingItem();
                stack.finishUsingItem(player.level(), player);
            }

            player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
            player.gameEvent(EnderscapeGameEvents.DASH_JUMP);

            EnderscapeCriteria.DASH_JUMP.trigger(player, stack);
            player.connection.send(new ClientboundDashJumpPayload(dash.power().calculate(player)));
            FueledTool.useFuelOrDamage(context, dash.durabilityDamage().calculate(player).asInteger(), ServerPlayer.getSlotForHand(player.getUsedItemHand()));

            player.causeFoodExhaustion(dash.foodExhaustion().calculate(player).asFloat());

            return true;
        }

        return false;
    }
}