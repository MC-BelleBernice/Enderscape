package net.bunten.enderscape.item.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.item.crafting.value.RustleRecipeEffects;
import net.bunten.enderscape.registry.EnderscapeRecipeSerializers;
import net.bunten.enderscape.registry.RegistryHelper;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;

public class RustleRecipe implements Recipe<SingleRecipeInput> {

    public static final Supplier<RecipeType<RustleRecipe>> TYPE = RegistryHelper.register(
            BuiltInRegistries.RECIPE_TYPE,
            Enderscape.id("rustle"),
            () -> RecipeType.simple(Enderscape.id("rustle"))
    );

    public static final MapCodec<RustleRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    VoidLachrymaRecipe.INPUT_CODEC.fieldOf("input").forGetter(RustleRecipe::input),
                    ItemStack.CODEC.fieldOf("result").forGetter(RustleRecipe::result),
                    RustleRecipeEffects.CODEC.optionalFieldOf("effects").forGetter(recipe -> java.util.Optional.of(recipe.effects())),
                    Codec.FLOAT.fieldOf("experience").forGetter(RustleRecipe::experience)
            ).apply(instance, RustleRecipe::decode)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, RustleRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC,
            RustleRecipe::input,
            ItemStack.STREAM_CODEC,
            RustleRecipe::result,
            RustleRecipeEffects.STREAM_CODEC,
            RustleRecipe::effects,
            ByteBufCodecs.FLOAT,
            RustleRecipe::experience,
            RustleRecipe::new
    );

    private final Ingredient input;
    private final ItemStack result;
    private final RustleRecipeEffects effects;
    private final float experience;

    private static RustleRecipe decode(Ingredient input, ItemStack result, java.util.Optional<RustleRecipeEffects> effects, float experience) {
        return new RustleRecipe(input, result, effects.orElseGet(RustleRecipeEffects::defaults), experience);
    }

    public RustleRecipe(Ingredient input, ItemStack result, RustleRecipeEffects effects, float experience) {
        this.input = input;
        this.result = result;
        this.effects = effects;
        this.experience = experience;
    }

    public Ingredient input() {
        return input;
    }

    public ItemStack result() {
        return result;
    }

    public RustleRecipeEffects effects() {
        return effects;
    }

    public float experience() {
        return experience;
    }

    @Override
    public boolean matches(SingleRecipeInput recipeInput, Level level) {
        return input.test(recipeInput.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput recipeInput, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return EnderscapeRecipeSerializers.RUSTLE.get();
    }

    @Override
    public RecipeType<?> getType() {
        return TYPE.get();
    }

    public static final class Serializer implements RecipeSerializer<RustleRecipe> {

        @Override
        public MapCodec<RustleRecipe> codec() {
            return MAP_CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, RustleRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
