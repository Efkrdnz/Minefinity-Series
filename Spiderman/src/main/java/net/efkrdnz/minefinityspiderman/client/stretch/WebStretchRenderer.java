package net.efkrdnz.minefinityspiderman.client.stretch;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.efkrdnz.minefinityspiderman.client.WebSilkRenderer;
import net.efkrdnz.minefinityspiderman.suit.WebStyle;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WebStretchRenderer {
    private static final int SEGMENTS = 16;
    private static final double MAX_RENDER_DISTANCE_SQUARED = 9216.0;
    private static final double MAX_STRETCH = 20.0;
    private static int renderTicks;

    private WebStretchRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_PARTICLES && !WebStretchClientState.isEmpty()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level != null) {
                renderTicks++;
                float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
                Vec3 cameraPosition = event.getCamera().getPosition();
                PoseStack poseStack = event.getPoseStack();
                Matrix4f matrix = poseStack.last().pose();
                BufferSource buffers = minecraft.renderBuffers().bufferSource();
                VertexConsumer consumer = buffers.getBuffer(RenderType.debugQuads());
                boolean rendered = false;

                for (Player player : minecraft.level.players()) {
                    for (WebShooterArm arm : WebShooterArm.values()) {
                        Vec3 anchor = WebStretchClientState.anchor(player, arm);
                        if (anchor != null && !(anchor.distanceToSqr(cameraPosition) > 9216.0)) {
                            drawStrand(matrix, consumer, player, arm, anchor, cameraPosition, partialTick);
                            rendered = true;
                        }
                    }
                }

                if (rendered) {
                    buffers.endBatch(RenderType.debugQuads());
                }
            }
        }
    }

    private static void drawStrand(
        Matrix4f matrix, VertexConsumer consumer, Player player, WebShooterArm arm, Vec3 anchor, Vec3 cameraPosition, float partialTick
    ) {
        Vec3 wrist = wristPosition(player, arm, partialTick).subtract(cameraPosition);
        Vec3 target = anchor.subtract(cameraPosition);
        Vec3 span = target.subtract(wrist);
        if (!(span.lengthSqr() < 1.0E-6)) {
            List<Vec3> points = new ArrayList<>(17);

            for (int index = 0; index <= 16; index++) {
                points.add(wrist.lerp(target, index / 16.0));
            }

            Vec3 direction = span.normalize();
            Vec3 side = WebSilkRenderer.sideAxis(direction);
            Vec3 up = side.cross(direction).normalize();
            Vec3 midpoint = wrist.lerp(target, 0.5);
            float stretchRatio = (float)Mth.clamp(WebStretchClientState.stretch(player, arm) / 20.0, 0.0, 1.0);
            double twist = Math.clamp(span.length() * 0.55, 3.0, 26.0) * (1.0 + stretchRatio);
            float slack = 0.35F * (1.0F - stretchRatio);
            float alpha = 1.0F - stretchRatio * 0.25F;
            double viewScale = WebSilkRenderer.viewScale(midpoint);
            if (WebSilkRenderer.styleFor(player) == WebStyle.SYMBIOTE) {
                WebSilkRenderer.drawGoo(matrix, consumer, points, side, up, renderTicks, viewScale, span.length(), alpha);
            } else {
                WebSilkRenderer.drawStrand(matrix, consumer, points, side, up, renderTicks, slack, twist, viewScale, alpha);
            }
        }
    }

    private static Vec3 wristPosition(Player player, WebShooterArm arm, float partialTick) {
        double x = Mth.lerp(partialTick, player.xOld, player.getX());
        double y = Mth.lerp(partialTick, player.yOld, player.getY()) + player.getEyeHeight() - 0.24;
        double z = Mth.lerp(partialTick, player.zOld, player.getZ());
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        flat = flat.lengthSqr() < 0.001 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
        Vec3 right = new Vec3(-flat.z, 0.0, flat.x);
        double side = arm == WebShooterArm.RIGHT ? 0.32 : -0.32;
        return new Vec3(x, y, z).add(look.scale(0.5)).add(right.scale(side));
    }
}
