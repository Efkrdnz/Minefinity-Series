package net.efkrdnz.minefinitygauntlet.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.efkrdnz.minefinitygauntlet.client.BlackHoleClientShader;
import net.efkrdnz.minefinitygauntlet.entity.BlackholeEntity;
import net.minecraft.client.model.ChickenModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

public class BlackholeRenderer extends MobRenderer<BlackholeEntity, ChickenModel<BlackholeEntity>> {
    public BlackholeRenderer(Context context) {
        super(context, new ChickenModel<>(context.bakeLayer(ModelLayers.CHICKEN)), 0.0F);
    }

    public void render(BlackholeEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (BlackHoleClientShader.BLACKHOLE_RENDER_TYPE != null) {
            float timeSeconds = (entity.tickCount + partialTick) / 20.0F;
            if (BlackHoleClientShader.beginFrameCapture(timeSeconds)) {
                poseStack.pushPose();
                poseStack.translate(0.0, entity.getBbHeight() * 0.5, 0.0);
                poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
                int sizeData = entity.getEntityData().get(BlackholeEntity.DATA_size);
                float size = 0.5F + sizeData * 0.115F;
                poseStack.scale(size, size, size);
                VertexConsumer vc = bufferSource.getBuffer(BlackHoleClientShader.BLACKHOLE_RENDER_TYPE);
                Matrix4f m = poseStack.last().pose();
                vc.addVertex(m, -1.0F, -1.0F, 0.0F).setUv(0.0F, 1.0F);
                vc.addVertex(m, 1.0F, -1.0F, 0.0F).setUv(1.0F, 1.0F);
                vc.addVertex(m, 1.0F, 1.0F, 0.0F).setUv(1.0F, 0.0F);
                vc.addVertex(m, -1.0F, 1.0F, 0.0F).setUv(0.0F, 0.0F);
                poseStack.popPose();
            }
        }
    }

    public ResourceLocation getTextureLocation(BlackholeEntity entity) {
        return ResourceLocation.parse("minefinity_gauntlet:textures/entities/inv.png");
    }
}
