package net.efkrdnz.minefinityspiderman.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.efkrdnz.minefinityspiderman.animation.SpidermanSwingAnimator;
import net.efkrdnz.minefinityspiderman.animation.SwingFlip;
import net.efkrdnz.minefinityspiderman.network.WebStretchPayload;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitAccess;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class WebStretchHandler {
    private static final double RANGE = 40.0;
    private static final double WEB_HIT_RADIUS = 1.1;
    private static final double SNAP_RADIUS = 1.6;
    private static final double SNAP_STEP = 1.5;
    private static final double MIN_ANCHOR_DISTANCE = 2.0;
    public static final double MAX_STRETCH = 20.0;
    private static final double BREAK_STRETCH = 28.0;
    private static final double RESIST_PER_BLOCK = 0.005;
    private static final double MAX_RESIST = 0.085;
    private static final double BASE_LAUNCH_SPEED = 1.5;
    private static final double LAUNCH_PER_ENERGY = 0.22;
    private static final double MAX_LAUNCH_SPEED = 6.0;
    private static final int LINEAR_LAUNCH_TICKS = 12;
    private static final int RELEASE_WINDOW_TICKS = 5;
    private static final double LOOK_BIAS = 0.22;
    private static final Map<UUID, WebStretchHandler.StretchState> STATES = new HashMap<>();

    private WebStretchHandler() {
    }

    public static boolean anchor(ServerPlayer player, WebShooterArm arm) {
        if (player.level() instanceof ServerLevel level) {
            Vec3 anchor = WebAimAssist.findAnchor(level, player, 40.0, 1.1, 1.6, 1.5, 2.0);
            if (anchor == null) {
                return false;
            }

            WebStretchHandler.StretchState state = STATES.computeIfAbsent(player.getUUID(), ignored -> new WebStretchHandler.StretchState());
            WebStretchHandler.ArmStretch limb = state.arm(arm);
            limb.anchor = anchor;
            limb.restLength = player.position().distanceTo(anchor);
            limb.active = true;
            limb.released = false;
            limb.storedEnergy = 0.0;
            limb.releaseDirection = null;
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.5F, 1.2F);
            sync(player, arm, limb);
            return true;
        } else {
            return false;
        }
    }

    public static boolean release(ServerPlayer player, WebShooterArm arm) {
        WebStretchHandler.StretchState state = STATES.get(player.getUUID());
        if (state == null) {
            return false;
        }

        WebStretchHandler.ArmStretch limb = state.arm(arm);
        if (!limb.active) {
            return false;
        }

        limb.snapshot(player);
        limb.active = false;
        limb.released = true;
        sync(player, arm, limb);
        WebStretchHandler.ArmStretch other = state.arm(arm.opposite());
        if (other.active) {
            if (state.releaseWindowStart < 0) {
                state.releaseWindowStart = player.tickCount;
            }

            return true;
        } else {
            launch(player, state);
            return true;
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WebStretchHandler.StretchState state = STATES.get(player.getUUID());
            if (state != null) {
                if (!SpidermanSuitAccess.canUseWebShooters(player)) {
                    clear(player);
                } else {
                    if (state.launchTicks > 0) {
                        if (!player.horizontalCollision && !player.verticalCollision) {
                            state.launchTicks--;
                            player.setDeltaMovement(state.launchVelocity);
                            player.hasImpulse = true;
                            player.hurtMarked = true;
                            player.fallDistance = 0.0F;
                            if (state.launchTicks <= 0) {
                                state.launchVelocity = null;
                            }
                        } else {
                            state.launchTicks = 0;
                            state.launchVelocity = null;
                        }
                    }

                    for (WebShooterArm arm : WebShooterArm.values()) {
                        tickArm(player, arm, state.arm(arm));
                    }

                    if (state.releaseWindowStart >= 0 && player.tickCount - state.releaseWindowStart >= 5) {
                        launch(player, state);
                    }

                    if (state.isIdle()) {
                        STATES.remove(player.getUUID(), state);
                    }
                }
            }
        }
    }

    private static void tickArm(ServerPlayer player, WebShooterArm arm, WebStretchHandler.ArmStretch limb) {
        if (limb.active) {
            Vec3 toAnchor = limb.anchor.subtract(player.position());
            double distance = toAnchor.length();
            double stretch = distance - limb.restLength;
            if (stretch > 28.0 || distance < 1.0E-4) {
                limb.reset();
                sync(player, arm, limb);
            } else if (!(stretch <= 0.0)) {
                double resist = Math.min(0.085, stretch * 0.005);
                player.setDeltaMovement(player.getDeltaMovement().add(toAnchor.scale(1.0 / distance).scale(resist)));
                player.hurtMarked = true;
            }
        }
    }

    private static void launch(ServerPlayer player, WebStretchHandler.StretchState state) {
        double totalEnergy = 0.0;
        Vec3 heading = Vec3.ZERO;
        WebShooterArm spinArm = WebShooterArm.RIGHT;
        double strongest = 0.0;

        for (WebShooterArm arm : WebShooterArm.values()) {
            WebStretchHandler.ArmStretch limb = state.arm(arm);
            if (limb.released && limb.releaseDirection != null && limb.storedEnergy > 0.0) {
                totalEnergy += limb.storedEnergy;
                heading = heading.add(limb.releaseDirection);
                if (limb.storedEnergy > strongest) {
                    strongest = limb.storedEnergy;
                    spinArm = arm;
                }
            }
        }

        WallMovementHandler.forceDetach(player);
        state.releaseWindowStart = -1;

        for (WebShooterArm arm : WebShooterArm.values()) {
            WebStretchHandler.ArmStretch limb = state.arm(arm);
            if (limb.released) {
                limb.reset();
                sync(player, arm, limb);
            }
        }

        if (!(totalEnergy <= 0.0)) {
            Vec3 direction = heading.lengthSqr() < 1.0E-4 ? player.getLookAngle() : heading.normalize();
            Vec3 look = player.getLookAngle();
            direction = direction.scale(0.78).add(look.scale(0.22));
            if (!(direction.lengthSqr() < 1.0E-6)) {
                direction = direction.normalize();
                double speed = Math.min(6.0, 1.5 + totalEnergy * 0.22);
                Vec3 velocity = direction.scale(speed);
                state.launchVelocity = velocity;
                state.launchTicks = 12;
                player.setDeltaMovement(velocity);
                player.hasImpulse = true;
                player.hurtMarked = true;
                player.fallDistance = 0.0F;
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.9F, 0.7F);
                SpidermanSwingAnimator.playLaunchSpin(player, spinArm, SwingFlip.BULLET);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            STATES.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        STATES.clear();
    }

    private static void clear(ServerPlayer player) {
        WebStretchHandler.StretchState state = STATES.remove(player.getUUID());
        if (state != null) {
            for (WebShooterArm arm : WebShooterArm.values()) {
                if (state.arm(arm).active || state.arm(arm).released) {
                    sync(player, arm, new WebStretchHandler.ArmStretch());
                }
            }
        }
    }

    private static void sync(ServerPlayer player, WebShooterArm arm, WebStretchHandler.ArmStretch limb) {
        WebStretchPayload payload = limb.active
            ? new WebStretchPayload(player.getId(), arm, true, limb.anchor.x, limb.anchor.y, limb.anchor.z, limb.restLength)
            : WebStretchPayload.cleared(player.getId(), arm);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, payload);
    }

    private static final class ArmStretch {
        private Vec3 anchor;
        private double restLength;
        private boolean active;
        private boolean released;
        private double storedEnergy;
        private Vec3 releaseDirection;

        private void snapshot(ServerPlayer player) {
            Vec3 toAnchor = this.anchor.subtract(player.position());
            double distance = toAnchor.length();
            this.storedEnergy = Math.clamp(distance - this.restLength, 0.0, 20.0);
            this.releaseDirection = distance < 1.0E-4 ? null : toAnchor.scale(1.0 / distance);
        }

        private void reset() {
            this.anchor = null;
            this.restLength = 0.0;
            this.active = false;
            this.released = false;
            this.storedEnergy = 0.0;
            this.releaseDirection = null;
        }
    }

    private static final class StretchState {
        private final WebStretchHandler.ArmStretch left = new WebStretchHandler.ArmStretch();
        private final WebStretchHandler.ArmStretch right = new WebStretchHandler.ArmStretch();
        private int releaseWindowStart = -1;
        private Vec3 launchVelocity;
        private int launchTicks;

        private WebStretchHandler.ArmStretch arm(WebShooterArm arm) {
            return arm == WebShooterArm.RIGHT ? this.right : this.left;
        }

        private boolean isIdle() {
            return !this.left.active
                && !this.right.active
                && !this.left.released
                && !this.right.released
                && this.releaseWindowStart < 0
                && this.launchTicks <= 0;
        }
    }
}
