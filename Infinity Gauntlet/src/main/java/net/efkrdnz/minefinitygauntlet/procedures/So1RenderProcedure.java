package net.efkrdnz.minefinitygauntlet.procedures;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer.Usage;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.math.Axis;
import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;

@EventBusSubscriber(Dist.CLIENT)
public class So1RenderProcedure {
    private static BufferBuilder bufferBuilder = null;
    private static VertexBuffer vertexBuffer = null;
    private static Mode mode = null;
    private static VertexFormat format = null;
    private static PoseStack poseStack = null;
    private static Matrix4f modelViewMatrix = null;
    private static Matrix4f projectionMatrix = null;
    private static boolean worldCoordinate = true;
    private static Vec3 offset = Vec3.ZERO;
    private static int currentStage = 0;
    private static int targetStage = 0;

    private static void add(float x, float y, float z, int color) {
        add(x, y, z, 0.0F, 0.0F, color);
    }

    private static void add(float x, float y, float z, float u, float v, int color) {
        if (bufferBuilder != null) {
            if (format == DefaultVertexFormat.POSITION_COLOR) {
                bufferBuilder.addVertex(x, y, z).setColor(color);
            } else if (format == DefaultVertexFormat.POSITION_TEX_COLOR) {
                bufferBuilder.addVertex(x, y, z).setUv(u, v).setColor(color);
            }
        }
    }

    private static boolean begin(Mode mode, VertexFormat format, boolean update) {
        if (bufferBuilder == null) {
            if (update) {
                clear();
            }

            if (vertexBuffer == null) {
                if (format == DefaultVertexFormat.POSITION_COLOR) {
                    So1RenderProcedure.mode = mode;
                    So1RenderProcedure.format = format;
                    bufferBuilder = Tesselator.getInstance().begin(mode, DefaultVertexFormat.POSITION_COLOR);
                    return true;
                }

                if (format == DefaultVertexFormat.POSITION_TEX_COLOR) {
                    So1RenderProcedure.mode = mode;
                    So1RenderProcedure.format = format;
                    bufferBuilder = Tesselator.getInstance().begin(mode, DefaultVertexFormat.POSITION_TEX_COLOR);
                    return true;
                }
            }
        }

        return false;
    }

    private static void clear() {
        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }
    }

    private static void end() {
        if (bufferBuilder != null) {
            if (vertexBuffer != null) {
                vertexBuffer.close();
            }

            MeshData meshData = bufferBuilder.build();
            if (meshData == null) {
                vertexBuffer = null;
                bufferBuilder = null;
            } else {
                vertexBuffer = new VertexBuffer(Usage.STATIC);
                vertexBuffer.bind();
                vertexBuffer.upload(meshData);
                VertexBuffer.unbind();
                bufferBuilder = null;
            }
        }
    }

    private static void offset(double x, double y, double z) {
        offset = new Vec3(x, y, z);
    }

    private static void release() {
        targetStage = 0;
    }

    private static VertexBuffer shape() {
        return vertexBuffer;
    }

    private static void system(boolean worldCoordinate) {
        So1RenderProcedure.worldCoordinate = worldCoordinate;
    }

    private static boolean target(int targetStage) {
        if (targetStage == currentStage) {
            So1RenderProcedure.targetStage = targetStage;
            return true;
        } else {
            return false;
        }
    }

    private static void renderShape(
        VertexBuffer vertexBuffer, double x, double y, double z, float yaw, float pitch, float roll, float xScale, float yScale, float zScale, int color
    ) {
        if (currentStage != 0 && currentStage == targetStage) {
            if (poseStack != null && projectionMatrix != null) {
                if (vertexBuffer != null) {
                    float i;
                    float j;
                    float k;
                    if (worldCoordinate) {
                        Vec3 pos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
                        i = (float)(x - pos.x());
                        j = (float)(y - pos.y());
                        k = (float)(z - pos.z());
                    } else {
                        i = (float)x;
                        j = (float)y;
                        k = (float)z;
                    }

                    poseStack.pushPose();
                    poseStack.mulPose(modelViewMatrix);
                    poseStack.translate(i, j, k);
                    poseStack.mulPose(Axis.YN.rotationDegrees(yaw));
                    poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
                    poseStack.mulPose(Axis.ZN.rotationDegrees(roll));
                    poseStack.scale(xScale, yScale, zScale);
                    poseStack.translate(offset.x(), offset.y(), offset.z());
                    RenderSystem.setShaderColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
                    vertexBuffer.bind();
                    vertexBuffer.drawWithShader(
                        poseStack.last().pose(),
                        projectionMatrix,
                        vertexBuffer.getFormat().hasUV(0) ? GameRenderer.getPositionTexColorShader() : GameRenderer.getPositionColorShader()
                    );
                    VertexBuffer.unbind();
                    RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                    poseStack.popPose();
                }
            }
        }
    }

    @SubscribeEvent
    public static void renderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_SKY) {
            currentStage = 1;
            poseStack = new PoseStack();
            RenderSystem.depthMask(false);
            renderShapes(event);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            currentStage = 0;
        } else if (event.getStage() == Stage.AFTER_PARTICLES) {
            currentStage = 2;
            poseStack = event.getPoseStack();
            RenderSystem.depthMask(true);
            renderShapes(event);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            currentStage = 0;
        }
    }

    private static void renderShapes(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Entity entity = minecraft.gameRenderer.getMainCamera().getEntity();
        if (level != null && entity != null) {
            modelViewMatrix = event.getModelViewMatrix();
            projectionMatrix = event.getProjectionMatrix();
            Vec3 pos = entity.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false));
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            execute(event, entity);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
        }
    }

    public static void execute(Entity entity) {
        execute(null, entity);
    }

    private static void execute(@Nullable Event event, Entity entity) {
        if (entity != null) {
            double i = 0.0;
            double j = 0.0;
            double k = 0.0;
            double l = 0.0;
            if (entity.getData(MinefinityGauntletModVariables.PLAYER_VARIABLES).soul_barrier) {
                if (begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR, !Minecraft.getInstance().isPaused())) {
                    for (int index0 = 0; index0 < 90; index0++) {
                        for (int index1 = 0; index1 < 45; index1++) {
                            k = 255.0 - j / 180.0 * 95.0;
                            l = 255.0 - (j + 4.0) / 180.0 * 95.0;
                            add(
                                (float)(Math.sin(Math.toRadians(i)) * Math.sin(Math.toRadians(j)) * 0.5),
                                (float)(Math.cos(Math.toRadians(j)) * 0.5),
                                (float)(Math.cos(Math.toRadians(i)) * Math.sin(Math.toRadians(j)) * 0.5),
                                0xFF000000 | (int)k << 16 | (int)k << 8 | (int)k
                            );
                            add(
                                (float)(Math.sin(Math.toRadians(i)) * Math.sin(Math.toRadians(j + 4.0)) * 0.5),
                                (float)(Math.cos(Math.toRadians(j + 4.0)) * 0.5),
                                (float)(Math.cos(Math.toRadians(i)) * Math.sin(Math.toRadians(j + 4.0)) * 0.5),
                                0xFF000000 | (int)l << 16 | (int)l << 8 | (int)l
                            );
                            add(
                                (float)(Math.sin(Math.toRadians(i + 4.0)) * Math.sin(Math.toRadians(j + 4.0)) * 0.5),
                                (float)(Math.cos(Math.toRadians(j + 4.0)) * 0.5),
                                (float)(Math.cos(Math.toRadians(i + 4.0)) * Math.sin(Math.toRadians(j + 4.0)) * 0.5),
                                0xFF000000 | (int)l << 16 | (int)l << 8 | (int)l
                            );
                            add(
                                (float)(Math.sin(Math.toRadians(i + 4.0)) * Math.sin(Math.toRadians(j)) * 0.5),
                                (float)(Math.cos(Math.toRadians(j)) * 0.5),
                                (float)(Math.cos(Math.toRadians(i + 4.0)) * Math.sin(Math.toRadians(j)) * 0.5),
                                0xFF000000 | (int)k << 16 | (int)k << 8 | (int)k
                            );
                            j += 4.0;
                        }

                        j = 0.0;
                        i += 4.0;
                    }

                    i = 0.0;
                    end();
                }

                if (target(2)) {
                    renderShape(
                        shape(),
                        entity.getX(),
                        entity.getY() + entity.getBbHeight() / 2.0F,
                        entity.getZ(),
                        0.0F,
                        0.0F,
                        0.0F,
                        2.0F * entity.getBbWidth() + 2.0F,
                        entity.getBbHeight() + 2.0F,
                        2.0F * entity.getBbWidth() + 2.0F,
                        1627368476
                    );
                    release();
                }
            }
        }
    }
}
