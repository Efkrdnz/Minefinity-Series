package net.efkrdnz.minefinity.api.client.animation;

import net.efkrdnz.minefinity.api.animation.MinefinityAnimationTime;

public record MinefinityAnimationFrameTime(long frameIndex, long elapsedMicros, long deltaMicros) {
    public static final MinefinityAnimationFrameTime ZERO = new MinefinityAnimationFrameTime(0L, 0L, 0L);

    public MinefinityAnimationFrameTime {
        if (frameIndex < 0L || elapsedMicros < 0L || deltaMicros < 0L) {
            throw new IllegalArgumentException("Animation frame timing values cannot be negative");
        }

        if (deltaMicros > elapsedMicros) {
            throw new IllegalArgumentException("Animation frame delta cannot exceed elapsed time");
        }
    }

    public double elapsedSeconds() {
        return MinefinityAnimationTime.toSeconds(this.elapsedMicros);
    }

    public double deltaSeconds() {
        return MinefinityAnimationTime.toSeconds(this.deltaMicros);
    }
}
