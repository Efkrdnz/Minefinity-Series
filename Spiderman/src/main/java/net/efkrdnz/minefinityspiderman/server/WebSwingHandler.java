package net.efkrdnz.minefinityspiderman.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.efkrdnz.minefinityspiderman.animation.SpidermanSwingAnimator;
import net.efkrdnz.minefinityspiderman.animation.SwingFlip;
import net.efkrdnz.minefinityspiderman.network.WebStrandPayload;
import net.efkrdnz.minefinityspiderman.network.WebSwingPayload;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class WebSwingHandler {
    private static final double MAX_RANGE = 68.0;
    private static final double MIN_ROPE = 5.0;
    private static final double MAX_ROPE = 24.0;
    private static final double SNAP_RADIUS = 4.25;
    private static final double SWING_WEB_RADIUS = 1.1;
    private static final double SNAP_STEP = 2.0;
    private static final double MIN_TENSION_DISTANCE = 0.5;
    private static final int BULLET_TICKS = 10;
    private static final double FORWARD_PUMP = 0.075;
    private static final double LATERAL_PUMP = 0.085;
    private static final double LATERAL_MIN = 0.35;
    private static final double MIN_PULL = 0.12;
    private static final double SIDE_PULL_RELIEF = 0.85;
    private static final double PAY_OUT_RATE = 0.55;
    private static final double CARVE_ARC = 1.2;
    private static final Map<UUID, WebSwingHandler.SwingState> STATES = new HashMap<>();

    private WebSwingHandler() {
    }

    public static void handleWebSwing(WebSwingPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                handleAction(player, payload.action());
            }
        });
    }

    public static boolean isSwinging(ServerPlayer player) {
        WebSwingHandler.SwingState state = STATES.get(player.getUUID());
        return state != null && state.active;
    }

    public static void releaseQuiet(ServerPlayer player) {
        WebSwingHandler.SwingState state = STATES.get(player.getUUID());
        if (state != null && state.active) {
            SpidermanSwingAnimator.stop(player);
            state.active = false;
            state.cooldownTicks = Math.max(state.cooldownTicks, 6);
            syncWeb(player, false, Vec3.ZERO);
        }
    }

    public static void handleAction(ServerPlayer player, WebSwingPayload.Action action) {
        switch (action) {
            case START:
                startSwing(player);
                break;
            case STOP:
            case BURST:
                releaseSwing(player, true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            UUID var4 = player.getUUID();
            WebSwingHandler.SwingState state = STATES.get(var4);
            if (state != null) {
                if (state.cooldownTicks > 0) {
                    state.cooldownTicks--;
                }

                if (state.active) {
                    tickSwing(player, state);
                }

                if (!state.active && state.cooldownTicks <= 0) {
                    STATES.remove(var4, state);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WebSwingHandler.SwingState state = STATES.remove(player.getUUID());
            if (state != null && state.active) {
                SpidermanSwingAnimator.stop(player);
                syncWeb(player, false, Vec3.ZERO);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(Clone event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            STATES.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        STATES.clear();
    }

    private static void startSwing(ServerPlayer player) {
        if (!WebShooterAccess.canSwing(player)) {
            syncWeb(player, false, Vec3.ZERO);
        } else if (player.level() instanceof ServerLevel level) {
            WebSwingHandler.SwingState state = STATES.computeIfAbsent(player.getUUID(), ignored -> new WebSwingHandler.SwingState(level.dimension()));
            if (!state.active && state.cooldownTicks <= 0) {
                Vec3 look = player.getLookAngle();
                Vec3 end = player.getEyePosition().add(look.scale(68.0));
                Vec3 anchor = findWebAnchor(level, player);
                if (anchor == null) {
                    renderBrokenWeb(level, player, end);
                    state.cooldownTicks = 5;
                    syncWeb(player, false, Vec3.ZERO);
                } else {
                    double ropeLength = Math.clamp(anchor.distanceTo(player.position().add(0.0, player.getBbHeight() * 0.5, 0.0)) * 0.82, 5.0, 24.0);
                    state.active = true;
                    state.dimension = level.dimension();
                    state.anchor = anchor;
                    state.ropeLength = ropeLength;
                    state.cooldownTicks = 5;
                    state.swingTicks = 0;
                    state.arcRadians = 0.0;
                    state.lastDirection = null;
                    state.arm = swingArm(player, anchor);
                    state.sideAnchor = sideAnchorFactor(anchor.subtract(player.position().add(0.0, player.getBbHeight() * 0.65, 0.0)));
                    state.inverted = SpidermanSwingAnimator.isInverted(player);
                    SpidermanSwingAnimator.playSwing(player, state.arm, state.inverted);
                    Vec3 launch = look.scale(0.45).add(0.0, 0.2, 0.0);
                    player.setDeltaMovement(player.getDeltaMovement().add(launch));
                    player.hurtMarked = true;
                    syncWeb(player, true, anchor);
                }
            }
        }
    }

    private static void tickSwing(ServerPlayer player, WebSwingHandler.SwingState state) {
        if (WebShooterAccess.canSwing(player) && player.level() instanceof ServerLevel level && level.dimension().equals(state.dimension)) {
            state.swingTicks++;
            state.trackArc(player.getDeltaMovement());
            Vec3 chest = player.position().add(0.0, player.getBbHeight() * 0.65, 0.0);
            Vec3 toAnchor = state.anchor.subtract(chest);
            double distance = toAnchor.length();
            if (distance < 0.5) {
                syncWeb(player, true, state.anchor);
            } else {
                Vec3 direction = toAnchor.normalize();
                Vec3 velocity = player.getDeltaMovement();
                if (distance > state.ropeLength) {
                    double inwardSpeed = velocity.dot(direction);
                    double receding = Math.max(0.0, -inwardSpeed);
                    if (receding > 0.0) {
                        state.ropeLength = Math.min(24.0, state.ropeLength + receding * state.sideAnchor * 0.55);
                    }

                    Vec3 tangent = velocity.subtract(direction.scale(inwardSpeed));
                    double tension = Math.min(0.44, (distance - state.ropeLength) * 0.1);
                    double preservedInward = Math.max(0.0, inwardSpeed) * 0.35;
                    double pull = 0.12 * (1.0 - state.sideAnchor * 0.85);
                    velocity = tangent.scale(1.01).add(direction.scale(Math.max(pull, tension + preservedInward)));
                } else {
                    velocity = velocity.add(direction.scale(0.055));
                }

                Vec3 look = player.getLookAngle();
                Vec3 forwardPump = new Vec3(look.x, 0.0, look.z);
                if (forwardPump.lengthSqr() > 0.001) {
                    velocity = velocity.add(forwardPump.normalize().scale(0.075 + 0.085 * state.sideAnchor));
                }

                velocity = velocity.add(0.0, -0.018, 0.0);
                double speed = velocity.length();
                if (speed > 2.15) {
                    velocity = velocity.scale(2.15 / speed);
                }

                player.setDeltaMovement(velocity);
                player.hurtMarked = true;
                player.fallDistance = 0.0F;
                syncWeb(player, true, state.anchor);
            }
        } else {
            releaseSwing(player, false);
        }
    }

    private static void releaseSwing(ServerPlayer player, boolean burst) {
        WebSwingHandler.SwingState state = STATES.get(player.getUUID());
        if (state != null && state.active) {
            Vec3 velocity = player.getDeltaMovement();
            if (burst) {
                Vec3 look = player.getLookAngle();
                if (look.lengthSqr() < 0.001) {
                    look = new Vec3(0.0, 0.0, 1.0);
                }

                Vec3 burstVelocity = velocity.scale(0.65).add(look.normalize().scale(1.35)).add(0.0, 0.16, 0.0);
                double speed = burstVelocity.length();
                if (speed > 2.35) {
                    burstVelocity = burstVelocity.scale(2.35 / speed);
                }

                player.setDeltaMovement(burstVelocity);
                player.hurtMarked = true;
            }

            if (burst) {
                SpidermanSwingAnimator.playFlip(player, state.arm, chooseFlip(player, state));
            } else {
                SpidermanSwingAnimator.stop(player);
            }

            player.fallDistance = 0.0F;
            state.active = false;
            state.cooldownTicks = Math.max(state.cooldownTicks, 8);
            syncWeb(player, false, Vec3.ZERO);
        }
    }

    private static double sideAnchorFactor(Vec3 toAnchor) {
        double length = toAnchor.length();
        if (length < 1.0E-4) {
            return 0.0;
        }

        double lateral = Math.sqrt(toAnchor.x * toAnchor.x + toAnchor.z * toAnchor.z) / length;
        return lateral <= 0.35 ? 0.0 : Math.min(1.0, (lateral - 0.35) / 0.65);
    }

    private static Vec3 findWebAnchor(ServerLevel level, ServerPlayer player) {
        return WebAimAssist.findAnchor(level, player, 68.0, 1.1, 4.25, 2.0, 4.0);
    }

    private static SwingFlip chooseFlip(ServerPlayer player, WebSwingHandler.SwingState state) {
        if (state.swingTicks <= 10) {
            return SwingFlip.BULLET;
        } else {
            Vec3 velocity = player.getDeltaMovement();
            double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
            if (velocity.y > horizontal * 0.55) {
                return SwingFlip.FRONT;
            } else {
                return state.arcRadians >= 1.2 ? SwingFlip.SIDE : SwingFlip.BACK;
            }
        }
    }

    static WebShooterArm swingArm(ServerPlayer player, Vec3 anchor) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        flat = flat.lengthSqr() < 0.001 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
        Vec3 right = new Vec3(-flat.z, 0.0, flat.x);
        Vec3 toAnchor = anchor.subtract(player.position());
        return new Vec3(toAnchor.x, 0.0, toAnchor.z).dot(right) < 0.0 ? WebShooterArm.LEFT : WebShooterArm.RIGHT;
    }

    static void renderBrokenWeb(ServerLevel level, ServerPlayer player, Vec3 end) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        if (flat.lengthSqr() < 0.001) {
            flat = new Vec3(0.0, 0.0, 1.0);
        }

        flat = flat.normalize();
        Vec3 right = new Vec3(-flat.z, 0.0, flat.x);
        Vec3 hand = player.getEyePosition().add(look.scale(0.64)).add(right.scale(0.3)).add(0.0, -0.3, 0.0);
        Vec3 strand = end.subtract(hand);

        for (int step = 0; step <= 10; step++) {
            Vec3 point = hand.add(strand.scale(step / 10.0));
            level.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 1, 0.01, 0.01, 0.01, 0.0);
        }

        Vec3 snap = hand.add(strand.scale(0.55));
        level.sendParticles(ParticleTypes.CLOUD, snap.x, snap.y, snap.z, 8, 0.18, 0.18, 0.18, 0.03);
    }

    private static void syncWeb(ServerPlayer player, boolean active, Vec3 anchor) {
        WebSwingHandler.SwingState state = STATES.get(player.getUUID());
        WebShooterArm arm = state == null ? WebShooterArm.RIGHT : state.arm;
        boolean inverted = state != null && state.inverted;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new WebStrandPayload(player.getId(), active, arm, inverted, anchor.x, anchor.y, anchor.z));
    }

    private static final class SwingState {
        private boolean active;
        private ResourceKey<Level> dimension;
        private Vec3 anchor = Vec3.ZERO;
        private double ropeLength;
        private int cooldownTicks;
        private WebShooterArm arm = WebShooterArm.RIGHT;
        private boolean inverted;
        private int swingTicks;
        private double sideAnchor;
        private double arcRadians;
        private Vec3 lastDirection;

        private SwingState(ResourceKey<Level> dimension) {
            this.dimension = dimension;
        }

        private void trackArc(Vec3 velocity) {
            Vec3 flat = new Vec3(velocity.x, 0.0, velocity.z);
            if (!(flat.lengthSqr() < 1.0E-4)) {
                Vec3 direction = flat.normalize();
                if (this.lastDirection != null) {
                    this.arcRadians += Math.acos(Math.clamp(this.lastDirection.dot(direction), -1.0, 1.0));
                }

                this.lastDirection = direction;
            }
        }
    }
}
