package net.efkrdnz.minefinity.api.animation;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

public final class MinefinityAnimationValidation {
    public static final int MAX_DISPLAY_NAME_LENGTH = 128;
    public static final long MAX_DURATION_MICROS = 600000000L;
    public static final int MAX_FRAMES_PER_SECOND = 240;
    public static final int MAX_TRACKS = 256;
    public static final int MAX_KEYFRAMES = 100000;

    private MinefinityAnimationValidation() {
    }

    public static ResourceLocation requireId(ResourceLocation id, String fieldName) {
        return Objects.requireNonNull(id, fieldName);
    }

    public static String requireDisplayName(String displayName) {
        Objects.requireNonNull(displayName, "displayName");
        String trimmed = displayName.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Animation display name cannot be blank");
        } else if (trimmed.length() > 128) {
            throw new IllegalArgumentException("Animation display name cannot exceed 128 characters");
        } else {
            return trimmed;
        }
    }

    public static long requireDuration(long durationMicros) {
        if (durationMicros <= 0L) {
            throw new IllegalArgumentException("Animation duration must be positive");
        } else if (durationMicros > 600000000L) {
            throw new IllegalArgumentException("Animation duration cannot exceed " + MinefinityAnimationTime.toSeconds(600000000L) + " seconds");
        } else {
            return durationMicros;
        }
    }

    public static int requireFramesPerSecond(int framesPerSecond) {
        if (framesPerSecond >= 1 && framesPerSecond <= 240) {
            return framesPerSecond;
        } else {
            throw new IllegalArgumentException("Animation FPS must be between 1 and 240");
        }
    }

    public static float requireFinite(float value, String fieldName) {
        if (!Float.isFinite(value)) {
            throw new IllegalArgumentException(fieldName + " must be finite");
        } else {
            return value;
        }
    }
}
