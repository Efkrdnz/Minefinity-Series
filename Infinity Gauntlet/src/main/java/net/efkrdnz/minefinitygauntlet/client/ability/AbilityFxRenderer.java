package net.efkrdnz.minefinitygauntlet.client.ability;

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
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.efkrdnz.minefinitygauntlet.network.AbilityFxNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT)
public final class AbilityFxRenderer {
    private static final Vec3 WORLD_UP = new Vec3(0.0, 1.0, 0.0);
    private static final int MAX_TRANSIENT_EFFECTS = 384;
    private static final int MAX_TRACKED_EFFECTS = 192;
    private static final int MAX_EVENTS_PER_FRAME = 512;
    private static final int MAX_RENDER_QUADS = 20000;
    private static final double MAX_RENDER_DISTANCE_SQUARED = 36864.0;
    private static final List<AbilityFxRenderer.EffectInstance> TRANSIENT_EFFECTS = new ArrayList<>();
    private static final Map<AbilityFxRenderer.TrackedKey, AbilityFxRenderer.EffectInstance> TRACKED_EFFECTS = new LinkedHashMap<>();
    private static VertexBuffer vertexBuffer;
    private static ClientLevel knownLevel;

    private AbilityFxRenderer() {
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_PARTICLES) {
            Minecraft minecraft = Minecraft.getInstance();
            ClientLevel level = minecraft.level;
            if (level != null) {
                if (knownLevel != level) {
                    boolean replacingLevel = knownLevel != null;
                    knownLevel = level;
                    TRANSIENT_EFFECTS.clear();
                    TRACKED_EFFECTS.clear();
                    if (replacingLevel) {
                        AbilityFxNetwork.clearClientEvents();
                    }
                }

                float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                double now = (float)level.getGameTime() + partialTick;
                AbilityFxNetwork.drainClientEvents(message -> accept(message, now), 512);
                pruneExpired(now);
                ShaderInstance shader = AbilityFxShader.shader();
                if (shader != null && (!TRANSIENT_EFFECTS.isEmpty() || !TRACKED_EFFECTS.isEmpty())) {
                    Vec3 cameraPosition = event.getCamera().getPosition();
                    Vec3 cameraForward = Vec3.directionFromRotation(event.getCamera().getXRot(), event.getCamera().getYRot()).normalize();
                    Vec3 cameraRight = cameraForward.cross(WORLD_UP);
                    if (cameraRight.lengthSqr() < 1.0E-7) {
                        cameraRight = new Vec3(1.0, 0.0, 0.0);
                    } else {
                        cameraRight = cameraRight.normalize();
                    }

                    Vec3 cameraUp = cameraRight.cross(cameraForward).normalize();
                    BufferBuilder builder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                    int quads = 0;

                    for (AbilityFxRenderer.EffectInstance effect : TRANSIENT_EFFECTS) {
                        quads += renderEffect(builder, level, effect, cameraPosition, cameraForward, cameraRight, cameraUp, now, partialTick, false);
                        if (quads >= 20000) {
                            break;
                        }
                    }

                    if (quads < 20000) {
                        for (AbilityFxRenderer.EffectInstance effect : TRACKED_EFFECTS.values()) {
                            quads += renderEffect(builder, level, effect, cameraPosition, cameraForward, cameraRight, cameraUp, now, partialTick, true);
                            if (quads >= 20000) {
                                break;
                            }
                        }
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

    private static void accept(AbilityFxNetwork.Message message, double now) {
        AbilityFxRenderer.EffectInstance incoming = new AbilityFxRenderer.EffectInstance(
            message.shapeId(),
            message.stoneId(),
            message.profileId(),
            message.sourceEntityId(),
            message.targetEntityId(),
            new Vec3(message.x(), message.y(), message.z()),
            new Vec3(message.endX(), message.endY(), message.endZ()),
            message.radius(),
            message.intensity(),
            message.durationTicks(),
            message.seed(),
            now,
            now + message.durationTicks()
        );
        if (isTracked(message)) {
            AbilityFxRenderer.TrackedKey key = new AbilityFxRenderer.TrackedKey(
                message.sourceEntityId(), message.targetEntityId(), message.shapeId(), message.stoneId(), message.profileId()
            );
            AbilityFxRenderer.EffectInstance existing = TRACKED_EFFECTS.get(key);
            if (existing == null) {
                if (TRACKED_EFFECTS.size() >= 192) {
                    Iterator<AbilityFxRenderer.TrackedKey> iterator = TRACKED_EFFECTS.keySet().iterator();
                    if (iterator.hasNext()) {
                        iterator.next();
                        iterator.remove();
                    }
                }

                TRACKED_EFFECTS.put(key, incoming);
            } else {
                existing.start = incoming.start;
                existing.end = incoming.end;
                existing.radius = incoming.radius;
                existing.intensity = incoming.intensity;
                existing.durationTicks = incoming.durationTicks;
                existing.expiresAt = incoming.expiresAt;
            }
        } else {
            if (TRANSIENT_EFFECTS.size() >= 384) {
                TRANSIENT_EFFECTS.removeFirst();
            }

            TRANSIENT_EFFECTS.add(incoming);
        }
    }

    private static boolean isTracked(AbilityFxNetwork.Message message) {
        if (message.sourceEntityId() < 0) {
            return false;
        }

        int shape = Byte.toUnsignedInt(message.shapeId());
        return shape == 3 || shape == 4 || shape == 6;
    }

    private static void pruneExpired(double now) {
        TRANSIENT_EFFECTS.removeIf(effect -> effect.expiresAt <= now);
        TRACKED_EFFECTS.values().removeIf(effect -> effect.expiresAt <= now);
    }

    private static int renderEffect(
        BufferBuilder builder,
        ClientLevel level,
        AbilityFxRenderer.EffectInstance effect,
        Vec3 cameraPosition,
        Vec3 cameraForward,
        Vec3 cameraRight,
        Vec3 cameraUp,
        double now,
        float partialTick,
        boolean tracked
    ) {
        Entity source = effect.sourceEntityId < 0 ? null : level.getEntity(effect.sourceEntityId);
        Entity target = effect.targetEntityId < 0 ? null : level.getEntity(effect.targetEntityId);
        Vec3 worldStart = source == null ? effect.start : entityCenter(source, partialTick);
        Vec3 worldEnd = target == null ? effect.end : entityCenter(target, partialTick);
        if (worldStart.distanceToSqr(cameraPosition) > 36864.0 && worldEnd.distanceToSqr(cameraPosition) > 36864.0) {
            return 0;
        }

        double rawAge = Math.max(0.0, now - effect.bornAt);
        double normalizedAge = Mth.clamp(rawAge / Math.max(1.0, effect.durationTicks), 0.0, 1.0);
        double visualAge = tracked ? rawAge % Math.max(1.0, effect.durationTicks) / Math.max(1.0, effect.durationTicks) : normalizedAge;
        double fadeIn = Mth.clamp(normalizedAge / 0.08, 0.0, 1.0);
        double fadeOut = tracked
            ? Mth.clamp((effect.expiresAt - now) / Math.min(6.0, Math.max(1.0, effect.durationTicks * 0.25)), 0.0, 1.0)
            : 1.0 - Mth.clamp((normalizedAge - 0.68) / 0.32, 0.0, 1.0);
        float opacity = (float)Mth.clamp(effect.intensity * fadeIn * fadeOut, 0.0, 1.0);
        if (opacity <= 0.002F) {
            return 0;
        }

        float scale = effect.radius * (0.78F + Math.min(3.0F, effect.intensity) * 0.22F);
        AbilityFxRenderer.FxData data = new AbilityFxRenderer.FxData(effect.stoneId, effect.profileId, visualAge, effect.seed, opacity);
        Vec3 start = worldStart.subtract(cameraPosition);
        Vec3 end = worldEnd.subtract(cameraPosition);
        int shape = Byte.toUnsignedInt(effect.shapeId);

        return switch (shape) {
            case 1 -> renderBeam(builder, start, end, cameraForward, scale, data, now);
            case 2 -> renderArea(builder, start, cameraForward, cameraRight, cameraUp, scale, data, now);
            case 3 -> renderAttached(builder, start, cameraForward, cameraRight, cameraUp, scale, data, now);
            case 4 -> renderTether(builder, start, end, cameraForward, scale, data, now);
            case 5 -> renderRing(builder, start, cameraForward, cameraRight, cameraUp, scale, data, now);
            case 6 -> renderTrail(builder, start, source, cameraForward, cameraRight, cameraUp, scale, data, now);
            case 7 -> renderMarker(builder, start, cameraForward, cameraRight, cameraUp, scale, data, now);
            default -> renderBurst(builder, start, cameraForward, cameraRight, cameraUp, scale, data, now);
        };
    }

    private static Vec3 entityCenter(Entity entity, float partialTick) {
        return entity.getPosition(partialTick).add(0.0, entity.getBbHeight() * 0.5, 0.0);
    }

    private static int renderBurst(
        BufferBuilder builder, Vec3 center, Vec3 cameraForward, Vec3 cameraRight, Vec3 cameraUp, double radius, AbilityFxRenderer.FxData data, double now
    ) {
        double expansion = 1.0 - Math.pow(1.0 - data.age, 2.7);
        int quads = 0;

        for (int index = 0; index < 18; index++) {
            double theta = random(data.seed, index * 7 + 1) * Math.PI * 2.0;
            double vertical = random(data.seed, index * 7 + 2) * 2.0 - 1.0;
            double horizontal = Math.sqrt(Math.max(0.0, 1.0 - vertical * vertical));
            Vec3 direction = new Vec3(Math.cos(theta) * horizontal, vertical, Math.sin(theta) * horizontal);
            double distance = radius * expansion * (0.18 + random(data.seed, index * 7 + 3) * 0.82);
            Vec3 panelCenter = center.add(direction.scale(distance));
            double width = radius * (0.15 + random(data.seed, index * 7 + 4) * 0.24) * (0.35 + expansion * 0.65);
            double height = width * (0.65 + random(data.seed, index * 7 + 5) * 1.15);
            double roll = theta + (random(data.seed, index * 7 + 6) - 0.5) * 1.7 + now * 0.015;
            addBillboard(
                builder,
                panelCenter,
                cameraRight,
                cameraUp,
                width,
                height,
                roll,
                data.withSeed(index * 53),
                data.opacity * (float)(0.55 + random(data.seed, index * 7 + 7) * 0.45)
            );
            quads++;
        }

        addBillboard(
            builder,
            center,
            cameraRight,
            cameraUp,
            radius * (0.75 + expansion * 0.55),
            radius * (0.75 + expansion * 0.55),
            now * 0.02,
            data.withSeed(991L),
            data.opacity
        );
        return quads + 1;
    }

    private static int renderBeam(BufferBuilder builder, Vec3 start, Vec3 end, Vec3 cameraForward, double radius, AbilityFxRenderer.FxData data, double now) {
        Vec3 axis = end.subtract(start);
        double length = axis.length();
        if (length < 0.04) {
            return 0;
        }

        Vec3 direction = axis.scale(1.0 / length);
        AbilityFxRenderer.Basis basis = basis(direction);
        int segments = Mth.clamp((int)Math.ceil(length * 1.5), 8, 32);
        int quads = 0;

        for (int strand = 0; strand < 4; strand++) {
            double phase = now * (0.045 + strand * 0.004) + strand * Math.PI * 0.5 + random(data.seed, strand) * Math.PI;
            Vec3 previous = start;

            for (int segment = 1; segment <= segments; segment++) {
                double progress = (double)segment / segments;
                double envelope = Math.sin(Math.PI * progress);
                double angle = phase + progress * Math.PI * (4.0 + strand * 0.55);
                Vec3 offset = basis.first.scale(Math.cos(angle) * radius * 0.17 * envelope).add(basis.second.scale(Math.sin(angle) * radius * 0.17 * envelope));
                Vec3 point = start.add(direction.scale(length * progress)).add(offset);
                addRibbon(
                    builder,
                    previous,
                    point,
                    cameraForward,
                    radius * (strand == 0 ? 0.105 : 0.055),
                    data.withSeed(strand * 131 + segment),
                    data.opacity * (strand == 0 ? 1.0F : 0.78F)
                );
                previous = point;
                quads++;
            }
        }

        return quads;
    }

    private static int renderArea(
        BufferBuilder builder, Vec3 center, Vec3 cameraForward, Vec3 cameraRight, Vec3 cameraUp, double radius, AbilityFxRenderer.FxData data, double now
    ) {
        double reveal = 0.48 + 0.52 * (1.0 - Math.pow(1.0 - data.age, 2.2));
        int quads = 0;

        for (int ring = 0; ring < 2; ring++) {
            quads += addHorizontalRing(
                builder,
                center.add(0.0, 0.025 + ring * 0.018, 0.0),
                radius * reveal * (0.72 + ring * 0.28),
                radius * (0.025 + ring * 0.009),
                28,
                data.withSeed(ring * 313),
                data.opacity * (ring == 0 ? 0.72F : 1.0F)
            );
        }

        for (int index = 0; index < 5; index++) {
            double theta = index * Math.PI * 2.0 / 5.0 + now * 0.012;
            Vec3 position = center.add(Math.cos(theta) * radius * 0.62, radius * (0.12 + 0.05 * Math.sin(now * 0.05 + index)), Math.sin(theta) * radius * 0.62);
            addBillboard(builder, position, cameraRight, cameraUp, radius * 0.36, radius * 0.52, theta, data.withSeed(index * 419), data.opacity * 0.55F);
            quads++;
        }

        for (int index = 0; index < 4; index++) {
            double theta = index * Math.PI * 0.5 + (Math.PI / 4);
            Vec3 bottom = center.add(Math.cos(theta) * radius, 0.03, Math.sin(theta) * radius);
            Vec3 top = bottom.add(0.0, radius * 0.55, 0.0);
            addRibbon(builder, bottom, top, cameraForward, radius * 0.035, data.withSeed(index * 557), data.opacity * 0.62F);
            quads++;
        }

        return quads;
    }

    private static int renderAttached(
        BufferBuilder builder, Vec3 center, Vec3 cameraForward, Vec3 cameraRight, Vec3 cameraUp, double radius, AbilityFxRenderer.FxData data, double now
    ) {
        int quads = 0;

        for (int index = 0; index < 9; index++) {
            double angle = now * (0.022 + index * 8.0E-4) + index * Math.PI * 2.0 / 9.0;
            double orbit = radius * (0.35 + random(data.seed, index * 3) * 0.28);
            Vec3 position = center.add(Math.cos(angle) * orbit, (random(data.seed, index * 3 + 1) - 0.5) * radius * 1.35, Math.sin(angle) * orbit);
            double size = radius * (0.22 + random(data.seed, index * 3 + 2) * 0.24);
            addBillboard(builder, position, cameraRight, cameraUp, size, size * 1.45, -angle, data.withSeed(index * 613), data.opacity * 0.72F);
            quads++;
        }

        return quads
            + addHorizontalRing(builder, center.add(0.0, -radius * 0.48, 0.0), radius * 0.72, radius * 0.035, 18, data.withSeed(701L), data.opacity * 0.82F);
    }

    private static int renderTether(BufferBuilder builder, Vec3 start, Vec3 end, Vec3 cameraForward, double radius, AbilityFxRenderer.FxData data, double now) {
        Vec3 axis = end.subtract(start);
        double length = axis.length();
        if (length < 0.05) {
            return 0;
        }

        Vec3 direction = axis.scale(1.0 / length);
        AbilityFxRenderer.Basis basis = basis(direction);
        int segments = Mth.clamp((int)Math.ceil(length * 1.25), 8, 28);
        int quads = 0;

        for (int strand = 0; strand < 3; strand++) {
            Vec3 previous = start;
            double phase = -now * 0.055 + strand * Math.PI * 2.0 / 3.0;

            for (int segment = 1; segment <= segments; segment++) {
                double progress = (double)segment / segments;
                double envelope = Math.sin(progress * Math.PI);
                double angle = phase + progress * Math.PI * (5.0 + strand * 0.45);
                Vec3 offset = basis.first.scale(Math.cos(angle) * radius * 0.16 * envelope).add(basis.second.scale(Math.sin(angle) * radius * 0.16 * envelope));
                Vec3 point = start.add(direction.scale(length * progress)).add(offset);
                addRibbon(
                    builder,
                    previous,
                    point,
                    cameraForward,
                    radius * (0.045 + strand * 0.008),
                    data.withSeed(strand * 733 + segment),
                    data.opacity * (0.7F + strand * 0.1F)
                );
                previous = point;
                quads++;
            }
        }

        return quads;
    }

    private static int renderRing(
        BufferBuilder builder, Vec3 center, Vec3 cameraForward, Vec3 cameraRight, Vec3 cameraUp, double radius, AbilityFxRenderer.FxData data, double now
    ) {
        double expansion = 0.25 + 0.75 * (1.0 - Math.pow(1.0 - data.age, 2.5));
        int quads = 0;

        for (int ring = 0; ring < 3; ring++) {
            double scale = expansion * (0.68 + ring * 0.18);
            quads += addCameraRing(
                builder,
                center.add(cameraForward.scale(ring * 0.012)),
                cameraRight,
                cameraUp,
                radius * scale,
                radius * (0.025 + ring * 0.011),
                28,
                data.withSeed(ring * 797),
                data.opacity * (1.0F - ring * 0.17F)
            );
        }

        return quads;
    }

    private static int renderTrail(
        BufferBuilder builder,
        Vec3 center,
        Entity source,
        Vec3 cameraForward,
        Vec3 cameraRight,
        Vec3 cameraUp,
        double radius,
        AbilityFxRenderer.FxData data,
        double now
    ) {
        Vec3 velocity = source == null ? Vec3.ZERO : source.getDeltaMovement();
        Vec3 direction = velocity.lengthSqr() < 0.0025 ? cameraForward.scale(-1.0) : velocity.normalize().scale(-1.0);
        double length = radius * Mth.clamp(1.4 + velocity.length() * 2.2, 1.4, 6.0);
        int quads = 0;

        for (int strand = 0; strand < 6; strand++) {
            Vec3 offset = cameraRight.scale((random(data.seed, strand * 3) - 0.5) * radius * 0.55)
                .add(cameraUp.scale((random(data.seed, strand * 3 + 1) - 0.5) * radius * 0.55));
            Vec3 head = center.add(offset);
            Vec3 tail = head.add(direction.scale(length * (0.45 + random(data.seed, strand * 3 + 2) * 0.55)));
            addRibbon(
                builder,
                tail,
                head,
                cameraForward,
                radius * (0.045 + random(data.seed, strand + 91) * 0.065),
                data.withSeed(strand * 863),
                data.opacity * 0.78F
            );
            quads++;
        }

        addBillboard(builder, center, cameraRight, cameraUp, radius * 0.85, radius * 0.85, now * 0.025, data.withSeed(877L), data.opacity * 0.72F);
        return quads + 1;
    }

    private static int renderMarker(
        BufferBuilder builder, Vec3 center, Vec3 cameraForward, Vec3 cameraRight, Vec3 cameraUp, double radius, AbilityFxRenderer.FxData data, double now
    ) {
        int quads = addHorizontalRing(builder, center.add(0.0, 0.025, 0.0), radius, radius * 0.045, 28, data.withSeed(911L), data.opacity);
        quads += addHorizontalRing(builder, center.add(0.0, radius * 0.12, 0.0), radius * 0.62, radius * 0.025, 22, data.withSeed(919L), data.opacity * 0.72F);
        Vec3 top = center.add(0.0, radius * 2.2, 0.0);
        addRibbon(builder, center, top, cameraForward, radius * 0.045, data.withSeed(929L), data.opacity * 0.78F);
        quads++;

        for (int index = 0; index < 3; index++) {
            double angle = now * 0.025 + index * Math.PI * 2.0 / 3.0;
            Vec3 position = center.add(Math.cos(angle) * radius * 0.58, radius * (0.55 + index * 0.22), Math.sin(angle) * radius * 0.58);
            addBillboard(builder, position, cameraRight, cameraUp, radius * 0.36, radius * 0.54, -angle, data.withSeed(index * 947), data.opacity * 0.72F);
            quads++;
        }

        return quads;
    }

    private static int addHorizontalRing(
        BufferBuilder builder, Vec3 center, double radius, double thickness, int segments, AbilityFxRenderer.FxData data, float opacity
    ) {
        int quads = 0;
        double innerRadius = Math.max(0.005, radius - thickness);
        double outerRadius = radius + thickness;

        for (int segment = 0; segment < segments; segment++) {
            double first = segment * Math.PI * 2.0 / segments;
            double second = (segment + 1) * Math.PI * 2.0 / segments;
            Vec3 innerFirst = center.add(Math.cos(first) * innerRadius, 0.0, Math.sin(first) * innerRadius);
            Vec3 outerFirst = center.add(Math.cos(first) * outerRadius, 0.0, Math.sin(first) * outerRadius);
            Vec3 outerSecond = center.add(Math.cos(second) * outerRadius, 0.0, Math.sin(second) * outerRadius);
            Vec3 innerSecond = center.add(Math.cos(second) * innerRadius, 0.0, Math.sin(second) * innerRadius);
            quad(builder, innerFirst, outerFirst, outerSecond, innerSecond, data.withSeed(segment * 967), opacity);
            quads++;
        }

        return quads;
    }

    private static int addCameraRing(
        BufferBuilder builder, Vec3 center, Vec3 right, Vec3 up, double radius, double thickness, int segments, AbilityFxRenderer.FxData data, float opacity
    ) {
        int quads = 0;
        double innerRadius = Math.max(0.005, radius - thickness);
        double outerRadius = radius + thickness;

        for (int segment = 0; segment < segments; segment++) {
            double first = segment * Math.PI * 2.0 / segments;
            double second = (segment + 1) * Math.PI * 2.0 / segments;
            Vec3 innerFirst = center.add(right.scale(Math.cos(first) * innerRadius)).add(up.scale(Math.sin(first) * innerRadius));
            Vec3 outerFirst = center.add(right.scale(Math.cos(first) * outerRadius)).add(up.scale(Math.sin(first) * outerRadius));
            Vec3 outerSecond = center.add(right.scale(Math.cos(second) * outerRadius)).add(up.scale(Math.sin(second) * outerRadius));
            Vec3 innerSecond = center.add(right.scale(Math.cos(second) * innerRadius)).add(up.scale(Math.sin(second) * innerRadius));
            quad(builder, innerFirst, outerFirst, outerSecond, innerSecond, data.withSeed(segment * 977), opacity);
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
        AbilityFxRenderer.FxData data,
        float opacity
    ) {
        double cosine = Math.cos(roll);
        double sine = Math.sin(roll);
        Vec3 right = cameraRight.scale(cosine).add(cameraUp.scale(sine)).scale(width * 0.5);
        Vec3 up = cameraUp.scale(cosine).subtract(cameraRight.scale(sine)).scale(height * 0.5);
        quad(
            builder,
            center.subtract(right).subtract(up),
            center.add(right).subtract(up),
            center.add(right).add(up),
            center.subtract(right).add(up),
            data,
            opacity
        );
    }

    private static void addRibbon(BufferBuilder builder, Vec3 tail, Vec3 head, Vec3 cameraForward, double width, AbilityFxRenderer.FxData data, float opacity) {
        Vec3 direction = head.subtract(tail);
        Vec3 side = direction.cross(cameraForward);
        if (side.lengthSqr() < 1.0E-7) {
            side = direction.cross(WORLD_UP);
        }

        if (side.lengthSqr() < 1.0E-7) {
            side = new Vec3(1.0, 0.0, 0.0);
        }

        side = side.normalize();
        Vec3 tailSide = side.scale(width * 0.55);
        Vec3 headSide = side.scale(width);
        quad(builder, tail.subtract(tailSide), tail.add(tailSide), head.add(headSide), head.subtract(headSide), data, opacity);
    }

    private static void quad(
        BufferBuilder builder, Vec3 bottomLeft, Vec3 bottomRight, Vec3 topRight, Vec3 topLeft, AbilityFxRenderer.FxData data, float opacity
    ) {
        vertex(builder, bottomLeft, 0.0F, 1.0F, data, opacity);
        vertex(builder, bottomRight, 1.0F, 1.0F, data, opacity);
        vertex(builder, topRight, 1.0F, 0.0F, data, opacity);
        vertex(builder, topLeft, 0.0F, 0.0F, data, opacity);
    }

    private static void vertex(BufferBuilder builder, Vec3 position, float u, float v, AbilityFxRenderer.FxData data, float opacity) {
        int packedProfile = (Byte.toUnsignedInt(data.stoneId) & 7) * 32 + (Byte.toUnsignedInt(data.profileId) & 31);
        int ageCode = Mth.clamp((int)Math.round(data.age * 255.0), 0, 255);
        int seedCode = (int)mix64(data.seed) & 0xFF;
        int alphaCode = Mth.clamp((int)Math.round(Mth.clamp(opacity, 0.0F, 1.0F) * 255.0), 0, 255);
        builder.addVertex((float)position.x, (float)position.y, (float)position.z).setUv(u, v).setColor(packedProfile, ageCode, seedCode, alphaCode);
    }

    private static AbilityFxRenderer.Basis basis(Vec3 direction) {
        Vec3 first = direction.cross(WORLD_UP);
        if (first.lengthSqr() < 1.0E-7) {
            first = new Vec3(1.0, 0.0, 0.0);
        } else {
            first = first.normalize();
        }

        return new AbilityFxRenderer.Basis(first, first.cross(direction).normalize());
    }

    private static double random(long seed, int salt) {
        long mixed = mix64(seed ^ salt * -7046029254386353131L);
        return (mixed >>> 11) * 1.1102230246251565E-16;
    }

    private static long mix64(long value) {
        value ^= value >>> 30;
        value *= -4658895280553007687L;
        value ^= value >>> 27;
        value *= -7723592293110705685L;
        return value ^ value >>> 31;
    }

    private record Basis(Vec3 first, Vec3 second) {
    }

    private static final class EffectInstance {
        private final byte shapeId;
        private final byte stoneId;
        private final byte profileId;
        private final int sourceEntityId;
        private final int targetEntityId;
        private Vec3 start;
        private Vec3 end;
        private float radius;
        private float intensity;
        private int durationTicks;
        private final long seed;
        private final double bornAt;
        private double expiresAt;

        private EffectInstance(
            byte shapeId,
            byte stoneId,
            byte profileId,
            int sourceEntityId,
            int targetEntityId,
            Vec3 start,
            Vec3 end,
            float radius,
            float intensity,
            int durationTicks,
            long seed,
            double bornAt,
            double expiresAt
        ) {
            this.shapeId = shapeId;
            this.stoneId = stoneId;
            this.profileId = profileId;
            this.sourceEntityId = sourceEntityId;
            this.targetEntityId = targetEntityId;
            this.start = start;
            this.end = end;
            this.radius = radius;
            this.intensity = intensity;
            this.durationTicks = durationTicks;
            this.seed = seed;
            this.bornAt = bornAt;
            this.expiresAt = expiresAt;
        }
    }

    private record FxData(byte stoneId, byte profileId, double age, long seed, float opacity) {
        private AbilityFxRenderer.FxData withSeed(long salt) {
            return new AbilityFxRenderer.FxData(this.stoneId, this.profileId, this.age, this.seed + salt, this.opacity);
        }
    }

    private record TrackedKey(int sourceEntityId, int targetEntityId, byte shapeId, byte stoneId, byte profileId) {
    }
}
