package net.efkrdnz.minefinitygauntlet.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.efkrdnz.minefinitygauntlet.entity.ExpEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;

public class ExpRenderer extends EntityRenderer<ExpEntity> {
    private static final ResourceLocation FALLBACK_TEXTURE = ResourceLocation.fromNamespaceAndPath("minefinity_gauntlet", "textures/entities/inv.png");

    public ExpRenderer(Context context) {
        super(context);
    }

    public void render(ExpEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
    }

    public ResourceLocation getTextureLocation(ExpEntity entity) {
        return FALLBACK_TEXTURE;
    }
}
