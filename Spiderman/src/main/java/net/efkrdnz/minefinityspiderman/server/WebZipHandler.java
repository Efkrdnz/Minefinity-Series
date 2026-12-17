package net.efkrdnz.minefinityspiderman.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.efkrdnz.minefinityspiderman.animation.SpidermanSwingAnimator;
import net.efkrdnz.minefinityspiderman.animation.SwingFlip;
import net.efkrdnz.minefinityspiderman.network.WebStrandPayload;
import net.efkrdnz.minefinityspiderman.network.WebZipPayload;
import net.efkrdnz.minefinityspiderman.webshooter.WebShooterArm;
import net.efkrdnz.minefinityspiderman.zip.WebZipPhase;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class WebZipHandler {
    private static final double MAX_RANGE = 68.0;
    private static final double SNAP_RADIUS = 3.0;
    private static final double SNAP_STEP = 2.0;
    private static final double ZIP_WEB_RADIUS = 1.1;
    private static final double MIN_DISTANCE = 4.0;
    private static final double ZIP_SPEED = 1.35;
    private static final double ARRIVE_DISTANCE = 1.7;
    private static final int TRAVEL_MAX_TICKS = 60;
    private static final int STALL_TICKS = 6;
    private static final double STALL_PROGRESS = 0.05;
    private static final int LATCH_TICKS = 10;
    private static final double LAUNCH_KEEP = 1.0;
    private static final double LAUNCH_BOOST = 0.75;
    private static final double LAUNCH_LIFT = 0.3;
    private static final double LAUNCH_MAX = 2.35;
    private static final int LAUNCH_LINEAR_TICKS = 6;
    private static final double LAUNCH_DECAY = 0.98;
    private static final int COOLDOWN_TICKS = 8;
    private static final Map<UUID, WebZipHandler.ZipState> STATES = new HashMap<>();

    private WebZipHandler() {
    }

    public static boolean isZipping(ServerPlayer player) {
        WebZipHandler.ZipState state = STATES.get(player.getUUID());
        return state != null && state.phase != WebZipPhase.NONE;
    }

    public static void start(ServerPlayer player) {
        if (WebShooterAccess.canSwing(player) && player.level() instanceof ServerLevel level) {
            WebZipHandler.ZipState state = STATES.computeIfAbsent(player.getUUID(), ignored -> new WebZipHandler.ZipState(level.dimension()));
            if (state.phase == WebZipPhase.NONE && state.cooldownTicks <= 0) {
                if (WebSwingHandler.isSwinging(player)) {
                    WebSwingHandler.releaseQuiet(player);
                }

                WebZipHandler.Anchor anchor = findAnchor(level, player);
                if (anchor == null) {
                    WebSwingHandler.renderBrokenWeb(level, player, player.getEyePosition().add(player.getLookAngle().scale(68.0)));
                    state.cooldownTicks = 5;
                } else {
                    state.phase = WebZipPhase.TRAVEL;
                    state.dimension = level.dimension();
                    state.anchor = anchor.point();
                    state.face = anchor.face();
                    state.ticks = 0;
                    state.stalledTicks = 0;
                    state.lastDistance = Double.MAX_VALUE;
                    state.arm = WebSwingHandler.swingArm(player, anchor.point());
                    state.inverted = SpidermanSwingAnimator.isInverted(player);
                    SpidermanSwingAnimator.playSwing(player, state.arm, state.inverted);
                    syncStrand(player, state, true);
                    syncPhase(player, state);
                }
            }
        }
    }

    private static WebZipHandler.Anchor findAnchor(ServerLevel level, ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(68.0));
        BlockHitResult direct = level.clip(new ClipContext(eye, end, Block.COLLIDER, Fluid.NONE, player));
        if (direct.getType() == Type.BLOCK && direct.getLocation().distanceTo(eye) >= 4.0) {
            return new WebZipHandler.Anchor(direct.getLocation(), direct.getDirection());
        }

        Vec3 assisted = WebAimAssist.findAnchor(level, player, 68.0, 1.1, 3.0, 2.0, 4.0);
        if (assisted == null) {
            return null;
        }

        BlockHitResult toward = level.clip(new ClipContext(eye, assisted, Block.COLLIDER, Fluid.NONE, player));
        return new WebZipHandler.Anchor(assisted, toward.getType() == Type.BLOCK ? toward.getDirection() : null);
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            UUID var6 = player.getUUID();
            WebZipHandler.ZipState state = STATES.get(var6);
            if (state != null) {
                if (state.cooldownTicks > 0) {
                    state.cooldownTicks--;
                }

                if (state.phase != WebZipPhase.NONE) {
                    if (WebShooterAccess.canSwing(player) && player.level() instanceof ServerLevel level && level.dimension().equals(state.dimension)) {
                        switch (state.phase) {
                            case TRAVEL:
                                tickTravel(player, state);
                                break;
                            case LATCH:
                                tickLatch(player, state);
                                break;
                            case LAUNCH:
                                tickLaunch(player, state);
                            case NONE:
                        }
                    } else {
                        end(player, state);
                    }
                }

                if (state.phase == WebZipPhase.NONE && state.cooldownTicks <= 0) {
                    STATES.remove(var6, state);
                }
            }
        }
    }

    private static void tickTravel(ServerPlayer player, WebZipHandler.ZipState state) {
        Vec3 chest = player.position().add(0.0, player.getBbHeight() * 0.6, 0.0);
        Vec3 toAnchor = state.anchor.subtract(chest);
        double distance = toAnchor.length();
        if (distance <= 1.7) {
            arrive(player, state);
        } else {
            if (distance > state.lastDistance - 0.05) {
                if (++state.stalledTicks > 6) {
                    end(player, state);
                    return;
                }
            } else {
                state.stalledTicks = 0;
            }

            state.lastDistance = distance;
            player.setDeltaMovement(toAnchor.scale(1.35 / distance));
            player.hurtMarked = true;
            player.fallDistance = 0.0F;
            if (++state.ticks > 60) {
                end(player, state);
            } else {
                syncStrand(player, state, true);
            }
        }
    }

    private static void arrive(ServerPlayer player, WebZipHandler.ZipState state) {
        boolean latches = state.face != null && state.face != Direction.UP;
        if (!latches) {
            end(player, state);
        } else {
            state.phase = WebZipPhase.LATCH;
            state.ticks = 0;
            state.bankedSpeed = 1.35;
            SpidermanSwingAnimator.stop(player);
            stickToSurface(player, state);
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
            player.fallDistance = 0.0F;
            syncStrand(player, state, true);
            syncPhase(player, state);
        }
    }

    private static void stickToSurface(ServerPlayer player, WebZipHandler.ZipState state) {
        Direction face = state.face;
        double offset = player.getBbWidth() * 0.5 + 0.02;
        Vec3 target = state.anchor.add(face.getStepX() * offset, face.getStepY() * offset, face.getStepZ() * offset);
        double feetY = face == Direction.DOWN ? target.y - player.getBbHeight() : target.y - player.getBbHeight() * 0.6;
        player.connection.teleport(target.x, feetY, target.z, player.getYRot(), player.getXRot());
    }

    private static void tickLatch(ServerPlayer player, WebZipHandler.ZipState state) {
        double gravity = player.getAttributeValue(Attributes.GRAVITY);
        player.setDeltaMovement(0.0, gravity, 0.0);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        syncStrand(player, state, true);
        if (++state.ticks >= 10) {
            launch(player, state);
        }
    }

    private static void launch(ServerPlayer player, WebZipHandler.ZipState state) {
        Vec3 look = player.getLookAngle();
        if (look.lengthSqr() < 1.0E-4) {
            look = state.face == null ? new Vec3(0.0, 1.0, 0.0) : new Vec3(state.face.getStepX(), state.face.getStepY(), state.face.getStepZ());
        }

        double speed = Math.min(2.35, state.bankedSpeed * 1.0 + 0.75);
        Vec3 launch = look.normalize().scale(speed).add(0.0, 0.3, 0.0);
        player.setDeltaMovement(launch);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        state.phase = WebZipPhase.LAUNCH;
        state.ticks = 0;
        state.launchVelocity = launch;
        syncStrand(player, state, false);
        syncPhase(player, state);
        SpidermanSwingAnimator.playLaunchSpin(player, state.arm, SwingFlip.BULLET);
    }

    private static void tickLaunch(ServerPlayer player, WebZipHandler.ZipState state) {
        if (++state.ticks > 6) {
            end(player, state);
        } else {
            state.launchVelocity = state.launchVelocity.scale(0.98);
            player.setDeltaMovement(state.launchVelocity);
            player.hurtMarked = true;
            player.fallDistance = 0.0F;
        }
    }

    private static void end(ServerPlayer player, WebZipHandler.ZipState state) {
        boolean wasTravelling = state.phase == WebZipPhase.TRAVEL || state.phase == WebZipPhase.LATCH;
        state.phase = WebZipPhase.NONE;
        state.cooldownTicks = Math.max(state.cooldownTicks, 8);
        state.launchVelocity = Vec3.ZERO;
        if (wasTravelling) {
            SpidermanSwingAnimator.stop(player);
        }

        syncStrand(player, state, false);
        syncPhase(player, state);
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            STATES.remove(player.getUUID());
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

    private static void syncStrand(ServerPlayer player, WebZipHandler.ZipState state, boolean active) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
            player, new WebStrandPayload(player.getId(), active, state.arm, state.inverted, state.anchor.x, state.anchor.y, state.anchor.z)
        );
    }

    private static void syncPhase(ServerPlayer player, WebZipHandler.ZipState state) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new WebZipPayload(player.getId(), state.phase, state.face));
    }

    private record Anchor(Vec3 point, Direction face) {
    }

    private static final class ZipState {
        private WebZipPhase phase = WebZipPhase.NONE;
        private ResourceKey<Level> dimension;
        private Vec3 anchor = Vec3.ZERO;
        private Direction face;
        private int ticks;
        private int stalledTicks;
        private double lastDistance = Double.MAX_VALUE;
        private int cooldownTicks;
        private double bankedSpeed;
        private Vec3 launchVelocity = Vec3.ZERO;
        private WebShooterArm arm = WebShooterArm.RIGHT;
        private boolean inverted;

        private ZipState(ResourceKey<Level> dimension) {
            this.dimension = dimension;
        }
    }
}
