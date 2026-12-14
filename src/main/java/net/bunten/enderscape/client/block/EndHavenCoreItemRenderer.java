package net.bunten.enderscape.client.block;

import com.mojang.blaze3d.vertex.PoseStack;
import net.bunten.enderscape.block.EndHavenCoreBlock;
import net.bunten.enderscape.block.state.EndHavenCoreState;
import net.bunten.enderscape.registry.EnderscapeBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** BEWLR stand-in for 3.0.7 EndHavenCoreSpecialRenderer: active shell + gateway cube. */
@OnlyIn(Dist.CLIENT)
public class EndHavenCoreItemRenderer extends BlockEntityWithoutLevelRenderer {

    public EndHavenCoreItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack pose, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        BlockState state = EnderscapeBlocks.END_HAVEN_CORE.get().defaultBlockState().setValue(EndHavenCoreBlock.STATE, EndHavenCoreState.ACTIVE);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, packedLight, packedOverlay);
        EndHavenCoreRenderer.renderSpecial(pose, buffers);
    }
}
