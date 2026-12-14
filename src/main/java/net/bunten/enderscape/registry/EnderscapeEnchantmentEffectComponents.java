package net.bunten.enderscape.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.bunten.enderscape.Enderscape;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.enchantment.ConditionalEffect;
import net.minecraft.world.item.enchantment.effects.EnchantmentValueEffect;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.Vec2;

import java.util.List;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public class EnderscapeEnchantmentEffectComponents {

    public static final Codec<Vec2> VEC2_PAIR = Codec.FLOAT.listOf().comapFlatMap(
            list -> list.size() == 2
                    ? DataResult.success(new Vec2(list.get(0), list.get(1)))
                    : DataResult.error(() -> "Vec2 needs exactly 2 floats"),
            vec -> List.of(vec.x, vec.y)
    );

    public static final Supplier<DataComponentType<EnchantmentValueEffect>> LODESTONE_TELEPORTATION_DISTANCE_TO_INCREASE_COST = register("lodestone_teleportation_distance_to_increase_cost", builder -> builder.persistent(EnchantmentValueEffect.CODEC));
    public static final Supplier<DataComponentType<EnchantmentValueEffect>> LODESTONE_TELEPORTATION_MAXIMUM_RANGE = register("lodestone_teleportation_maximum_range", builder -> builder.persistent(EnchantmentValueEffect.CODEC));
    public static final Supplier<DataComponentType<EnchantmentValueEffect>> LODESTONE_TELEPORTATION_ENABLE_TRANSDIMENSIONAL = register("lodestone_teleportation_enable_transdimensional", builder -> builder.persistent(EnchantmentValueEffect.CODEC));
    public static final Supplier<DataComponentType<EnchantmentValueEffect>> MAGNET_ENABLE_DEPOSIT_INTO_BUNDLES = register("magnet_enable_deposit_into_bundles", builder -> builder.persistent(EnchantmentValueEffect.CODEC));
    public static final Supplier<DataComponentType<EnchantmentValueEffect>> STUN_ATTACK_COOLDOWN_TIME = register("stun_attack_cooldown_time", builder -> builder.persistent(EnchantmentValueEffect.CODEC));
    public static final Supplier<DataComponentType<EnchantmentValueEffect>> STUN_ATTACK_EFFECT_DURATION = register("stun_attack_effect_duration", builder -> builder.persistent(EnchantmentValueEffect.CODEC));
    public static final Supplier<DataComponentType<List<Holder<SoundEvent>>>> STUN_ATTACK_SOUND = register("stun_attack_sound", builder -> builder.persistent(SoundEvent.CODEC.listOf()));
    public static final Supplier<DataComponentType<List<Vec2>>> AREA_OF_EFFECT_STUN_ATTACK_RADIUS = register("area_of_effect_stun_attack_radius", builder -> builder.persistent(VEC2_PAIR.listOf()));
    public static final Supplier<DataComponentType<List<ConditionalEffect<EnchantmentValueEffect>>>> INTEGER_COUNTER_THRESHOLD = register("integer_counter_threshold", builder -> builder.persistent(ConditionalEffect.codec(EnchantmentValueEffect.CODEC, LootContextParamSets.ENCHANTED_ITEM).listOf()));

    private static <T> Supplier<DataComponentType<T>> register(String name, UnaryOperator<DataComponentType.Builder<T>> operator) {
        return RegistryHelper.register(BuiltInRegistries.ENCHANTMENT_EFFECT_COMPONENT_TYPE, Enderscape.id(name), () -> operator.apply(DataComponentType.builder()).build());
    }
}