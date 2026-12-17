package net.efkrdnz.minefinitygauntlet.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.efkrdnz.minefinitygauntlet.block.entity.IllusionBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

public class IllusionBlockEntityRenderer implements BlockEntityRenderer<IllusionBlockEntity> {
    public IllusionBlockEntityRenderer(Context context) {
    }

    public void render(IllusionBlockEntity illusion, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = illusion.getMimickedState();
        VertexConsumer translucent = new IllusionBlockEntityRenderer.HalfAlphaVertexConsumer(bufferSource.getBuffer(Sheets.translucentCullBlockSheet()));
        MultiBufferSource alphaBuffer = ignored -> translucent;
        Minecraft.getInstance()
            .getBlockRenderer()
            .renderSingleBlock(state, poseStack, alphaBuffer, packedLight, packedOverlay, ModelData.EMPTY, Sheets.translucentCullBlockSheet());
    }

    public boolean shouldRenderOffScreen(IllusionBlockEntity illusion) {
        return true;
    }

    private static final class HalfAlphaVertexConsumer implements VertexConsumer {
        private final VertexConsumer delegate;

        private HalfAlphaVertexConsumer(VertexConsumer delegate) {
            this.delegate = delegate;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.delegate.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            this.delegate.setColor(red, green, blue, Math.max(1, alpha / 2));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.delegate.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            this.delegate.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            this.delegate.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            this.delegate.setNormal(x, y, z);
            return this;
        }
    }
}
