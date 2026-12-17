package net.efkrdnz.minefinity.api.animation;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

public record MinefinityAnimationClip(
    ResourceLocation id,
    ResourceLocation rigId,
    String displayName,
    long durationMicros,
    int framesPerSecond,
    MinefinityAnimationLoopMode loopMode,
    List<MinefinityAnimationTrack> tracks
) {
    public MinefinityAnimationClip(
        ResourceLocation id,
        ResourceLocation rigId,
        String displayName,
        long durationMicros,
        int framesPerSecond,
        MinefinityAnimationLoopMode loopMode,
        List<MinefinityAnimationTrack> tracks
    ) {
        MinefinityAnimationValidation.requireId(id, "id");
        MinefinityAnimationValidation.requireId(rigId, "rigId");
        displayName = MinefinityAnimationValidation.requireDisplayName(displayName);
        MinefinityAnimationValidation.requireDuration(durationMicros);
        MinefinityAnimationValidation.requireFramesPerSecond(framesPerSecond);
        Objects.requireNonNull(loopMode, "loopMode");
        Objects.requireNonNull(tracks, "tracks");
        if (tracks.size() > 256) {
            throw new IllegalArgumentException("Animation cannot contain more than 256 tracks");
        }

        Set<ResourceLocation> boneIds = new HashSet<>();
        int keyframeCount = 0;

        for (MinefinityAnimationTrack track : tracks) {
            Objects.requireNonNull(track, "tracks cannot contain null");
            if (!boneIds.add(track.boneId())) {
                throw new IllegalArgumentException("Animation contains duplicate track " + track.boneId());
            }

            keyframeCount = Math.addExact(keyframeCount, track.keyframes().size());
            if (keyframeCount > 100000) {
                throw new IllegalArgumentException("Animation cannot contain more than 100000 keyframes");
            }

            for (MinefinityAnimationKeyframe keyframe : track.keyframes()) {
                if (keyframe.timeMicros() > durationMicros) {
                    throw new IllegalArgumentException("Keyframe for " + track.boneId() + " is after the animation duration");
                }
            }
        }

        tracks = List.copyOf(tracks);
        this.id = id;
        this.rigId = rigId;
        this.displayName = displayName;
        this.durationMicros = durationMicros;
        this.framesPerSecond = framesPerSecond;
        this.loopMode = loopMode;
        this.tracks = tracks;
    }

    public static MinefinityAnimationClip seconds(
        ResourceLocation id,
        ResourceLocation rigId,
        String displayName,
        double durationSeconds,
        int framesPerSecond,
        MinefinityAnimationLoopMode loopMode,
        List<MinefinityAnimationTrack> tracks
    ) {
        return new MinefinityAnimationClip(id, rigId, displayName, MinefinityAnimationTime.fromSeconds(durationSeconds), framesPerSecond, loopMode, tracks);
    }

    public double durationSeconds() {
        return MinefinityAnimationTime.toSeconds(this.durationMicros);
    }

    public int keyframeCount() {
        return this.tracks.stream().mapToInt(track -> track.keyframes().size()).sum();
    }

    public Optional<MinefinityAnimationTrack> track(ResourceLocation boneId) {
        Objects.requireNonNull(boneId, "boneId");
        return this.tracks.stream().filter(track -> track.boneId().equals(boneId)).findFirst();
    }
}
