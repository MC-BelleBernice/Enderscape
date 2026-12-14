package net.bunten.enderscape.client.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.bunten.enderscape.block.EndHavenCoreBlock;
import net.bunten.enderscape.block.EndHavenCoreBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.function.Predicate;

@OnlyIn(Dist.CLIENT)
public class EndHavenCoreRenderer implements BlockEntityRenderer<EndHavenCoreBlockEntity> {

    public EndHavenCoreRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(EndHavenCoreBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (!EndHavenCoreBlock.isActive(entity.getBlockState())) {
            return;
        }
        renderCube(pose, buffers.getBuffer(RenderType.endGateway()), entity::shouldRenderFace);
    }

    /** Item path: gateway cube with all faces (3.0.7 submitSpecial equivalent). */
    public static void renderSpecial(PoseStack pose, MultiBufferSource buffers) {
        renderCube(pose, buffers.getBuffer(RenderType.endGateway()), direction -> true);
    }

    private static void renderCube(PoseStack poseStack, VertexConsumer consumer, Predicate<Direction> faceFilter) {
        Matrix4f pose = poseStack.last().pose();
        float inset = 0.05F;
        renderFace(pose, consumer, faceFilter, 0.0F + inset, 1.0F - inset, 0.0F + inset, 1.0F - inset, 1.0F - inset, 1.0F - inset, 1.0F - inset, 1.0F - inset, Direction.SOUTH);
        renderFace(pose, consumer, faceFilter, 0.0F + inset, 1.0F - inset, 1.0F - inset, 0.0F + inset, 0.0F + inset, 0.0F + inset, 0.0F + inset, 0.0F + inset, Direction.NORTH);
        renderFace(pose, consumer, faceFilter, 1.0F - inset, 1.0F - inset, 1.0F - inset, 0.0F + inset, 0.0F + inset, 1.0F - inset, 1.0F - inset, 0.0F + inset, Direction.EAST);
        renderFace(pose, consumer, faceFilter, 0.0F + inset, 0.0F + inset, 0.0F + inset, 1.0F - inset, 0.0F + inset, 1.0F - inset, 1.0F - inset, 0.0F + inset, Direction.WEST);
        renderFace(pose, consumer, faceFilter, 0.0F + inset, 1.0F - inset, 0.0F + inset, 0.0F + inset, 0.0F + inset, 0.0F + inset, 1.0F - inset, 1.0F - inset, Direction.DOWN);
        renderFace(pose, consumer, faceFilter, 0.0F + inset, 1.0F - inset, 1.0F - inset, 1.0F - inset, 1.0F - inset, 1.0F - inset, 0.0F + inset, 0.0F + inset, Direction.UP);
    }

    private static void renderFace(
            Matrix4f pose,
            VertexConsumer consumer,
            Predicate<Direction> faceFilter,
            float x0,
            float x1,
            float y0,
            float y1,
            float z0,
            float z1,
            float z2,
            float z3,
            Direction direction
    ) {
        if (faceFilter.test(direction)) {
            consumer.addVertex(pose, x0, y0, z0);
            consumer.addVertex(pose, x1, y0, z1);
            consumer.addVertex(pose, x1, y1, z2);
            consumer.addVertex(pose, x0, y1, z3);
        }
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
