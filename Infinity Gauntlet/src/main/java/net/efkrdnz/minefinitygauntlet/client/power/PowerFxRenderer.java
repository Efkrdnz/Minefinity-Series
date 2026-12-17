package net.efkrdnz.minefinitygauntlet.client.power;

import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexBuffer.Usage;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.efkrdnz.minefinitygauntlet.entity.ExpEntity;
import net.efkrdnz.minefinitygauntlet.entity.InvEntity;
import net.efkrdnz.minefinitygauntlet.network.PowerFxNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;

@EventBusSubscriber(Dist.CLIENT)
public final class PowerFxRenderer {
    private static final Vec3 WORLD_UP = new Vec3(0.0, 1.0, 0.0);
    private static final int EXPLOSION_SHADER_CODE = 250;
    private static final int PROJECTILE_SHADER_CODE = 118;
    private static final int MAX_TRANSIENT_EFFECTS = 224;
    private static final double MAX_RENDER_DISTANCE_SQUARED = 22500.0;
    private static final List<PowerFxRenderer.EffectInstance> TRANSIENT_EFFECTS = new ArrayList<>();
    private static final Map<Long, PowerFxRenderer.EffectInstance> ATTACHED_EFFECTS = new HashMap<>();
    private static VertexBuffer vertexBuffer;
    private static ClientLevel knownLevel;

    private PowerFxRenderer() {
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_PARTICLES) {
            Minecraft minecraft = Minecraft.getInstance();
            ClientLevel level = minecraft.level;
            if (level != null) {
                if (knownLevel != level) {
                    knownLevel = level;
                    TRANSIENT_EFFECTS.clear();
                    ATTACHED_EFFECTS.clear();
                }

                float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                double now = (float)level.getGameTime() + partialTick;
                PowerFxNetwork.drainClientEvents(message -> accept(message, now));
                pruneExpired(now);
                ShaderInstance shader = PowerFxShader.shader();
                if (shader != null) {
                    Vec3 cameraPosition = event.getCamera().getPosition();
                    Vec3 cameraForward = Vec3.directionFromRotation(event.getCamera().getXRot(), event.getCamera().getYRot()).normalize();
                    Vec3 cameraRight = cameraForward.cross(WORLD_UP);
                    if (cameraRight.lengthSqr() < 1.0E-6) {
                        cameraRight = new Vec3(1.0, 0.0, 0.0);
                    } else {
                        cameraRight = cameraRight.normalize();
                    }

                    Vec3 cameraUp = cameraRight.cross(cameraForward).normalize();
                    BufferBuilder builder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                    int quads = renderNetworkEffects(builder, level, cameraPosition, cameraForward, cameraRight, cameraUp, now, partialTick);
                    AABB searchBounds = new AABB(cameraPosition, cameraPosition).inflate(150.0);

                    for (ExpEntity explosion : level.getEntitiesOfClass(ExpEntity.class, searchBounds)) {
                        quads += renderExplosion(builder, explosion, cameraPosition, cameraForward, cameraRight, cameraUp, partialTick);
                    }

                    for (InvEntity projectile : level.getEntitiesOfClass(InvEntity.class, searchBounds)) {
                        quads += renderProjectile(builder, projectile, cameraPosition, cameraForward, cameraRight, cameraUp, partialTick);
                    }

                    MeshData mesh = builder.build();
                    if (quads != 0 && mesh != null) {
                        Uniform timeUniform = shader.getUniform("Time");
                        if (timeUniform != null) {
                            timeUniform.set((float)(now / 20.0));
                        }

                        RenderSystem.enableBlend();
                        RenderSystem.blendFunc(SourceFactor.SRC_ALPHA, DestFactor.ONE);
                        RenderSystem.enableDepthTest();
                        RenderSystem.depthMask(false);
                        RenderSystem.disableCull();
                        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

                        try {
                            if (vertexBuffer == null) {
                                vertexBuffer = new VertexBuffer(Usage.DYNAMIC);
                            }

                            vertexBuffer.bind();
                            vertexBuffer.upload(mesh);
                            Matrix4f modelView = event.getModelViewMatrix();
                            vertexBuffer.drawWithShader(modelView, event.getProjectionMatrix(), shader);
                        } finally {
                            VertexBuffer.unbind();
                            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                            RenderSystem.enableCull();
                            RenderSystem.depthMask(true);
                            RenderSystem.defaultBlendFunc();
                            RenderSystem.disableBlend();
                        }
                    } else {
                        if (mesh != null) {
                            mesh.close();
                        }
                    }
                }
            }
        }
    }

    private static void accept(PowerFxNetwork.Message message, double now) {
        PowerFxNetwork.FxType type = PowerFxNetwork.FxType.byId(message.effectId());
        PowerFxRenderer.EffectInstance incoming = new PowerFxRenderer.EffectInstance(
            type,
            message.entityId(),
            new Vec3(message.x(), message.y(), message.z()),
            message.seed(),
            Mth.clamp(message.intensity(), 0.1F, 3.0F),
            now,
            now + type.durationTicks()
        );
        if (type.attached() && message.entityId() >= 0) {
            long key = (long)message.entityId() << 8 ^ type.ordinal();
            PowerFxRenderer.EffectInstance existing = ATTACHED_EFFECTS.get(key);
            if (existing == null) {
                ATTACHED_EFFECTS.put(key, incoming);
            } else {
                existing.position = incoming.position;
                existing.expiresAt = incoming.expiresAt;
                existing.intensity = Math.max(existing.intensity, incoming.intensity);
                if (type == PowerFxNetwork.FxType.LAUNCH_TRAIL) {
                    existing.bornAt = now;
                }
            }
        } else {
            if (TRANSIENT_EFFECTS.size() >= 224) {
                TRANSIENT_EFFECTS.removeFirst();
            }

            TRANSIENT_EFFECTS.add(incoming);
        }
    }

    private static void pruneExpired(double now) {
        TRANSIENT_EFFECTS.removeIf(effect -> effect.expiresAt <= now);
        ATTACHED_EFFECTS.values().removeIf(effect -> effect.expiresAt <= now);
    }

    private static int renderNetworkEffects(
        BufferBuilder builder, ClientLevel level, Vec3 cameraPosition, Vec3 cameraForward, Vec3 cameraRight, Vec3 cameraUp, double now, float partialTick
    ) {
        int quads = 0;

        for (PowerFxRenderer.EffectInstance effect : TRANSIENT_EFFECTS) {
            quads += renderEffect(builder, effect, null, cameraPosition, cameraForward, cameraRight, cameraUp, now);
        }

        Iterator<PowerFxRenderer.EffectInstance> iterator = ATTACHED_EFFECTS.values().iterator();

        while (iterator.hasNext()) {
            PowerFxRenderer.EffectInstance effect = iterator.next();
            Entity anchor = level.getEntity(effect.entityId);
            if (anchor != null) {
                effect.position = anchor.getPosition(partialTick).add(0.0, anchor.getBbHeight() * 0.48, 0.0);
                quads += renderEffect(builder, effect, anchor, cameraPosition, cameraForward, cameraRight, cameraUp, now);
            } else if (effect.expiresAt > now) {
                quads += renderEffect(builder, effect, null, cameraPosition, cameraForward, cameraRight, cameraUp, now);
            } else {
                iterator.remove();
            }
        }

        return quads;
    }

    private static int renderEffect(
        BufferBuilder builder,
        PowerFxRenderer.EffectInstance effect,
        Entity anchor,
        Vec3 cameraPosition,
        Vec3 cameraForward,
        Vec3 cameraRight,
        Vec3 cameraUp,
        double now
    ) {
        if (effect.position.distanceToSqr(cameraPosition) > 22500.0) {
            return 0;
        }

        double duration = effect.type.durationTicks();
        double rawAge = Math.max(0.0, now - effect.bornAt);
        double age = effect.type.attached() ? rawAge % duration / duration : Mth.clamp(rawAge / duration, 0.0, 1.0);
        double fade = effect.type.attached() ? 1.0 : 1.0 - Mth.clamp((age - 0.62) / 0.38, 0.0, 1.0);
        Vec3 center = effect.position.subtract(cameraPosition);
        int mode = effect.type.shaderCode();
        float intensity = (float)(effect.intensity * fade);

        return switch (effect.type) {
            case PASSIVE_AURA -> addCloud(
                builder,
                center.add(0.0, 0.1, 0.0),
                cameraForward,
                cameraRight,
                cameraUp,
                effect.seed,
                mode,
                age * 0.44,
                intensity * 0.52F,
                6,
                0.62,
                1.38,
                0.55,
                0.42
            );
            case PUNCH_IMPACT -> addCloud(
                builder,
                center.add(0.0, 0.65, 0.0),
                cameraForward,
                cameraRight,
                cameraUp,
                effect.seed,
                mode,
                age,
                intensity,
                9,
                1.3 + age * 0.85,
                1.05 + age * 0.65,
                0.82,
                0.58
            );
            case LAUNCH_BURST -> addCloud(
                builder, center, cameraForward, cameraRight, cameraUp, effect.seed, mode, age, intensity, 8, 1.45 + age, 2.1 + age * 1.4, 0.95, 0.76
            );
            case LAUNCH_TRAIL -> renderLaunchTrail(builder, center, anchor, cameraForward, cameraRight, cameraUp, effect.seed, mode, age, intensity);
            case LANDING_IMPACT -> addCloud(
                builder,
                center.add(0.0, 0.32, 0.0),
                cameraForward,
                cameraRight,
                cameraUp,
                effect.seed,
                mode,
                age,
                intensity,
                16,
                3.0 + age * 3.4,
                1.45 + age * 1.65,
                1.85,
                0.72
            );
            case SUNDER_IMPACT -> addCloud(
                builder,
                center.add(0.0, 0.55, 0.0),
                cameraForward,
                cameraRight,
                cameraUp,
                effect.seed,
                mode,
                age,
                intensity,
                22,
                4.2 + age * 5.6,
                4.8 + age * 4.2,
                2.7,
                1.0
            );
            case DISINTEGRATE -> addCloud(
                builder, center, cameraForward, cameraRight, cameraUp, effect.seed, mode, age, intensity, 11, 1.05 + age * 1.8, 2.0 + age * 3.0, 1.0, 0.82
            );
        };
    }

    private static int renderLaunchTrail(
        BufferBuilder builder, Vec3 center, Entity anchor, Vec3 cameraForward, Vec3 cameraRight, Vec3 cameraUp, int seed, int mode, double age, float intensity
    ) {
        Vec3 velocity = anchor == null ? Vec3.ZERO : anchor.getDeltaMovement();
        Vec3 travel = velocity.lengthSqr() < 0.01 ? cameraForward.scale(-1.0) : velocity.normalize();
        double length = Mth.clamp(velocity.length() * 1.25 + 0.8, 0.8, 4.6);
        int quads = addCloud(builder, center, cameraForward, cameraRight, cameraUp, seed, mode, age, intensity * 0.72F, 5, 0.75, 1.15, 0.55, 0.55);

        for (int strand = 0; strand < 4; strand++) {
            double lateral = (random(seed, strand * 7 + 2) - 0.5) * 0.58;
            Vec3 offset = cameraRight.scale(lateral).add(cameraUp.scale((random(seed, strand * 7 + 3) - 0.5) * 0.38));
            Vec3 head = center.add(offset);
            Vec3 tail = head.subtract(travel.scale(length * (0.56 + random(seed, strand * 7 + 4) * 0.65)));
            addRibbon(builder, tail, head, cameraForward, 0.1 + random(seed, strand * 7 + 5) * 0.15, mode, age, seed + strand * 31, intensity * 0.78F);
            quads++;
        }

        return quads;
    }

    private static int renderExplosion(
        BufferBuilder builder, ExpEntity explosion, Vec3 cameraPosition, Vec3 cameraForward, Vec3 cameraRight, Vec3 cameraUp, float partialTick
    ) {
        Vec3 worldCenter = explosion.getPosition(partialTick).add(0.0, 0.25, 0.0);
        if (worldCenter.distanceToSqr(cameraPosition) > 22500.0) {
            return 0;
        }

        double age = Mth.clamp((explosion.tickCount + partialTick) / 41.0, 0.0, 1.0);
        double expansion = 1.0 - Math.pow(1.0 - age, 2.4);
        double radius = 1.7 + expansion * 8.4;
        return addCloud(
            builder,
            worldCenter.subtract(cameraPosition),
            cameraForward,
            cameraRight,
            cameraUp,
            explosion.getId() * 8191,
            250,
            age,
            1.0F,
            24,
            radius,
            radius * 0.86,
            radius * 0.42,
            1.0
        );
    }

    private static int renderProjectile(
        BufferBuilder builder, InvEntity projectile, Vec3 cameraPosition, Vec3 cameraForward, Vec3 cameraRight, Vec3 cameraUp, float partialTick
    ) {
        Vec3 head = projectile.getPosition(partialTick).subtract(cameraPosition);
        if (head.lengthSqr() > 22500.0) {
            return 0;
        }

        Vec3 velocity = projectile.getDeltaMovement();
        Vec3 direction = velocity.lengthSqr() < 1.0E-5 ? cameraForward : velocity.normalize();
        double age = Mth.clamp((projectile.tickCount + partialTick) / 7.0, 0.0, 1.0);
        int seed = projectile.getId() * 3571;
        int quads = addCloud(builder, head, cameraForward, cameraRight, cameraUp, seed, 118, age * 0.55, 0.92F, 4, 0.48, 0.66, 0.2, 0.55);

        for (int strand = 0; strand < 3; strand++) {
            Vec3 offset = cameraRight.scale((random(seed, strand * 5 + 1) - 0.5) * 0.22).add(cameraUp.scale((random(seed, strand * 5 + 2) - 0.5) * 0.2));
            Vec3 tail = head.add(offset).subtract(direction.scale(0.65 + random(seed, strand * 5 + 3) * 1.25));
            addRibbon(builder, tail, head.add(offset), cameraForward, 0.055 + random(seed, strand * 5 + 4) * 0.085, 118, age * 0.55, seed + strand * 47, 0.82F);
            quads++;
        }

        return quads;
    }

    private static int addCloud(
        BufferBuilder builder,
        Vec3 center,
        Vec3 cameraForward,
        Vec3 cameraRight,
        Vec3 cameraUp,
        int seed,
        int mode,
        double age,
        float intensity,
        int count,
        double width,
        double height,
        double spread,
        double depthSpread
    ) {
        int quads = 0;
        double growth = 0.45 + (1.0 - Math.pow(1.0 - Mth.clamp(age, 0.0, 1.0), 2.2)) * 0.55;

        for (int index = 0; index < count; index++) {
            double xOffset = (random(seed, index * 11 + 1) - 0.5) * spread * 2.0;
            double yOffset = (random(seed, index * 11 + 2) - 0.42) * spread * 1.55 + age * (random(seed, index * 11 + 3) - 0.25) * height * 0.28;
            double zOffset = (random(seed, index * 11 + 4) - 0.5) * depthSpread * 2.0;
            Vec3 panelCenter = center.add(cameraRight.scale(xOffset)).add(cameraUp.scale(yOffset)).add(cameraForward.scale(zOffset));
            double panelWidth = width * growth * (0.34 + random(seed, index * 11 + 5) * 0.82);
            double panelHeight = height * growth * (0.36 + random(seed, index * 11 + 6) * 0.88);
            double roll = (random(seed, index * 11 + 7) - 0.5) * Math.PI * 1.72 + age * (random(seed, index * 11 + 8) - 0.5) * 0.85;
            float layerAlpha = intensity * (float)(0.44 + random(seed, index * 11 + 9) * 0.56);
            addBillboard(builder, panelCenter, cameraRight, cameraUp, panelWidth, panelHeight, roll, mode, age, seed + index * 53, layerAlpha);
            quads++;
        }

        return quads;
    }

    private static void addBillboard(
        BufferBuilder builder,
        Vec3 center,
        Vec3 cameraRight,
        Vec3 cameraUp,
        double width,
        double height,
        double roll,
        int mode,
        double age,
        int seed,
        float alpha
    ) {
        double cosine = Math.cos(roll);
        double sine = Math.sin(roll);
        Vec3 right = cameraRight.scale(cosine).add(cameraUp.scale(sine)).scale(width * 0.5);
        Vec3 up = cameraUp.scale(cosine).subtract(cameraRight.scale(sine)).scale(height * 0.5);
        Vec3 bottomLeft = center.subtract(right).subtract(up);
        Vec3 bottomRight = center.add(right).subtract(up);
        Vec3 topRight = center.add(right).add(up);
        Vec3 topLeft = center.subtract(right).add(up);
        int ageCode = Mth.clamp((int)Math.round(age * 255.0), 0, 255);
        int seedCode = mixSeed(seed) & 0xFF;
        int alphaCode = Mth.clamp((int)Math.round(alpha * 255.0), 0, 255);
        vertex(builder, bottomLeft, 0.0F, 1.0F, mode, ageCode, seedCode, alphaCode);
        vertex(builder, bottomRight, 1.0F, 1.0F, mode, ageCode, seedCode, alphaCode);
        vertex(builder, topRight, 1.0F, 0.0F, mode, ageCode, seedCode, alphaCode);
        vertex(builder, topLeft, 0.0F, 0.0F, mode, ageCode, seedCode, alphaCode);
    }

    private static void addRibbon(BufferBuilder builder, Vec3 tail, Vec3 head, Vec3 cameraForward, double width, int mode, double age, int seed, float alpha) {
        Vec3 direction = head.subtract(tail);
        Vec3 side = direction.cross(cameraForward);
        if (side.lengthSqr() < 1.0E-6) {
            side = direction.cross(WORLD_UP);
        }

        if (side.lengthSqr() < 1.0E-6) {
            side = new Vec3(1.0, 0.0, 0.0);
        }

        side = side.normalize();
        Vec3 tailSide = side.scale(width * 0.32);
        Vec3 headSide = side.scale(width);
        int ageCode = Mth.clamp((int)Math.round(age * 255.0), 0, 255);
        int seedCode = mixSeed(seed) & 0xFF;
        int alphaCode = Mth.clamp((int)Math.round(alpha * 255.0), 0, 255);
        vertex(builder, tail.subtract(tailSide), 0.0F, 1.0F, mode, ageCode, seedCode, alphaCode);
        vertex(builder, tail.add(tailSide), 1.0F, 1.0F, mode, ageCode, seedCode, alphaCode);
        vertex(builder, head.add(headSide), 1.0F, 0.0F, mode, ageCode, seedCode, alphaCode);
        vertex(builder, head.subtract(headSide), 0.0F, 0.0F, mode, ageCode, seedCode, alphaCode);
    }

    private static void vertex(BufferBuilder builder, Vec3 position, float u, float v, int mode, int age, int seed, int alpha) {
        builder.addVertex((float)position.x, (float)position.y, (float)position.z).setUv(u, v).setColor(mode, age, seed, alpha);
    }

    private static double random(int seed, int salt) {
        int mixed = mixSeed(seed ^ salt * -1640531527);
        return (mixed & 2147483647) / 2.147483647E9;
    }

    private static int mixSeed(int value) {
        value ^= value >>> 16;
        value *= 2146121005;
        value ^= value >>> 15;
        value *= -2073254261;
        return value ^ value >>> 16;
    }

    private static final class EffectInstance {
        private final PowerFxNetwork.FxType type;
        private final int entityId;
        private Vec3 position;
        private final int seed;
        private float intensity;
        private double bornAt;
        private double expiresAt;

        private EffectInstance(PowerFxNetwork.FxType type, int entityId, Vec3 position, int seed, float intensity, double bornAt, double expiresAt) {
            this.type = type;
            this.entityId = entityId;
            this.position = position;
            this.seed = seed;
            this.intensity = intensity;
            this.bornAt = bornAt;
            this.expiresAt = expiresAt;
        }
    }
}
