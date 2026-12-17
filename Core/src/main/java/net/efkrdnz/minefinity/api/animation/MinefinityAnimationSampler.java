package net.efkrdnz.minefinity.api.animation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

public final class MinefinityAnimationSampler {
    private MinefinityAnimationSampler() {
    }

    public static MinefinityAnimationPose sample(MinefinityAnimationClip clip, long timeMicros) {
        Objects.requireNonNull(clip, "clip");
        long clampedTime = Math.max(0L, Math.min(timeMicros, clip.durationMicros()));
        Map<ResourceLocation, MinefinityAnimationTransform> transforms = new LinkedHashMap<>();

        for (MinefinityAnimationTrack track : clip.tracks()) {
            transforms.put(track.boneId(), sampleTrack(track, clampedTime));
        }

        return transforms.isEmpty() ? MinefinityAnimationPose.EMPTY : new MinefinityAnimationPose(transforms);
    }

    public static long playbackTime(MinefinityAnimationClip clip, long elapsedMicros) {
        Objects.requireNonNull(clip, "clip");
        if (elapsedMicros <= 0L) {
            return 0L;
        } else {
            return clip.loopMode() == MinefinityAnimationLoopMode.LOOP ? elapsedMicros % clip.durationMicros() : Math.min(elapsedMicros, clip.durationMicros());
        }
    }

    public static MinefinityAnimationPose samplePlayback(MinefinityAnimationClip clip, long elapsedMicros) {
        return sample(clip, playbackTime(clip, elapsedMicros));
    }

    public static boolean isFinished(MinefinityAnimationClip clip, long elapsedMicros) {
        Objects.requireNonNull(clip, "clip");
        return clip.loopMode() == MinefinityAnimationLoopMode.ONCE && elapsedMicros >= clip.durationMicros();
    }

    private static MinefinityAnimationTransform sampleTrack(MinefinityAnimationTrack track, long timeMicros) {
        List<MinefinityAnimationKeyframe> keyframes = track.keyframes();
        MinefinityAnimationKeyframe first = keyframes.getFirst();
        if (timeMicros <= first.timeMicros()) {
            return first.transform();
        }

        MinefinityAnimationKeyframe last = keyframes.getLast();
        if (timeMicros >= last.timeMicros()) {
            return last.transform();
        }

        int low = 0;
        int high = keyframes.size() - 1;

        while (low <= high) {
            int middle = low + high >>> 1;
            long middleTime = keyframes.get(middle).timeMicros();
            if (middleTime < timeMicros) {
                low = middle + 1;
            } else {
                if (middleTime <= timeMicros) {
                    return keyframes.get(middle).transform();
                }

                high = middle - 1;
            }
        }

        MinefinityAnimationKeyframe start = keyframes.get(low - 1);
        MinefinityAnimationKeyframe end = keyframes.get(low);
        double progress = (double)(timeMicros - start.timeMicros()) / (end.timeMicros() - start.timeMicros());
        double easedProgress = start.easing().apply(progress);
        return MinefinityAnimationTransform.interpolate(start.transform(), end.transform(), easedProgress);
    }
}
