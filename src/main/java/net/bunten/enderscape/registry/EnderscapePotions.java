package net.bunten.enderscape.registry;

import net.bunten.enderscape.Enderscape;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;

import java.util.function.Supplier;

import static net.bunten.enderscape.registry.EnderscapeItems.DRIFT_JELLY_BOTTLE;
import static net.bunten.enderscape.registry.EnderscapeItems.PURUBERRY;

@EventBusSubscriber(modid = Enderscape.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class EnderscapePotions {

    public static final Holder<Potion> LOW_GRAVITY = register("low_gravity", () -> new Potion("low_gravity", new MobEffectInstance(EnderscapeMobEffects.LOW_GRAVITY, 1200)));
    public static final Holder<Potion> LONG_LOW_GRAVITY = register("long_low_gravity", () -> new Potion("low_gravity", new MobEffectInstance(EnderscapeMobEffects.LOW_GRAVITY, 2400)));
    public static final Holder<Potion> VOID_PURIFICATION = register("void_purification", () -> new Potion("void_purification", new MobEffectInstance(EnderscapeMobEffects.VOID_PURIFICATION, 1800)));
    public static final Holder<Potion> LONG_VOID_PURIFICATION = register("long_void_purification", () -> new Potion("void_purification", new MobEffectInstance(EnderscapeMobEffects.VOID_PURIFICATION, 4800)));
    public static final Holder<Potion> STRONG_VOID_PURIFICATION = register("strong_void_purification", () -> new Potion("void_purification", new MobEffectInstance(EnderscapeMobEffects.VOID_PURIFICATION, 600, 1)));
    public static final Holder<Potion> VOID_RESISTANCE = register("void_resistance", () -> new Potion("void_resistance", new MobEffectInstance(EnderscapeMobEffects.VOID_RESISTANCE, 60 * 20)));
    public static final Holder<Potion> LONG_VOID_RESISTANCE = register("long_void_resistance", () -> new Potion("void_resistance", new MobEffectInstance(EnderscapeMobEffects.VOID_RESISTANCE, 180 * 20)));
    public static final Holder<Potion> VOID_CORRUPTION = register("void_corruption", () -> new Potion("void_corruption", new MobEffectInstance(EnderscapeMobEffects.VOID_CORRUPTION, 40 * 20)));
    public static final Holder<Potion> LONG_VOID_CORRUPTION = register("long_void_corruption", () -> new Potion("void_corruption", new MobEffectInstance(EnderscapeMobEffects.VOID_CORRUPTION, 80 * 20)));
    public static final Holder<Potion> STRONG_VOID_CORRUPTION = register("strong_void_corruption", () -> new Potion("void_corruption", new MobEffectInstance(EnderscapeMobEffects.VOID_CORRUPTION, 20 * 20, 1)));

    private static Holder<Potion> register(String name, Supplier<Potion> potion) {
        return RegistryHelper.registerForHolder(BuiltInRegistries.POTION, Enderscape.id(name), potion);
    }

    @SubscribeEvent
    public static void registerRecipes(RegisterBrewingRecipesEvent event) {
        var builder = event.getBuilder();
        builder.addMix(
                Potions.AWKWARD,
                DRIFT_JELLY_BOTTLE.get(),
                LOW_GRAVITY
        );

        builder.addMix(
                LOW_GRAVITY,
                Items.REDSTONE,
                LONG_LOW_GRAVITY
        );

        builder.addMix(Potions.AWKWARD, PURUBERRY.get(), VOID_PURIFICATION);
        builder.addMix(VOID_PURIFICATION, Items.REDSTONE, LONG_VOID_PURIFICATION);
        builder.addMix(VOID_PURIFICATION, Items.GLOWSTONE_DUST, STRONG_VOID_PURIFICATION);

        // Base void_corruption / void_resistance have no awkward ingredient in 3.0.7 datapacks (creative/loot only);
        // redstone/glowstone extensions match Fabric brewing recipes.
        builder.addMix(VOID_RESISTANCE, Items.REDSTONE, LONG_VOID_RESISTANCE);
        builder.addMix(VOID_CORRUPTION, Items.REDSTONE, LONG_VOID_CORRUPTION);
        builder.addMix(VOID_CORRUPTION, Items.GLOWSTONE_DUST, STRONG_VOID_CORRUPTION);
    }
}