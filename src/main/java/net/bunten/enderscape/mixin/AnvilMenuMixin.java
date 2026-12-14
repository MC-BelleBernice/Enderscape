package net.bunten.enderscape.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.bunten.enderscape.registry.tag.EnderscapeItemTags;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import static net.bunten.enderscape.item.component.FueledTool.currentFuel;
import static net.bunten.enderscape.item.component.FueledTool.is;
import static net.bunten.enderscape.item.component.FueledTool.maxFuel;
import static net.bunten.enderscape.item.component.FueledTool.setFuel;

@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {

    @WrapOperation(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isDamageableItem()Z", ordinal = 1))
    public boolean Enderscape$allowCombiningFueledTools(ItemStack stack, Operation<Boolean> original) {
        return (original.call(stack) || is(stack)) && !stack.is(EnderscapeItemTags.CANNOT_COMBINE_IN_ANVIL);
    }

    @WrapOperation(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/ResultContainer;setItem(ILnet/minecraft/world/item/ItemStack;)V", ordinal = 4))
    public void Enderscape$combineFuelAmounts(ResultContainer container, int i, ItemStack result, Operation<Void> original) {
        AnvilMenu menu = (AnvilMenu) (Object) this;
        ItemStack input1 = menu.getSlot(0).getItem().copy();
        ItemStack input2 = menu.getSlot(1).getItem().copy();

        if (is(input1) && is(input2) && is(result)) {
            setFuel(result, Math.min(maxFuel(result), currentFuel(input1) + currentFuel(input2)));
        }

        original.call(container, i, result);
    }
}
