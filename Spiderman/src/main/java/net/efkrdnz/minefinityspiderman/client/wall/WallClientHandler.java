package net.efkrdnz.minefinityspiderman.client.wall;

import net.efkrdnz.minefinityspiderman.client.SpidermanKeyMappings;
import net.efkrdnz.minefinityspiderman.client.WebStrandRenderer;
import net.efkrdnz.minefinityspiderman.client.webshooter.WebShooterClientState;
import net.efkrdnz.minefinityspiderman.client.zip.WebZipClientState;
import net.efkrdnz.minefinityspiderman.network.WallActionPayload;
import net.efkrdnz.minefinityspiderman.network.WallStatePayload;
import net.efkrdnz.minefinityspiderman.network.WallStateUpdatePayload;
import net.efkrdnz.minefinityspiderman.registry.SpidermanAttachments;
import net.efkrdnz.minefinityspiderman.wall.WallMoveSnapshot;
import net.efkrdnz.minefinityspiderman.wall.WallMoveState;
import net.efkrdnz.minefinityspiderman.wall.WallMovementEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_spiderman", value = Dist.CLIENT)
public final class WallClientHandler {
    private static final int RECONCILE_TICKS = 10;
    private static boolean jumpWasDown;
    private static WallMoveState sentState = WallMoveState.NONE;
    private static Direction sentDirection;
    private static WallMoveState serverState = WallMoveState.NONE;
    private static Direction serverDirection;
    private static int divergenceTicks;

    private WallClientHandler() {
    }

    public static void acceptState(WallStatePayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) {
            if (minecraft.player != null && payload.playerId() == minecraft.player.getId()) {
                serverState = payload.state();
                serverDirection = payload.wallDirection();
                if (payload.forced()) {
                    WallMovementEngine.snapshot(minecraft.player).setState(payload.state(), payload.wallDirection());
                    sentState = payload.state();
                    sentDirection = payload.wallDirection();
                    divergenceTicks = 0;
                }
            } else {
                if (minecraft.level.getEntity(payload.playerId()) instanceof Player player) {
                    player.getData(SpidermanAttachments.WALL_MOVE.get()).setState(payload.state(), payload.wallDirection());
                }
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            reset();
        } else {
            boolean jumpDown = minecraft.screen == null && minecraft.options.keyJump.isDown();
            boolean jumpPressed = jumpDown && !jumpWasDown;
            jumpWasDown = jumpDown;
            if (WebZipClientState.isLocalActive()) {
                divergenceTicks = 0;
            } else {
                boolean noScreen = minecraft.screen == null;
                WallMovementEngine.snapshot(player).setSprintHeld(noScreen && minecraft.options.keySprint.isDown());
                WallMovementEngine.snapshot(player).setGripHeld(noScreen && SpidermanKeyMappings.isGripHeld());
                WallMovementEngine.tick(player, WebStrandRenderer.isLocalSwingActive());
                WallMoveSnapshot snapshot = WallMovementEngine.snapshot(player);
                if (snapshot.state() != sentState || snapshot.wallDirection() != sentDirection) {
                    sentState = snapshot.state();
                    sentDirection = snapshot.wallDirection();
                    PacketDistributor.sendToServer(new WallStateUpdatePayload(sentState, sentDirection));
                }

                if (snapshot.consumePendingVault()) {
                    PacketDistributor.sendToServer(new WallActionPayload(WallActionPayload.Action.VAULT));
                }

                if (snapshot.state() != serverState) {
                    if (++divergenceTicks > 10) {
                        snapshot.setState(serverState, serverDirection);
                        sentState = serverState;
                        sentDirection = serverDirection;
                        divergenceTicks = 0;
                    }
                } else {
                    divergenceTicks = 0;
                }

                if (jumpPressed && !WebStrandRenderer.isLocalSwingActive() && snapshot.state().isActive()) {
                    PacketDistributor.sendToServer(new WallActionPayload(WallActionPayload.Action.JUMP));
                    WallMovementEngine.wallJump(player);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteraction(InteractionKeyMappingTriggered event) {
        if (event.isUseItem()) {
            Minecraft minecraft = Minecraft.getInstance();
            LocalPlayer player = minecraft.player;
            if (player != null && minecraft.screen == null && !WebShooterClientState.isLocalModeActive() && WebStrandRenderer.isLocalSwingActive()) {
                WallMoveSnapshot snapshot = WallMovementEngine.snapshot(player);
                if (snapshot.state().isWallRun()) {
                    event.setCanceled(true);
                    event.setSwingHand(false);
                    PacketDistributor.sendToServer(new WallActionPayload(WallActionPayload.Action.WEB_VAULT));
                    WallMovementEngine.webVault(player);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        reset();
    }

    private static void reset() {
        jumpWasDown = false;
        sentState = WallMoveState.NONE;
        sentDirection = null;
        serverState = WallMoveState.NONE;
        serverDirection = null;
        divergenceTicks = 0;
    }
}
