package net.efkrdnz.minefinity.api.client.animation;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent.Pre;

@EventBusSubscriber(modid = "minefinity_core", value = Dist.CLIENT)
public final class MinefinityRealtimeAnimationClock {
    private static final double MICROS_PER_REALTIME_TICK = 50000.0;
    private static volatile MinefinityAnimationFrameTime currentFrame = MinefinityAnimationFrameTime.ZERO;
    private static long frameIndex;
    private static long elapsedMicros;
    private static double fractionalMicros;

    private MinefinityRealtimeAnimationClock() {
    }

    public static MinefinityAnimationFrameTime currentFrame() {
        return currentFrame;
    }

    public static synchronized void reset() {
        frameIndex = 0L;
        elapsedMicros = 0L;
        fractionalMicros = 0.0;
        currentFrame = MinefinityAnimationFrameTime.ZERO;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static synchronized void onRenderFrame(Pre event) {
        double realtimeTicks = event.getPartialTick().getRealtimeDeltaTicks();
        if (!Double.isFinite(realtimeTicks) || realtimeTicks < 0.0) {
            realtimeTicks = 0.0;
        }

        double exactMicros = realtimeTicks * 50000.0 + fractionalMicros;
        long requestedDelta;
        if (exactMicros >= 9.223372E18F) {
            requestedDelta = Long.MAX_VALUE;
            fractionalMicros = 0.0;
        } else {
            requestedDelta = (long)Math.floor(exactMicros);
            fractionalMicros = exactMicros - requestedDelta;
        }

        long available = Long.MAX_VALUE - elapsedMicros;
        long appliedDelta = Math.min(requestedDelta, available);
        elapsedMicros += appliedDelta;
        if (appliedDelta < requestedDelta) {
            fractionalMicros = 0.0;
        }

        if (frameIndex < Long.MAX_VALUE) {
            frameIndex++;
        }

        currentFrame = new MinefinityAnimationFrameTime(frameIndex, elapsedMicros, appliedDelta);
    }
}
