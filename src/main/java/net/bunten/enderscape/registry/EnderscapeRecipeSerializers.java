package net.bunten.enderscape.registry;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.item.crafting.MirrorDyingRecipe;
import net.bunten.enderscape.item.crafting.RustleRecipe;
import net.bunten.enderscape.item.crafting.ToolFuelingRecipe;
import net.bunten.enderscape.item.crafting.VoidLachrymaRecipe;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;

import java.util.function.Supplier;

public class EnderscapeRecipeSerializers {

    public static final Supplier<RecipeSerializer<ToolFuelingRecipe>> TOOL_FUELING = register("tool_fueling", () -> new SimpleCraftingRecipeSerializer<>(ToolFuelingRecipe::new));
    public static final Supplier<RecipeSerializer<VoidLachrymaRecipe>> VOID_LACHRYMA = register("void_lachryma", VoidLachrymaRecipe.Serializer::new);
    public static final Supplier<RecipeSerializer<RustleRecipe>> RUSTLE = register("rustle", RustleRecipe.Serializer::new);
    public static final Supplier<RecipeSerializer<MirrorDyingRecipe>> MIRROR_DYING = register("mirror_dying", () -> new SimpleCraftingRecipeSerializer<>(MirrorDyingRecipe::new));

    private static <T extends Recipe<?>> Supplier<RecipeSerializer<T>> register(String name, Supplier<RecipeSerializer<T>> serializer) {
        return RegistryHelper.register(BuiltInRegistries.RECIPE_SERIALIZER, Enderscape.id(name), serializer);
    }
}