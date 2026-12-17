package net.efkrdnz.minefinitygauntlet.client.erasure;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Supplier;
import net.efkrdnz.minefinitygauntlet.network.EntityErasureNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Vector4f;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT)
public final class EntityErasureRenderer {
    private static final int MAX_ACTIVE_ERASURES = 256;
    private static final double MAX_RENDER_DISTANCE_SQUARED = 25600.0;
    private static final List<EntityErasureRenderer.Erasure> ACTIVE = new ArrayList<>();
    private static ClientLevel knownLevel;
    private static EntityErasureRenderer.Erasure rendering;

    private EntityErasureRenderer() {
    }

    public static void accept(EntityErasureNetwork.Message message) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level != null) {
            if (level.getEntity(message.entityId()) instanceof LivingEntity living) {
                if (knownLevel != level) {
                    ACTIVE.clear();
                    knownLevel = level;
                }

                double now = level.getGameTime();
                ACTIVE.removeIf(erasure -> erasure.entity.getId() == message.entityId());
                if (ACTIVE.size() >= 256) {
                    ACTIVE.remove(0);
                }

                boolean horizontal = living.getBbWidth() > living.getBbHeight();
                ACTIVE.add(
                    new EntityErasureRenderer.Erasure(
                        living,
                        EntityErasureNetwork.Style.byId(message.styleId()),
                        horizontal,
                        message.seed(),
                        now,
                        now + message.durationTicks(),
                        living.getBoundingBox()
                    )
                );
            }
        }
    }

    public static Supplier<ShaderInstance> overrideShader(Supplier<ShaderInstance> requested) {
        if (rendering == null) {
            return requested;
        }

        ShaderInstance original = requested.get();
        ShaderInstance replacement = EntityErasureShader.shader();
        return replacement != null && original != null && original.getVertexFormat().equals(DefaultVertexFormat.NEW_ENTITY)
            ? () -> replacement
            : () -> original;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_ENTITIES) {
            Minecraft minecraft = Minecraft.getInstance();
            ClientLevel level = minecraft.level;
            if (level != null && EntityErasureShader.shader() != null) {
                if (knownLevel != level) {
                    ACTIVE.clear();
                    knownLevel = level;
                } else {
                    float framePartial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                    double now = (float)level.getGameTime() + framePartial;
                    Iterator<EntityErasureRenderer.Erasure> iterator = ACTIVE.iterator();

                    while (iterator.hasNext()) {
                        EntityErasureRenderer.Erasure erasure = iterator.next();
                        if (now >= erasure.endsAt) {
                            iterator.remove();
                        } else if (minecraft.player != null
                            && !(minecraft.player.distanceToSqr(erasure.entity) > 25600.0)
                            && (level.getEntity(erasure.entity.getId()) != erasure.entity || erasure.entity.isRemoved())) {
                            float progress = Mth.clamp((float)((now - erasure.bornAt) / (erasure.endsAt - erasure.bornAt)), 0.0F, 1.0F);
                            EntityErasureRenderer.ScreenBounds bounds = projectBounds(erasure.bounds, event);
                            if (bounds != null) {
                                renderErasure(erasure, bounds, progress, now, event, minecraft);
                            }
                        }
                    }
                }
            }
        }
    }

    private static void renderErasure(
        EntityErasureRenderer.Erasure erasure,
        EntityErasureRenderer.ScreenBounds bounds,
        float progress,
        double now,
        RenderLevelStageEvent event,
        Minecraft minecraft
    ) {
        ShaderInstance shader = EntityErasureShader.shader();
        set(shader, "ScreenBounds", bounds.minX, bounds.minY, bounds.maxX, bounds.maxY);
        set(shader, "Progress", progress);
        set(shader, "Horizontal", erasure.horizontal ? 1.0F : 0.0F);
        set(shader, "Style", erasure.style.id());
        set(shader, "EffectSeed", (float)((erasure.seed & 65535L) / 65535.0));
        set(shader, "EffectTime", (float)(now / 20.0));
        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        BufferSource buffers = minecraft.renderBuffers().bufferSource();
        EntityRenderer<? super LivingEntity> renderer = minecraft.getEntityRenderDispatcher().getRenderer(erasure.entity);
        poseStack.pushPose();
        poseStack.translate(erasure.entity.getX() - camera.x, erasure.entity.getY() - camera.y, erasure.entity.getZ() - camera.z);
        boolean customNameVisible = erasure.entity.isCustomNameVisible();
        erasure.entity.setCustomNameVisible(false);
        rendering = erasure;

        try {
            renderer.render(
                erasure.entity,
                erasure.entity.getViewYRot(1.0F),
                1.0F,
                poseStack,
                buffers,
                minecraft.getEntityRenderDispatcher().getPackedLightCoords(erasure.entity, 1.0F)
            );
            buffers.endBatch();
        } finally {
            rendering = null;
            erasure.entity.setCustomNameVisible(customNameVisible);
            poseStack.popPose();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static EntityErasureRenderer.ScreenBounds projectBounds(AABB box, RenderLevelStageEvent event) {
        Vec3 camera = event.getCamera().getPosition();
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;

        for (int corner = 0; corner < 8; corner++) {
            double x = (corner & 1) == 0 ? box.minX : box.maxX;
            double y = (corner & 2) == 0 ? box.minY : box.maxY;
            double z = (corner & 4) == 0 ? box.minZ : box.maxZ;
            Vector4f clip = new Vector4f((float)(x - camera.x), (float)(y - camera.y), (float)(z - camera.z), 1.0F);
            event.getModelViewMatrix().transform(clip);
            event.getProjectionMatrix().transform(clip);
            if (clip.w <= 0.001F) {
                return null;
            }

            float screenX = (clip.x / clip.w * 0.5F + 0.5F) * Minecraft.getInstance().getWindow().getWidth();
            float screenY = (clip.y / clip.w * 0.5F + 0.5F) * Minecraft.getInstance().getWindow().getHeight();
            minX = Math.min(minX, screenX);
            minY = Math.min(minY, screenY);
            maxX = Math.max(maxX, screenX);
            maxY = Math.max(maxY, screenY);
        }

        float padding = 8.0F;
        return !(maxX - minX < 2.0F) && !(maxY - minY < 2.0F)
            ? new EntityErasureRenderer.ScreenBounds(minX - padding, minY - padding, maxX + padding, maxY + padding)
            : null;
    }

    private static void set(ShaderInstance shader, String name, float value) {
        Uniform uniform = shader.getUniform(name);
        if (uniform != null) {
            uniform.set(value);
        }
    }

    private static void set(ShaderInstance shader, String name, float x, float y, float z, float w) {
        Uniform uniform = shader.getUniform(name);
        if (uniform != null) {
            uniform.set(x, y, z, w);
        }
    }

    @EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT, bus = Bus.MOD)
    public static final class Bootstrap {
        private Bootstrap() {
        }

        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            EntityErasureNetwork.bindClientHandler(EntityErasureRenderer::accept);
        }
    }

    private record Erasure(LivingEntity entity, EntityErasureNetwork.Style style, boolean horizontal, long seed, double bornAt, double endsAt, AABB bounds) {
    }

    private record ScreenBounds(float minX, float minY, float maxX, float maxY) {
    }
}
