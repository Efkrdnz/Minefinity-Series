package net.efkrdnz.minefinityspiderman.client.link;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.efkrdnz.minefinityspiderman.client.WebSilkRenderer;
import net.efkrdnz.minefinityspiderman.link.WebRope;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WebLineRenderer {
    private static final double MAX_RENDER_DISTANCE_SQUARED = 16384.0;
    private static final float LINE_SLACK = 0.25F;
    private static int renderTicks;

    private WebLineRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_PARTICLES && !WebLinkClientState.isEmpty()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level != null) {
                renderTicks++;
                Vec3 cameraPosition = event.getCamera().getPosition();
                PoseStack poseStack = event.getPoseStack();
                Matrix4f matrix = poseStack.last().pose();
                BufferSource buffers = minecraft.renderBuffers().bufferSource();
                VertexConsumer consumer = buffers.getBuffer(RenderType.debugQuads());
                boolean rendered = false;

                for (WebLinkClientState.Strung strung : WebLinkClientState.ropes()) {
                    WebRope rope = strung.rope();
                    if (!(rope.point(0).distanceToSqr(cameraPosition) > 16384.0)) {
                        drawRope(matrix, consumer, rope, cameraPosition, strung.symbiote());
                        rendered = true;
                    }
                }

                if (rendered) {
                    buffers.endBatch(RenderType.debugQuads());
                }
            }
        }
    }

    private static void drawRope(Matrix4f matrix, VertexConsumer consumer, WebRope rope, Vec3 cameraPosition, boolean symbiote) {
        int count = rope.pointCount();
        List<Vec3> points = new ArrayList<>(count);

        for (int index = 0; index < count; index++) {
            points.add(rope.point(index).subtract(cameraPosition));
        }

        Vec3 span = points.get(count - 1).subtract(points.get(0));
        if (!(span.lengthSqr() < 1.0E-6)) {
            Vec3 direction = span.normalize();
            Vec3 side = WebSilkRenderer.sideAxis(direction);
            Vec3 up = side.cross(direction).normalize();
            Vec3 midpoint = points.get(0).lerp(points.get(count - 1), 0.5);
            double viewScale = WebSilkRenderer.viewScale(midpoint);
            if (symbiote) {
                WebSilkRenderer.drawGoo(matrix, consumer, points, side, up, renderTicks, viewScale, rope.span(), 1.0F);
            } else {
                double twist = Math.clamp(rope.span() * 0.55, 3.0, 26.0);
                WebSilkRenderer.drawStrand(matrix, consumer, points, side, up, renderTicks, 0.25F, twist, viewScale, 1.0F);
            }
        }
    }
}
