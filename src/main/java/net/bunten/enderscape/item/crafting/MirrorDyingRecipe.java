package net.bunten.enderscape.item.crafting;

import net.bunten.enderscape.registry.EnderscapeDataComponents;
import net.bunten.enderscape.registry.EnderscapeItems;
import net.bunten.enderscape.registry.EnderscapeRecipeSerializers;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class MirrorDyingRecipe extends CustomRecipe {

    public MirrorDyingRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        int mirrorIndex = getMirror(input);
        if (mirrorIndex < 0) {
            return false;
        }
        return getDye(input, mirrorIndex) >= 0;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        int mirrorIndex = getMirror(input);
        if (mirrorIndex < 0) {
            return ItemStack.EMPTY;
        }
        int dyeIndex = getDye(input, mirrorIndex);
        if (dyeIndex < 0) {
            return ItemStack.EMPTY;
        }

        ItemStack mirror = input.getItem(mirrorIndex).copy();
        DyeColor color = ((DyeItem) input.getItem(dyeIndex).getItem()).getDyeColor();
        mirror.set(EnderscapeDataComponents.DYE_COLOR, color);
        return mirror;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    private static int getMirror(CraftingInput input) {
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(EnderscapeItems.MIRROR.get())) {
                return i;
            }
        }
        return -1;
    }

    private static int getDye(CraftingInput input, int mirrorIndex) {
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty() || i == mirrorIndex) {
                continue;
            }
            if (canUseAsDye(stack, input.getItem(mirrorIndex))) {
                return i;
            }
        }
        return -1;
    }

    private static boolean canUseAsDye(ItemStack stack, ItemStack tool) {
        if (stack.getItem() instanceof DyeItem dye) {
            DyeColor color = dye.getDyeColor();
            return !tool.has(EnderscapeDataComponents.DYE_COLOR) || !color.equals(tool.get(EnderscapeDataComponents.DYE_COLOR));
        }
        return false;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return EnderscapeRecipeSerializers.MIRROR_DYING.get();
    }
}
