package net.efkrdnz.minefinityironman.client.suit;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexBuffer.Usage;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.ArrayList;
import java.util.List;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.network.suit.TargetingSnapshotPayload;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = "minefinity_ironman", value = Dist.CLIENT)
public final class TargetWorldRenderer {
    private static final Vec3 WORLD_UP = new Vec3(0.0, 1.0, 0.0);
    private static final int LOCKED_COLOR = -12258049;
    private static final int ACQUIRING_COLOR = -26578;
    private static final int FULL_BRIGHT = 15728880;
    private static VertexBuffer vertexBuffer;

    private TargetWorldRenderer() {
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_PARTICLES && SuitHudRenderer.shouldRenderTargetingCrosshair()) {
            Minecraft minecraft = Minecraft.getInstance();
            ClientLevel level = minecraft.level;
            SuitStatePayload state = IronManClientState.localState();
            if (level != null && minecraft.player != null && state != null && !IronManClientState.targets().isEmpty()) {
                float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                Camera camera = event.getCamera();
                Vec3 cameraPosition = camera.getPosition();
                TargetWorldRenderer.CameraBasis basis = cameraBasis(camera);
                float projectionScale = event.getProjectionMatrix().m11();
                int guiHeight = minecraft.getWindow().getGuiScaledHeight();
                if (Float.isFinite(projectionScale) && !(Math.abs(projectionScale) <= 1.0E-6F) && guiHeight > 0) {
                    BufferBuilder builder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                    List<TargetWorldRenderer.Marker> labels = new ArrayList<>();
                    int quads = 0;

                    for (TargetingSnapshotPayload.TargetInfo info : IronManClientState.targets()) {
                        if (level.getEntity(info.entityId()) instanceof LivingEntity target
                            && target.isAlive()
                            && !target.isRemoved()
                            && target != minecraft.player) {
                            Vec3 anchor = target.getPosition(partialTick).add(0.0, target.getBbHeight() * 0.58, 0.0);
                            Vec3 relative = anchor.subtract(cameraPosition);
                            double viewDepth = relative.dot(basis.forward());
                            if (Double.isFinite(viewDepth) && !(viewDepth <= 0.2)) {
                                double worldPerPixel = TargetMarkerScale.worldUnitsPerGuiPixel(viewDepth, projectionScale, guiHeight);
                                boolean locked = state.lockedTargetIds().contains(info.entityId());
                                boolean acquiring = state.lockCandidateIds().contains(info.entityId());
                                int color = locked ? -12258049 : (acquiring ? -26578 : classificationColor(info.classification()));
                                double halfSize = locked ? 13.0 : (acquiring ? 11.0 : 9.0);
                                double lineThickness = locked ? 1.5 : 1.1;
                                quads += addBrackets(builder, relative, basis, worldPerPixel, halfSize, lineThickness, color);
                                if (locked || acquiring) {
                                    labels.add(new TargetWorldRenderer.Marker(target, relative, worldPerPixel, halfSize, color, locked));
                                }
                            }
                        }
                    }

                    MeshData mesh = builder.build();
                    if (quads > 0 && mesh != null) {
                        drawBrackets(event, mesh);
                    } else if (mesh != null) {
                        mesh.close();
                    }

                    if (!labels.isEmpty()) {
                        drawLabels(event, minecraft, state, labels);
                    }
                }
            }
        }
    }

    private static void drawBrackets(RenderLevelStageEvent event, MeshData mesh) {
        ShaderInstance shader = GameRenderer.getPositionColorShader();
        if (shader == null) {
            mesh.close();
        } else {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

            try {
                if (vertexBuffer == null) {
                    vertexBuffer = new VertexBuffer(Usage.DYNAMIC);
                }

                vertexBuffer.bind();
                vertexBuffer.upload(mesh);
                vertexBuffer.drawWithShader(event.getModelViewMatrix(), event.getProjectionMatrix(), shader);
            } finally {
                VertexBuffer.unbind();
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                RenderSystem.enableCull();
                RenderSystem.depthMask(true);
                RenderSystem.enableDepthTest();
                RenderSystem.defaultBlendFunc();
                RenderSystem.disableBlend();
            }
        }
    }

    private static void drawLabels(RenderLevelStageEvent event, Minecraft minecraft, SuitStatePayload state, List<TargetWorldRenderer.Marker> markers) {
        PoseStack poseStack = event.getPoseStack();
        BufferSource buffers = minecraft.renderBuffers().bufferSource();

        for (TargetWorldRenderer.Marker marker : markers) {
            LivingEntity target = marker.target();
            int lockIndex = state.lockedTargetIds().indexOf(target.getId()) + 1;
            String name = minecraft.font.plainSubstrByWidth(target.getName().getString(), 112);
            String top = marker.locked()
                ? "LOCK " + lockIndex + "/" + state.lockedTargetIds().size() + " | " + name
                : "LOCKING " + state.lockProgressTicks() * 10 + "% | " + name;
            String bottom = Math.round(minecraft.player.distanceTo(target)) + "m | " + Math.round(target.getHealth()) + " HP";
            poseStack.pushPose();
            poseStack.translate(marker.relative().x, marker.relative().y, marker.relative().z);
            poseStack.mulPose(event.getCamera().rotation());
            float scale = (float)marker.worldPerPixel();
            poseStack.scale(scale, -scale, scale);
            Matrix4f pose = poseStack.last().pose();
            minecraft.font
                .drawInBatch(
                    top,
                    -minecraft.font.width(top) / 2.0F,
                    (float)(-marker.halfSize() - 13.0),
                    marker.color(),
                    false,
                    pose,
                    buffers,
                    DisplayMode.SEE_THROUGH,
                    1912801806,
                    15728880
                );
            minecraft.font
                .drawInBatch(
                    bottom,
                    -minecraft.font.width(bottom) / 2.0F,
                    (float)(marker.halfSize() + 5.0),
                    -1573889,
                    false,
                    pose,
                    buffers,
                    DisplayMode.SEE_THROUGH,
                    1644366350,
                    15728880
                );
            poseStack.popPose();
        }

        buffers.endBatch();
    }

    private static int addBrackets(
        BufferBuilder builder, Vec3 center, TargetWorldRenderer.CameraBasis basis, double worldPerPixel, double half, double thickness, int color
    ) {
        double arm = half * 0.48;
        int quads = 0;
        quads += addRect(builder, center, basis, worldPerPixel, -half, -half + arm, half - thickness / 2.0, half + thickness / 2.0, color);
        quads += addRect(builder, center, basis, worldPerPixel, half - arm, half, half - thickness / 2.0, half + thickness / 2.0, color);
        quads += addRect(builder, center, basis, worldPerPixel, -half, -half + arm, -half - thickness / 2.0, -half + thickness / 2.0, color);
        quads += addRect(builder, center, basis, worldPerPixel, half - arm, half, -half - thickness / 2.0, -half + thickness / 2.0, color);
        quads += addRect(builder, center, basis, worldPerPixel, -half - thickness / 2.0, -half + thickness / 2.0, half - arm, half, color);
        quads += addRect(builder, center, basis, worldPerPixel, half - thickness / 2.0, half + thickness / 2.0, half - arm, half, color);
        quads += addRect(builder, center, basis, worldPerPixel, -half - thickness / 2.0, -half + thickness / 2.0, -half, -half + arm, color);
        return quads + addRect(builder, center, basis, worldPerPixel, half - thickness / 2.0, half + thickness / 2.0, -half, -half + arm, color);
    }

    private static int addRect(
        BufferBuilder builder, Vec3 center, TargetWorldRenderer.CameraBasis basis, double worldPerPixel, double x0, double x1, double y0, double y1, int color
    ) {
        vertex(builder, offset(center, basis, worldPerPixel, x0, y0), color);
        vertex(builder, offset(center, basis, worldPerPixel, x1, y0), color);
        vertex(builder, offset(center, basis, worldPerPixel, x1, y1), color);
        vertex(builder, offset(center, basis, worldPerPixel, x0, y1), color);
        return 1;
    }

    private static Vec3 offset(Vec3 center, TargetWorldRenderer.CameraBasis basis, double worldPerPixel, double x, double y) {
        return center.add(basis.right().scale(x * worldPerPixel)).add(basis.up().scale(y * worldPerPixel));
    }

    private static void vertex(BufferBuilder builder, Vec3 position, int color) {
        VertexConsumer vertex = builder.addVertex((float)position.x, (float)position.y, (float)position.z);
        vertex.setColor(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, color >>> 24 & 0xFF);
    }

    private static TargetWorldRenderer.CameraBasis cameraBasis(Camera camera) {
        Vec3 forward = Vec3.directionFromRotation(camera.getXRot(), camera.getYRot()).normalize();
        Vec3 right = forward.cross(WORLD_UP);
        if (right.lengthSqr() < 1.0E-7) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }

        return new TargetWorldRenderer.CameraBasis(right, right.cross(forward).normalize(), forward);
    }

    private static int classificationColor(int classification) {
        return switch (classification) {
            case 0 -> -11163393;
            case 1 -> -8875;
            case 2 -> -30170;
            case 3 -> -52412;
            case 4 -> -2597633;
            default -> -9967105;
        };
    }

    private record CameraBasis(Vec3 right, Vec3 up, Vec3 forward) {
    }

    private record Marker(LivingEntity target, Vec3 relative, double worldPerPixel, double halfSize, int color, boolean locked) {
    }
}
