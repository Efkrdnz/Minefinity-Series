package net.efkrdnz.minefinitygauntlet.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT)
public class CorridorShapeRenderer {
    private static final List<CorridorShapeRenderer.RoomShape> shapes = new ArrayList<>();
    private static long lastUpdateTime = 0L;
    private static final Random random = new Random();
    private static int lastKnownLoopCount = 0;
    private static Level lastLevel = null;

    @SubscribeEvent
    public static void onRenderWorld(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_TRANSLUCENT_BLOCKS) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.player != null) {
                String dimensionKey = mc.level.dimension().location().toString();
                if (dimensionKey.equals("minefinity_gauntlet:infinite_corridor")) {
                    if (mc.level != lastLevel) {
                        lastLevel = mc.level;
                        shapes.clear();
                        lastKnownLoopCount = 0;
                        lastUpdateTime = 0L;
                        generateShapesForStart();
                    }

                    long currentTime = mc.level.getGameTime();
                    if (currentTime - lastUpdateTime > 100L) {
                        updateShapes(mc.player.position(), mc.level);
                        lastUpdateTime = currentTime;
                    }

                    PoseStack poseStack = event.getPoseStack();
                    BufferSource bufferSource = mc.renderBuffers().bufferSource();
                    Vec3 cameraPos = event.getCamera().getPosition();
                    poseStack.pushPose();
                    poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

                    for (CorridorShapeRenderer.RoomShape shape : shapes) {
                        if (!(shape.position.distanceTo(cameraPos) > 64.0)) {
                            renderShape(shape, poseStack, bufferSource, currentTime);
                        }
                    }

                    poseStack.popPose();
                    bufferSource.endBatch();
                }
            }
        }
    }

    private static void updateShapes(Vec3 playerPos, Level level) {
        int currentLoopCount = (int)MinefinityGauntletModVariables.WorldVariables.get(level).corridor_loop_count;
        if (currentLoopCount > lastKnownLoopCount) {
            for (int loopNum = lastKnownLoopCount + 1; loopNum <= currentLoopCount; loopNum++) {
                generateShapesForLoop(loopNum);
            }

            lastKnownLoopCount = currentLoopCount;
        }

        shapes.removeIf(shape -> shape.position.x < playerPos.x - 100.0);
    }

    private static void generateShapesForLoop(int loopNumber) {
        double loopX = 24 * loopNumber;
        double loopY = 60.0;
        double loopZ = 0.0;
        double[][] roomOffsets = new double[][]{{6.5, 2.5, 2.5}, {6.5, 2.5, 13.5}, {18.5, 2.5, 2.5}, {18.5, 2.5, 13.5}};

        for (double[] offset : roomOffsets) {
            Vec3 roomCenter = new Vec3(loopX + offset[0], loopY + offset[1], loopZ + offset[2]);
            if (random.nextFloat() < 0.3F) {
                int count = 2 + random.nextInt(2);

                for (int i = 0; i < count; i++) {
                    shapes.add(new CorridorShapeRenderer.RoomShape(roomCenter, true));
                }
            } else {
                shapes.add(new CorridorShapeRenderer.RoomShape(roomCenter, false));
            }
        }
    }

    private static void generateShapesForStart() {
        double loopX = -1.0;
        double loopY = 60.0;
        double loopZ = 0.0;
        double[][] roomOffsets = new double[][]{{6.5, 2.5, 2.5}, {6.5, 2.5, 13.5}, {18.5, 2.5, 2.5}, {18.5, 2.5, 13.5}};

        for (double[] offset : roomOffsets) {
            Vec3 roomCenter = new Vec3(loopX + offset[0], loopY + offset[1], loopZ + offset[2]);
            if (random.nextFloat() < 0.3F) {
                int count = 2 + random.nextInt(2);

                for (int i = 0; i < count; i++) {
                    shapes.add(new CorridorShapeRenderer.RoomShape(roomCenter, true));
                }
            } else {
                shapes.add(new CorridorShapeRenderer.RoomShape(roomCenter, false));
            }
        }
    }

    private static void renderShape(CorridorShapeRenderer.RoomShape shape, PoseStack poseStack, MultiBufferSource bufferSource, long time) {
        float t = (float)(time + shape.timeOffset) * 0.05F;
        poseStack.pushPose();
        poseStack.translate(shape.position.x, shape.position.y, shape.position.z);
        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.debugLineStrip(1.5));
        shape.render(buffer, matrix, t);
        poseStack.popPose();
    }

    private static class RoomShape {
        Vec3 position;
        int shapeType;
        float[] color;
        float size;
        int timeOffset;
        float rotationSpeed;
        float[] params;
        boolean isStatic;

        RoomShape(Vec3 pos, boolean isGrouped) {
            this.position = pos;
            this.shapeType = CorridorShapeRenderer.random.nextInt(15);
            if (isGrouped) {
                this.size = 0.9F + CorridorShapeRenderer.random.nextFloat() * 0.5F;
            } else {
                this.size = 1.0F + CorridorShapeRenderer.random.nextFloat() * 0.5F;
            }

            this.timeOffset = CorridorShapeRenderer.random.nextInt(10000);
            this.isStatic = CorridorShapeRenderer.random.nextFloat() < 0.15F;
            this.rotationSpeed = this.isStatic ? 0.0F : 0.2F + CorridorShapeRenderer.random.nextFloat() * 0.6F;
            this.params = new float[8];

            for (int i = 0; i < this.params.length; i++) {
                this.params[i] = 1.0F + CorridorShapeRenderer.random.nextFloat() * 4.0F;
            }

            float[][] colors = new float[][]{
                {0.3F, 0.6F, 1.0F},
                {1.0F, 0.3F, 0.3F},
                {0.9F, 0.3F, 1.0F},
                {0.3F, 1.0F, 0.5F},
                {1.0F, 0.7F, 0.2F},
                {1.0F, 1.0F, 0.4F},
                {0.5F, 0.3F, 1.0F},
                {1.0F, 0.5F, 0.8F}
            };
            this.color = colors[CorridorShapeRenderer.random.nextInt(colors.length)];
        }

        RoomShape(Vec3 pos) {
            this(pos, false);
        }

        void render(VertexConsumer buffer, Matrix4f matrix, float t) {
            switch (this.shapeType % 15) {
                case 0:
                    this.renderTorusKnot(buffer, matrix, t);
                    break;
                case 1:
                    this.renderLissajous(buffer, matrix, t);
                    break;
                case 2:
                    this.renderPenroseTriangle(buffer, matrix, t);
                    break;
                case 3:
                    this.renderTesseract(buffer, matrix, t);
                    break;
                case 4:
                    this.renderSuperformula(buffer, matrix, t);
                    break;
                case 5:
                    this.renderButterfly(buffer, matrix, t);
                    break;
                case 6:
                    this.renderMobius(buffer, matrix, t);
                    break;
                case 7:
                    this.renderHypocycloid(buffer, matrix, t);
                    break;
                case 8:
                    this.renderSpiral(buffer, matrix, t);
                    break;
                case 9:
                    this.renderRoseCurve(buffer, matrix, t);
                    break;
                case 10:
                    this.renderNeckerCube(buffer, matrix, t);
                    break;
                case 11:
                    this.renderDNAHelix(buffer, matrix, t);
                    break;
                case 12:
                    this.renderTetrahedron(buffer, matrix, t);
                    break;
                case 13:
                    this.renderOctahedron(buffer, matrix, t);
                    break;
                case 14:
                    this.renderIcosahedron(buffer, matrix, t);
            }
        }

        void renderTorusKnot(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 150;
            float p = 2.0F + (float)Math.sin(t * 0.08F) * 0.5F;
            float q = 3.0F + (float)Math.cos(t * 0.1F) * 0.8F;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.3F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 2.0F;
                float r = 0.3F + 0.2F * (float)Math.cos(q * u + rot);
                float x = (1.2F + r * (float)Math.cos(q * u)) * (float)Math.cos(p * u);
                float y = (1.2F + r * (float)Math.cos(q * u)) * (float)Math.sin(p * u);
                float z = r * (float)Math.sin(q * u);
                buffer.addVertex(matrix, x * this.size, y * this.size, z * this.size).setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderLissajous(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 200;
            float a = this.params[0] + (float)Math.sin(t * 0.06F) * 0.8F;
            float b = this.params[1] + (float)Math.cos(t * 0.08F) * 0.8F;
            float c = this.params[2] + (float)Math.sin(t * 0.05F) * 0.8F;
            float delta = t * 0.1F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 4.0F;
                float x = (float)Math.sin(a * u + delta);
                float y = (float)Math.sin(b * u);
                float z = (float)Math.sin(c * u + delta * 0.7F);
                buffer.addVertex(matrix, x * this.size, y * this.size, z * this.size).setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderPenroseTriangle(VertexConsumer buffer, Matrix4f matrix, float t) {
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed;
            Vector3f[] vertices = new Vector3f[3];

            for (int i = 0; i < 3; i++) {
                float angle = i / 3.0F * (float) Math.PI * 2.0F + rot;
                vertices[i] = new Vector3f((float)Math.cos(angle) * this.size, (float)Math.sin(angle) * this.size, 0.0F);
            }

            float thickness = this.size * 0.2F;

            for (int i = 0; i < 3; i++) {
                Vector3f v1 = vertices[i];
                Vector3f v2 = vertices[(i + 1) % 3];

                for (int j = 0; j <= 20; j++) {
                    float progress = j / 20.0F;
                    Vector3f pos = new Vector3f(
                        v1.x + (v2.x - v1.x) * progress, v1.y + (v2.y - v1.y) * progress, (float)Math.sin(progress * Math.PI) * thickness * 0.3F
                    );
                    buffer.addVertex(matrix, pos.x, pos.y, pos.z).setColor(this.color[0], this.color[1], this.color[2], 0.95F);
                }
            }
        }

        void renderTesseract(VertexConsumer buffer, Matrix4f matrix, float t) {
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed;
            float rot4d = t * this.rotationSpeed * 0.3F;
            float s = this.size * 0.3F;
            float[][] vertices4d = new float[16][4];
            int idx = 0;

            for (int i = 0; i < 2; i++) {
                for (int j = 0; j < 2; j++) {
                    for (int k = 0; k < 2; k++) {
                        for (int l = 0; l < 2; l++) {
                            vertices4d[idx][0] = (i * 2 - 1) * s;
                            vertices4d[idx][1] = (j * 2 - 1) * s;
                            vertices4d[idx][2] = (k * 2 - 1) * s;
                            vertices4d[idx][3] = (l * 2 - 1) * s;
                            idx++;
                        }
                    }
                }
            }

            Vector3f[] projected = new Vector3f[16];

            for (int i = 0; i < 16; i++) {
                float x4 = vertices4d[i][0];
                float y4 = vertices4d[i][1];
                float z4 = vertices4d[i][2];
                float w4 = vertices4d[i][3];
                float x4r = x4 * (float)Math.cos(rot4d) - w4 * (float)Math.sin(rot4d);
                float w4r = x4 * (float)Math.sin(rot4d) + w4 * (float)Math.cos(rot4d);
                float distance = 3.0F;
                float w = 1.0F / Math.max(0.5F, distance - w4r * 0.3F);
                w = Math.min(w, 2.0F);
                projected[i] = new Vector3f(x4r * w, y4 * w, z4 * w);
                float x = projected[i].x * (float)Math.cos(rot) - projected[i].z * (float)Math.sin(rot);
                float z = projected[i].x * (float)Math.sin(rot) + projected[i].z * (float)Math.cos(rot);
                projected[i].x = x;
                projected[i].z = z;
            }

            int[][] edges = new int[][]{
                {0, 1},
                {2, 3},
                {4, 5},
                {6, 7},
                {8, 9},
                {10, 11},
                {12, 13},
                {14, 15},
                {0, 2},
                {1, 3},
                {4, 6},
                {5, 7},
                {8, 10},
                {9, 11},
                {12, 14},
                {13, 15},
                {0, 4},
                {1, 5},
                {2, 6},
                {3, 7},
                {8, 12},
                {9, 13},
                {10, 14},
                {11, 15},
                {0, 8},
                {1, 9},
                {2, 10},
                {3, 11},
                {4, 12},
                {5, 13},
                {6, 14},
                {7, 15}
            };

            for (int[] edge : edges) {
                Vector3f v1 = projected[edge[0]];
                Vector3f v2 = projected[edge[1]];
                buffer.addVertex(matrix, v1.x, v1.y, v1.z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
                buffer.addVertex(matrix, v2.x, v2.y, v2.z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
            }
        }

        void renderSuperformula(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 120;
            float m = 6.0F;
            float n1 = this.params[5] * (float)Math.sin(t * 0.04F);
            float n2 = this.params[6] * (float)Math.cos(t * 0.05F);
            float n3 = this.params[7];
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.3F;

            for (int i = 0; i <= segments; i++) {
                float phi = (float)i / segments * (float) Math.PI * 2.0F;
                float r = (float)Math.pow(
                    Math.pow(Math.abs(Math.cos(m * phi / 4.0F)), n2) + Math.pow(Math.abs(Math.sin(m * phi / 4.0F)), n3), -1.0 / Math.abs(n1 + 0.1)
                );
                float x = r * (float)Math.cos(phi + rot);
                float y = r * (float)Math.sin(phi + rot);
                float z = (float)Math.sin(phi * 2.0F + t * 0.3F);
                buffer.addVertex(matrix, x * this.size * 0.6F, y * this.size * 0.6F, z * this.size * 0.6F)
                    .setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderButterfly(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 180;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.3F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 12.0F;
                float ex = (float)Math.exp(Math.sin(u + t * 0.08F)) - 2.0F * (float)Math.cos(4.0F * u) - (float)Math.pow(Math.sin(u / 12.0F), 5.0);
                float x = (float)Math.sin(u) * ex;
                float y = (float)Math.cos(u) * ex;
                float z = (float)Math.sin(u * 2.0F + rot) * 0.4F;
                buffer.addVertex(matrix, x * this.size * 0.2F, y * this.size * 0.2F, z * this.size)
                    .setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderMobius(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 120;
            float vWidth = 0.25F + (float)Math.sin(t * 0.08F) * 0.1F;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.2F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 2.0F;
                float twist = (float)Math.sin(rot) * 0.3F;
                float x = (1.0F + vWidth * (float)Math.cos(u / 2.0F + twist)) * (float)Math.cos(u);
                float y = (1.0F + vWidth * (float)Math.cos(u / 2.0F + twist)) * (float)Math.sin(u);
                float z = vWidth * (float)Math.sin(u / 2.0F + twist);
                buffer.addVertex(matrix, x * this.size * 0.9F, y * this.size * 0.9F, z * this.size * 0.9F)
                    .setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderHypocycloid(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 120;
            float a = 4.0F + (float)Math.sin(t * 0.06F);
            float b = this.params[3] + (float)Math.sin(t * 0.08F) * 1.0F;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.3F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 2.0F;
                float ratio = (a - b) / b;
                float x = (a - b) * (float)Math.cos(u + rot) + b * (float)Math.cos(ratio * u);
                float y = (a - b) * (float)Math.sin(u + rot) - b * (float)Math.sin(ratio * u);
                float z = (float)Math.sin(u * 3.0F + t * 0.4F) * 0.5F;
                buffer.addVertex(matrix, x * this.size * 0.25F, y * this.size * 0.25F, z * this.size)
                    .setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderSpiral(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 150;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.2F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 4.0F;
                float radius = 0.3F + 0.4F * (float)Math.sin(u * 1.2F + t * 0.3F);
                float x = radius * (float)Math.cos(u + rot);
                float y = u * 0.2F - 2.0F;
                float z = radius * (float)Math.sin(u + rot);
                buffer.addVertex(matrix, x * this.size, y * this.size, z * this.size).setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderRoseCurve(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 150;
            float k = this.params[4];
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.3F;

            for (int i = 0; i <= segments; i++) {
                float theta = (float)i / segments * (float) Math.PI * 6.0F;
                float r = (float)Math.sin(k * theta + t * 0.08F);
                float x = r * (float)Math.cos(theta + rot);
                float y = r * (float)Math.sin(theta + rot);
                float z = (float)Math.sin(theta * 2.0F + t * 0.4F) * 0.4F;
                buffer.addVertex(matrix, x * this.size, y * this.size, z * this.size).setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderNeckerCube(VertexConsumer buffer, Matrix4f matrix, float t) {
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed;
            float s = this.size * 0.5F;
            Vector3f[] vertices = new Vector3f[]{
                new Vector3f(-s, -s, -s),
                new Vector3f(s, -s, -s),
                new Vector3f(s, s, -s),
                new Vector3f(-s, s, -s),
                new Vector3f(-s, -s, s),
                new Vector3f(s, -s, s),
                new Vector3f(s, s, s),
                new Vector3f(-s, s, s)
            };

            for (Vector3f v : vertices) {
                float x = v.x * (float)Math.cos(rot) - v.z * (float)Math.sin(rot);
                float z = v.x * (float)Math.sin(rot) + v.z * (float)Math.cos(rot);
                v.x = x;
                v.z = z;
            }

            int[][] edges = new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

            for (int[] edge : edges) {
                Vector3f v1 = vertices[edge[0]];
                Vector3f v2 = vertices[edge[1]];
                buffer.addVertex(matrix, v1.x, v1.y, v1.z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
                buffer.addVertex(matrix, v2.x, v2.y, v2.z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
            }
        }

        void renderDNAHelix(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 100;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.3F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 3.0F;
                float x1 = (float)Math.cos(u + rot) * this.size * 0.4F;
                float y1 = u * 0.25F - 2.0F;
                float z1 = (float)Math.sin(u + rot) * this.size * 0.4F;
                buffer.addVertex(matrix, x1, y1, z1).setColor(this.color[0], this.color[1], this.color[2], 0.95F);
                float x2 = (float)Math.cos(u + (float) Math.PI + rot) * this.size * 0.4F;
                float z2 = (float)Math.sin(u + (float) Math.PI + rot) * this.size * 0.4F;
                buffer.addVertex(matrix, x2, y1, z2).setColor(this.color[0] * 0.7F, this.color[1] * 0.7F, this.color[2] * 0.7F, 0.95F);
                if (i % 10 == 0) {
                    buffer.addVertex(matrix, x1, y1, z1).setColor(this.color[0] * 0.5F, this.color[1] * 0.5F, this.color[2] * 0.5F, 0.8F);
                    buffer.addVertex(matrix, x2, y1, z2).setColor(this.color[0] * 0.5F, this.color[1] * 0.5F, this.color[2] * 0.5F, 0.8F);
                }
            }
        }

        void renderTetrahedron(VertexConsumer buffer, Matrix4f matrix, float t) {
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed;
            float s = this.size;
            Vector3f[] vertices = new Vector3f[]{new Vector3f(s, s, s), new Vector3f(s, -s, -s), new Vector3f(-s, s, -s), new Vector3f(-s, -s, s)};

            for (Vector3f v : vertices) {
                float x = v.x * (float)Math.cos(rot) - v.z * (float)Math.sin(rot);
                float z = v.x * (float)Math.sin(rot) + v.z * (float)Math.cos(rot);
                v.x = x;
                v.z = z;
            }

            int[][] edges = new int[][]{{0, 1}, {0, 2}, {0, 3}, {1, 2}, {1, 3}, {2, 3}};

            for (int[] edge : edges) {
                Vector3f v1 = vertices[edge[0]];
                Vector3f v2 = vertices[edge[1]];
                buffer.addVertex(matrix, v1.x, v1.y, v1.z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
                buffer.addVertex(matrix, v2.x, v2.y, v2.z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
            }
        }

        void renderOctahedron(VertexConsumer buffer, Matrix4f matrix, float t) {
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed;
            float s = this.size;
            Vector3f[] vertices = new Vector3f[]{
                new Vector3f(s, 0.0F, 0.0F),
                new Vector3f(-s, 0.0F, 0.0F),
                new Vector3f(0.0F, s, 0.0F),
                new Vector3f(0.0F, -s, 0.0F),
                new Vector3f(0.0F, 0.0F, s),
                new Vector3f(0.0F, 0.0F, -s)
            };

            for (Vector3f v : vertices) {
                float x = v.x * (float)Math.cos(rot) - v.z * (float)Math.sin(rot);
                float z = v.x * (float)Math.sin(rot) + v.z * (float)Math.cos(rot);
                v.x = x;
                v.z = z;
            }

            int[][] edges = new int[][]{{0, 2}, {0, 3}, {0, 4}, {0, 5}, {1, 2}, {1, 3}, {1, 4}, {1, 5}, {2, 4}, {4, 3}, {3, 5}, {5, 2}};

            for (int[] edge : edges) {
                Vector3f v1 = vertices[edge[0]];
                Vector3f v2 = vertices[edge[1]];
                buffer.addVertex(matrix, v1.x, v1.y, v1.z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
                buffer.addVertex(matrix, v2.x, v2.y, v2.z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
            }
        }

        void renderIcosahedron(VertexConsumer buffer, Matrix4f matrix, float t) {
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed;
            float phi = (1.0F + (float)Math.sqrt(5.0)) / 2.0F;
            float s = this.size * 0.5F;
            Vector3f[] vertices = new Vector3f[]{
                new Vector3f(-s, phi * s, 0.0F),
                new Vector3f(s, phi * s, 0.0F),
                new Vector3f(-s, -phi * s, 0.0F),
                new Vector3f(s, -phi * s, 0.0F),
                new Vector3f(0.0F, -s, phi * s),
                new Vector3f(0.0F, s, phi * s),
                new Vector3f(0.0F, -s, -phi * s),
                new Vector3f(0.0F, s, -phi * s),
                new Vector3f(phi * s, 0.0F, -s),
                new Vector3f(phi * s, 0.0F, s),
                new Vector3f(-phi * s, 0.0F, -s),
                new Vector3f(-phi * s, 0.0F, s)
            };

            for (Vector3f v : vertices) {
                float x = v.x * (float)Math.cos(rot) - v.z * (float)Math.sin(rot);
                float z = v.x * (float)Math.sin(rot) + v.z * (float)Math.cos(rot);
                v.x = x;
                v.z = z;
            }

            int[][] edges = new int[][]{
                {0, 11},
                {0, 5},
                {0, 1},
                {0, 7},
                {0, 10},
                {1, 5},
                {5, 9},
                {11, 5},
                {11, 4},
                {11, 10},
                {2, 3},
                {3, 9},
                {3, 4},
                {4, 9},
                {2, 6},
                {6, 7},
                {7, 8},
                {8, 9},
                {8, 1},
                {1, 7},
                {2, 10},
                {6, 10},
                {6, 8},
                {3, 2},
                {4, 2}
            };

            for (int[] edge : edges) {
                Vector3f v1 = vertices[edge[0]];
                Vector3f v2 = vertices[edge[1]];
                buffer.addVertex(matrix, v1.x, v1.y, v1.z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
                buffer.addVertex(matrix, v2.x, v2.y, v2.z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
            }
        }
    }
}
