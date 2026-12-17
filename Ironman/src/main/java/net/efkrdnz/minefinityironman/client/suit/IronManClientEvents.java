package net.efkrdnz.minefinityironman.client.suit;

import net.efkrdnz.minefinityironman.network.suit.FlightInputPayload;
import net.efkrdnz.minefinityironman.network.suit.SuitCommandPayload;
import net.efkrdnz.minefinityironman.network.suit.SuitStatePayload;
import net.efkrdnz.minefinityironman.suit.FlightPhysics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "minefinity_ironman", value = Dist.CLIENT)
public final class IronManClientEvents {
    private static byte lastForward;
    private static byte lastStrafe;
    private static byte lastVertical;
    private static boolean lastBoost;
    private static boolean predictionActive;
    private static boolean previousNoGravity;
    private static float smoothZoom = 1.0F;
    private static boolean autopilotSprintPresentation;

    private IronManClientEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            IronManClientState.clear();
            resetPresentation();
        } else {
            SuitStatePayload state = IronManClientState.localState();
            updateAutopilotSprintPresentation(player, state);
            boolean acceptingMovement = state != null && state.flightEnabled() && minecraft.screen == null;
            byte forward = acceptingMovement ? axis(minecraft.options.keyUp.isDown(), minecraft.options.keyDown.isDown()) : 0;
            byte strafe = acceptingMovement ? axis(minecraft.options.keyRight.isDown(), minecraft.options.keyLeft.isDown()) : 0;
            byte vertical = acceptingMovement ? axis(minecraft.options.keyJump.isDown(), minecraft.options.keyShift.isDown()) : 0;
            boolean boost = acceptingMovement && minecraft.options.keySprint.isDown();
            if (changed(forward, strafe, vertical, boost) || player.tickCount % 2 == 0 && state != null && state.flightEnabled()) {
                PacketDistributor.sendToServer(new FlightInputPayload(forward, strafe, vertical, boost));
                lastForward = forward;
                lastStrafe = strafe;
                lastVertical = vertical;
                lastBoost = boost;
            }

            if (state != null && state.flightEnabled()) {
                beginPrediction(player);
                if (!state.autopilotActive()) {
                    Vec3 velocity = FlightPhysics.nextVelocity(
                        player.getDeltaMovement(),
                        player.getYRot(),
                        player.getXRot(),
                        state.flightMode(),
                        state.speedStep(),
                        forward,
                        strafe,
                        vertical,
                        boost,
                        state.autoHover(),
                        state.rescueHover(),
                        state.reactorLoad()
                    );
                    if (player.horizontalCollision) {
                        velocity = new Vec3(0.0, velocity.y, 0.0);
                    }

                    player.setDeltaMovement(velocity);
                }

                player.fallDistance = 0.0F;
            } else if (state != null && state.landingAssist()) {
                beginPrediction(player);
                Vec3 velocity = player.getDeltaMovement();
                player.setDeltaMovement(velocity.x * 0.82, Math.max(velocity.y * 0.65, -0.18), velocity.z * 0.82);
                player.fallDistance = 0.0F;
            } else {
                endPrediction(player);
            }
        }
    }

    private static void resetPresentation() {
        autopilotSprintPresentation = false;
    }

    private static void updateAutopilotSprintPresentation(LocalPlayer player, SuitStatePayload state) {
        if (state != null && state.autopilotActive()) {
            player.setSprinting(state.autopilotSprinting());
            autopilotSprintPresentation = state.autopilotSprinting();
        } else if (autopilotSprintPresentation) {
            player.setSprinting(false);
            autopilotSprintPresentation = false;
        }
    }

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        SuitStatePayload state = IronManClientState.localState();
        boolean zooming = state != null && state.zoomEnabled() && state.helmetClosed();
        float target = zooming ? 1.0F / (1 << state.zoomStep()) : 1.0F;
        smoothZoom = smoothZoom + (target - smoothZoom) * 0.22F;
        if (Math.abs(smoothZoom - 1.0F) > 0.001F) {
            event.setNewFovModifier(event.getNewFovModifier() * smoothZoom);
        }
    }

    @SubscribeEvent
    public static void onMouseScroll(MouseScrollingEvent event) {
        SuitStatePayload state = IronManClientState.localState();
        if (state != null && state.zoomEnabled() && state.helmetClosed() && event.getScrollDeltaY() != 0.0) {
            PacketDistributor.sendToServer(new SuitCommandPayload(SuitCommandPayload.Command.ZOOM_DELTA, event.getScrollDeltaY() > 0.0 ? 1 : -1));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderHud(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
        SuitHudRenderer.render(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    @SubscribeEvent
    public static void onRenderGuiLayer(Pre event) {
        if (VanillaGuiLayers.CROSSHAIR.equals(event.getName()) && SuitHudRenderer.shouldRenderTargetingCrosshair()) {
            event.setCanceled(true);
        }
    }

    private static byte axis(boolean positive, boolean negative) {
        return (byte)((positive ? 1 : 0) - (negative ? 1 : 0));
    }

    private static boolean changed(byte forward, byte strafe, byte vertical, boolean boost) {
        return forward != lastForward || strafe != lastStrafe || vertical != lastVertical || boost != lastBoost;
    }

    private static void beginPrediction(LocalPlayer player) {
        if (!predictionActive) {
            predictionActive = true;
            previousNoGravity = player.isNoGravity();
        }

        player.setNoGravity(true);
    }

    private static void endPrediction(LocalPlayer player) {
        if (predictionActive) {
            player.setNoGravity(previousNoGravity);
            predictionActive = false;
        }
    }
}
