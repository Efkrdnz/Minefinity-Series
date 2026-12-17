package net.efkrdnz.minefinitygauntlet.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.core.particles.ParticleTypes;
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
public class UnrealVoidRenderer {
    private static final List<UnrealVoidRenderer.CosmicStructure> structures = new ArrayList<>();
    private static long lastUpdateTime = 0L;
    private static final int MAX_STRUCTURES = 60;
    private static final double RENDER_DISTANCE = 200.0;
    private static final Random random = new Random();
    private static Level lastLevel = null;

    @SubscribeEvent
    public static void onRenderWorld(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_TRANSLUCENT_BLOCKS) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.player != null) {
                String dimensionKey = mc.level.dimension().location().toString();
                if (dimensionKey.equals("minefinity_gauntlet:unreal_void")) {
                    if (mc.level != lastLevel) {
                        lastLevel = mc.level;
                        structures.clear();
                        lastUpdateTime = 0L;
                    }

                    long currentTime = mc.level.getGameTime();
                    if (currentTime - lastUpdateTime > 60L) {
                        updateStructures(mc.player.position());
                        lastUpdateTime = currentTime;
                    }

                    PoseStack poseStack = event.getPoseStack();
                    BufferSource bufferSource = mc.renderBuffers().bufferSource();
                    Vec3 cameraPos = event.getCamera().getPosition();
                    poseStack.pushPose();
                    poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

                    for (UnrealVoidRenderer.CosmicStructure structure : structures) {
                        if (!(structure.position.distanceTo(cameraPos) > 200.0)) {
                            renderStructure(structure, poseStack, bufferSource, currentTime, mc.level, cameraPos);
                        }
                    }

                    poseStack.popPose();
                    bufferSource.endBatch();
                }
            }
        }
    }

    private static void updateStructures(Vec3 playerPos) {
        structures.removeIf(s -> s.position.distanceTo(playerPos) > 280.0);

        while (structures.size() < 60) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = 20.0 + random.nextDouble() * 140.0;
            double x = playerPos.x + Math.cos(angle) * distance;
            double y = playerPos.y + (random.nextDouble() - 0.5) * 100.0;
            double z = playerPos.z + Math.sin(angle) * distance;
            Vec3 pos = new Vec3(x, y, z);
            boolean tooClose = false;

            for (UnrealVoidRenderer.CosmicStructure existing : structures) {
                if (existing.position.distanceTo(pos) < 8.0) {
                    tooClose = true;
                    break;
                }
            }

            if (!tooClose) {
                structures.add(new UnrealVoidRenderer.CosmicStructure(pos));
            }
        }
    }

    private static void renderStructure(
        UnrealVoidRenderer.CosmicStructure structure, PoseStack poseStack, MultiBufferSource bufferSource, long time, Level level, Vec3 cameraPos
    ) {
        float t = (float)(time + structure.timeOffset) * 0.05F;
        poseStack.pushPose();
        poseStack.translate(structure.position.x, structure.position.y, structure.position.z);
        Matrix4f matrix = poseStack.last().pose();
        if (structure.type == UnrealVoidRenderer.StructureType.GALAXY) {
            VertexConsumer buffer = bufferSource.getBuffer(RenderType.debugLineStrip(1.0));
            structure.render(buffer, matrix, t);
            if (time % 3L == 0L && structure.position.distanceTo(cameraPos) < 80.0) {
                spawnGalaxyParticles(structure, level, t);
            }
        } else {
            VertexConsumer buffer = bufferSource.getBuffer(RenderType.debugLineStrip(1.5));
            structure.render(buffer, matrix, t);
        }

        poseStack.popPose();
    }

    private static void spawnGalaxyParticles(UnrealVoidRenderer.CosmicStructure structure, Level level, float t) {
        if (structure.type == UnrealVoidRenderer.StructureType.GALAXY) {
            for (int i = 0; i < 2; i++) {
                float angle = random.nextFloat() * (float) Math.PI * 2.0F;
                float radius = random.nextFloat() * structure.size * 0.7F;
                float spiralAngle = angle + radius * 0.4F + t * 0.05F;
                double px = structure.position.x + radius * Math.cos(spiralAngle);
                double py = structure.position.y + (random.nextDouble() - 0.5) * structure.size * 0.05;
                double pz = structure.position.z + radius * Math.sin(spiralAngle);
                level.addParticle(ParticleTypes.END_ROD, px, py, pz, 0.0, 0.0, 0.0);
            }
        }
    }

    private static class CosmicStructure {
        Vec3 position;
        UnrealVoidRenderer.StructureType type;
        int shapeType;
        float[] color;
        float size;
        int timeOffset;
        float rotationSpeed;
        Vector3f rotationAxis;
        float[] params;
        boolean isStatic;
        float glitchPhase;

        CosmicStructure(Vec3 pos) {
            this.position = pos;
            float typeRoll = UnrealVoidRenderer.random.nextFloat();
            if (typeRoll < 0.2F) {
                this.type = UnrealVoidRenderer.StructureType.GALAXY;
            } else if (typeRoll < 0.35F) {
                this.type = UnrealVoidRenderer.StructureType.IMPOSSIBLE;
            } else if (typeRoll < 0.5F) {
                this.type = UnrealVoidRenderer.StructureType.GEOMETRIC;
            } else if (typeRoll < 0.6F) {
                this.type = UnrealVoidRenderer.StructureType.PLANE;
            } else if (typeRoll < 0.7F) {
                this.type = UnrealVoidRenderer.StructureType.CONSTELLATION;
            } else if (typeRoll < 0.8F) {
                this.type = UnrealVoidRenderer.StructureType.VORTEX;
            } else if (typeRoll < 0.9F) {
                this.type = UnrealVoidRenderer.StructureType.GLITCH;
            } else if (typeRoll < 0.95F) {
                this.type = UnrealVoidRenderer.StructureType.FRACTAL;
            } else {
                this.type = UnrealVoidRenderer.StructureType.PARAMETRIC;
            }

            this.shapeType = UnrealVoidRenderer.random.nextInt(25);
            this.isStatic = UnrealVoidRenderer.random.nextFloat() < 0.3F;
            this.glitchPhase = UnrealVoidRenderer.random.nextFloat() * 100.0F;
            if (this.type == UnrealVoidRenderer.StructureType.GALAXY) {
                this.size = 10.0F + UnrealVoidRenderer.random.nextFloat() * 18.0F;
            } else if (this.type == UnrealVoidRenderer.StructureType.PLANE) {
                this.size = 8.0F + UnrealVoidRenderer.random.nextFloat() * 15.0F;
            } else if (this.type == UnrealVoidRenderer.StructureType.CONSTELLATION) {
                this.size = 6.0F + UnrealVoidRenderer.random.nextFloat() * 12.0F;
            } else {
                this.size = 3.0F + UnrealVoidRenderer.random.nextFloat() * 8.0F;
            }

            this.timeOffset = UnrealVoidRenderer.random.nextInt(10000);
            this.rotationSpeed = this.isStatic ? 0.0F : 0.1F + UnrealVoidRenderer.random.nextFloat() * 0.4F;
            this.rotationAxis = new Vector3f(
                    UnrealVoidRenderer.random.nextFloat() - 0.5F, UnrealVoidRenderer.random.nextFloat() - 0.5F, UnrealVoidRenderer.random.nextFloat() - 0.5F
                )
                .normalize();
            this.params = new float[10];

            for (int i = 0; i < this.params.length; i++) {
                this.params[i] = 1.0F + UnrealVoidRenderer.random.nextFloat() * 5.0F;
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
            this.color = colors[UnrealVoidRenderer.random.nextInt(colors.length)];
        }

        void render(VertexConsumer buffer, Matrix4f matrix, float t) {
            switch (this.type) {
                case GALAXY:
                    this.renderGalaxy(buffer, matrix, t);
                    break;
                case PARAMETRIC:
                    this.renderParametric(buffer, matrix, t);
                    break;
                case FRACTAL:
                    this.renderFractal(buffer, matrix, t);
                    break;
                case VORTEX:
                    this.renderVortex(buffer, matrix, t);
                    break;
                case CONSTELLATION:
                    this.renderConstellation(buffer, matrix, t);
                    break;
                case IMPOSSIBLE:
                    this.renderImpossible(buffer, matrix, t);
                    break;
                case GEOMETRIC:
                    this.renderGeometric(buffer, matrix, t);
                    break;
                case PLANE:
                    this.renderPlane(buffer, matrix, t);
                    break;
                case GLITCH:
                    this.renderGlitch(buffer, matrix, t);
            }
        }

        void renderGalaxy(VertexConsumer buffer, Matrix4f matrix, float t) {
            int arms = 2 + UnrealVoidRenderer.random.nextInt(3);
            int pointsPerArm = 120;

            for (int arm = 0; arm < arms; arm++) {
                float armOffset = (float)arm / arms * (float) Math.PI * 2.0F;

                for (int i = 0; i <= pointsPerArm; i++) {
                    float radius = (float)i / pointsPerArm * this.size;
                    float angle = armOffset + radius * 0.3F + t * this.rotationSpeed * 0.2F;
                    float wobble = (float)Math.sin(radius * 1.5F + t * 0.2F) * 0.15F;
                    float x = radius * (float)Math.cos(angle + wobble);
                    float y = (float)Math.sin(radius * 2.0F + t * 0.3F) * this.size * 0.03F;
                    float z = radius * (float)Math.sin(angle + wobble);
                    float brightness = 1.0F - radius / this.size * 0.4F;
                    buffer.addVertex(matrix, x, y, z).setColor(this.color[0] * brightness, this.color[1] * brightness, this.color[2] * brightness, 0.95F);
                }
            }

            int corePoints = 40;

            for (int i = 0; i <= corePoints; i++) {
                float angle = (float)i / corePoints * (float) Math.PI * 2.0F;
                float radius = 0.3F + (float)Math.sin(angle * 6.0F + t * 0.5F) * 0.1F;
                float x = radius * (float)Math.cos(angle + t);
                float y = radius * (float)Math.sin(angle + t) * 0.2F;
                float z = radius * (float)Math.sin(angle + t);
                buffer.addVertex(matrix, x, y, z).setColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
        }

        void renderImpossible(VertexConsumer buffer, Matrix4f matrix, float t) {
            switch (this.shapeType % 5) {
                case 0:
                    this.renderPenroseTriangle(buffer, matrix, t);
                    break;
                case 1:
                    this.renderNeckerCube(buffer, matrix, t);
                    break;
                case 2:
                    this.renderImpossibleStaircase(buffer, matrix, t);
                    break;
                case 3:
                    this.renderInterlockingRings(buffer, matrix, t);
                    break;
                case 4:
                    this.renderTesseract(buffer, matrix, t);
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

                for (int j = 0; j <= 30; j++) {
                    float progress = j / 30.0F;
                    Vector3f pos = new Vector3f(
                        v1.x + (v2.x - v1.x) * progress, v1.y + (v2.y - v1.y) * progress, (float)Math.sin(progress * Math.PI) * thickness * 0.3F
                    );
                    buffer.addVertex(matrix, pos.x, pos.y, pos.z).setColor(this.color[0], this.color[1], this.color[2], 0.95F);
                }

                for (int j = 0; j <= 30; j++) {
                    float progress = j / 30.0F;
                    Vector3f innerDir = new Vector3f(v2.x - v1.x, v2.y - v1.y, 0.0F).normalize().mul(thickness);
                    Vector3f perpendicular = new Vector3f(-innerDir.y, innerDir.x, 0.0F);
                    Vector3f pos = new Vector3f(
                        v1.x + (v2.x - v1.x) * progress + perpendicular.x,
                        v1.y + (v2.y - v1.y) * progress + perpendicular.y,
                        -((float)Math.sin(progress * Math.PI)) * thickness * 0.3F
                    );
                    buffer.addVertex(matrix, pos.x, pos.y, pos.z).setColor(this.color[0] * 0.7F, this.color[1] * 0.7F, this.color[2] * 0.7F, 0.95F);
                }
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

        void renderImpossibleStaircase(VertexConsumer buffer, Matrix4f matrix, float t) {
            int steps = 8;
            float stepSize = this.size * 0.3F;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed;

            for (int i = 0; i < steps; i++) {
                float angle = (float)i / steps * (float) Math.PI * 2.0F + rot;
                float nextAngle = (float)(i + 1) / steps * (float) Math.PI * 2.0F + rot;
                float x1 = (float)Math.cos(angle) * this.size;
                float z1 = (float)Math.sin(angle) * this.size;
                float y1 = i * stepSize;
                float x2 = (float)Math.cos(nextAngle) * this.size;
                float z2 = (float)Math.sin(nextAngle) * this.size;
                float y2 = (i + 1) * stepSize;
                buffer.addVertex(matrix, x1, y1, z1).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
                buffer.addVertex(matrix, x2, y1, z2).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
                buffer.addVertex(matrix, x2, y1, z2).setColor(this.color[0] * 0.7F, this.color[1] * 0.7F, this.color[2] * 0.7F, 0.9F);
                buffer.addVertex(matrix, x2, y2, z2).setColor(this.color[0] * 0.7F, this.color[1] * 0.7F, this.color[2] * 0.7F, 0.9F);
            }
        }

        void renderInterlockingRings(VertexConsumer buffer, Matrix4f matrix, float t) {
            int rings = 3;
            int segments = 80;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed;

            for (int ring = 0; ring < rings; ring++) {
                float ringAngle = (float)ring / rings * (float) Math.PI * 2.0F;

                for (int i = 0; i <= segments; i++) {
                    float u = (float)i / segments * (float) Math.PI * 2.0F;
                    float x = (this.size + this.size * 0.3F * (float)Math.cos(u)) * (float)Math.cos(ringAngle + rot);
                    float y = this.size * 0.3F * (float)Math.sin(u);
                    float z = (this.size + this.size * 0.3F * (float)Math.cos(u)) * (float)Math.sin(ringAngle + rot);
                    buffer.addVertex(matrix, x, y, z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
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

        void renderGeometric(VertexConsumer buffer, Matrix4f matrix, float t) {
            switch (this.shapeType % 6) {
                case 0:
                    this.renderTetrahedron(buffer, matrix, t);
                    break;
                case 1:
                    this.renderOctahedron(buffer, matrix, t);
                    break;
                case 2:
                    this.renderIcosahedron(buffer, matrix, t);
                    break;
                case 3:
                    this.renderDodecahedron(buffer, matrix, t);
                    break;
                case 4:
                    this.renderGeodesicSphere(buffer, matrix, t);
                    break;
                case 5:
                    this.renderDNAHelix(buffer, matrix, t);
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

        void renderDodecahedron(VertexConsumer buffer, Matrix4f matrix, float t) {
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed;
            float phi = (1.0F + (float)Math.sqrt(5.0)) / 2.0F;
            float s = this.size * 0.4F;
            Vector3f[] vertices = new Vector3f[20];
            int idx = 0;

            for (int i = -1; i <= 1; i += 2) {
                for (int j = -1; j <= 1; j += 2) {
                    for (int k = -1; k <= 1; k += 2) {
                        vertices[idx++] = new Vector3f(i * s, j * s, k * s);
                    }
                }
            }

            vertices[8] = new Vector3f(0.0F, phi * s, 1.0F / phi * s);
            vertices[9] = new Vector3f(0.0F, phi * s, -1.0F / phi * s);
            vertices[10] = new Vector3f(0.0F, -phi * s, 1.0F / phi * s);
            vertices[11] = new Vector3f(0.0F, -phi * s, -1.0F / phi * s);
            vertices[12] = new Vector3f(1.0F / phi * s, 0.0F, phi * s);
            vertices[13] = new Vector3f(-1.0F / phi * s, 0.0F, phi * s);
            vertices[14] = new Vector3f(1.0F / phi * s, 0.0F, -phi * s);
            vertices[15] = new Vector3f(-1.0F / phi * s, 0.0F, -phi * s);
            vertices[16] = new Vector3f(phi * s, 1.0F / phi * s, 0.0F);
            vertices[17] = new Vector3f(phi * s, -1.0F / phi * s, 0.0F);
            vertices[18] = new Vector3f(-phi * s, 1.0F / phi * s, 0.0F);
            vertices[19] = new Vector3f(-phi * s, -1.0F / phi * s, 0.0F);

            for (Vector3f v : vertices) {
                float x = v.x * (float)Math.cos(rot) - v.z * (float)Math.sin(rot);
                float z = v.x * (float)Math.sin(rot) + v.z * (float)Math.cos(rot);
                v.x = x;
                v.z = z;
            }

            for (int i = 0; i < vertices.length; i++) {
                for (int j = i + 1; j < vertices.length; j++) {
                    float dist = vertices[i].distance(vertices[j]);
                    if (dist < this.size * 1.2F) {
                        buffer.addVertex(matrix, vertices[i].x, vertices[i].y, vertices[i].z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
                        buffer.addVertex(matrix, vertices[j].x, vertices[j].y, vertices[j].z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
                    }
                }
            }
        }

        void renderGeodesicSphere(VertexConsumer buffer, Matrix4f matrix, float t) {
            int subdivisions = 2;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed;
            List<Vector3f> vertices = new ArrayList<>();
            float phi = (1.0F + (float)Math.sqrt(5.0)) / 2.0F;
            vertices.add(new Vector3f(-1.0F, phi, 0.0F).normalize().mul(this.size));
            vertices.add(new Vector3f(1.0F, phi, 0.0F).normalize().mul(this.size));
            vertices.add(new Vector3f(-1.0F, -phi, 0.0F).normalize().mul(this.size));
            vertices.add(new Vector3f(1.0F, -phi, 0.0F).normalize().mul(this.size));
            vertices.add(new Vector3f(0.0F, -1.0F, phi).normalize().mul(this.size));
            vertices.add(new Vector3f(0.0F, 1.0F, phi).normalize().mul(this.size));
            vertices.add(new Vector3f(0.0F, -1.0F, -phi).normalize().mul(this.size));
            vertices.add(new Vector3f(0.0F, 1.0F, -phi).normalize().mul(this.size));
            vertices.add(new Vector3f(phi, 0.0F, -1.0F).normalize().mul(this.size));
            vertices.add(new Vector3f(phi, 0.0F, 1.0F).normalize().mul(this.size));
            vertices.add(new Vector3f(-phi, 0.0F, -1.0F).normalize().mul(this.size));
            vertices.add(new Vector3f(-phi, 0.0F, 1.0F).normalize().mul(this.size));

            for (Vector3f v : vertices) {
                float x = v.x * (float)Math.cos(rot) - v.z * (float)Math.sin(rot);
                float z = v.x * (float)Math.sin(rot) + v.z * (float)Math.cos(rot);
                v.x = x;
                v.z = z;
            }

            for (int i = 0; i < vertices.size(); i++) {
                for (int j = i + 1; j < vertices.size(); j++) {
                    float dist = vertices.get(i).distance(vertices.get(j));
                    if (dist < this.size * 1.1F) {
                        Vector3f v1 = vertices.get(i);
                        Vector3f v2 = vertices.get(j);
                        buffer.addVertex(matrix, v1.x, v1.y, v1.z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
                        buffer.addVertex(matrix, v2.x, v2.y, v2.z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
                    }
                }
            }
        }

        void renderDNAHelix(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 200;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.3F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 4.0F;
                float x1 = (float)Math.cos(u + rot) * this.size * 0.4F;
                float y1 = u * 0.4F - 5.0F;
                float z1 = (float)Math.sin(u + rot) * this.size * 0.4F;
                buffer.addVertex(matrix, x1, y1, z1).setColor(this.color[0], this.color[1], this.color[2], 0.95F);
                float x2 = (float)Math.cos(u + (float) Math.PI + rot) * this.size * 0.4F;
                float z2 = (float)Math.sin(u + (float) Math.PI + rot) * this.size * 0.4F;
                buffer.addVertex(matrix, x2, y1, z2).setColor(this.color[0] * 0.7F, this.color[1] * 0.7F, this.color[2] * 0.7F, 0.95F);
                if (i % 15 == 0) {
                    buffer.addVertex(matrix, x1, y1, z1).setColor(this.color[0] * 0.5F, this.color[1] * 0.5F, this.color[2] * 0.5F, 0.8F);
                    buffer.addVertex(matrix, x2, y1, z2).setColor(this.color[0] * 0.5F, this.color[1] * 0.5F, this.color[2] * 0.5F, 0.8F);
                }
            }
        }

        void renderPlane(VertexConsumer buffer, Matrix4f matrix, float t) {
            switch (this.shapeType % 4) {
                case 0:
                    this.renderGridPlane(buffer, matrix, t);
                    break;
                case 1:
                    this.renderWavePlane(buffer, matrix, t);
                    break;
                case 2:
                    this.renderSpiralPlane(buffer, matrix, t);
                    break;
                case 3:
                    this.renderHexagonalPlane(buffer, matrix, t);
            }
        }

        void renderGridPlane(VertexConsumer buffer, Matrix4f matrix, float t) {
            int lines = 16;
            if (this.isStatic) {
                float rot = 0.0F;
            } else {
                float rot = t * this.rotationSpeed * 0.5F;
            }

            for (int i = -lines / 2; i <= lines / 2; i++) {
                float offset = (float)i / lines * this.size * 2.0F;
                float x1 = -this.size;
                float x2 = this.size;
                float z = offset;
                float y = (float)Math.sin(offset * 0.5F + t * 0.3F) * this.size * 0.1F;
                buffer.addVertex(matrix, x1, y, z).setColor(this.color[0], this.color[1], this.color[2], 0.8F);
                buffer.addVertex(matrix, x2, y, z).setColor(this.color[0], this.color[1], this.color[2], 0.8F);
                float x = offset;
                float z1 = -this.size;
                float z2 = this.size;
                y = (float)Math.sin(offset * 0.5F + t * 0.3F) * this.size * 0.1F;
                buffer.addVertex(matrix, x, y, z1).setColor(this.color[0], this.color[1], this.color[2], 0.8F);
                buffer.addVertex(matrix, x, y, z2).setColor(this.color[0], this.color[1], this.color[2], 0.8F);
            }
        }

        void renderWavePlane(VertexConsumer buffer, Matrix4f matrix, float t) {
            int resolution = 20;

            for (int i = 0; i < resolution; i++) {
                for (int j = 0; j <= resolution; j++) {
                    float x = ((float)i / resolution - 0.5F) * this.size * 2.0F;
                    float z = ((float)j / resolution - 0.5F) * this.size * 2.0F;
                    float y = (float)(Math.sin(x * 0.5F + t * 0.3F) * Math.cos(z * 0.5F + t * 0.3F)) * this.size * 0.2F;
                    buffer.addVertex(matrix, x, y, z).setColor(this.color[0], this.color[1], this.color[2], 0.85F);
                }
            }
        }

        void renderSpiralPlane(VertexConsumer buffer, Matrix4f matrix, float t) {
            int spirals = 8;
            int segments = 100;

            for (int spiral = 0; spiral < spirals; spiral++) {
                float spiralOffset = (float)spiral / spirals * (float) Math.PI * 2.0F;

                for (int i = 0; i <= segments; i++) {
                    float progress = (float)i / segments;
                    float radius = progress * this.size;
                    float angle = spiralOffset + progress * (float) Math.PI * 4.0F + t * this.rotationSpeed * 0.3F;
                    float x = radius * (float)Math.cos(angle);
                    float y = (float)Math.sin(progress * Math.PI * 2.0 + t * 0.5F) * this.size * 0.1F;
                    float z = radius * (float)Math.sin(angle);
                    buffer.addVertex(matrix, x, y, z).setColor(this.color[0], this.color[1], this.color[2], 0.85F);
                }
            }
        }

        void renderHexagonalPlane(VertexConsumer buffer, Matrix4f matrix, float t) {
            int rings = 6;

            for (int ring = 1; ring <= rings; ring++) {
                int hexagons = ring * 6;
                float radius = ring * this.size * 0.3F;

                for (int i = 0; i <= hexagons; i++) {
                    float angle = (float)i / hexagons * (float) Math.PI * 2.0F;
                    float x = radius * (float)Math.cos(angle);
                    float z = radius * (float)Math.sin(angle);
                    float y = (float)Math.sin(angle * 6.0F + t * 0.5F) * this.size * 0.05F;
                    buffer.addVertex(matrix, x, y, z).setColor(this.color[0], this.color[1], this.color[2], 0.85F);
                }
            }
        }

        void renderVortex(VertexConsumer buffer, Matrix4f matrix, float t) {
            int layers = 6;
            int pointsPerLayer = 60;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.3F;

            for (int layer = 0; layer < layers; layer++) {
                float layerHeight = ((float)layer / layers - 0.5F) * this.size * 1.5F;
                float layerRadius = this.size * (1.0F - (float)layer / layers * 0.6F);

                for (int i = 0; i <= pointsPerLayer; i++) {
                    float angle = (float)i / pointsPerLayer * (float) Math.PI * 2.0F;
                    float spiral = angle + layerHeight * 0.3F + rot;
                    float r = layerRadius * (0.5F + (float)Math.sin(angle * 3.0F + t * 0.3F) * 0.1F);
                    float x = r * (float)Math.cos(spiral);
                    float y = layerHeight;
                    float z = r * (float)Math.sin(spiral);
                    buffer.addVertex(matrix, x, y, z).setColor(this.color[0], this.color[1], this.color[2], 0.9F);
                }
            }
        }

        void renderConstellation(VertexConsumer buffer, Matrix4f matrix, float t) {
            int stars = 6 + UnrealVoidRenderer.random.nextInt(6);
            Vector3f[] starPositions = new Vector3f[stars];

            for (int i = 0; i < stars; i++) {
                float theta = UnrealVoidRenderer.random.nextFloat() * (float) Math.PI * 2.0F;
                float phi = UnrealVoidRenderer.random.nextFloat() * (float) Math.PI;
                float r = this.size * (0.5F + UnrealVoidRenderer.random.nextFloat() * 0.5F);
                starPositions[i] = new Vector3f(
                    r * (float)Math.sin(phi) * (float)Math.cos(theta), r * (float)Math.sin(phi) * (float)Math.sin(theta), r * (float)Math.cos(phi)
                );
            }

            for (int i = 0; i < stars; i++) {
                Vector3f star1 = starPositions[i];
                float pulse = (float)Math.sin(t + i) * 0.15F + 0.25F;

                for (int j = 0; j < 15; j++) {
                    Vector3f offset = new Vector3f(
                        (UnrealVoidRenderer.random.nextFloat() - 0.5F) * pulse,
                        (UnrealVoidRenderer.random.nextFloat() - 0.5F) * pulse,
                        (UnrealVoidRenderer.random.nextFloat() - 0.5F) * pulse
                    );
                    buffer.addVertex(matrix, star1.x + offset.x, star1.y + offset.y, star1.z + offset.z).setColor(1.0F, 1.0F, 1.0F, 0.95F);
                }

                for (int j = i + 1; j < stars && j < i + 3; j++) {
                    Vector3f star2 = starPositions[j];
                    buffer.addVertex(matrix, star1.x, star1.y, star1.z).setColor(this.color[0], this.color[1], this.color[2], 0.7F);
                    buffer.addVertex(matrix, star2.x, star2.y, star2.z).setColor(this.color[0], this.color[1], this.color[2], 0.7F);
                }
            }
        }

        void renderFractal(VertexConsumer buffer, Matrix4f matrix, float t) {
            this.renderFractalBranch(buffer, matrix, 0.0F, 0.0F, 0.0F, this.size, t, 0.0F, 3);
        }

        void renderFractalBranch(VertexConsumer buffer, Matrix4f matrix, float x, float y, float z, float length, float t, float angle, int depth) {
            if (depth > 0) {
                int segments = 20;
                float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.2F;

                for (int i = 0; i <= segments; i++) {
                    float progress = (float)i / segments;
                    float currentAngle = angle + progress * (float) Math.PI * this.params[0] + rot;
                    float nx = x + length * progress * (float)Math.cos(currentAngle);
                    float ny = y + length * progress * (float)Math.sin(progress * (float) Math.PI * 0.5F);
                    float nz = z + length * progress * (float)Math.sin(currentAngle);
                    buffer.addVertex(matrix, nx, ny, nz).setColor(this.color[0], this.color[1], this.color[2], 0.85F);
                }

                if (depth > 1) {
                    float newLength = length * 0.6F;
                    float endX = x + length * (float)Math.cos(angle);
                    float endZ = z + length * (float)Math.sin(angle);
                    this.renderFractalBranch(buffer, matrix, endX, y, endZ, newLength, t, angle + 0.6F, depth - 1);
                    this.renderFractalBranch(buffer, matrix, endX, y, endZ, newLength, t, angle - 0.6F, depth - 1);
                }
            }
        }

        void renderGlitch(VertexConsumer buffer, Matrix4f matrix, float t) {
            float glitchIntensity = (float)Math.sin((t + this.glitchPhase) * 0.5F);
            boolean shouldRender = glitchIntensity > -0.5F;
            if (shouldRender || !(UnrealVoidRenderer.random.nextFloat() > 0.8F)) {
                switch (this.shapeType % 3) {
                    case 0:
                        this.renderGlitchTorus(buffer, matrix, t, glitchIntensity);
                        break;
                    case 1:
                        this.renderGlitchCube(buffer, matrix, t, glitchIntensity);
                        break;
                    case 2:
                        this.renderGlitchSphere(buffer, matrix, t, glitchIntensity);
                }
            }
        }

        void renderGlitchTorus(VertexConsumer buffer, Matrix4f matrix, float t, float glitchIntensity) {
            int segments = 150;
            float rot = t * this.rotationSpeed * 0.4F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 2.0F;
                if (!(glitchIntensity > 0.0F) || !(UnrealVoidRenderer.random.nextFloat() < 0.3F)) {
                    float R = this.size * 0.8F;
                    float r = this.size * 0.3F;
                    float x = (R + r * (float)Math.cos(u)) * (float)Math.cos(u * 3.0F + rot);
                    float y = r * (float)Math.sin(u);
                    float z = (R + r * (float)Math.cos(u)) * (float)Math.sin(u * 3.0F + rot);
                    if (glitchIntensity > 0.5F) {
                        x += (UnrealVoidRenderer.random.nextFloat() - 0.5F) * this.size * 0.2F;
                        y += (UnrealVoidRenderer.random.nextFloat() - 0.5F) * this.size * 0.2F;
                        z += (UnrealVoidRenderer.random.nextFloat() - 0.5F) * this.size * 0.2F;
                    }

                    float alpha = 0.9F - Math.abs(glitchIntensity) * 0.3F;
                    buffer.addVertex(matrix, x, y, z).setColor(this.color[0], this.color[1], this.color[2], alpha);
                }
            }
        }

        void renderGlitchCube(VertexConsumer buffer, Matrix4f matrix, float t, float glitchIntensity) {
            float s = this.size * 0.6F;
            float rot = t * this.rotationSpeed * 0.4F;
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
                if (glitchIntensity > 0.3F) {
                    v.x = v.x + (UnrealVoidRenderer.random.nextFloat() - 0.5F) * s * 0.3F;
                    v.y = v.y + (UnrealVoidRenderer.random.nextFloat() - 0.5F) * s * 0.3F;
                    v.z = v.z + (UnrealVoidRenderer.random.nextFloat() - 0.5F) * s * 0.3F;
                }

                float x = v.x * (float)Math.cos(rot) - v.z * (float)Math.sin(rot);
                float z = v.x * (float)Math.sin(rot) + v.z * (float)Math.cos(rot);
                v.x = x;
                v.z = z;
            }

            int[][] edges = new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

            for (int[] edge : edges) {
                if (!(glitchIntensity > 0.0F) || !(UnrealVoidRenderer.random.nextFloat() < 0.4F)) {
                    Vector3f v1 = vertices[edge[0]];
                    Vector3f v2 = vertices[edge[1]];
                    float alpha = 0.9F - Math.abs(glitchIntensity) * 0.4F;
                    buffer.addVertex(matrix, v1.x, v1.y, v1.z).setColor(this.color[0], this.color[1], this.color[2], alpha);
                    buffer.addVertex(matrix, v2.x, v2.y, v2.z).setColor(this.color[0], this.color[1], this.color[2], alpha);
                }
            }
        }

        void renderGlitchSphere(VertexConsumer buffer, Matrix4f matrix, float t, float glitchIntensity) {
            int rings = 12;
            int segments = 16;
            float rot = t * this.rotationSpeed * 0.4F;

            for (int i = 0; i < rings; i++) {
                float phi1 = (float)i / rings * (float) Math.PI;
                float phi2 = (float)(i + 1) / rings * (float) Math.PI;

                for (int j = 0; j <= segments; j++) {
                    if (!(glitchIntensity > 0.0F) || !(UnrealVoidRenderer.random.nextFloat() < 0.25F)) {
                        float theta = (float)j / segments * (float) Math.PI * 2.0F + rot;
                        float x = this.size * (float)Math.sin(phi1) * (float)Math.cos(theta);
                        float y = this.size * (float)Math.cos(phi1);
                        float z = this.size * (float)Math.sin(phi1) * (float)Math.sin(theta);
                        if (glitchIntensity > 0.5F) {
                            x += (UnrealVoidRenderer.random.nextFloat() - 0.5F) * this.size * 0.2F;
                            y += (UnrealVoidRenderer.random.nextFloat() - 0.5F) * this.size * 0.2F;
                            z += (UnrealVoidRenderer.random.nextFloat() - 0.5F) * this.size * 0.2F;
                        }

                        float alpha = 0.9F - Math.abs(glitchIntensity) * 0.3F;
                        buffer.addVertex(matrix, x, y, z).setColor(this.color[0], this.color[1], this.color[2], alpha);
                    }
                }
            }
        }

        void renderParametric(VertexConsumer buffer, Matrix4f matrix, float t) {
            switch (this.shapeType % 8) {
                case 0:
                    this.renderTorusKnot(buffer, matrix, t);
                    break;
                case 1:
                    this.renderLissajous(buffer, matrix, t);
                    break;
                case 2:
                    this.renderSuperformula(buffer, matrix, t);
                    break;
                case 3:
                    this.renderButterfly(buffer, matrix, t);
                    break;
                case 4:
                    this.renderRoseCurve(buffer, matrix, t);
                    break;
                case 5:
                    this.renderSpiral(buffer, matrix, t);
                    break;
                case 6:
                    this.renderHypocycloid(buffer, matrix, t);
                    break;
                case 7:
                    this.renderMobius(buffer, matrix, t);
            }
        }

        void renderTorusKnot(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 200;
            float p = 2.0F + (float)Math.sin(t * 0.08F) * 0.5F;
            float q = 3.0F + (float)Math.cos(t * 0.1F) * 0.8F;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.3F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 2.0F;
                float r = 0.5F + 0.3F * (float)Math.cos(q * u + rot);
                float x = (2.0F + r * (float)Math.cos(q * u)) * (float)Math.cos(p * u);
                float y = (2.0F + r * (float)Math.cos(q * u)) * (float)Math.sin(p * u);
                float z = r * (float)Math.sin(q * u);
                buffer.addVertex(matrix, x * this.size * 0.4F, y * this.size * 0.4F, z * this.size * 0.4F)
                    .setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderLissajous(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 300;
            float a = this.params[0] + (float)Math.sin(t * 0.06F) * 1.0F;
            float b = this.params[1] + (float)Math.cos(t * 0.08F) * 1.0F;
            float c = this.params[2] + (float)Math.sin(t * 0.05F) * 1.0F;
            float delta = t * 0.1F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 4.0F;
                float x = (float)Math.sin(a * u + delta);
                float y = (float)Math.sin(b * u);
                float z = (float)Math.sin(c * u + delta * 0.7F);
                buffer.addVertex(matrix, x * this.size, y * this.size, z * this.size).setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderSuperformula(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 150;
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
                buffer.addVertex(matrix, x * this.size * 0.8F, y * this.size * 0.8F, z * this.size * 0.8F)
                    .setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderButterfly(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 250;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.3F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 12.0F;
                float ex = (float)Math.exp(Math.sin(u + t * 0.08F)) - 2.0F * (float)Math.cos(4.0F * u) - (float)Math.pow(Math.sin(u / 12.0F), 5.0);
                float x = (float)Math.sin(u) * ex;
                float y = (float)Math.cos(u) * ex;
                float z = (float)Math.sin(u * 2.0F + rot) * 0.5F;
                buffer.addVertex(matrix, x * this.size * 0.3F, y * this.size * 0.3F, z * this.size)
                    .setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderRoseCurve(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 200;
            float k = this.params[4];
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.3F;

            for (int i = 0; i <= segments; i++) {
                float theta = (float)i / segments * (float) Math.PI * 6.0F;
                float r = (float)Math.sin(k * theta + t * 0.08F);
                float x = r * (float)Math.cos(theta + rot);
                float y = r * (float)Math.sin(theta + rot);
                float z = (float)Math.sin(theta * 2.0F + t * 0.4F) * 0.5F;
                buffer.addVertex(matrix, x * this.size * 1.5F, y * this.size * 1.5F, z * this.size * 1.5F)
                    .setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderSpiral(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 250;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.2F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 6.0F;
                float radius = 0.5F + 0.6F * (float)Math.sin(u * 1.2F + t * 0.3F);
                float x = radius * (float)Math.cos(u + rot);
                float y = u * 0.3F - 4.0F;
                float z = radius * (float)Math.sin(u + rot);
                buffer.addVertex(matrix, x * this.size, y * this.size, z * this.size).setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderHypocycloid(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 180;
            float a = 5.0F + (float)Math.sin(t * 0.06F);
            float b = this.params[3] + (float)Math.sin(t * 0.08F) * 1.5F;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.3F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 2.0F;
                float ratio = (a - b) / b;
                float x = (a - b) * (float)Math.cos(u + rot) + b * (float)Math.cos(ratio * u);
                float y = (a - b) * (float)Math.sin(u + rot) - b * (float)Math.sin(ratio * u);
                float z = (float)Math.sin(u * 3.0F + t * 0.4F) * 0.6F;
                buffer.addVertex(matrix, x * this.size * 0.35F, y * this.size * 0.35F, z * this.size)
                    .setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }

        void renderMobius(VertexConsumer buffer, Matrix4f matrix, float t) {
            int segments = 180;
            float vWidth = 0.3F + (float)Math.sin(t * 0.08F) * 0.15F;
            float rot = this.isStatic ? 0.0F : t * this.rotationSpeed * 0.2F;

            for (int i = 0; i <= segments; i++) {
                float u = (float)i / segments * (float) Math.PI * 2.0F;
                float twist = (float)Math.sin(rot) * 0.3F;
                float x = (1.0F + vWidth * (float)Math.cos(u / 2.0F + twist)) * (float)Math.cos(u);
                float y = (1.0F + vWidth * (float)Math.cos(u / 2.0F + twist)) * (float)Math.sin(u);
                float z = vWidth * (float)Math.sin(u / 2.0F + twist);
                buffer.addVertex(matrix, x * this.size * 1.2F, y * this.size * 1.2F, z * this.size * 1.2F)
                    .setColor(this.color[0], this.color[1], this.color[2], 0.95F);
            }
        }
    }

    enum StructureType {
        GALAXY,
        PARAMETRIC,
        FRACTAL,
        VORTEX,
        CONSTELLATION,
        IMPOSSIBLE,
        GEOMETRIC,
        PLANE,
        GLITCH;
    }
}
