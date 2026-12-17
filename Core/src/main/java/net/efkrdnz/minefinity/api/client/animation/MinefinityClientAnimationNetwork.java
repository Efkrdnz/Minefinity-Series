package net.efkrdnz.minefinity.api.client.animation;

import com.mojang.logging.LogUtils;
import java.util.Objects;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationClip;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationCodec;
import net.efkrdnz.minefinity.api.animation.network.MinefinityAnimationControlPayload;
import net.efkrdnz.minefinity.api.animation.network.MinefinityAnimationControlRequestPayload;
import net.efkrdnz.minefinity.api.animation.network.MinefinityAnimationNetwork;
import net.efkrdnz.minefinity.api.animation.network.MinefinityAnimationPlayPayload;
import net.efkrdnz.minefinity.api.animation.network.MinefinityAnimationPlayRequestPayload;
import net.efkrdnz.minefinity.api.animation.network.MinefinityAnimationStopPayload;
import net.efkrdnz.minefinity.api.animation.network.MinefinityAnimationStopRequestPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

@EventBusSubscriber(modid = "minefinity_core", bus = Bus.MOD, value = Dist.CLIENT)
public final class MinefinityClientAnimationNetwork {
    private static final Logger LOGGER = LogUtils.getLogger();

    private MinefinityClientAnimationNetwork() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        MinefinityAnimationNetwork.bindClientHandlers(
            MinefinityClientAnimationNetwork::handlePlay, MinefinityClientAnimationNetwork::handleStop, MinefinityClientAnimationNetwork::handleControl
        );
    }

    public static boolean requestPlay(MinefinityAnimationClip clip) {
        return requestPlay(clip, 1.0);
    }

    public static boolean requestPlay(MinefinityAnimationClip clip, double speed) {
        Objects.requireNonNull(clip, "clip");
        if (Minecraft.getInstance().getConnection() == null) {
            return false;
        }

        MinefinityAnimationNetwork.requirePlayableClip(clip);
        PacketDistributor.sendToServer(new MinefinityAnimationPlayRequestPayload(MinefinityAnimationCodec.encode(clip), speed));
        return true;
    }

    public static boolean requestStop() {
        if (Minecraft.getInstance().getConnection() == null) {
            return false;
        }

        PacketDistributor.sendToServer(MinefinityAnimationStopRequestPayload.INSTANCE);
        return true;
    }

    public static boolean requestPause() {
        return requestControl(MinefinityAnimationControlRequestPayload.pause());
    }

    public static boolean requestResume() {
        return requestControl(MinefinityAnimationControlRequestPayload.resume());
    }

    public static boolean requestSpeed(double speed) {
        return requestControl(MinefinityAnimationControlRequestPayload.speed(speed));
    }

    private static void handlePlay(MinefinityAnimationPlayPayload payload) {
        try {
            MinefinityAnimationClip clip = MinefinityAnimationNetwork.requirePlayableClip(MinefinityAnimationCodec.decode(payload.clipJson()));
            if (payload.initialPlayheadMicros() > clip.durationMicros()) {
                throw new IllegalArgumentException("Initial animation playhead exceeds clip duration");
            }

            MinefinityClientAnimationPlayer.play(payload.playerId(), clip, payload.speed(), payload.initialPlayheadMicros());
        } catch (RuntimeException exception) {
            LOGGER.warn("Ignored invalid server animation playback for {}: {}", payload.playerId(), exception.getMessage());
        }
    }

    private static void handleStop(MinefinityAnimationStopPayload payload) {
        MinefinityClientAnimationPlayer.stopServerPlayback(payload.playerId());
    }

    private static void handleControl(MinefinityAnimationControlPayload payload) {
        if (MinefinityClientAnimationPlayer.seekServerPlayback(payload.playerId(), payload.playheadMicros())) {
            MinefinityClientAnimationPlayer.setServerPlaybackSpeed(payload.playerId(), payload.speed());
            switch (payload.action()) {
                case PAUSE:
                    MinefinityClientAnimationPlayer.pauseServerPlayback(payload.playerId());
                    break;
                case RESUME:
                    MinefinityClientAnimationPlayer.resumeServerPlayback(payload.playerId());
                case SPEED:
            }
        }
    }

    private static boolean requestControl(MinefinityAnimationControlRequestPayload payload) {
        if (Minecraft.getInstance().getConnection() == null) {
            return false;
        }

        PacketDistributor.sendToServer(payload);
        return true;
    }
}
