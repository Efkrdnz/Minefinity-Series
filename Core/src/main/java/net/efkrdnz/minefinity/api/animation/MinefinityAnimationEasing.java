package net.efkrdnz.minefinity.api.animation;

import java.util.Arrays;
import net.minecraft.resources.ResourceLocation;

public enum MinefinityAnimationEasing {
    LINEAR("linear") {
        @Override
        protected double ease(double progress) {
            return progress;
        }
    },
    EASE_IN("ease_in") {
        @Override
        protected double ease(double progress) {
            return progress * progress * progress;
        }
    },
    EASE_OUT("ease_out") {
        @Override
        protected double ease(double progress) {
            double inverse = 1.0 - progress;
            return 1.0 - inverse * inverse * inverse;
        }
    },
    EASE_IN_OUT("ease_in_out") {
        @Override
        protected double ease(double progress) {
            if (progress < 0.5) {
                return 4.0 * progress * progress * progress;
            }

            double inverse = -2.0 * progress + 2.0;
            return 1.0 - inverse * inverse * inverse / 2.0;
        }
    },
    SMOOTH("smooth") {
        @Override
        protected double ease(double progress) {
            return progress * progress * progress * (progress * (progress * 6.0 - 15.0) + 10.0);
        }
    },
    BACK("back") {
        @Override
        protected double ease(double progress) {
            double overshoot = 1.70158;
            double shifted = progress - 1.0;
            return 1.0 + (overshoot + 1.0) * shifted * shifted * shifted + overshoot * shifted * shifted;
        }
    },
    HOLD("hold") {
        @Override
        protected double ease(double progress) {
            return progress >= 1.0 ? 1.0 : 0.0;
        }
    };

    private final ResourceLocation id;

    MinefinityAnimationEasing(String path) {
        this.id = ResourceLocation.fromNamespaceAndPath("minefinity_core", path);
    }

    public ResourceLocation id() {
        return this.id;
    }

    public double apply(double progress) {
        if (!Double.isFinite(progress)) {
            throw new IllegalArgumentException("Animation easing progress must be finite");
        } else {
            return this.ease(Math.max(0.0, Math.min(1.0, progress)));
        }
    }

    protected abstract double ease(double var1);

    public static MinefinityAnimationEasing fromId(ResourceLocation id) {
        return Arrays.stream(values())
            .filter(easing -> easing.id.equals(id))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown animation easing: " + id));
    }
}
