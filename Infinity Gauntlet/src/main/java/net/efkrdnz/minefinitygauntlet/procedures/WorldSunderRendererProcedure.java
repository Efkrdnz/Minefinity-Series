package net.efkrdnz.minefinitygauntlet.procedures;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexBuffer.Usage;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;

@EventBusSubscriber(Dist.CLIENT)
public class WorldSunderRendererProcedure {
    private static VertexBuffer VOID_ENERGY_VB = null;
    private static final int SIZE = 12;
    private static long lastMeshRebuild = 0L;
    private static final long MESH_REBUILD_INTERVAL = 3L;
    public static final Map<BlockPos, Float> CLIENT_VOID_BLOCKS = new ConcurrentHashMap<>();
    private static final ResourceLocation VOID_TEXTURE = ResourceLocation.parse("minecraft:textures/block/soul_sand.png");

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_ENTITIES) {
            Minecraft mc = Minecraft.getInstance();
            ClientLevel level = mc.level;
            if (level != null) {
                if (!CLIENT_VOID_BLOCKS.isEmpty()) {
                    Vec3 cam = event.getCamera().getPosition();
                    BlockPos camPos = BlockPos.containing(cam.x, cam.y, cam.z);
                    double partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                    double time = level.getGameTime() + partial;
                    PoseStack poseStack = event.getPoseStack();
                    Matrix4f modelViewMatrix = event.getModelViewMatrix();
                    Matrix4f projectionMatrix = event.getProjectionMatrix();
                    RenderSystem.enableBlend();
                    RenderSystem.defaultBlendFunc();
                    RenderSystem.disableDepthTest();
                    RenderSystem.setShaderTexture(0, VOID_TEXTURE);
                    boolean shouldRebuildMesh = level.getGameTime() - lastMeshRebuild >= 3L;
                    if (shouldRebuildMesh) {
                        lastMeshRebuild = level.getGameTime();
                        buildVoidEnergyMesh(0L, time, 1.0F);
                    }

                    List<WorldSunderRendererProcedure.BlockRenderData> closeBlocks = new ArrayList<>();
                    List<WorldSunderRendererProcedure.BlockRenderData> mediumBlocks = new ArrayList<>();
                    List<WorldSunderRendererProcedure.BlockRenderData> farBlocks = new ArrayList<>();
                    Iterator<Entry<BlockPos, Float>> iterator = CLIENT_VOID_BLOCKS.entrySet().iterator();

                    while (iterator.hasNext()) {
                        Entry<BlockPos, Float> entry = iterator.next();
                        BlockPos pos = entry.getKey();
                        float intensity = entry.getValue();
                        float newIntensity = intensity - 0.008F;
                        if (newIntensity <= 0.0F) {
                            iterator.remove();
                        } else {
                            entry.setValue(newIntensity);
                            double distSq = pos.distSqr(camPos);
                            if (!(distSq > 22500.0) && level.isLoaded(pos)) {
                                WorldSunderRendererProcedure.BlockRenderData data = new WorldSunderRendererProcedure.BlockRenderData(pos, newIntensity, distSq);
                                if (distSq < 900.0) {
                                    closeBlocks.add(data);
                                } else if (distSq < 6400.0) {
                                    mediumBlocks.add(data);
                                } else {
                                    farBlocks.add(data);
                                }
                            }
                        }
                    }

                    if (VOID_ENERGY_VB == null) {
                        RenderSystem.enableDepthTest();
                        RenderSystem.disableBlend();
                    } else {
                        for (WorldSunderRendererProcedure.BlockRenderData data : closeBlocks) {
                            double cx = data.pos.getX() + 0.5;
                            double cy = data.pos.getY() + 0.5;
                            double cz = data.pos.getZ() + 0.5;

                            for (Direction face : Direction.values()) {
                                BlockPos neighborPos = data.pos.relative(face);
                                if (level.isLoaded(neighborPos) && level.isEmptyBlock(neighborPos)) {
                                    renderVoidOnFace(
                                        VOID_ENERGY_VB, poseStack, modelViewMatrix, projectionMatrix, cx, cy, cz, face, time, data.pos.asLong(), data.intensity
                                    );
                                }
                            }
                        }

                        for (WorldSunderRendererProcedure.BlockRenderData data : mediumBlocks) {
                            double cx = data.pos.getX() + 0.5;
                            double cy = data.pos.getY() + 0.5;
                            double cz = data.pos.getZ() + 0.5;
                            BlockPos topNeighbor = data.pos.relative(Direction.UP);
                            if (level.isLoaded(topNeighbor) && level.isEmptyBlock(topNeighbor)) {
                                renderVoidOnFace(
                                    VOID_ENERGY_VB,
                                    poseStack,
                                    modelViewMatrix,
                                    projectionMatrix,
                                    cx,
                                    cy,
                                    cz,
                                    Direction.UP,
                                    time,
                                    data.pos.asLong(),
                                    data.intensity
                                );
                            }

                            Vec3 viewDir = cam.subtract(cx, cy, cz).normalize();
                            Direction cameraSide = viewDir.x > 0.0 ? Direction.WEST : Direction.EAST;
                            BlockPos sideNeighbor = data.pos.relative(cameraSide);
                            if (level.isLoaded(sideNeighbor) && level.isEmptyBlock(sideNeighbor)) {
                                renderVoidOnFace(
                                    VOID_ENERGY_VB,
                                    poseStack,
                                    modelViewMatrix,
                                    projectionMatrix,
                                    cx,
                                    cy,
                                    cz,
                                    cameraSide,
                                    time,
                                    data.pos.asLong(),
                                    data.intensity
                                );
                            }
                        }

                        for (WorldSunderRendererProcedure.BlockRenderData data : farBlocks) {
                            double cx = data.pos.getX() + 0.5;
                            double cy = data.pos.getY() + 0.5;
                            double cz = data.pos.getZ() + 0.5;
                            BlockPos topNeighbor = data.pos.relative(Direction.UP);
                            if (level.isLoaded(topNeighbor) && level.isEmptyBlock(topNeighbor)) {
                                renderVoidOnFace(
                                    VOID_ENERGY_VB,
                                    poseStack,
                                    modelViewMatrix,
                                    projectionMatrix,
                                    cx,
                                    cy,
                                    cz,
                                    Direction.UP,
                                    time,
                                    data.pos.asLong(),
                                    data.intensity
                                );
                            }
                        }

                        RenderSystem.enableDepthTest();
                        RenderSystem.disableBlend();
                    }
                }
            }
        }
    }

    private static void buildVoidEnergyMesh(long seed, double time, float intensity) {
        BufferBuilder bb = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float step = 0.083333336F;
        double speed = 0.08;

        for (int row = 0; row < 12; row++) {
            for (int col = 0; col < 12; col++) {
                float y1 = 0.5F - row * step;
                float y0 = y1 - step;
                float x0 = -0.5F + col * step;
                float x1 = x0 + step;
                float z = 0.0F;
                double uvOffset = time * speed;
                float u0 = (float)((col + uvOffset) / 12.0);
                float u1 = (float)((col + 1 + uvOffset) / 12.0);
                float v0 = (float)((row + uvOffset * 0.7) / 12.0);
                float v1 = (float)((row + 1 + uvOffset * 0.7) / 12.0);
                long hash = seed ^ row * 7349L ^ col * 9151L;
                double noise = (hash & 255L) / 255.0;
                int r = (int)(100.0 * (0.7 + noise * 0.6));
                int g = (int)(20.0 * (0.7 + noise * 0.6));
                int b = (int)(140.0 * (0.7 + noise * 0.6));
                int a = 255;
                int color = a << 24 | r << 16 | g << 8 | b;
                bb.addVertex(x0, y0, z).setUv(u0, v1).setColor(color);
                bb.addVertex(x1, y0, z).setUv(u1, v1).setColor(color);
                bb.addVertex(x1, y1, z).setUv(u1, v0).setColor(color);
                bb.addVertex(x0, y1, z).setUv(u0, v0).setColor(color);
            }
        }

        MeshData meshData = bb.build();
        if (meshData != null) {
            if (VOID_ENERGY_VB == null) {
                VOID_ENERGY_VB = new VertexBuffer(Usage.DYNAMIC);
            }

            VOID_ENERGY_VB.bind();
            VOID_ENERGY_VB.upload(meshData);
            VertexBuffer.unbind();
        }
    }

    private static void renderVoidOnFace(
        VertexBuffer vb,
        PoseStack poseStack,
        Matrix4f modelViewMatrix,
        Matrix4f projectionMatrix,
        double cx,
        double cy,
        double cz,
        Direction face,
        double time,
        long seed,
        float intensity
    ) {
        if (vb != null && !(intensity <= 0.0F)) {
            Minecraft mc = Minecraft.getInstance();
            Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
            float dx = (float)(cx - camPos.x());
            float dy = (float)(cy - camPos.y());
            float dz = (float)(cz - camPos.z());
            double phase = (seed & 65535L) * 0.001 + face.ordinal();
            double wobble = 0.02 * Math.sin(time * 0.15 + phase);
            float offset = 0.501F + (float)wobble;
            poseStack.pushPose();
            poseStack.mulPose(modelViewMatrix);
            poseStack.translate(dx, dy, dz);
            switch (face) {
                case SOUTH:
                    poseStack.translate(0.0F, 0.0F, offset);
                    break;
                case NORTH:
                    poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
                    poseStack.translate(0.0F, 0.0F, offset);
                    break;
                case EAST:
                    poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
                    poseStack.translate(0.0F, 0.0F, offset);
                    break;
                case WEST:
                    poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
                    poseStack.translate(0.0F, 0.0F, offset);
                    break;
                case UP:
                    poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                    poseStack.translate(0.0F, 0.0F, offset);
                    break;
                case DOWN:
                    poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                    poseStack.translate(0.0F, 0.0F, offset);
            }

            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, intensity);
            vb.bind();
            vb.drawWithShader(poseStack.last().pose(), projectionMatrix, GameRenderer.getPositionTexColorShader());
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
        }
    }

    private static class BlockRenderData {
        BlockPos pos;
        float intensity;
        double distanceSq;

        BlockRenderData(BlockPos pos, float intensity, double distanceSq) {
            this.pos = pos;
            this.intensity = intensity;
            this.distanceSq = distanceSq;
        }
    }
}
