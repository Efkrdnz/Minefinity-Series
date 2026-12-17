package net.efkrdnz.minefinity.api.animation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

public record MinefinityAnimationTrack(ResourceLocation boneId, List<MinefinityAnimationKeyframe> keyframes) {
    public MinefinityAnimationTrack(ResourceLocation boneId, List<MinefinityAnimationKeyframe> keyframes) {
        MinefinityAnimationValidation.requireId(boneId, "boneId");
        Objects.requireNonNull(keyframes, "keyframes");
        if (keyframes.isEmpty()) {
            throw new IllegalArgumentException("Animation track " + boneId + " must contain a keyframe");
        }

        if (keyframes.size() > 100000) {
            throw new IllegalArgumentException("Animation track " + boneId + " contains too many keyframes");
        }

        List<MinefinityAnimationKeyframe> sorted = new ArrayList<>(keyframes.size());

        for (MinefinityAnimationKeyframe keyframe : keyframes) {
            sorted.add(Objects.requireNonNull(keyframe, "keyframes cannot contain null"));
        }

        sorted.sort(Comparator.comparingLong(MinefinityAnimationKeyframe::timeMicros));

        for (int index = 1; index < sorted.size(); index++) {
            if (sorted.get(index - 1).timeMicros() == sorted.get(index).timeMicros()) {
                throw new IllegalArgumentException(
                    "Animation track " + boneId + " contains duplicate keyframes at " + sorted.get(index).timeMicros() + " microseconds"
                );
            }
        }

        keyframes = List.copyOf(sorted);
        this.boneId = boneId;
        this.keyframes = keyframes;
    }
}
