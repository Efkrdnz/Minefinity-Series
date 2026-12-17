package net.efkrdnz.minefinity.api.animation;

public final class MinefinityAnimationTime {
    public static final long MICROS_PER_SECOND = 1000000L;

    private MinefinityAnimationTime() {
    }

    public static long fromSeconds(double seconds) {
        if (Double.isFinite(seconds) && !(seconds < 0.0)) {
            double micros = seconds * 1000000.0;
            if (micros > 9.223372E18F) {
                throw new IllegalArgumentException("Animation time is too large");
            } else {
                return Math.round(micros);
            }
        } else {
            throw new IllegalArgumentException("Animation time must be a finite, non-negative value");
        }
    }

    public static double toSeconds(long micros) {
        return micros / 1000000.0;
    }

    public static long frameToMicros(long frame, int framesPerSecond) {
        if (frame < 0L) {
            throw new IllegalArgumentException("Animation frame cannot be negative");
        }

        MinefinityAnimationValidation.requireFramesPerSecond(framesPerSecond);
        return Math.round(frame * 1000000.0 / framesPerSecond);
    }
}
