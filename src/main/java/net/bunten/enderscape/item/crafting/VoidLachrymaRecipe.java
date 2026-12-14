package net.bunten.enderscape.item.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.registry.EnderscapeEntitySounds;
import net.bunten.enderscape.registry.EnderscapeParticles;
import net.bunten.enderscape.registry.EnderscapeRecipeSerializers;
import net.bunten.enderscape.registry.RegistryHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.function.Supplier;

public class VoidLachrymaRecipe implements Recipe<SingleRecipeInput> {

    public static final float DEFAULT_CONVERSION_CHANCE = 1.0F;
    public static final float DEFAULT_MINIMUM_VOIDED_PERCENTAGE = 1.0F;

    /**
     * Fabric 3.0.7 datapacks use a bare item id for {@code input}; NeoForge {@link Ingredient#CODEC} needs an object or array.
     */
    public static final Codec<Ingredient> INPUT_CODEC = Codec.withAlternative(
            Ingredient.CODEC,
            ResourceLocation.CODEC.flatXmap(
                    id -> BuiltInRegistries.ITEM.getOptional(id)
                            .map(item -> DataResult.success(Ingredient.of(item)))
                            .orElseGet(() -> DataResult.error(() -> "Unknown item: " + id)),
                    ingredient -> {
                        ItemStack[] items = ingredient.getItems();
                        if (items.length != 1) {
                            return DataResult.error(() -> "Expected single-item void lachryma input");
                        }
                        Item item = items[0].getItem();
                        return DataResult.success(BuiltInRegistries.ITEM.getKey(item));
                    }
            )
    );

    public static final Supplier<RecipeType<VoidLachrymaRecipe>> TYPE = RegistryHelper.register(
            BuiltInRegistries.RECIPE_TYPE,
            Enderscape.id("void_lachryma"),
            () -> RecipeType.simple(Enderscape.id("void_lachryma"))
    );

    public static final MapCodec<VoidLachrymaRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    INPUT_CODEC.fieldOf("input").forGetter(VoidLachrymaRecipe::input),
                    ItemStack.CODEC.fieldOf("result").forGetter(VoidLachrymaRecipe::result),
                    SoundEvent.CODEC.optionalFieldOf("sound").forGetter(recipe -> Optional.of(recipe.sound)),
                    ParticleTypes.CODEC.optionalFieldOf("particle").forGetter(recipe -> Optional.of(recipe.particle)),
                    com.mojang.serialization.Codec.FLOAT.optionalFieldOf("average_chance_per_second").forGetter(recipe -> Optional.of(recipe.averageChancePerSecond)),
                    com.mojang.serialization.Codec.FLOAT.optionalFieldOf("minimum_voided_percentage").forGetter(recipe -> Optional.of(recipe.minimumVoidedPercentage))
            ).apply(instance, VoidLachrymaRecipe::decode)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, VoidLachrymaRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC,
            VoidLachrymaRecipe::input,
            ItemStack.STREAM_CODEC,
            VoidLachrymaRecipe::result,
            SoundEvent.STREAM_CODEC,
            VoidLachrymaRecipe::sound,
            ParticleTypes.STREAM_CODEC,
            VoidLachrymaRecipe::particle,
            ByteBufCodecs.FLOAT,
            VoidLachrymaRecipe::averageChancePerSecond,
            ByteBufCodecs.FLOAT,
            VoidLachrymaRecipe::minimumVoidedPercentage,
            VoidLachrymaRecipe::new
    );

    private final Ingredient input;
    private final ItemStack result;
    private final Holder<SoundEvent> sound;
    private final ParticleOptions particle;
    private final float averageChancePerSecond;
    private final float minimumVoidedPercentage;

    private static VoidLachrymaRecipe decode(
            Ingredient input,
            ItemStack result,
            Optional<Holder<SoundEvent>> sound,
            Optional<ParticleOptions> particle,
            Optional<Float> averageChancePerSecond,
            Optional<Float> minimumVoidedPercentage
    ) {
        return new VoidLachrymaRecipe(
                input,
                result,
                sound.orElse(EnderscapeEntitySounds.ITEM_VOID_LACHRYMA_CORRUPTION),
                particle.orElseGet(() -> EnderscapeParticles.VOID_POOF.get()),
                averageChancePerSecond.orElse(DEFAULT_CONVERSION_CHANCE),
                minimumVoidedPercentage.orElse(DEFAULT_MINIMUM_VOIDED_PERCENTAGE)
        );
    }

    public VoidLachrymaRecipe(
            Ingredient input,
            ItemStack result,
            Holder<SoundEvent> sound,
            ParticleOptions particle,
            float averageChancePerSecond,
            float minimumVoidedPercentage
    ) {
        this.input = input;
        this.result = result;
        this.sound = sound;
        this.particle = particle;
        this.averageChancePerSecond = averageChancePerSecond;
        this.minimumVoidedPercentage = minimumVoidedPercentage;
    }

    public Ingredient input() {
        return input;
    }

    public ItemStack result() {
        return result;
    }

    public Holder<SoundEvent> sound() {
        return sound;
    }

    public ParticleOptions particle() {
        return particle;
    }

    public float averageChancePerSecond() {
        return averageChancePerSecond;
    }

    public float minimumVoidedPercentage() {
        return minimumVoidedPercentage;
    }

    public float averageChance() {
        return averageChancePerSecond() / 20.0F;
    }

    public ItemStack createConvertedStack(ItemStack original) {
        ItemStack stack = result.copyWithCount(original.getCount());
        stack.applyComponents(original.getComponentsPatch());
        return stack;
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
        return ItemStack.EMPTY;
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
    public RecipeSerializer<?> getSerializer() {
        return EnderscapeRecipeSerializers.VOID_LACHRYMA.get();
    }

    @Override
    public RecipeType<?> getType() {
        return TYPE.get();
    }

    public static final class Serializer implements RecipeSerializer<VoidLachrymaRecipe> {

        @Override
        public MapCodec<VoidLachrymaRecipe> codec() {
            return MAP_CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, VoidLachrymaRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}