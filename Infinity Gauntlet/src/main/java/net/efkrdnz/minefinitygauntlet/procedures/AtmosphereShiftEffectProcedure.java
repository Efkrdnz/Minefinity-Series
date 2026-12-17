package net.efkrdnz.minefinitygauntlet.procedures;

import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexBuffer.Usage;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.math.Axis;
import java.lang.reflect.Field;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.efkrdnz.minefinitygauntlet.ability.GauntletStones;
import net.efkrdnz.minefinitygauntlet.network.MinefinityGauntletModVariables;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.DimensionSpecialEffectsManager;
import org.joml.Matrix4f;

@EventBusSubscriber(value = Dist.CLIENT, bus = Bus.MOD)
public class AtmosphereShiftEffectProcedure {
    private static int ticks = 0;
    private static float partialTick = 0.0F;
    private static PoseStack poseStack = null;
    private static Matrix4f projectionMatrix = null;
    private static Runnable setupFog = null;
    private static VertexBuffer abyssBuffer = null;
    private static VertexBuffer deepSkyBuffer = null;
    private static VertexBuffer skyboxBuffer = null;
    private static VertexBuffer starBuffer = null;
    private static int amount = 0;
    private static int seed = 0;
    private static final Predicate<Object[]> PREDICATE = params -> {
        ticks = (Integer)params[1];
        partialTick = (Float)params[2];
        projectionMatrix = (Matrix4f)params[5];
        setupFog = (Runnable)params[7];
        FogRenderer.levelFogColor();
        setupFog.run();
        Minecraft minecraft = Minecraft.getInstance();
        Entity entity = minecraft.gameRenderer.getMainCamera().getEntity();
        if (entity != null) {
            ClientLevel level = minecraft.level;
            Vec3 pos = entity.getPosition(partialTick);
            poseStack = new PoseStack();
            poseStack.mulPose((Matrix4f)params[3]);
            execute(null, level, level.dimension(), entity);
            return true;
        } else {
            return false;
        }
    };

    public static void renderAbyss(int color, boolean constant) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean visible = minecraft.player.getEyePosition(partialTick).y() - minecraft.level.getLevelData().getHorizonHeight(minecraft.level) < 0.0;
        if (visible || constant) {
            if (abyssBuffer != null) {
                abyssBuffer.bind();
            } else {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                RenderSystem.setShader(GameRenderer::getPositionShader);
                BufferBuilder bufferBuilder = Tesselator.getInstance().begin(Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION);
                bufferBuilder.addVertex(0.0F, -16.0F, 0.0F);

                for (int i = 0; i <= 8; i++) {
                    bufferBuilder.addVertex(
                        -512.0F * Mth.cos(i * 45.0F * (float) (Math.PI / 180.0)), -16.0F, 512.0F * Mth.sin(i * 45.0F * (float) (Math.PI / 180.0))
                    );
                }

                abyssBuffer = new VertexBuffer(Usage.STATIC);
                abyssBuffer.bind();
                abyssBuffer.upload(bufferBuilder.buildOrThrow());
            }

            poseStack.pushPose();
            poseStack.translate(0.0F, 12.0F, 0.0F);
            RenderSystem.setShaderColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
            abyssBuffer.drawWithShader(poseStack.last().pose(), projectionMatrix, GameRenderer.getPositionShader());
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
        }
    }

    public static void renderDeepSky(int color) {
        if (deepSkyBuffer == null) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.setShader(GameRenderer::getPositionShader);
            BufferBuilder bufferBuilder = Tesselator.getInstance().begin(Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION);
            bufferBuilder.addVertex(0.0F, 16.0F, 0.0F);

            for (int i = 0; i <= 8; i++) {
                bufferBuilder.addVertex(512.0F * Mth.cos(45.0F * i * (float) (Math.PI / 180.0)), 16.0F, 512.0F * Mth.sin(45.0F * i * (float) (Math.PI / 180.0)));
            }

            deepSkyBuffer = new VertexBuffer(Usage.STATIC);
            deepSkyBuffer.bind();
            deepSkyBuffer.upload(bufferBuilder.buildOrThrow());
        } else {
            deepSkyBuffer.bind();
        }

        RenderSystem.setShaderColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
        deepSkyBuffer.drawWithShader(poseStack.last().pose(), projectionMatrix, GameRenderer.getPositionShader());
        VertexBuffer.unbind();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void renderEndSky(float yaw, float pitch, float roll, int color, boolean constant) {
        Minecraft minecraft = Minecraft.getInstance();
        Vec3 pos = minecraft.gameRenderer.getMainCamera().getPosition();
        boolean invisible = minecraft.level.effects().isFoggyAt(Mth.floor(pos.x()), Mth.floor(pos.y()))
            || minecraft.gui.getBossOverlay().shouldCreateWorldFog();
        if (!invisible || constant) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YN.rotationDegrees(yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.mulPose(Axis.ZN.rotationDegrees(roll));
            Matrix4f matrix4f = poseStack.last().pose();
            RenderSystem.setShaderColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            BufferBuilder bufferBuilder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX);

            for (int i = 0; i < 6; i++) {
                switch (i) {
                    case 0:
                        bufferBuilder.addVertex(matrix4f, -100.0F, -100.0F, -100.0F).setUv(0.0F, 0.0F);
                        bufferBuilder.addVertex(matrix4f, -100.0F, -100.0F, 100.0F).setUv(0.0F, 16.0F);
                        bufferBuilder.addVertex(matrix4f, 100.0F, -100.0F, 100.0F).setUv(16.0F, 16.0F);
                        bufferBuilder.addVertex(matrix4f, 100.0F, -100.0F, -100.0F).setUv(16.0F, 0.0F);
                        break;
                    case 1:
                        bufferBuilder.addVertex(matrix4f, -100.0F, -100.0F, 100.0F).setUv(0.0F, 0.0F);
                        bufferBuilder.addVertex(matrix4f, -100.0F, 100.0F, 100.0F).setUv(0.0F, 16.0F);
                        bufferBuilder.addVertex(matrix4f, 100.0F, 100.0F, 100.0F).setUv(16.0F, 16.0F);
                        bufferBuilder.addVertex(matrix4f, 100.0F, -100.0F, 100.0F).setUv(16.0F, 0.0F);
                        break;
                    case 2:
                        bufferBuilder.addVertex(matrix4f, -100.0F, 100.0F, -100.0F).setUv(0.0F, 0.0F);
                        bufferBuilder.addVertex(matrix4f, -100.0F, -100.0F, -100.0F).setUv(0.0F, 16.0F);
                        bufferBuilder.addVertex(matrix4f, 100.0F, -100.0F, -100.0F).setUv(16.0F, 16.0F);
                        bufferBuilder.addVertex(matrix4f, 100.0F, 100.0F, -100.0F).setUv(16.0F, 0.0F);
                        break;
                    case 3:
                        bufferBuilder.addVertex(matrix4f, -100.0F, 100.0F, 100.0F).setUv(0.0F, 0.0F);
                        bufferBuilder.addVertex(matrix4f, -100.0F, 100.0F, -100.0F).setUv(0.0F, 16.0F);
                        bufferBuilder.addVertex(matrix4f, 100.0F, 100.0F, -100.0F).setUv(16.0F, 16.0F);
                        bufferBuilder.addVertex(matrix4f, 100.0F, 100.0F, 100.0F).setUv(16.0F, 0.0F);
                        break;
                    case 4:
                        bufferBuilder.addVertex(matrix4f, -100.0F, 100.0F, -100.0F).setUv(0.0F, 0.0F);
                        bufferBuilder.addVertex(matrix4f, -100.0F, 100.0F, 100.0F).setUv(0.0F, 16.0F);
                        bufferBuilder.addVertex(matrix4f, -100.0F, -100.0F, 100.0F).setUv(16.0F, 16.0F);
                        bufferBuilder.addVertex(matrix4f, -100.0F, -100.0F, -100.0F).setUv(16.0F, 0.0F);
                        break;
                    case 5:
                        bufferBuilder.addVertex(matrix4f, 100.0F, -100.0F, -100.0F).setUv(0.0F, 0.0F);
                        bufferBuilder.addVertex(matrix4f, 100.0F, -100.0F, 100.0F).setUv(0.0F, 16.0F);
                        bufferBuilder.addVertex(matrix4f, 100.0F, 100.0F, 100.0F).setUv(16.0F, 16.0F);
                        bufferBuilder.addVertex(matrix4f, 100.0F, 100.0F, -100.0F).setUv(16.0F, 0.0F);
                }
            }

            BufferUploader.drawWithShader(bufferBuilder.buildOrThrow());
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
        }
    }

    public static void renderMoon(float size, int color, boolean phase, boolean constant) {
        ClientLevel level = Minecraft.getInstance().level;
        float r = size / 2.0F;
        float u0 = 0.0F;
        float v0 = 0.0F;
        float u1 = 1.0F;
        float v1 = 1.0F;
        if (phase) {
            int i0 = level.getMoonPhase();
            int i1 = i0 & 3;
            int i2 = i0 >> 2 & 1;
            u0 = i1 / 4.0F;
            v0 = i2 / 2.0F;
            u1 = (i1 + 1) / 4.0F;
            v1 = (i2 + 1) / 2.0F;
        }

        float alpha = (color >>> 24) / 255.0F;
        if (!constant) {
            alpha *= 1.0F - level.getRainLevel(partialTick);
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(level.getTimeOfDay(partialTick) * 360.0F));
        Matrix4f matrix4f = poseStack.last().pose();
        RenderSystem.setShaderColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, alpha);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        BufferBuilder bufferBuilder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bufferBuilder.addVertex(matrix4f, -r, -100.0F, -r).setUv(u1, v1);
        bufferBuilder.addVertex(matrix4f, -r, -100.0F, r).setUv(u0, v1);
        bufferBuilder.addVertex(matrix4f, r, -100.0F, r).setUv(u0, v0);
        bufferBuilder.addVertex(matrix4f, r, -100.0F, -r).setUv(u1, v0);
        BufferUploader.drawWithShader(bufferBuilder.buildOrThrow());
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();
    }

    public static void renderSky(boolean deepSky, boolean sunlights, boolean sun, boolean moon, boolean stars, boolean abyss) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (deepSky) {
            Vec3 color = level.getSkyColor(minecraft.gameRenderer.getMainCamera().getPosition(), partialTick);
            RenderSystem.defaultBlendFunc();
            renderDeepSky(0xFF000000 | (int)(color.x() * 255.0) << 16 | (int)(color.y() * 255.0) << 8 | (int)(color.z() * 255.0));
        }

        if (sunlights) {
            float[] color = level.effects().getSunriseColor(level.getTimeOfDay(partialTick), partialTick);
            if (color != null) {
                RenderSystem.defaultBlendFunc();
                renderSunlights((int)(color[3] * 255.0F) << 24 | (int)(color[0] * 255.0F) << 16 | (int)(color[1] * 255.0F) << 8 | (int)(color[2] * 255.0F));
            }
        }

        if (sun) {
            RenderSystem.setShaderTexture(0, ResourceLocation.withDefaultNamespace("textures/environment/sun.png"));
            RenderSystem.blendFuncSeparate(SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ONE, DestFactor.ZERO);
            renderSun(60.0F, -1, false);
        }

        if (moon) {
            RenderSystem.setShaderTexture(0, ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png"));
            RenderSystem.blendFuncSeparate(SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ONE, DestFactor.ZERO);
            renderMoon(40.0F, -1, true, false);
        }

        if (stars) {
            int color = (int)(level.getStarBrightness(partialTick) * 255.0F);
            RenderSystem.blendFuncSeparate(SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ONE, DestFactor.ZERO);
            renderStars(1500, 10842, 90.0F, level.getTimeOfDay(partialTick) * 360.0F, 0.0F, color << 24 | color << 16 | color << 8 | color, false);
        }

        if (abyss) {
            RenderSystem.defaultBlendFunc();
            renderAbyss(-16777216, false);
        }
    }

    public static void renderSkybox(float yaw, float pitch, float roll, int color, boolean constant) {
        Minecraft minecraft = Minecraft.getInstance();
        Vec3 pos = minecraft.gameRenderer.getMainCamera().getPosition();
        boolean invisible = minecraft.level.effects().isFoggyAt(Mth.floor(pos.x()), Mth.floor(pos.y()))
            || minecraft.gui.getBossOverlay().shouldCreateWorldFog();
        if (!invisible || constant) {
            if (skyboxBuffer != null) {
                skyboxBuffer.bind();
            } else {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                RenderSystem.setShader(GameRenderer::getPositionTexShader);
                BufferBuilder bufferBuilder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX);

                for (int i = 0; i < 6; i++) {
                    switch (i) {
                        case 0:
                            bufferBuilder.addVertex(-0.5F, -0.5F, -0.5F).setUv(0.0F, 0.0F);
                            bufferBuilder.addVertex(-0.5F, -0.5F, 0.5F).setUv(0.0F, 0.5F);
                            bufferBuilder.addVertex(0.5F, -0.5F, 0.5F).setUv(0.33333334F, 0.5F);
                            bufferBuilder.addVertex(0.5F, -0.5F, -0.5F).setUv(0.33333334F, 0.0F);
                            break;
                        case 1:
                            bufferBuilder.addVertex(-0.5F, 0.5F, 0.5F).setUv(0.33333334F, 0.0F);
                            bufferBuilder.addVertex(-0.5F, 0.5F, -0.5F).setUv(0.33333334F, 0.5F);
                            bufferBuilder.addVertex(0.5F, 0.5F, -0.5F).setUv(0.6666667F, 0.5F);
                            bufferBuilder.addVertex(0.5F, 0.5F, 0.5F).setUv(0.6666667F, 0.0F);
                            break;
                        case 2:
                            bufferBuilder.addVertex(0.5F, 0.5F, 0.5F).setUv(0.6666667F, 0.0F);
                            bufferBuilder.addVertex(0.5F, -0.5F, 0.5F).setUv(0.6666667F, 0.5F);
                            bufferBuilder.addVertex(-0.5F, -0.5F, 0.5F).setUv(1.0F, 0.5F);
                            bufferBuilder.addVertex(-0.5F, 0.5F, 0.5F).setUv(1.0F, 0.0F);
                            break;
                        case 3:
                            bufferBuilder.addVertex(-0.5F, 0.5F, 0.5F).setUv(0.0F, 0.5F);
                            bufferBuilder.addVertex(-0.5F, -0.5F, 0.5F).setUv(0.0F, 1.0F);
                            bufferBuilder.addVertex(-0.5F, -0.5F, -0.5F).setUv(0.33333334F, 1.0F);
                            bufferBuilder.addVertex(-0.5F, 0.5F, -0.5F).setUv(0.33333334F, 0.5F);
                            break;
                        case 4:
                            bufferBuilder.addVertex(-0.5F, 0.5F, -0.5F).setUv(0.33333334F, 0.5F);
                            bufferBuilder.addVertex(-0.5F, -0.5F, -0.5F).setUv(0.33333334F, 1.0F);
                            bufferBuilder.addVertex(0.5F, -0.5F, -0.5F).setUv(0.6666667F, 1.0F);
                            bufferBuilder.addVertex(0.5F, 0.5F, -0.5F).setUv(0.6666667F, 0.5F);
                            break;
                        case 5:
                            bufferBuilder.addVertex(0.5F, 0.5F, -0.5F).setUv(0.6666667F, 0.5F);
                            bufferBuilder.addVertex(0.5F, -0.5F, -0.5F).setUv(0.6666667F, 1.0F);
                            bufferBuilder.addVertex(0.5F, -0.5F, 0.5F).setUv(1.0F, 1.0F);
                            bufferBuilder.addVertex(0.5F, 0.5F, 0.5F).setUv(1.0F, 0.5F);
                    }
                }

                skyboxBuffer = new VertexBuffer(Usage.STATIC);
                skyboxBuffer.bind();
                skyboxBuffer.upload(bufferBuilder.buildOrThrow());
            }

            float size = minecraft.options.getEffectiveRenderDistance() << 6;
            poseStack.pushPose();
            poseStack.mulPose(Axis.YN.rotationDegrees(yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.mulPose(Axis.ZN.rotationDegrees(roll));
            poseStack.scale(size, size, size);
            RenderSystem.setShaderColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
            skyboxBuffer.drawWithShader(poseStack.last().pose(), projectionMatrix, GameRenderer.getPositionTexShader());
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
        }
    }

    public static void renderStars(int amount, int seed, float yaw, float pitch, float roll, int color, boolean constant) {
        if (starBuffer != null && amount == AtmosphereShiftEffectProcedure.amount && seed == AtmosphereShiftEffectProcedure.seed) {
            starBuffer.bind();
        } else {
            AtmosphereShiftEffectProcedure.amount = amount;
            AtmosphereShiftEffectProcedure.seed = seed;
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.setShader(GameRenderer::getPositionShader);
            BufferBuilder bufferBuilder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION);
            RandomSource randomsource = RandomSource.create(seed);

            for (int i = 0; i < amount; i++) {
                float f0 = randomsource.nextFloat() * 2.0F - 1.0F;
                float f1 = randomsource.nextFloat() * 2.0F - 1.0F;
                float f2 = randomsource.nextFloat() * 2.0F - 1.0F;
                float f3 = 0.15F + 0.1F * randomsource.nextFloat();
                float f4 = f0 * f0 + f1 * f1 + f2 * f2;
                if (f4 < 1.0F && f4 > 0.01F) {
                    f4 = 1.0F / Mth.sqrt(f4);
                    f0 *= f4;
                    f1 *= f4;
                    f2 *= f4;
                    float f5 = f0 * 100.0F;
                    float f6 = f1 * 100.0F;
                    float f7 = f2 * 100.0F;
                    float f8 = (float)Math.atan2(f0, f2);
                    float f9 = Mth.sin(f8);
                    float f10 = Mth.cos(f8);
                    float f11 = (float)Math.atan2(Mth.sqrt(f0 * f0 + f2 * f2), f1);
                    float f12 = Mth.sin(f11);
                    float f13 = Mth.cos(f11);
                    float f14 = (float)randomsource.nextDouble() * (float) Math.PI * 2.0F;
                    float f15 = Mth.sin(f14);
                    float f16 = Mth.cos(f14);

                    for (int j = 0; j < 4; j++) {
                        float f17 = ((j & 2) - 1) * f3;
                        float f18 = ((j + 1 & 2) - 1) * f3;
                        float f20 = f17 * f16 - f18 * f15;
                        float f21 = f18 * f16 + f17 * f15;
                        float f22 = -f20 * f13;
                        float f23 = f22 * f9 - f21 * f10;
                        float f24 = f20 * f12;
                        float f25 = f21 * f9 + f22 * f10;
                        bufferBuilder.addVertex(f5 + f23, f6 + f24, f7 + f25);
                    }
                }
            }

            if (starBuffer != null) {
                starBuffer.close();
            }

            starBuffer = new VertexBuffer(Usage.STATIC);
            starBuffer.bind();
            starBuffer.upload(bufferBuilder.buildOrThrow());
        }

        float alpha = (color >>> 24) / 255.0F;
        if (!constant) {
            alpha *= 1.0F - Minecraft.getInstance().level.getRainLevel(partialTick);
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YN.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.mulPose(Axis.ZN.rotationDegrees(roll));
        FogRenderer.setupNoFog();
        RenderSystem.setShaderColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, alpha);
        starBuffer.drawWithShader(poseStack.last().pose(), projectionMatrix, GameRenderer.getPositionShader());
        VertexBuffer.unbind();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        setupFog.run();
        poseStack.popPose();
    }

    public static void renderSun(float size, int color, boolean constant) {
        ClientLevel level = Minecraft.getInstance().level;
        float r = size / 2.0F;
        float alpha = (color >>> 24) / 255.0F;
        if (!constant) {
            alpha *= 1.0F - level.getRainLevel(partialTick);
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(level.getTimeOfDay(partialTick) * 360.0F));
        Matrix4f matrix4f = poseStack.last().pose();
        RenderSystem.setShaderColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, alpha);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        BufferBuilder bufferBuilder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bufferBuilder.addVertex(matrix4f, r, 100.0F, -r).setUv(0.0F, 0.0F);
        bufferBuilder.addVertex(matrix4f, r, 100.0F, r).setUv(1.0F, 0.0F);
        bufferBuilder.addVertex(matrix4f, -r, 100.0F, r).setUv(1.0F, 1.0F);
        bufferBuilder.addVertex(matrix4f, -r, 100.0F, -r).setUv(0.0F, 1.0F);
        BufferUploader.drawWithShader(bufferBuilder.buildOrThrow());
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();
    }

    public static void renderSunlights(int color) {
        ClientLevel level = Minecraft.getInstance().level;
        float[] rawColor = level.effects().getSunriseColor(level.getTimeOfDay(partialTick), partialTick);
        if (rawColor != null) {
            int red = color >> 16 & 0xFF;
            int green = color >> 8 & 0xFF;
            int blue = color & 0xFF;
            int alpha = (int)((color >>> 24) * rawColor[3]);
            Matrix4f matrix4f = poseStack.last().pose();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferBuilder bufferBuilder = Tesselator.getInstance().begin(Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
            boolean flag = Mth.sin(level.getSunAngle(partialTick)) < 0.0F;
            if (flag) {
                bufferBuilder.addVertex(matrix4f, 100.0F, 0.0F, 0.0F).setColor(red, green, blue, alpha);
            } else {
                bufferBuilder.addVertex(matrix4f, -100.0F, 0.0F, 0.0F).setColor(red, green, blue, alpha);
            }

            for (int i = 0; i <= 16; i++) {
                float deg = i * (float) (Math.PI * 2) / 16.0F;
                float sin = Mth.sin(deg);
                float cos = Mth.cos(deg);
                if (flag) {
                    bufferBuilder.addVertex(matrix4f, cos * 120.0F, cos * 40.0F * rawColor[3], -sin * 120.0F).setColor(red, green, blue, 0);
                } else {
                    bufferBuilder.addVertex(matrix4f, -cos * 120.0F, cos * 40.0F * rawColor[3], sin * 120.0F).setColor(red, green, blue, 0);
                }
            }

            BufferUploader.drawWithShader(bufferBuilder.buildOrThrow());
        }
    }

    public static void renderTexture(float size, float yaw, float pitch, float roll, int color, boolean constant) {
        float r = size / 2.0F;
        float alpha = (color >>> 24) / 255.0F;
        if (!constant) {
            alpha *= 1.0F - Minecraft.getInstance().level.getRainLevel(partialTick);
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YN.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.mulPose(Axis.ZN.rotationDegrees(roll));
        Matrix4f matrix4f = poseStack.last().pose();
        RenderSystem.setShaderColor((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, alpha);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        BufferBuilder bufferBuilder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bufferBuilder.addVertex(matrix4f, r, r, 100.0F).setUv(0.0F, 0.0F);
        bufferBuilder.addVertex(matrix4f, r, -r, 100.0F).setUv(0.0F, 1.0F);
        bufferBuilder.addVertex(matrix4f, -r, -r, 100.0F).setUv(1.0F, 1.0F);
        bufferBuilder.addVertex(matrix4f, -r, r, 100.0F).setUv(1.0F, 0.0F);
        BufferUploader.drawWithShader(bufferBuilder.buildOrThrow());
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();
    }

    @SubscribeEvent
    public static void skySetup(FMLClientSetupEvent event) {
        try {
            Field field = DimensionSpecialEffectsManager.class.getDeclaredField("EFFECTS");
            field.setAccessible(true);

            for (DimensionSpecialEffects dimensionSpecialEffects : ((ImmutableMap<ResourceLocation, DimensionSpecialEffects>)field.get(null)).values()) {
                Class<?> effects = dimensionSpecialEffects.getClass();
                ((Set)effects.getField("CUSTOM_SKY").get(null)).add(PREDICATE);
            }
        } catch (Exception var5) {
        }
    }

    public static void execute(LevelAccessor world, ResourceKey<Level> dimension, Entity entity) {
        execute(null, world, dimension, entity);
    }

    private static void execute(@Nullable Event event, LevelAccessor world, ResourceKey<Level> dimension, Entity entity) {
        if (dimension != null && entity != null) {
            if (entity instanceof Player player && GauntletStones.hasCarriedStone(player, 2)) {
                if (MinefinityGauntletModVariables.MapVariables.get(world).colorshift && dimension == entity.level().dimension()) {
                    renderDeepSky(-65536);
                }
            }
        }
    }
}
