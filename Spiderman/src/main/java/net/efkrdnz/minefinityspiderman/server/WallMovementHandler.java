package net.efkrdnz.minefinityspiderman.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.efkrdnz.minefinityspiderman.network.WallActionPayload;
import net.efkrdnz.minefinityspiderman.network.WallStatePayload;
import net.efkrdnz.minefinityspiderman.network.WallStateUpdatePayload;
import net.efkrdnz.minefinityspiderman.registry.SpidermanSuits;
import net.efkrdnz.minefinityspiderman.suit.SpidermanSuitAccess;
import net.efkrdnz.minefinityspiderman.wall.WallMoveSnapshot;
import net.efkrdnz.minefinityspiderman.wall.WallMoveState;
import net.efkrdnz.minefinityspiderman.wall.WallMovementEngine;
import net.efkrdnz.minefinityspiderman.wall.WallSense;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = "minefinity_spiderman")
public final class WallMovementHandler {
    private static final int PLAUSIBILITY_GRACE_TICKS = 6;
    private static final int SPRINT_MEMORY_TICKS = 6;
    private static final Map<UUID, WallMovementHandler.Broadcast> LAST = new HashMap<>();
    private static final Map<UUID, Integer> IMPLAUSIBLE = new HashMap<>();

    private WallMovementHandler() {
    }

    public static void handleStateUpdate(WallStateUpdatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                WallMoveSnapshot snapshot = WallMovementEngine.snapshot(player);
                if (snapshot.state() != payload.state() || snapshot.wallDirection() != payload.wallDirection()) {
                    if (isPlausible(player, payload.state(), payload.wallDirection())) {
                        snapshot.setState(payload.state(), payload.wallDirection());
                    } else {
                        snapshot.setState(WallMoveState.NONE, null);
                    }

                    IMPLAUSIBLE.remove(player.getUUID());
                    broadcastIfChanged(player);
                }
            }
        });
    }

    private static boolean isPlausible(ServerPlayer player, WallMoveState state, Direction direction) {
        if (state == WallMoveState.NONE) {
            return true;
        }

        if (SpidermanSuitAccess.isActive(player, SpidermanSuits.WALL_CRAWL) && !player.isSpectator() && !player.getAbilities().flying) {
            return switch (state) {
                case CEILING -> WallSense.isCeilingAbove(player);
                case CLING, RUN_UP, RUN_ALONG -> direction != null && WallSense.isWallToward(player, direction);
                case NONE -> true;
            };
        } else {
            return false;
        }
    }

    public static void handleAction(WallActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                switch (payload.action()) {
                    case JUMP:
                        if (!WebSwingHandler.isSwinging(player)) {
                            WallMovementEngine.wallJump(player);
                        }
                        break;
                    case WEB_VAULT:
                        if (WebSwingHandler.isSwinging(player) && WallMovementEngine.snapshot(player).state().isWallRun()) {
                            WebSwingHandler.releaseQuiet(player);
                            WallMovementEngine.webVault(player);
                        }
                        break;
                    case VAULT:
                        WallMoveSnapshot snapshot = WallMovementEngine.snapshot(player);
                        Direction wall = WallSense.findWall(player);
                        if (wall != null && snapshot.wasSprinting() && snapshot.vaultCooldown() <= 0 && WallSense.wallHeightAboveFeet(player, wall) == 2) {
                            WallMovementEngine.applyVault(player, snapshot, wall);
                        }
                }
            }
        });
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (!WebZipHandler.isZipping(player)) {
                WallMoveSnapshot snapshot = WallMovementEngine.snapshot(player);
                snapshot.tickCooldowns();
                if (player.isSprinting()) {
                    snapshot.markSprinting(6);
                }

                if (snapshot.launchTicks() > 0) {
                    snapshot.tickLaunch();
                }

                if (snapshot.state().isActive() && !isPlausible(player, snapshot.state(), snapshot.wallDirection())) {
                    int strikes = IMPLAUSIBLE.merge(player.getUUID(), 1, Integer::sum);
                    if (strikes > 6) {
                        snapshot.setState(WallMoveState.NONE, null);
                        IMPLAUSIBLE.remove(player.getUUID());
                    }
                } else {
                    IMPLAUSIBLE.remove(player.getUUID());
                }

                broadcastIfChanged(player);
            }
        }
    }

    public static void forceDetach(ServerPlayer player) {
        WallMoveSnapshot snapshot = WallMovementEngine.snapshot(player);
        if (snapshot.state().isActive()) {
            snapshot.setState(WallMoveState.NONE, null);
            LAST.put(player.getUUID(), new WallMovementHandler.Broadcast(WallMoveState.NONE, null));
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, WallStatePayload.forcedDetach(player.getId()));
        }
    }

    private static void broadcastIfChanged(ServerPlayer player) {
        WallMoveSnapshot snapshot = WallMovementEngine.snapshot(player);
        WallMovementHandler.Broadcast current = new WallMovementHandler.Broadcast(snapshot.state(), snapshot.wallDirection());
        if (!current.equals(LAST.get(player.getUUID()))) {
            LAST.put(player.getUUID(), current);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, WallStatePayload.of(player.getId(), current.state(), current.direction()));
        }
    }

    @SubscribeEvent
    public static void onStartTracking(StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer viewer) {
            WallMoveSnapshot snapshot = WallMovementEngine.snapshot(target);
            if (snapshot.state().isActive()) {
                PacketDistributor.sendToPlayer(viewer, WallStatePayload.of(target.getId(), snapshot.state(), snapshot.wallDirection()));
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
        IMPLAUSIBLE.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LAST.clear();
        IMPLAUSIBLE.clear();
    }

    private record Broadcast(WallMoveState state, Direction direction) {
    }
}
