package net.efkrdnz.minefinityspiderman.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.efkrdnz.minefinityspiderman.client.WebSilkRenderer;
import net.efkrdnz.minefinityspiderman.entity.WebProjectileEntity;
import net.efkrdnz.minefinityspiderman.suit.WebStyle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;

public class WebProjectileRenderer extends EntityRenderer<WebProjectileEntity> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("minefinity_spiderman", "textures/entity/web_projectile.png");
    private static final int BARS = 6;
    private static final float RADIUS = 0.19F;
    private static final float BAR_HALF_WIDTH = 0.022F;
    private static final float SPIN_PER_TICK = 0.22F;

    public WebProjectileRenderer(Context context) {
        super(context);
    }

    public void render(WebProjectileEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.debugQuads());
        float spin = (entity.tickCount + partialTick) * 0.22F;
        boolean goo = entity.getOwner() instanceof Player owner && WebSilkRenderer.styleFor(owner) == WebStyle.SYMBIOTE;
        float halfWidth = goo ? 0.057199996F : 0.022F;

        for (int bar = 0; bar < 6; bar++) {
            float angle = bar * (float) Math.PI / 6.0F + spin;
            float radius = 0.19F * (bar % 2 == 0 ? 1.0F : 0.68F) * (goo ? 0.78F : 1.0F);
            drawBar(matrix, consumer, angle, radius, halfWidth, 0.85F, goo);
        }

        drawBar(matrix, consumer, spin * 0.5F, 0.057F, 0.057F, 0.95F, goo);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void drawBar(Matrix4f matrix, VertexConsumer consumer, float angle, float radius, float halfWidth, float alpha, boolean goo) {
        float cos = Mth.cos(angle);
        float sin = Mth.sin(angle);
        float alongX = cos * radius;
        float alongY = sin * radius;
        float acrossX = -sin * halfWidth;
        float acrossY = cos * halfWidth;
        vertex(matrix, consumer, -alongX - acrossX, -alongY - acrossY, alpha, goo);
        vertex(matrix, consumer, alongX - acrossX, alongY - acrossY, alpha, goo);
        vertex(matrix, consumer, alongX + acrossX, alongY + acrossY, alpha, goo);
        vertex(matrix, consumer, -alongX + acrossX, -alongY + acrossY, alpha, goo);
    }

    private static void vertex(Matrix4f matrix, VertexConsumer consumer, float x, float y, float alpha, boolean goo) {
        if (goo) {
            consumer.addVertex(matrix, x, y, 0.0F).setColor(0.075F, 0.045F, 0.115F, alpha);
        } else {
            consumer.addVertex(matrix, x, y, 0.0F).setColor(0.94F, 0.98F, 1.0F, alpha);
        }
    }

    public ResourceLocation getTextureLocation(WebProjectileEntity entity) {
        return TEXTURE;
    }
}
