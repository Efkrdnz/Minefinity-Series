package net.efkrdnz.minefinityironman.client.weaponfx;

import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer.Usage;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.efkrdnz.minefinityironman.client.suit.IronManClientState;
import net.efkrdnz.minefinityironman.entity.ArcProjectileEntity;
import net.efkrdnz.minefinityironman.entity.HomingMissileEntity;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.network.weapon.WeaponFxPayload;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponAbility;
import net.efkrdnz.minefinityironman.suit.weapon.SuitWeaponOrigin;
import net.efkrdnz.minefinityironman.suit.weapon.WeaponGroup;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = "minefinity_ironman", value = Dist.CLIENT)
public final class WeaponFxRenderer {
    private static final Vec3 WORLD_UP = new Vec3(0.0, 1.0, 0.0);
    private static final double MAX_RENDER_DISTANCE_SQUARED = 30976.0;
    private static final int MAX_TRAIL_POINTS = 16;
    private static final int REPULSOR_CORE = 20;
    private static final int REPULSOR_HALO = 42;
    private static final int UNIBEAM_CORE = 67;
    private static final int UNIBEAM_HALO = 91;
    private static final int MISSILE_BODY = 122;
    private static final int MISSILE_TRAIL = 148;
    private static final int DETONATION = 194;
    private static final int FIZZLE = 220;
    private static final int ARC_FLASH = 232;
    private static final int MUZZLE = 239;
    private static final int EMP_FLARE = 248;
    private static final Map<Integer, WeaponFxRenderer.TrailHistory> MISSILE_TRAILS = new HashMap<>();
    private static final Map<Integer, WeaponFxRenderer.TrailHistory> ARC_PROJECTILE_TRAILS = new HashMap<>();
    private static ClientLevel knownLevel;
    private static VertexBuffer vertexBuffer;

    private WeaponFxRenderer() {
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() == Stage.AFTER_PARTICLES) {
            Minecraft minecraft = Minecraft.getInstance();
            ClientLevel level = minecraft.level;
            if (level != null && minecraft.player != null) {
                if (knownLevel != level) {
                    MISSILE_TRAILS.clear();
                    ARC_PROJECTILE_TRAILS.clear();
                    knownLevel = level;
                }

                float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                double now = (float)level.getGameTime() + partialTick;
                ShaderInstance customShader = WeaponEnergyShader.shader();
                boolean custom = customShader != null;
                VertexFormat format = custom ? DefaultVertexFormat.POSITION_TEX_COLOR : DefaultVertexFormat.POSITION_COLOR;
                BufferBuilder builder = Tesselator.getInstance().begin(Mode.QUADS, format);
                Vec3 cameraPosition = event.getCamera().getPosition();
                WeaponFxRenderer.CameraBasis cameraBasis = cameraBasis(event.getCamera());
                Matrix4f projection = event.getProjectionMatrix();
                int guiHeight = minecraft.getWindow().getGuiScaledHeight();
                int quads = renderEvents(
                    builder,
                    custom,
                    minecraft,
                    level,
                    WeaponFxClientState.effects(partialTick),
                    cameraPosition,
                    cameraBasis,
                    projection,
                    guiHeight,
                    now,
                    partialTick
                );
                quads += renderMissiles(builder, custom, level, cameraPosition, cameraBasis, now, partialTick);
                quads += renderArcProjectiles(builder, custom, minecraft, level, cameraPosition, cameraBasis, projection, guiHeight, now, partialTick);
                MeshData mesh = builder.build();
                if (quads != 0 && mesh != null) {
                    ShaderInstance shader = custom ? customShader : GameRenderer.getPositionColorShader();
                    if (shader == null) {
                        mesh.close();
                    } else {
                        if (custom) {
                            Uniform timeUniform = shader.getUniform("Time");
                            if (timeUniform != null) {
                                timeUniform.set((float)(now / 20.0));
                            }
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
                    }
                } else {
                    if (mesh != null) {
                        mesh.close();
                    }
                }
            }
        }
    }

    private static int renderEvents(
        BufferBuilder builder,
        boolean custom,
        Minecraft minecraft,
        ClientLevel level,
        List<WeaponFxClientState.FxInstance> effects,
        Vec3 cameraPosition,
        WeaponFxRenderer.CameraBasis camera,
        Matrix4f projection,
        int guiHeight,
        double now,
        float partialTick
    ) {
        int quads = 0;

        for (WeaponFxClientState.FxInstance effect : effects) {
            WeaponFxPayload payload = effect.payload();
            if (!(cameraPosition.distanceToSqr(payload.start()) > 30976.0) || !(cameraPosition.distanceToSqr(payload.end()) > 30976.0)) {
                float progress = effect.progress(now);
                int age = Mth.clamp(Math.round(progress * 255.0F), 0, 255);
                int seed = payload.seed() & 0xFF;
                int alpha = Mth.clamp(Math.round(effect.remaining(now) * 255.0F), 0, 255);
                if (payload.effect() == WeaponFxPayload.FxType.CHARGE) {
                    FirstPersonWeaponPlacement.Placement placement = firstPersonHandCannonPlacement(
                        minecraft, payload, cameraPosition, camera, projection, guiHeight
                    );
                    Vec3 origin = attachedOrigin(minecraft, level, payload, payload.start(), partialTick, camera, projection, guiHeight)
                        .subtract(cameraPosition);
                    double charge = Math.clamp(payload.intensity(), 0.05F, 1.0F);
                    double pulse = 0.92 + Math.sin(now * 1.25 + seed * 0.03) * 0.08;
                    double coreRadius = placement == null ? (0.055 + charge * 0.085) * pulse : placement.radiusForGuiPixels((5.0 + charge * 5.5) * pulse);
                    quads += addFlare(builder, custom, origin, camera, coreRadius, 232, age, seed, alpha);
                    quads += addFlare(builder, custom, origin, camera, coreRadius * 1.85, 232, age, seed ^ 45, alpha / 2);
                    WeaponFxRenderer.Basis ringBasis = basis(camera.forward);
                    quads += addRing(builder, custom, origin, ringBasis, coreRadius * 1.25, coreRadius * 1.58, 12, 91, age, seed, alpha * 2 / 3);
                } else if (payload.effect() == WeaponFxPayload.FxType.SHOT || payload.effect() == WeaponFxPayload.FxType.BEAM) {
                    boolean sustainedBeam = payload.effect() == WeaponFxPayload.FxType.BEAM;
                    double density = sustainedBeam ? Math.clamp(payload.intensity(), 0.55F, 2.2F) : 1.0;
                    Vec3 end = visualEnd(minecraft, level, payload, effect.visualEnd(now), effect.beamFresh(now), partialTick, cameraPosition, camera);
                    Vec3 start = attachedOrigin(minecraft, level, payload, end, partialTick, camera, projection, guiHeight);
                    Vec3 localStart = start.subtract(cameraPosition);
                    Vec3 localEnd = end.subtract(cameraPosition);
                    if (payload.ability() == SuitWeaponAbility.HAND_CANNON) {
                        FirstPersonWeaponPlacement.Placement placement = firstPersonHandCannonPlacement(
                            minecraft, payload, cameraPosition, camera, projection, guiHeight
                        );
                        Vec3 direction = localEnd.subtract(localStart);
                        Vec3 muzzleEnd = direction.lengthSqr() < 1.0E-7 ? localStart : localStart.add(direction.normalize().scale(0.72));
                        quads += addTube(builder, custom, localStart, muzzleEnd, 0.052, 7, 3, 20, age, seed, alpha);
                        double muzzleRadius = placement == null ? 0.18 : placement.radiusForGuiPixels(13.0);
                        quads += addFlare(builder, custom, localStart, camera, muzzleRadius, 232, age, seed, alpha);
                    } else if (payload.ability() == SuitWeaponAbility.REPULSOR_BLAST) {
                        quads += addTube(builder, custom, localStart, localEnd, 0.03 * density, 7, sustainedBeam ? 7 : 4, 20, age, seed, alpha);
                        quads += addTube(builder, custom, localStart, localEnd, 0.085 * density, 8, sustainedBeam ? 8 : 5, 42, age, seed, alpha * 3 / 5);
                        if (sustainedBeam && density > 1.35) {
                            quads += addTube(builder, custom, localStart, localEnd, 0.13 * density, 10, 9, 91, age, seed ^ 57, alpha / 3);
                            quads += addTravelingRings(builder, custom, localStart, localEnd, 0.16 * density, 5, 91, age, seed, alpha / 2, now * 0.34);
                        }

                        quads += addFlare(builder, custom, localStart, camera, 0.13 * (sustainedBeam ? Math.min(density, 1.8) : 1.0), 239, age, seed, alpha);
                        quads += addFlare(builder, custom, localEnd, camera, 0.22 * (sustainedBeam ? Math.min(density, 1.8) : 1.0), 194, age, seed, alpha);
                    } else if (payload.ability() == SuitWeaponAbility.UNIBEAM) {
                        quads += addTube(builder, custom, localStart, localEnd, 0.075 * density, 10, 10, 67, age, seed, alpha);
                        quads += addTube(builder, custom, localStart, localEnd, 0.18 * density, 12, 12, 91, age, seed, alpha / 2);
                        quads += addTravelingRings(
                            builder, custom, localStart, localEnd, 0.22 * density, sustainedBeam ? 8 : 6, 91, age, seed, alpha * 2 / 3, now * 0.22
                        );
                        quads += addFlare(builder, custom, localStart, camera, 0.26 * Math.min(density, 1.9), 239, age, seed, alpha);
                        quads += addFlare(builder, custom, localEnd, camera, 0.4 * Math.min(density, 1.9), 194, age, seed, alpha);
                    } else if (payload.ability() == SuitWeaponAbility.POWER_PUNCH) {
                        quads += addTube(builder, custom, localStart, localEnd, 0.105, 7, 3, 122, age, seed, alpha * 3 / 4);
                        quads += addFlare(builder, custom, localEnd, camera, 0.38, 194, age, seed, alpha);
                    } else if (payload.ability() == SuitWeaponAbility.GROUND_SLAM) {
                        quads += addTube(builder, custom, localStart, localEnd, 0.12, 8, 3, 91, age, seed, alpha * 2 / 3);
                        double radius = 0.45 + progress * 2.25;
                        quads += addFlare(builder, custom, localEnd, camera, radius, 194, age, seed, alpha);
                        quads += addFlare(
                            builder,
                            custom,
                            localEnd,
                            new WeaponFxRenderer.CameraBasis(camera.up, camera.right, camera.forward),
                            radius * 0.82,
                            194,
                            age,
                            seed ^ 83,
                            alpha * 3 / 4
                        );
                    } else {
                        quads += addFlare(
                            builder,
                            custom,
                            localStart,
                            camera,
                            payload.ability() == SuitWeaponAbility.MISSILE_SALVO ? 0.27 : 0.18,
                            payload.ability() == SuitWeaponAbility.EMP_GRENADE ? 248 : 239,
                            age,
                            seed,
                            alpha
                        );
                    }
                } else if (payload.effect() == WeaponFxPayload.FxType.ARC_DETONATION) {
                    quads += renderArcDetonation(builder, custom, payload, cameraPosition, camera, progress, age, seed, alpha);
                } else {
                    Vec3 center = payload.start().subtract(cameraPosition);
                    int profile = payload.ability() == SuitWeaponAbility.EMP_GRENADE
                        ? 248
                        : (payload.effect() == WeaponFxPayload.FxType.MISSILE_DETONATION ? 194 : 220);
                    double radius = payload.intensity() * (0.18 + progress * 1.45);
                    quads += addFlare(builder, custom, center, camera, radius, profile, age, seed, alpha);
                    quads += addFlare(
                        builder,
                        custom,
                        center,
                        new WeaponFxRenderer.CameraBasis(camera.up, camera.right, camera.forward),
                        radius * 0.72,
                        profile,
                        age,
                        seed ^ 109,
                        alpha * 3 / 4
                    );
                }
            }
        }

        return quads;
    }

    private static int renderArcDetonation(
        BufferBuilder builder,
        boolean custom,
        WeaponFxPayload payload,
        Vec3 cameraPosition,
        WeaponFxRenderer.CameraBasis camera,
        float progress,
        int age,
        int seed,
        int alpha
    ) {
        ArcDetonationVisual.Sample visual = ArcDetonationVisual.sample(progress, payload.intensity());
        int stagedAlpha = Mth.clamp(Math.round(alpha * visual.opacity()), 0, 255);
        if (stagedAlpha <= 0) {
            return 0;
        }

        Vec3 center = payload.start().subtract(cameraPosition);
        Vec3 authoredAxis = payload.end().subtract(payload.start());
        Vec3 axis = authoredAxis.lengthSqr() > 1.0E-7 ? authoredAxis.normalize() : WORLD_UP;
        WeaponFxRenderer.Basis impactBasis = basis(axis);
        int quads = 0;
        quads += addFlare(builder, custom, center, camera, visual.coreRadius(), 232, age, seed, stagedAlpha);
        quads += addFlare(builder, custom, center, camera, visual.coreRadius() * 0.48, 232, age / 2, seed ^ 69, stagedAlpha);
        double shellInner = visual.shellRadius() * 0.91;
        quads += addRing(builder, custom, center, impactBasis, shellInner, visual.shellRadius(), 12, 91, age, seed, stagedAlpha * 3 / 4);
        quads += addRing(builder, custom, center, basis(impactBasis.first), shellInner, visual.shellRadius(), 12, 91, age, seed ^ 49, stagedAlpha * 2 / 3);
        quads += addRing(builder, custom, center, basis(impactBasis.second), shellInner, visual.shellRadius(), 12, 91, age, seed ^ 103, stagedAlpha * 2 / 3);
        Vec3 impactCenter = center.add(axis.scale(0.012));
        quads += addRing(
            builder, custom, impactCenter, impactBasis, visual.impactRadius() * 0.76, visual.impactRadius() * 0.84, 12, 42, age, seed ^ 82, stagedAlpha * 3 / 4
        );
        quads += addRing(builder, custom, impactCenter, impactBasis, visual.impactRadius() * 0.93, visual.impactRadius(), 12, 20, age, seed ^ 121, stagedAlpha);

        for (int ribbon = 0; ribbon < 8; ribbon++) {
            Vec3 direction = deterministicDirection(seed, ribbon).add(axis.scale(0.14)).normalize();
            double length = visual.ribbonRadius() * (0.72 + randomUnit(seed, ribbon, 2) * 0.28);
            Vec3 end = center.add(direction.scale(length));
            Vec3 bend = deterministicDirection(seed ^ 23063, ribbon).scale(length * 0.14);
            Vec3 middle = center.add(direction.scale(length * 0.48)).add(bend);
            quads += addRibbon(builder, custom, center, middle, end, camera, 0.025 + visual.opacity() * 0.035, 20, age, seed + ribbon * 19, stagedAlpha * 3 / 4);
        }

        return quads;
    }

    private static int renderArcProjectiles(
        BufferBuilder builder,
        boolean custom,
        Minecraft minecraft,
        ClientLevel level,
        Vec3 cameraPosition,
        WeaponFxRenderer.CameraBasis camera,
        Matrix4f projection,
        int guiHeight,
        double now,
        float partialTick
    ) {
        AABB bounds = new AABB(cameraPosition, cameraPosition).inflate(176.0);
        List<ArcProjectileEntity> projectiles = level.getEntitiesOfClass(ArcProjectileEntity.class, bounds);
        Set<Integer> seen = new HashSet<>();
        int quads = 0;

        for (ArcProjectileEntity projectile : projectiles) {
            seen.add(projectile.getId());
            Vec3 authoritativePosition = interpolatedPosition(projectile, partialTick);
            Vec3 velocity = projectile.getDeltaMovement();
            Vec3 direction = velocity.lengthSqr() > 1.0E-6 ? velocity.normalize() : new Vec3(0.0, 0.0, 1.0);
            WeaponFxRenderer.TrailHistory history = ARC_PROJECTILE_TRAILS.computeIfAbsent(projectile.getId(), ignored -> new WeaponFxRenderer.TrailHistory());
            if (!history.launchResolved) {
                history.launchResolved = true;
                if (projectile.getOwner() == minecraft.player && projectile.tickCount <= 4) {
                    FirstPersonWeaponPlacement.Placement placement = firstPersonHandCannonPlacement(
                        minecraft, projectile.rightArm(), cameraPosition, camera, projection, guiHeight
                    );
                    if (placement != null) {
                        history.launchAnchor = placement.anchor();
                    }
                }
            }

            Vec3 position = authoritativePosition;
            if (history.launchAnchor != null && projectile.tickCount + partialTick < 4.0F) {
                double blend = Math.clamp((projectile.tickCount + partialTick) / 3.0, 0.0, 1.0);
                blend = blend * blend * (3.0 - 2.0 * blend);
                position = history.launchAnchor.lerp(authoritativePosition, blend);
            }

            history.add(position, now);
            int seed = projectile.effectSeed() & 0xFF;
            Vec3 local = position.subtract(cameraPosition);
            quads += addTube(builder, custom, local.subtract(direction.scale(0.13)), local.add(direction.scale(0.13)), 0.07, 7, 2, 20, 40, seed, 255);
            quads += addFlare(builder, custom, local, camera, 0.12, 232, 36, seed, 255);
            quads += addFlare(builder, custom, local, camera, 0.2, 232, 52, seed ^ 99, 145);
            quads += addTrail(builder, custom, history.points, cameraPosition, camera, seed, 0.055, 42);
        }

        ARC_PROJECTILE_TRAILS.entrySet().removeIf(entry -> !seen.contains(entry.getKey()) && entry.getValue().lastSeen < now - 2.0);
        return quads;
    }

    private static int renderMissiles(
        BufferBuilder builder, boolean custom, ClientLevel level, Vec3 cameraPosition, WeaponFxRenderer.CameraBasis camera, double now, float partialTick
    ) {
        AABB bounds = new AABB(cameraPosition, cameraPosition).inflate(176.0);
        List<HomingMissileEntity> missiles = level.getEntitiesOfClass(HomingMissileEntity.class, bounds);
        Set<Integer> seen = new HashSet<>();
        int quads = 0;

        for (HomingMissileEntity missile : missiles) {
            seen.add(missile.getId());
            Vec3 position = interpolatedPosition(missile, partialTick);
            Vec3 velocity = missile.getDeltaMovement();
            Vec3 direction = velocity.lengthSqr() > 1.0E-6 ? velocity.normalize() : new Vec3(0.0, 0.0, 1.0);
            WeaponFxRenderer.TrailHistory history = MISSILE_TRAILS.computeIfAbsent(missile.getId(), ignored -> new WeaponFxRenderer.TrailHistory());
            history.add(position, now);
            int seed = missile.effectSeed() & 0xFF;
            Vec3 localPosition = position.subtract(cameraPosition);
            boolean grenade = missile.visualAbility().group() == WeaponGroup.GRENADES;
            boolean emp = missile.visualAbility() == SuitWeaponAbility.EMP_GRENADE;
            int bodyProfile = emp ? 91 : 122;
            if (grenade) {
                quads += addTube(
                    builder,
                    custom,
                    localPosition.subtract(direction.scale(0.1)),
                    localPosition.add(direction.scale(0.1)),
                    0.105,
                    7,
                    2,
                    bodyProfile,
                    32,
                    seed,
                    255
                );
                quads += addFlare(builder, custom, localPosition, camera, 0.14, emp ? 248 : 239, 48, seed, 220);
            } else {
                quads += addTube(
                    builder, custom, localPosition.subtract(direction.scale(0.24)), localPosition.add(direction.scale(0.13)), 0.075, 6, 2, 122, 32, seed, 255
                );
                Vec3 engine = localPosition.subtract(direction.scale(0.28));
                quads += addFlare(builder, custom, engine, camera, 0.13, 239, 48, seed, 235);
            }

            quads += addTrail(
                builder,
                custom,
                history.points,
                cameraPosition,
                camera,
                seed,
                grenade ? 0.045 : (missile.visualAbility() == SuitWeaponAbility.MISSILE_SALVO ? 0.085 : 0.065),
                emp ? 42 : 148
            );
        }

        MISSILE_TRAILS.entrySet().removeIf(entry -> !seen.contains(entry.getKey()) && entry.getValue().lastSeen < now - 2.0);
        return quads;
    }

    private static Vec3 visualEnd(
        Minecraft minecraft,
        ClientLevel level,
        WeaponFxPayload payload,
        Vec3 authoredEnd,
        boolean freshBeam,
        float partialTick,
        Vec3 cameraPosition,
        WeaponFxRenderer.CameraBasis camera
    ) {
        if (payload.effect() == WeaponFxPayload.FxType.BEAM && minecraft.player != null && payload.sourceEntityId() == minecraft.player.getId() && freshBeam) {
            boolean firstPerson = minecraft.options.getCameraType().isFirstPerson();
            Vec3 origin = firstPerson ? cameraPosition : minecraft.player.getEyePosition(partialTick);
            Vec3 direction = firstPerson ? camera.forward : minecraft.player.getViewVector(partialTick);
            double range = payload.intensity() > 1.35F ? 64.0 : (payload.ability() == SuitWeaponAbility.UNIBEAM ? 58.0 : 48.0);
            Vec3 maximumEnd = origin.add(direction.normalize().scale(range));
            HitResult terrainHit = level.clip(new ClipContext(origin, maximumEnd, Block.COLLIDER, Fluid.NONE, minecraft.player));
            Vec3 terrainEnd = terrainHit.getType() == Type.MISS ? maximumEnd : terrainHit.getLocation();
            if (localBeamPierces(payload)) {
                return terrainEnd;
            }

            double inflate = payload.intensity() > 1.35F ? 0.34 : 0.22;
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                minecraft.player,
                origin,
                terrainEnd,
                new AABB(origin, terrainEnd).inflate(inflate),
                candidate -> candidate instanceof LivingEntity living
                    && living.isAlive()
                    && living != minecraft.player
                    && !minecraft.player.isAlliedTo(living)
                    && !living.isAlliedTo(minecraft.player),
                origin.distanceToSqr(terrainEnd)
            );
            return entityHit == null ? terrainEnd : entityHit.getLocation();
        } else {
            return authoredEnd;
        }
    }

    private static boolean localBeamPierces(WeaponFxPayload payload) {
        if (payload.ability() == SuitWeaponAbility.UNIBEAM) {
            return true;
        }

        SuitStatePayload state = IronManClientState.localState();
        return payload.intensity() > 1.35F
            && state != null
            && (state.leftWeapon() == SuitWeaponAbility.UNIBEAM || state.rightWeapon() == SuitWeaponAbility.UNIBEAM);
    }

    private static Vec3 attachedOrigin(
        Minecraft minecraft,
        ClientLevel level,
        WeaponFxPayload payload,
        Vec3 visualEnd,
        float partialTick,
        WeaponFxRenderer.CameraBasis camera,
        Matrix4f projection,
        int guiHeight
    ) {
        Entity source = level.getEntity(payload.sourceEntityId());
        if (source instanceof LivingEntity living) {
            FirstPersonWeaponPlacement.Placement handCannonPlacement = firstPersonHandCannonPlacement(
                minecraft, payload, minecraft.gameRenderer.getMainCamera().getPosition(), camera, projection, guiHeight
            );
            if (handCannonPlacement != null) {
                return handCannonPlacement.anchor();
            }

            Vec3 authoredDirection = visualEnd.subtract(payload.start());
            Vec3 direction = payload.effect() != WeaponFxPayload.FxType.CHARGE
                    && (source != minecraft.player || payload.effect() != WeaponFxPayload.FxType.BEAM)
                ? (authoredDirection.lengthSqr() < 1.0E-7 ? living.getViewVector(partialTick).normalize() : authoredDirection.normalize())
                : living.getViewVector(partialTick).normalize();
            if (source == minecraft.player && minecraft.options.getCameraType().isFirstPerson()) {
                Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
                double side = payload.rightArm() ? 1.0 : -1.0;
                if (payload.effect() == WeaponFxPayload.FxType.BEAM) {
                    return eye.add(direction.scale(0.7)).add(camera.right.scale(side * 0.245)).add(camera.up.scale(-0.12));
                }

                return switch (payload.ability()) {
                    case REPULSOR_BLAST, HAND_CANNON, POWER_PUNCH, CONCUSSION_GRENADE, EMP_GRENADE, GROUND_SLAM -> eye.add(direction.scale(0.7))
                        .add(camera.right.scale(side * 0.245))
                        .add(camera.up.scale(-0.12));
                    case UNIBEAM -> eye.add(direction.scale(0.54)).add(camera.up.scale(-0.48));
                    default -> eye.add(direction.scale(0.46)).add(camera.right.scale(side * 0.36)).add(camera.up.scale(-0.16));
                };
            } else {
                if (payload.effect() == WeaponFxPayload.FxType.BEAM) {
                    return SuitWeaponOrigin.worldPalm(living, payload.rightArm(), direction, partialTick);
                }

                return switch (payload.ability()) {
                    case REPULSOR_BLAST, HAND_CANNON, POWER_PUNCH, CONCUSSION_GRENADE, EMP_GRENADE, GROUND_SLAM -> SuitWeaponOrigin.worldPalm(
                        living, payload.rightArm(), direction, partialTick
                    );
                    case UNIBEAM -> SuitWeaponOrigin.worldArcReactor(living, direction, partialTick);
                    default -> SuitWeaponOrigin.worldShoulder(living, payload.rightArm(), direction, partialTick);
                };
            }
        } else {
            return payload.start();
        }
    }

    private static FirstPersonWeaponPlacement.Placement firstPersonHandCannonPlacement(
        Minecraft minecraft, WeaponFxPayload payload, Vec3 cameraPosition, WeaponFxRenderer.CameraBasis camera, Matrix4f projection, int guiHeight
    ) {
        return payload.ability() == SuitWeaponAbility.HAND_CANNON && minecraft.player != null && payload.sourceEntityId() == minecraft.player.getId()
            ? firstPersonHandCannonPlacement(minecraft, payload.rightArm(), cameraPosition, camera, projection, guiHeight)
            : null;
    }

    private static FirstPersonWeaponPlacement.Placement firstPersonHandCannonPlacement(
        Minecraft minecraft, boolean rightArm, Vec3 cameraPosition, WeaponFxRenderer.CameraBasis camera, Matrix4f projection, int guiHeight
    ) {
        if (minecraft.player != null && minecraft.options.getCameraType().isFirstPerson()) {
            try {
                return FirstPersonWeaponPlacement.resolve(
                    cameraPosition, camera.right, camera.up, camera.forward, rightArm, projection.m00(), projection.m11(), guiHeight
                );
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        } else {
            return null;
        }
    }

    private static Vec3 interpolatedPosition(Entity entity, float partialTick) {
        return new Vec3(
            Mth.lerp(partialTick, entity.xo, entity.getX()), Mth.lerp(partialTick, entity.yo, entity.getY()), Mth.lerp(partialTick, entity.zo, entity.getZ())
        );
    }

    private static int addRibbon(
        BufferBuilder builder,
        boolean custom,
        Vec3 start,
        Vec3 middle,
        Vec3 end,
        WeaponFxRenderer.CameraBasis camera,
        double width,
        int profile,
        int age,
        int seed,
        int alpha
    ) {
        return addRibbonSegment(builder, custom, start, middle, camera, width * 0.72, width, profile, age, seed, alpha, 0.0, 0.5)
            + addRibbonSegment(builder, custom, middle, end, camera, width, width * 0.16, profile, age, seed ^ 43, alpha, 0.5, 1.0);
    }

    private static int addRibbonSegment(
        BufferBuilder builder,
        boolean custom,
        Vec3 start,
        Vec3 end,
        WeaponFxRenderer.CameraBasis camera,
        double startWidth,
        double endWidth,
        int profile,
        int age,
        int seed,
        int alpha,
        double u0,
        double u1
    ) {
        Vec3 segment = end.subtract(start);
        if (segment.lengthSqr() < 1.0E-7) {
            return 0;
        }

        Vec3 side = segment.normalize().cross(camera.forward);
        if (side.lengthSqr() < 1.0E-7) {
            side = camera.right;
        } else {
            side = side.normalize();
        }

        Vec3 startOffset = side.scale(startWidth);
        Vec3 endOffset = side.scale(endWidth);
        vertex(builder, custom, start.subtract(startOffset), u0, 0.0, profile, age, seed, alpha);
        vertex(builder, custom, start.add(startOffset), u0, 1.0, profile, age, seed, alpha);
        vertex(builder, custom, end.add(endOffset), u1, 1.0, profile, age, seed, alpha);
        vertex(builder, custom, end.subtract(endOffset), u1, 0.0, profile, age, seed, alpha);
        return 1;
    }

    private static int addTube(
        BufferBuilder builder, boolean custom, Vec3 start, Vec3 end, double radius, int sides, int segments, int profile, int age, int seed, int alpha
    ) {
        Vec3 delta = end.subtract(start);
        if (delta.lengthSqr() < 1.0E-7) {
            return 0;
        }

        Vec3 direction = delta.normalize();
        WeaponFxRenderer.Basis basis = basis(direction);
        int quads = 0;

        for (int segment = 0; segment < segments; segment++) {
            double p0 = (double)segment / segments;
            double p1 = (segment + 1.0) / segments;
            Vec3 c0 = start.add(delta.scale(p0));
            Vec3 c1 = start.add(delta.scale(p1));
            double pulse0 = radius * (0.82 + 0.18 * Math.sin(p0 * Math.PI));
            double pulse1 = radius * (0.82 + 0.18 * Math.sin(p1 * Math.PI));

            for (int side = 0; side < sides; side++) {
                double a0 = (Math.PI * 2) * side / sides;
                double a1 = (Math.PI * 2) * (side + 1.0) / sides;
                Vec3 v00 = c0.add(basis.radial(a0).scale(pulse0));
                Vec3 v01 = c0.add(basis.radial(a1).scale(pulse0));
                Vec3 v11 = c1.add(basis.radial(a1).scale(pulse1));
                Vec3 v10 = c1.add(basis.radial(a0).scale(pulse1));
                vertex(builder, custom, v00, p0, (double)side / sides, profile, age, seed, alpha);
                vertex(builder, custom, v01, p0, (side + 1.0) / sides, profile, age, seed, alpha);
                vertex(builder, custom, v11, p1, (side + 1.0) / sides, profile, age, seed, alpha);
                vertex(builder, custom, v10, p1, (double)side / sides, profile, age, seed, alpha);
                quads++;
            }
        }

        return quads;
    }

    private static int addTravelingRings(
        BufferBuilder builder, boolean custom, Vec3 start, Vec3 end, double radius, int ringCount, int profile, int age, int seed, int alpha, double phase
    ) {
        Vec3 delta = end.subtract(start);
        if (delta.lengthSqr() < 1.0E-7) {
            return 0;
        }

        Vec3 direction = delta.normalize();
        WeaponFxRenderer.Basis basis = basis(direction);
        int quads = 0;

        for (int ring = 0; ring < ringCount; ring++) {
            double progress = positiveModulo((double)ring / ringCount + phase, 1.0);
            Vec3 center = start.add(delta.scale(progress));
            quads += addRing(builder, custom, center, basis, radius * 0.82, radius, 12, profile, age, seed + ring * 17, alpha);
        }

        return quads;
    }

    private static int addRing(
        BufferBuilder builder,
        boolean custom,
        Vec3 center,
        WeaponFxRenderer.Basis basis,
        double innerRadius,
        double outerRadius,
        int segments,
        int profile,
        int age,
        int seed,
        int alpha
    ) {
        for (int segment = 0; segment < segments; segment++) {
            double a0 = (Math.PI * 2) * segment / segments;
            double a1 = (Math.PI * 2) * (segment + 1.0) / segments;
            vertex(builder, custom, center.add(basis.radial(a0).scale(innerRadius)), 0.0, (double)segment / segments, profile, age, seed, alpha);
            vertex(builder, custom, center.add(basis.radial(a0).scale(outerRadius)), 1.0, (double)segment / segments, profile, age, seed, alpha);
            vertex(builder, custom, center.add(basis.radial(a1).scale(outerRadius)), 1.0, (segment + 1.0) / segments, profile, age, seed, alpha);
            vertex(builder, custom, center.add(basis.radial(a1).scale(innerRadius)), 0.0, (segment + 1.0) / segments, profile, age, seed, alpha);
        }

        return segments;
    }

    private static int addFlare(
        BufferBuilder builder, boolean custom, Vec3 center, WeaponFxRenderer.CameraBasis camera, double radius, int profile, int age, int seed, int alpha
    ) {
        Vec3 right = camera.right.scale(radius);
        Vec3 up = camera.up.scale(radius);
        vertex(builder, custom, center.subtract(right).subtract(up), 0.0, 0.0, profile, age, seed, alpha);
        vertex(builder, custom, center.add(right).subtract(up), 1.0, 0.0, profile, age, seed, alpha);
        vertex(builder, custom, center.add(right).add(up), 1.0, 1.0, profile, age, seed, alpha);
        vertex(builder, custom, center.subtract(right).add(up), 0.0, 1.0, profile, age, seed, alpha);
        return 1;
    }

    private static int addTrail(
        BufferBuilder builder,
        boolean custom,
        ArrayDeque<WeaponFxRenderer.TrailPoint> points,
        Vec3 cameraPosition,
        WeaponFxRenderer.CameraBasis camera,
        int seed,
        double width,
        int profile
    ) {
        if (points.size() < 2) {
            return 0;
        }

        WeaponFxRenderer.TrailPoint[] samples = points.toArray(WeaponFxRenderer.TrailPoint[]::new);
        int quads = 0;

        for (int index = 1; index < samples.length; index++) {
            Vec3 worldStart = samples[index - 1].position;
            Vec3 worldEnd = samples[index].position;
            Vec3 segment = worldEnd.subtract(worldStart);
            if (!(segment.lengthSqr() < 1.0E-7)) {
                Vec3 view = worldStart.subtract(cameraPosition);
                Vec3 side = segment.normalize().cross(view.normalize());
                if (side.lengthSqr() < 1.0E-7) {
                    side = camera.right;
                } else {
                    side = side.normalize();
                }

                double p0 = (index - 1.0) / (samples.length - 1.0);
                double p1 = (double)index / (samples.length - 1);
                double w0 = width * (0.18 + p0 * 0.82);
                double w1 = width * (0.18 + p1 * 0.82);
                Vec3 start = worldStart.subtract(cameraPosition);
                Vec3 end = worldEnd.subtract(cameraPosition);
                vertex(builder, custom, start.subtract(side.scale(w0)), p0, 0.0, profile, 96, seed, 155);
                vertex(builder, custom, start.add(side.scale(w0)), p0, 1.0, profile, 96, seed, 155);
                vertex(builder, custom, end.add(side.scale(w1)), p1, 1.0, profile, 48, seed, 235);
                vertex(builder, custom, end.subtract(side.scale(w1)), p1, 0.0, profile, 48, seed, 235);
                quads++;
            }
        }

        return quads;
    }

    private static void vertex(BufferBuilder builder, boolean custom, Vec3 position, double u, double v, int profile, int age, int seed, int alpha) {
        VertexConsumer vertex = builder.addVertex((float)position.x, (float)position.y, (float)position.z);
        if (custom) {
            vertex.setUv((float)u, (float)v).setColor(profile & 0xFF, age & 0xFF, seed & 0xFF, Mth.clamp(alpha, 0, 255));
        } else {
            WeaponFxRenderer.FallbackColor color = fallbackColor(profile);
            vertex.setColor(color.red, color.green, color.blue, Mth.clamp(alpha, 0, 255));
        }
    }

    private static WeaponFxRenderer.FallbackColor fallbackColor(int profile) {
        if (profile == 232) {
            return new WeaponFxRenderer.FallbackColor(126, 244, 255);
        } else if (profile >= 220) {
            return profile == 220
                ? new WeaponFxRenderer.FallbackColor(160, 168, 178)
                : (profile == 248 ? new WeaponFxRenderer.FallbackColor(105, 238, 255) : new WeaponFxRenderer.FallbackColor(255, 205, 95));
        } else if (profile >= 194) {
            return new WeaponFxRenderer.FallbackColor(255, 132, 38);
        } else if (profile >= 122) {
            return new WeaponFxRenderer.FallbackColor(255, 176, 54);
        } else {
            return profile >= 67 ? new WeaponFxRenderer.FallbackColor(105, 238, 255) : new WeaponFxRenderer.FallbackColor(74, 220, 255);
        }
    }

    private static WeaponFxRenderer.Basis basis(Vec3 direction) {
        Vec3 reference = Math.abs(direction.y) > 0.92 ? new Vec3(1.0, 0.0, 0.0) : WORLD_UP;
        Vec3 first = direction.cross(reference).normalize();
        Vec3 second = direction.cross(first).normalize();
        return new WeaponFxRenderer.Basis(first, second);
    }

    private static WeaponFxRenderer.CameraBasis cameraBasis(Camera camera) {
        Vec3 forward = Vec3.directionFromRotation(camera.getXRot(), camera.getYRot()).normalize();
        Vec3 right = forward.cross(WORLD_UP);
        if (right.lengthSqr() < 1.0E-7) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }

        return new WeaponFxRenderer.CameraBasis(right, right.cross(forward).normalize(), forward);
    }

    private static double positiveModulo(double value, double modulus) {
        double result = value % modulus;
        return result < 0.0 ? result + modulus : result;
    }

    private static Vec3 deterministicDirection(int seed, int index) {
        double y = randomUnit(seed, index, 0) * 2.0 - 1.0;
        double angle = randomUnit(seed, index, 1) * Math.PI * 2.0;
        double horizontal = Math.sqrt(Math.max(0.0, 1.0 - y * y));
        return new Vec3(Math.cos(angle) * horizontal, y, Math.sin(angle) * horizontal);
    }

    private static double randomUnit(int seed, int index, int lane) {
        long value = (long)seed << 32 ^ index * -7046029254386353131L ^ lane * -3335678366873096957L;
        long mixed = mix64(value);
        return (mixed >>> 11) * 1.1102230246251565E-16;
    }

    private static long mix64(long value) {
        value = (value ^ value >>> 30) * -4658895280553007687L;
        value = (value ^ value >>> 27) * -7723592293110705685L;
        return value ^ value >>> 31;
    }

    private record Basis(Vec3 first, Vec3 second) {
        private Vec3 radial(double angle) {
            return this.first.scale(Math.cos(angle)).add(this.second.scale(Math.sin(angle)));
        }
    }

    private record CameraBasis(Vec3 right, Vec3 up, Vec3 forward) {
    }

    private record FallbackColor(int red, int green, int blue) {
    }

    private static final class TrailHistory {
        private final ArrayDeque<WeaponFxRenderer.TrailPoint> points = new ArrayDeque<>();
        private double lastSeen;
        private boolean launchResolved;
        private Vec3 launchAnchor;

        private void add(Vec3 position, double now) {
            this.lastSeen = now;
            WeaponFxRenderer.TrailPoint last = this.points.peekLast();
            if (last == null || last.position.distanceToSqr(position) > 0.0025) {
                this.points.addLast(new WeaponFxRenderer.TrailPoint(position, now));
            }

            while (this.points.size() > 16) {
                this.points.removeFirst();
            }

            while (!this.points.isEmpty() && this.points.peekFirst().time < now - 12.0) {
                this.points.removeFirst();
            }
        }
    }

    private record TrailPoint(Vec3 position, double time) {
    }
}
