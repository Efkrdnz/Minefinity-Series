package net.efkrdnz.minefinity.api.animation;

public record MinefinityAnimationTransform(float x, float y, float z, float pitch, float yaw, float roll) {
    public static final MinefinityAnimationTransform ZERO = new MinefinityAnimationTransform(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

    public MinefinityAnimationTransform {
        MinefinityAnimationValidation.requireFinite(x, "x");
        MinefinityAnimationValidation.requireFinite(y, "y");
        MinefinityAnimationValidation.requireFinite(z, "z");
        MinefinityAnimationValidation.requireFinite(pitch, "pitch");
        MinefinityAnimationValidation.requireFinite(yaw, "yaw");
        MinefinityAnimationValidation.requireFinite(roll, "roll");
    }

    public static MinefinityAnimationTransform interpolate(MinefinityAnimationTransform start, MinefinityAnimationTransform end, double progress) {
        if (!Double.isFinite(progress)) {
            throw new IllegalArgumentException("Animation interpolation progress must be finite");
        } else {
            return new MinefinityAnimationTransform(
                lerp(start.x, end.x, progress),
                lerp(start.y, end.y, progress),
                lerp(start.z, end.z, progress),
                lerp(start.pitch, end.pitch, progress),
                lerp(start.yaw, end.yaw, progress),
                lerp(start.roll, end.roll, progress)
            );
        }
    }

    private static float lerp(float start, float end, double progress) {
        return (float)(start + (end - start) * progress);
    }
}
