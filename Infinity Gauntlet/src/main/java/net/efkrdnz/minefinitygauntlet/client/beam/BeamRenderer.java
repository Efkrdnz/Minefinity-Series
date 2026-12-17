package net.efkrdnz.minefinitygauntlet.client.beam;

import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexBuffer.Usage;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.ArrayList;
import java.util.List;
import net.efkrdnz.minefinitygauntlet.beam.BeamAbilityType;
import net.efkrdnz.minefinitygauntlet.beam.BeamOrigin;
import net.efkrdnz.minefinitygauntlet.beam.BeamTargeting;
import net.efkrdnz.minefinitygauntlet.network.InfinityBeamNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;

@EventBusSubscriber(Dist.CLIENT)
public final class BeamRenderer {
    private static final Vec3 WORLD_UP = new Vec3(0.0, 1.0, 0.0);
    private static final double MAX_RENDER_DISTANCE_SQUARED = 20736.0;
    private static final List<BeamRenderer.InfinityShot> INFINITY_SHOTS = new ArrayList<>();
    private static final BeamRenderer.Color[] INFINITY_COLORS = new BeamRenderer.Color[]{
        new BeamRenderer.Color(55, 126, 255, 255),
        new BeamRenderer.Color(190, 43, 255, 255),
        new BeamRenderer.Color(255, 42, 70, 255),
        new BeamRenderer.Color(41, 232, 113, 255),
        new BeamRenderer.Color(255, 135, 27, 255),
        new BeamRenderer.Color(255, 232, 82, 255)
    };
    private static ClientLevel infinityLevel;
    private static VertexBuffer beamBuffer;

    private BeamRenderer() {
    }

    @SubscribeEvent
    public static void renderBeams(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_PARTICLES) {
            Minecraft minecraft = Minecraft.getInstance();
            ClientLevel level = minecraft.level;
            if (level != null && minecraft.player != null) {
                float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                Vec3 cameraPosition = event.getCamera().getPosition();
                BufferBuilder builder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                boolean drewAnything = false;

                for (Player player : level.players()) {
                    if (player.isAlive() && !(player.distanceToSqr(cameraPosition) > 20736.0)) {
                        BeamAbilityType type = activeType(player);
                        if (type != null) {
                            BeamTargeting.BeamTrace trace = BeamTargeting.trace(level, player, type, partialTick);
                            Vec3 start = renderOrigin(minecraft, player, trace, partialTick);
                            float charge = chargeProgress(player, type, partialTick);
                            double extension = 1.0 - Math.pow(1.0 - charge, 3.0);
                            Vec3 end = start.add(trace.end().subtract(start).scale(extension));
                            if (!(start.distanceToSqr(end) < 0.0025)) {
                                double time = (float)level.getGameTime() + partialTick;
                                drawBeam(
                                    builder,
                                    type,
                                    start.subtract(cameraPosition),
                                    end.subtract(cameraPosition),
                                    trace,
                                    cameraPosition,
                                    time,
                                    partialTick,
                                    charge
                                );
                                drewAnything = true;
                            }
                        }
                    }
                }

                if (drawInfinityShots(minecraft, level, builder, cameraPosition, partialTick)) {
                    drewAnything = true;
                }

                MeshData mesh = builder.build();
                if (drewAnything && mesh != null) {
                    RenderSystem.enableBlend();
                    RenderSystem.blendFunc(SourceFactor.SRC_ALPHA, DestFactor.ONE);
                    RenderSystem.enableDepthTest();
                    RenderSystem.depthMask(false);
                    RenderSystem.disableCull();
                    RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

                    try {
                        if (beamBuffer == null) {
                            beamBuffer = new VertexBuffer(Usage.DYNAMIC);
                        }

                        beamBuffer.bind();
                        beamBuffer.upload(mesh);
                        Matrix4f modelView = event.getModelViewMatrix();
                        beamBuffer.drawWithShader(modelView, event.getProjectionMatrix(), GameRenderer.getPositionColorShader());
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

    public static void acceptInfinityShot(InfinityBeamNetwork.Message message) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level != null) {
            if (level != infinityLevel) {
                INFINITY_SHOTS.clear();
                infinityLevel = level;
            }

            BeamRenderer.InfinityShot previous = null;

            for (int index = INFINITY_SHOTS.size() - 1; index >= 0; index--) {
                BeamRenderer.InfinityShot candidate = INFINITY_SHOTS.get(index);
                if (candidate.entityId == message.entityId()) {
                    previous = candidate;
                    break;
                }
            }

            INFINITY_SHOTS.removeIf(shot -> shot.entityId == message.entityId());
            if (message.active()) {
                long now = level.getGameTime();
                long createdAt = previous != null && previous.fullPower == message.fullPower() ? previous.createdAt : now;
                Vec3 previousStart = previous == null ? message.start() : previous.start;
                Vec3 previousEnd = previous == null ? message.end() : previous.end;
                INFINITY_SHOTS.add(
                    new BeamRenderer.InfinityShot(
                        message.entityId(),
                        previousStart,
                        previousEnd,
                        message.start(),
                        message.end(),
                        message.fullPower(),
                        message.rightArm(),
                        message.seed(),
                        now,
                        createdAt,
                        now + message.lifetimeTicks()
                    )
                );
                if (INFINITY_SHOTS.size() > 24) {
                    INFINITY_SHOTS.removeFirst();
                }
            }
        }
    }

    public static HumanoidArm infinityArm(LivingEntity entity) {
        if (entity.level() != infinityLevel) {
            return null;
        }

        long now = entity.level().getGameTime();

        for (int index = INFINITY_SHOTS.size() - 1; index >= 0; index--) {
            BeamRenderer.InfinityShot shot = INFINITY_SHOTS.get(index);
            if (shot.entityId == entity.getId() && shot.expiresAt > now) {
                return shot.rightArm ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
            }
        }

        return null;
    }

    private static boolean drawInfinityShots(Minecraft minecraft, ClientLevel level, BufferBuilder builder, Vec3 cameraPosition, float partialTick) {
        if (level != infinityLevel) {
            INFINITY_SHOTS.clear();
            infinityLevel = level;
        }

        double time = (float)level.getGameTime() + partialTick;
        INFINITY_SHOTS.removeIf(shotx -> shotx.expiresAt <= time);
        boolean drew = false;

        for (BeamRenderer.InfinityShot shot : INFINITY_SHOTS) {
            if (!(cameraPosition.distanceToSqr(shot.start) > 20736.0) || !(cameraPosition.distanceToSqr(shot.end) > 20736.0)) {
                double movement = Mth.clamp(time - shot.updatedAt, 0.0, 1.0);
                Vec3 worldStart = shot.previousStart.lerp(shot.start, movement);
                Vec3 end = shot.previousEnd.lerp(shot.end, movement);
                Vec3 start = infinityRenderOrigin(minecraft, level, shot, worldStart, end, partialTick);
                if (!(start.distanceToSqr(end) < 0.0025)) {
                    double age = Math.max(0.0, time - shot.createdAt);
                    double remaining = Math.max(0.0, shot.expiresAt - time);
                    double strength = Mth.clamp(age / 1.75, 0.08, 1.0) * Mth.clamp(remaining / 1.25, 0.0, 1.0);
                    drawInfinityBeam(builder, start.subtract(cameraPosition), end.subtract(cameraPosition), time, strength, shot.fullPower, shot.seed);
                    drew = true;
                }
            }
        }

        return drew;
    }

    private static Vec3 infinityRenderOrigin(
        Minecraft minecraft, ClientLevel level, BeamRenderer.InfinityShot shot, Vec3 worldStart, Vec3 end, float partialTick
    ) {
        if (level.getEntity(shot.entityId) instanceof Player player && player == minecraft.player && minecraft.options.getCameraType().isFirstPerson()) {
            Vec3 direction = end.subtract(worldStart).normalize();
            Vec3 right = BeamOrigin.viewRight(direction);
            Vec3 up = BeamOrigin.viewUp(direction);
            double side = shot.rightArm ? 1.0 : -1.0;
            double recoil = Mth.sin((player.tickCount + partialTick) * 0.88F) * 0.012;
            return player.getEyePosition(partialTick).add(direction.scale(0.74)).add(right.scale(side * 0.245)).add(up.scale(-0.11 + recoil));
        } else {
            return worldStart;
        }
    }

    private static BeamAbilityType activeType(Player player) {
        if (BeamAbilityType.POWER.isActive(player)) {
            return BeamAbilityType.POWER;
        } else {
            return BeamAbilityType.SOUL.isActive(player) ? BeamAbilityType.SOUL : null;
        }
    }

    private static float chargeProgress(Player player, BeamAbilityType type, float partialTick) {
        float age = player.isUsingItem() ? player.getTicksUsingItem() + partialTick : type.chargeTicks();
        float linear = Mth.clamp(age / type.chargeTicks(), 0.06F, 1.0F);
        return linear * linear * (3.0F - 2.0F * linear);
    }

    private static Vec3 renderOrigin(Minecraft minecraft, Player player, BeamTargeting.BeamTrace trace, float partialTick) {
        boolean firstPerson = player == minecraft.player && minecraft.options.getCameraType().isFirstPerson();
        if (!firstPerson) {
            return trace.start();
        }

        Vec3 look = player.getViewVector(partialTick).normalize();
        Vec3 right = BeamOrigin.viewRight(look);
        Vec3 up = BeamOrigin.viewUp(look);
        double side = BeamOrigin.usedArm(player) == HumanoidArm.RIGHT ? 1.0 : -1.0;
        double recoil = Mth.sin((player.tickCount + partialTick) * 0.72F) * 0.008;
        return player.getEyePosition(partialTick).add(look.scale(0.72)).add(right.scale(side * 0.235)).add(up.scale(-0.135 + recoil));
    }

    private static void drawBeam(
        BufferBuilder builder,
        BeamAbilityType type,
        Vec3 start,
        Vec3 end,
        BeamTargeting.BeamTrace trace,
        Vec3 cameraPosition,
        double time,
        float partialTick,
        float charge
    ) {
        Vec3 axis = end.subtract(start);
        double length = axis.length();
        if (!(length < 0.05)) {
            Vec3 direction = axis.scale(1.0 / length);
            BeamRenderer.Basis basis = basis(direction);
            if (type == BeamAbilityType.POWER) {
                drawPowerBeam(builder, start, end, direction, length, basis, trace, cameraPosition, time, partialTick, charge);
            } else {
                drawSoulBeam(builder, start, end, direction, length, basis, trace, time, charge);
            }
        }
    }

    private static void drawPowerBeam(
        BufferBuilder builder,
        Vec3 start,
        Vec3 end,
        Vec3 direction,
        double length,
        BeamRenderer.Basis basis,
        BeamTargeting.BeamTrace trace,
        Vec3 cameraPosition,
        double time,
        float partialTick,
        float charge
    ) {
        double pulse = 0.94 + Mth.sin((float)time * 0.82F) * 0.06;
        double strength = 0.42 + charge * 0.58;
        addTube(
            builder,
            start,
            end,
            basis,
            0.34 * strength * pulse,
            10,
            18,
            time * 0.34,
            new BeamRenderer.Color(70, 10, 210, 20),
            new BeamRenderer.Color(195, 38, 255, 50)
        );
        addTube(
            builder,
            start,
            end,
            basis,
            0.155 * strength,
            8,
            22,
            -time * 0.52,
            new BeamRenderer.Color(107, 25, 255, 145),
            new BeamRenderer.Color(241, 72, 255, 205)
        );
        addTube(
            builder,
            start,
            end,
            basis,
            0.047 * (0.7 + charge * 0.3),
            6,
            24,
            time * 0.76,
            new BeamRenderer.Color(225, 205, 255, 245),
            new BeamRenderer.Color(255, 255, 255, 255)
        );

        for (int ribbon = 0; ribbon < 4; ribbon++) {
            double phase = time * (ribbon % 2 == 0 ? 0.23 : -0.19) + ribbon * Math.PI * 0.5;
            BeamRenderer.Color color = ribbon % 2 == 0 ? new BeamRenderer.Color(255, 53, 223, 185) : new BeamRenderer.Color(75, 145, 255, 170);
            addEnergyRibbon(
                builder,
                start,
                direction,
                length,
                basis,
                0.225 * strength,
                0.032,
                3.8 + ribbon * 0.18,
                phase,
                ribbon % 2 == 0 ? 1.0 : -1.0,
                color,
                color.fade(0.72)
            );
        }

        addTravelingRings(builder, start, direction, length, basis, time * 0.11, false, 0.245 * strength, 0.036, new BeamRenderer.Color(235, 138, 255, 170));
        double muzzlePulse = 1.0 + Mth.sin((float)time * 1.1F) * 0.1;
        addRing(builder, start.add(direction.scale(0.025)), basis, 0.075, 0.34 * strength * muzzlePulse, 24, new BeamRenderer.Color(226, 91, 255, 220));
        addRing(builder, start.add(direction.scale(0.13)), basis, 0.1, 0.255 * strength, 20, new BeamRenderer.Color(112, 164, 255, 170));
        if (charge > 0.92F) {
            for (LivingEntity target : trace.targets()) {
                Vec3 targetCenter = target.getPosition(partialTick).add(0.0, target.getBbHeight() * 0.52, 0.0).subtract(cameraPosition);
                double along = Mth.clamp(targetCenter.subtract(start).dot(direction), 0.0, length);
                addRing(builder, start.add(direction.scale(along)), basis, 0.105, 0.315, 18, new BeamRenderer.Color(255, 175, 255, 205));
            }

            if (trace.hitBlock()) {
                addPowerImpact(builder, end, direction, basis, time);
            }
        }
    }

    private static void drawSoulBeam(
        BufferBuilder builder,
        Vec3 start,
        Vec3 end,
        Vec3 direction,
        double length,
        BeamRenderer.Basis basis,
        BeamTargeting.BeamTrace trace,
        double time,
        float charge
    ) {
        double strength = 0.48 + charge * 0.52;
        addTube(
            builder, start, end, basis, 0.13 * strength, 8, 18, -time * 0.24, new BeamRenderer.Color(104, 18, 4, 40), new BeamRenderer.Color(255, 98, 10, 92)
        );
        addTube(
            builder,
            start,
            end,
            basis,
            0.038 * strength,
            6,
            22,
            time * 0.68,
            new BeamRenderer.Color(255, 226, 139, 245),
            new BeamRenderer.Color(255, 252, 220, 255)
        );
        BeamRenderer.Color[] colors = new BeamRenderer.Color[]{
            new BeamRenderer.Color(255, 176, 35, 225), new BeamRenderer.Color(184, 42, 7, 215), new BeamRenderer.Color(255, 96, 12, 205)
        };

        for (int strand = 0; strand < colors.length; strand++) {
            double phase = -time * (0.28 + strand * 0.035) + strand * Math.PI * 2.0 / colors.length;
            addSoulTendril(builder, start, direction, length, basis, 0.12 * strength, 0.018 + strand * 0.003, 5.4 + strand * 0.4, phase, colors[strand]);
        }

        addTravelingRings(builder, start, direction, length, basis, time * 0.15, true, 0.165 * strength, 0.026, new BeamRenderer.Color(255, 200, 72, 205));
        addRing(builder, start.add(direction.scale(0.02)), basis, 0.052, 0.245 * strength, 22, new BeamRenderer.Color(255, 128, 18, 215));
        if (charge > 0.9F && trace.primaryTarget() != null) {
            addSoulAnchor(builder, end, direction, basis, time);
        }
    }

    private static void drawInfinityBeam(BufferBuilder builder, Vec3 start, Vec3 end, double time, double strength, boolean fullPower, long seed) {
        Vec3 axis = end.subtract(start);
        double length = axis.length();
        if (!(length < 0.05) && !(strength <= 0.001)) {
            Vec3 direction = axis.scale(1.0 / length);
            BeamRenderer.Basis beamBasis = basis(direction);
            double pulse = 0.91 + Math.sin(time * (fullPower ? 1.08 : 0.86) + hashUnit(seed, 0) * 4.0) * 0.09;
            double outerRadius = (fullPower ? 2.15 : 0.69) * strength * pulse;
            double bodyRadius = (fullPower ? 0.82 : 0.29) * strength;
            double coreRadius = (fullPower ? 0.23 : 0.085) * Math.max(0.45, strength);
            double colorPhase = time * 0.045 + hashUnit(seed, 1);
            addRainbowTube(
                builder, start, end, beamBasis, outerRadius, fullPower ? 16 : 12, fullPower ? 34 : 26, time * 0.31, colorPhase, (int)(42.0 * strength)
            );
            addRainbowTube(
                builder, start, end, beamBasis, bodyRadius, fullPower ? 14 : 12, fullPower ? 46 : 32, -time * 0.53, colorPhase + 0.22, (int)(210.0 * strength)
            );
            addTube(
                builder,
                start,
                end,
                beamBasis,
                coreRadius,
                8,
                fullPower ? 48 : 34,
                time * 0.82,
                new BeamRenderer.Color(255, 244, 255, (int)(245.0 * strength)),
                new BeamRenderer.Color(255, 255, 255, (int)(255.0 * strength))
            );
            int filaments = fullPower ? 17 : 9;

            for (int index = 0; index < filaments; index++) {
                BeamRenderer.Color color = INFINITY_COLORS[index % INFINITY_COLORS.length].fade(strength * (0.68 + hashUnit(seed, index + 8) * 0.3));
                double orbit = bodyRadius * (0.82 + hashUnit(seed, index + 31) * (fullPower ? 1.75 : 1.28));
                double width = (fullPower ? 0.072 : 0.035) * (0.72 + hashUnit(seed, index + 47) * 0.72) * strength;
                addEntropyFilament(builder, start, direction, length, beamBasis, orbit, width, time, seed, index, color);
            }

            double muzzle = outerRadius * (fullPower ? 0.76 : 0.88);
            addRing(
                builder,
                start.add(direction.scale(0.035)),
                beamBasis,
                muzzle * 0.34,
                muzzle,
                fullPower ? 30 : 24,
                rainbowColor(colorPhase + 0.16, (int)(220.0 * strength))
            );
            addInfinityImpact(builder, end, direction, beamBasis, time, strength, fullPower, seed);
        }
    }

    private static void addRainbowTube(
        BufferBuilder builder,
        Vec3 start,
        Vec3 end,
        BeamRenderer.Basis beamBasis,
        double radius,
        int sides,
        int segments,
        double phase,
        double colorPhase,
        int alpha
    ) {
        if (!(radius <= 0.001) && alpha > 0) {
            Vec3 axis = end.subtract(start);

            for (int segment = 0; segment < segments; segment++) {
                double t0 = (double)segment / segments;
                double t1 = (double)(segment + 1) / segments;
                Vec3 center0 = start.add(axis.scale(t0));
                Vec3 center1 = start.add(axis.scale(t1));
                double radius0 = radius * radiusPulse(t0, phase);
                double radius1 = radius * radiusPulse(t1, phase);

                for (int side = 0; side < sides; side++) {
                    double sideProgress0 = (double)side / sides;
                    double sideProgress1 = (double)(side + 1) / sides;
                    double angle0 = (Math.PI * 2) * sideProgress0 + phase;
                    double angle1 = (Math.PI * 2) * sideProgress1 + phase;
                    Vec3 radial0 = beamBasis.radial(angle0);
                    Vec3 radial1 = beamBasis.radial(angle1);
                    BeamRenderer.Color color00 = rainbowColor(colorPhase + t0 * 1.72 + sideProgress0 * 0.34, alpha);
                    BeamRenderer.Color color10 = rainbowColor(colorPhase + t1 * 1.72 + sideProgress0 * 0.34, alpha);
                    BeamRenderer.Color color11 = rainbowColor(colorPhase + t1 * 1.72 + sideProgress1 * 0.34, alpha);
                    BeamRenderer.Color color01 = rainbowColor(colorPhase + t0 * 1.72 + sideProgress1 * 0.34, alpha);
                    vertex(builder, center0.add(radial0.scale(radius0)), color00);
                    vertex(builder, center1.add(radial0.scale(radius1)), color10);
                    vertex(builder, center1.add(radial1.scale(radius1)), color11);
                    vertex(builder, center0.add(radial1.scale(radius0)), color01);
                }
            }
        }
    }

    private static void addEntropyFilament(
        BufferBuilder builder,
        Vec3 start,
        Vec3 direction,
        double length,
        BeamRenderer.Basis beamBasis,
        double orbitRadius,
        double strandRadius,
        double time,
        long seed,
        int index,
        BeamRenderer.Color color
    ) {
        int segments = Mth.clamp((int)(length * 1.5), 30, 94);
        double phase = hashUnit(seed, index + 71) * Math.PI * 2.0 + time * (index % 2 == 0 ? 0.21 : -0.17);
        double turns = 3.2 + hashUnit(seed, index + 103) * 5.8;
        Vec3 previous = entropyPoint(start, direction, length, beamBasis, orbitRadius, turns, phase, seed, index, 0.0);

        for (int segment = 1; segment <= segments; segment++) {
            double progress = (double)segment / segments;
            Vec3 point = entropyPoint(start, direction, length, beamBasis, orbitRadius, turns, phase, seed, index, progress);
            double flicker = 0.58 + 0.42 * Math.abs(Math.sin(progress * (19.0 + index * 0.71) + phase * 2.0));
            addPrismSegment(builder, previous, point, strandRadius * edgeEnvelope(progress) * flicker, color.fade(0.62 + flicker * 0.38));
            previous = point;
        }
    }

    private static Vec3 entropyPoint(
        Vec3 start,
        Vec3 direction,
        double length,
        BeamRenderer.Basis beamBasis,
        double orbitRadius,
        double turns,
        double phase,
        long seed,
        int index,
        double progress
    ) {
        double warp = Math.sin(progress * (13.0 + hashUnit(seed, index + 137) * 11.0) + phase * 1.7) * 0.43 + Math.sin(progress * 37.0 - phase * 0.63) * 0.16;
        double angle = phase + progress * Math.PI * 2.0 * turns + warp;
        double noise = 0.66 + Math.sin(progress * (9.0 + index * 0.37) - phase * 2.1) * 0.19 + Math.sin(progress * 31.0 + phase) * 0.11;
        return start.add(direction.scale(length * progress)).add(beamBasis.radial(angle).scale(orbitRadius * edgeEnvelope(progress) * Math.max(0.22, noise)));
    }

    private static void addInfinityImpact(
        BufferBuilder builder, Vec3 center, Vec3 direction, BeamRenderer.Basis beamBasis, double time, double strength, boolean fullPower, long seed
    ) {
        double radius = (fullPower ? 4.2 : 1.15) * strength * (0.91 + Math.sin(time * 1.27 + hashUnit(seed, 191) * 5.0) * 0.09);
        addRing(
            builder,
            center.subtract(direction.scale(0.08)),
            beamBasis,
            radius * 0.18,
            radius,
            fullPower ? 36 : 26,
            rainbowColor(time * 0.08 + hashUnit(seed, 197), (int)(185.0 * strength))
        );
        addDiamondBurst(
            builder,
            center.subtract(direction.scale(0.16)),
            direction,
            beamBasis,
            radius * (fullPower ? 1.12 : 0.78),
            radius * 0.48,
            new BeamRenderer.Color(255, 242, 255, (int)(180.0 * strength))
        );
        int spikes = fullPower ? 26 : 12;

        for (int index = 0; index < spikes; index++) {
            double angle = hashUnit(seed, index + 211) * Math.PI * 2.0;
            double axial = (hashUnit(seed, index + 251) - 0.5) * (fullPower ? 1.9 : 0.55);
            double reach = radius * (0.46 + hashUnit(seed, index + 277) * 0.92);
            Vec3 root = center.add(direction.scale(axial * 0.18));
            Vec3 tip = root.add(beamBasis.radial(angle).scale(reach)).add(direction.scale(axial));
            BeamRenderer.Color color = INFINITY_COLORS[index % INFINITY_COLORS.length].fade(strength * (0.62 + hashUnit(seed, index + 307) * 0.35));
            addPrismSegment(builder, root, tip, (fullPower ? 0.095 : 0.042) * strength, color);
        }
    }

    private static BeamRenderer.Color rainbowColor(double progress, int alpha) {
        double wrapped = positiveModulo(progress, 1.0) * INFINITY_COLORS.length;
        int index = (int)Math.floor(wrapped) % INFINITY_COLORS.length;
        BeamRenderer.Color first = INFINITY_COLORS[index];
        BeamRenderer.Color second = INFINITY_COLORS[(index + 1) % INFINITY_COLORS.length];
        BeamRenderer.Color blended = first.lerp(second, wrapped - Math.floor(wrapped));
        return new BeamRenderer.Color(blended.red, blended.green, blended.blue, Mth.clamp(alpha, 0, 255));
    }

    private static double hashUnit(long seed, int salt) {
        long value = seed + -7046029254386353131L * (salt + 1L);
        value = (value ^ value >>> 30) * -4658895280553007687L;
        value = (value ^ value >>> 27) * -7723592293110705685L;
        value ^= value >>> 31;
        return (value >>> 11) * 1.1102230246251565E-16;
    }

    private static void addPowerImpact(BufferBuilder builder, Vec3 center, Vec3 direction, BeamRenderer.Basis basis, double time) {
        double pulse = 1.0 + Mth.sin((float)time * 1.35F) * 0.12;
        addRing(builder, center.subtract(direction.scale(0.035)), basis, 0.16, 0.58 * pulse, 28, new BeamRenderer.Color(221, 82, 255, 220));
        addRing(builder, center.subtract(direction.scale(0.1)), basis, 0.33, 0.82 * pulse, 28, new BeamRenderer.Color(104, 144, 255, 115));
        addDiamondBurst(builder, center.subtract(direction.scale(0.08)), direction, basis, 0.48, 0.3, new BeamRenderer.Color(255, 208, 255, 185));
    }

    private static void addSoulAnchor(BufferBuilder builder, Vec3 center, Vec3 direction, BeamRenderer.Basis basis, double time) {
        double pulse = 1.0 + Mth.sin((float)time * 1.05F) * 0.09;

        for (int ring = -1; ring <= 1; ring++) {
            double offset = ring * 0.14;
            double radius = (0.29 - Math.abs(ring) * 0.055) * pulse;
            addRing(
                builder,
                center.add(direction.scale(offset)),
                basis,
                radius * 0.54,
                radius,
                22,
                new BeamRenderer.Color(255, 163 + ring * 18, 29, 225 - Math.abs(ring) * 35)
            );
        }

        addDiamondBurst(builder, center, direction, basis, 0.25, 0.2, new BeamRenderer.Color(255, 229, 145, 205));
    }

    private static void addTube(
        BufferBuilder builder,
        Vec3 start,
        Vec3 end,
        BeamRenderer.Basis basis,
        double radius,
        int sides,
        int segments,
        double phase,
        BeamRenderer.Color startColor,
        BeamRenderer.Color endColor
    ) {
        Vec3 axis = end.subtract(start);

        for (int segment = 0; segment < segments; segment++) {
            double t0 = (double)segment / segments;
            double t1 = (double)(segment + 1) / segments;
            Vec3 center0 = start.add(axis.scale(t0));
            Vec3 center1 = start.add(axis.scale(t1));
            double radius0 = radius * radiusPulse(t0, phase);
            double radius1 = radius * radiusPulse(t1, phase);
            BeamRenderer.Color color0 = startColor.lerp(endColor, t0);
            BeamRenderer.Color color1 = startColor.lerp(endColor, t1);

            for (int side = 0; side < sides; side++) {
                double angle0 = (Math.PI * 2) * side / sides + phase;
                double angle1 = (Math.PI * 2) * (side + 1) / sides + phase;
                Vec3 radial0 = basis.radial(angle0);
                Vec3 radial1 = basis.radial(angle1);
                vertex(builder, center0.add(radial0.scale(radius0)), color0);
                vertex(builder, center1.add(radial0.scale(radius1)), color1);
                vertex(builder, center1.add(radial1.scale(radius1)), color1);
                vertex(builder, center0.add(radial1.scale(radius0)), color0);
            }
        }
    }

    private static double radiusPulse(double progress, double phase) {
        double opening = Mth.clamp(progress * 9.0, 0.28, 1.0);
        double closing = Mth.clamp((1.0 - progress) * 12.0, 0.34, 1.0);
        return opening * closing * (0.9 + 0.1 * Math.sin(progress * 30.0 - phase * 3.0));
    }

    private static void addEnergyRibbon(
        BufferBuilder builder,
        Vec3 start,
        Vec3 direction,
        double length,
        BeamRenderer.Basis basis,
        double orbitRadius,
        double halfWidth,
        double turns,
        double phase,
        double handedness,
        BeamRenderer.Color startColor,
        BeamRenderer.Color endColor
    ) {
        int segments = Mth.clamp((int)(length * 1.7), 24, 84);

        for (int segment = 0; segment < segments; segment++) {
            double t0 = (double)segment / segments;
            double t1 = (double)(segment + 1) / segments;
            double angle0 = phase + handedness * t0 * Math.PI * 2.0 * turns;
            double angle1 = phase + handedness * t1 * Math.PI * 2.0 * turns;
            double envelope0 = edgeEnvelope(t0);
            double envelope1 = edgeEnvelope(t1);
            Vec3 radial0 = basis.radial(angle0);
            Vec3 radial1 = basis.radial(angle1);
            Vec3 point0 = start.add(direction.scale(length * t0)).add(radial0.scale(orbitRadius * envelope0));
            Vec3 point1 = start.add(direction.scale(length * t1)).add(radial1.scale(orbitRadius * envelope1));
            Vec3 width0 = basis.radial(angle0 + (Math.PI / 2)).scale(halfWidth * envelope0);
            Vec3 width1 = basis.radial(angle1 + (Math.PI / 2)).scale(halfWidth * envelope1);
            BeamRenderer.Color color0 = startColor.lerp(endColor, t0);
            BeamRenderer.Color color1 = startColor.lerp(endColor, t1);
            vertex(builder, point0.subtract(width0), color0);
            vertex(builder, point1.subtract(width1), color1);
            vertex(builder, point1.add(width1), color1);
            vertex(builder, point0.add(width0), color0);
        }
    }

    private static void addSoulTendril(
        BufferBuilder builder,
        Vec3 start,
        Vec3 direction,
        double length,
        BeamRenderer.Basis basis,
        double radius,
        double strandRadius,
        double turns,
        double phase,
        BeamRenderer.Color color
    ) {
        int segments = Mth.clamp((int)(length * 1.9), 24, 78);
        Vec3 previous = tendrilPoint(start, direction, length, basis, radius, turns, phase, 0.0);

        for (int segment = 1; segment <= segments; segment++) {
            double progress = (double)segment / segments;
            Vec3 point = tendrilPoint(start, direction, length, basis, radius, turns, phase, progress);
            addPrismSegment(builder, previous, point, strandRadius * edgeEnvelope(progress), color.fade(0.72 + progress * 0.28));
            previous = point;
        }
    }

    private static Vec3 tendrilPoint(
        Vec3 start, Vec3 direction, double length, BeamRenderer.Basis basis, double radius, double turns, double phase, double progress
    ) {
        double angle = phase - progress * Math.PI * 2.0 * turns + Math.sin(progress * 17.0 + phase) * 0.24;
        double wave = 0.78 + Math.sin(progress * 11.0 - phase * 2.0) * 0.22;
        return start.add(direction.scale(length * progress)).add(basis.radial(angle).scale(radius * edgeEnvelope(progress) * wave));
    }

    private static double edgeEnvelope(double progress) {
        return Mth.clamp(progress * 8.0, 0.12, 1.0) * Mth.clamp((1.0 - progress) * 9.0, 0.16, 1.0);
    }

    private static void addTravelingRings(
        BufferBuilder builder,
        Vec3 start,
        Vec3 direction,
        double length,
        BeamRenderer.Basis basis,
        double phase,
        boolean reverse,
        double radius,
        double thickness,
        BeamRenderer.Color color
    ) {
        int count = Mth.clamp((int)(length / 4.0), 3, 10);

        for (int index = 0; index < count; index++) {
            double progress = positiveModulo(phase + (double)index / count, 1.0);
            if (reverse) {
                progress = 1.0 - progress;
            }

            double envelope = edgeEnvelope(progress);
            double outer = Math.max(0.018, radius * envelope);
            addRing(
                builder,
                start.add(direction.scale(length * progress)),
                basis,
                Math.max(0.008, outer - thickness),
                outer,
                18,
                color.fade(0.55 + envelope * 0.45)
            );
        }
    }

    private static double positiveModulo(double value, double modulus) {
        return (value % modulus + modulus) % modulus;
    }

    private static void addPrismSegment(BufferBuilder builder, Vec3 start, Vec3 end, double radius, BeamRenderer.Color color) {
        Vec3 direction = end.subtract(start);
        if (!(direction.lengthSqr() < 1.0E-7) && !(radius <= 0.001)) {
            BeamRenderer.Basis basis = basis(direction.normalize());

            for (int side = 0; side < 4; side++) {
                Vec3 radial0 = basis.radial((Math.PI * 2) * side / 4.0).scale(radius);
                Vec3 radial1 = basis.radial((Math.PI * 2) * (side + 1) / 4.0).scale(radius);
                vertex(builder, start.add(radial0), color);
                vertex(builder, end.add(radial0), color);
                vertex(builder, end.add(radial1), color);
                vertex(builder, start.add(radial1), color);
            }
        }
    }

    private static void addRing(
        BufferBuilder builder, Vec3 center, BeamRenderer.Basis basis, double innerRadius, double outerRadius, int segments, BeamRenderer.Color color
    ) {
        if (!(outerRadius <= 0.0)) {
            double safeInner = Math.max(0.0, Math.min(innerRadius, outerRadius * 0.94));
            BeamRenderer.Color innerColor = color.fade(0.28);

            for (int segment = 0; segment < segments; segment++) {
                double angle0 = (Math.PI * 2) * segment / segments;
                double angle1 = (Math.PI * 2) * (segment + 1) / segments;
                Vec3 radial0 = basis.radial(angle0);
                Vec3 radial1 = basis.radial(angle1);
                vertex(builder, center.add(radial0.scale(safeInner)), innerColor);
                vertex(builder, center.add(radial0.scale(outerRadius)), color);
                vertex(builder, center.add(radial1.scale(outerRadius)), color);
                vertex(builder, center.add(radial1.scale(safeInner)), innerColor);
            }
        }
    }

    private static void addDiamondBurst(
        BufferBuilder builder, Vec3 center, Vec3 direction, BeamRenderer.Basis basis, double axialRadius, double radialRadius, BeamRenderer.Color color
    ) {
        Vec3 front = center.add(direction.scale(axialRadius));
        Vec3 back = center.subtract(direction.scale(axialRadius));
        int segments = 10;

        for (int segment = 0; segment < segments; segment++) {
            Vec3 rim0 = center.add(basis.radial((Math.PI * 2) * segment / segments).scale(radialRadius));
            Vec3 rim1 = center.add(basis.radial((Math.PI * 2) * (segment + 1) / segments).scale(radialRadius));
            vertex(builder, front, color.fade(0.7));
            vertex(builder, rim0, color);
            vertex(builder, rim1, color);
            vertex(builder, front, color.fade(0.7));
            vertex(builder, back, color.fade(0.55));
            vertex(builder, rim1, color);
            vertex(builder, rim0, color);
            vertex(builder, back, color.fade(0.55));
        }
    }

    private static BeamRenderer.Basis basis(Vec3 direction) {
        Vec3 reference = Math.abs(direction.y) > 0.92 ? new Vec3(1.0, 0.0, 0.0) : WORLD_UP;
        Vec3 first = direction.cross(reference).normalize();
        Vec3 second = direction.cross(first).normalize();
        return new BeamRenderer.Basis(first, second);
    }

    private static void vertex(BufferBuilder builder, Vec3 position, BeamRenderer.Color color) {
        builder.addVertex((float)position.x, (float)position.y, (float)position.z).setColor(color.red, color.green, color.blue, color.alpha);
    }

    private record Basis(Vec3 first, Vec3 second) {
        private Vec3 radial(double angle) {
            return this.first.scale(Math.cos(angle)).add(this.second.scale(Math.sin(angle)));
        }
    }

    @EventBusSubscriber(modid = "minefinity_gauntlet", value = Dist.CLIENT, bus = Bus.MOD)
    public static final class Bootstrap {
        private Bootstrap() {
        }

        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            InfinityBeamNetwork.bindClientHandler(BeamRenderer::acceptInfinityShot);
        }
    }

    private record Color(int red, int green, int blue, int alpha) {
        private BeamRenderer.Color lerp(BeamRenderer.Color other, double amount) {
            return new BeamRenderer.Color(
                (int)Mth.lerp(amount, this.red, other.red),
                (int)Mth.lerp(amount, this.green, other.green),
                (int)Mth.lerp(amount, this.blue, other.blue),
                (int)Mth.lerp(amount, this.alpha, other.alpha)
            );
        }

        private BeamRenderer.Color fade(double multiplier) {
            return new BeamRenderer.Color(this.red, this.green, this.blue, Mth.clamp((int)Math.round(this.alpha * multiplier), 0, 255));
        }
    }

    private record InfinityShot(
        int entityId,
        Vec3 previousStart,
        Vec3 previousEnd,
        Vec3 start,
        Vec3 end,
        boolean fullPower,
        boolean rightArm,
        long seed,
        long updatedAt,
        long createdAt,
        long expiresAt
    ) {
    }
}
