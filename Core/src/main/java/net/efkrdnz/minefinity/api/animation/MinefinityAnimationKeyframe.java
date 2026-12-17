package net.efkrdnz.minefinity.api.animation;

import java.util.Objects;

public record MinefinityAnimationKeyframe(long timeMicros, MinefinityAnimationTransform transform, MinefinityAnimationEasing easing) {
    public MinefinityAnimationKeyframe {
        if (timeMicros < 0L) {
            throw new IllegalArgumentException("Animation keyframe time cannot be negative");
        }

        Objects.requireNonNull(transform, "transform");
        Objects.requireNonNull(easing, "easing");
    }

    public static MinefinityAnimationKeyframe atSeconds(double seconds, MinefinityAnimationTransform transform, MinefinityAnimationEasing easing) {
        return new MinefinityAnimationKeyframe(MinefinityAnimationTime.fromSeconds(seconds), transform, easing);
    }

    public double timeSeconds() {
        return MinefinityAnimationTime.toSeconds(this.timeMicros);
    }
}
