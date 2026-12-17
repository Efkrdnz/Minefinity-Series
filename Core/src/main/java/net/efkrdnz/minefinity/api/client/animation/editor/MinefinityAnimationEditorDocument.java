package net.efkrdnz.minefinity.api.client.animation.editor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Map.Entry;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationBones;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationClip;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationEasing;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationKeyframe;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationLoopMode;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationSampler;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationTrack;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationTransform;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public final class MinefinityAnimationEditorDocument {
    public static final int MAX_HISTORY_ENTRIES = 128;
    public static final long DEFAULT_DURATION_MICROS = 1000000L;
    public static final int DEFAULT_FRAMES_PER_SECOND = 20;
    private static final Comparator<MinefinityAnimationTrack> TRACK_ORDER = Comparator.comparingInt(track -> boneIndex(track.boneId()));
    private final Deque<MinefinityAnimationEditorDocument.DocumentState> undoHistory = new ArrayDeque<>();
    private final Deque<MinefinityAnimationEditorDocument.DocumentState> redoHistory = new ArrayDeque<>();
    private MinefinityAnimationClip clip;
    private MinefinityAnimationClip savedBaseline;
    private ResourceLocation selectedBone;
    private Long selectedKeyframeMicros;
    private long playheadMicros;
    private long contentRevision;
    private MinefinityAnimationEditorDocument.DocumentState coalescedBaseline;

    private MinefinityAnimationEditorDocument(MinefinityAnimationClip clip, MinefinityAnimationClip savedBaseline) {
        this.clip = requireEditableClip(clip);
        this.savedBaseline = savedBaseline == null ? null : requireEditableClip(savedBaseline);
        this.selectedBone = initialBone(clip);
        this.selectedKeyframeMicros = firstKeyframeTime(clip, this.selectedBone).orElse(null);
        this.playheadMicros = this.selectedKeyframeMicros == null ? 0L : this.selectedKeyframeMicros;
    }

    public static MinefinityAnimationEditorDocument open(MinefinityAnimationClip clip) {
        return new MinefinityAnimationEditorDocument(clip, clip);
    }

    public static MinefinityAnimationEditorDocument createDefault(ResourceLocation id, String displayName) {
        List<MinefinityAnimationTrack> tracks = MinefinityAnimationBones.PLAYER_BIPED_BONES
            .stream()
            .map(
                bone -> new MinefinityAnimationTrack(
                    bone, List.of(new MinefinityAnimationKeyframe(0L, MinefinityAnimationTransform.ZERO, MinefinityAnimationEasing.SMOOTH))
                )
            )
            .toList();
        MinefinityAnimationClip clip = new MinefinityAnimationClip(
            id, MinefinityAnimationBones.PLAYER_BIPED_RIG, displayName, 1000000L, 20, MinefinityAnimationLoopMode.LOOP, tracks
        );
        return new MinefinityAnimationEditorDocument(clip, null);
    }

    public MinefinityAnimationClip clip() {
        return this.clip;
    }

    public long contentRevision() {
        return this.contentRevision;
    }

    public boolean isDirty() {
        return this.savedBaseline == null || !this.savedBaseline.equals(this.clip);
    }

    public boolean isNew() {
        return this.savedBaseline == null;
    }

    public Optional<MinefinityAnimationClip> savedBaseline() {
        return Optional.ofNullable(this.savedBaseline);
    }

    public ResourceLocation selectedBone() {
        return this.selectedBone;
    }

    public OptionalLong selectedKeyframeMicros() {
        return this.selectedKeyframeMicros == null ? OptionalLong.empty() : OptionalLong.of(this.selectedKeyframeMicros);
    }

    public long playheadMicros() {
        return this.playheadMicros;
    }

    public boolean canUndo() {
        return this.coalescedBaseline == null && !this.undoHistory.isEmpty();
    }

    public boolean canRedo() {
        return this.coalescedBaseline == null && !this.redoHistory.isEmpty();
    }

    public int undoDepth() {
        return this.undoHistory.size();
    }

    public int redoDepth() {
        return this.redoHistory.size();
    }

    public void markSaved() {
        this.requireNoCoalescedEdit();
        this.savedBaseline = this.clip;
    }

    public void selectBone(ResourceLocation boneId) {
        this.selectedBone = requireKnownBone(boneId);
        this.selectedKeyframeMicros = null;
    }

    public void selectKeyframe(ResourceLocation boneId, long timeMicros) {
        MinefinityAnimationKeyframe keyframe = this.keyframe(boneId, timeMicros)
            .orElseThrow(() -> new IllegalArgumentException("No keyframe for " + boneId + " at " + timeMicros + " microseconds"));
        this.selectedBone = boneId;
        this.selectedKeyframeMicros = keyframe.timeMicros();
        this.playheadMicros = keyframe.timeMicros();
    }

    public void seek(long timeMicros) {
        this.playheadMicros = Math.max(0L, Math.min(timeMicros, this.clip.durationMicros()));
    }

    public List<MinefinityAnimationKeyframe> keyframes(ResourceLocation boneId) {
        ResourceLocation checkedBone = requireKnownBone(boneId);
        return this.clip.track(checkedBone).map(MinefinityAnimationTrack::keyframes).orElse(List.of());
    }

    public Optional<MinefinityAnimationKeyframe> keyframe(ResourceLocation boneId, long timeMicros) {
        return this.keyframes(boneId).stream().filter(keyframe -> keyframe.timeMicros() == timeMicros).findFirst();
    }

    public MinefinityAnimationTransform sampledTransform(ResourceLocation boneId) {
        ResourceLocation checkedBone = requireKnownBone(boneId);
        return MinefinityAnimationSampler.sample(this.clip, this.playheadMicros).transform(checkedBone);
    }

    public boolean setMetadata(String displayName, long durationMicros, int framesPerSecond, MinefinityAnimationLoopMode loopMode) {
        MinefinityAnimationClip next = rebuild(this.clip.id(), displayName, durationMicros, framesPerSecond, loopMode, this.clip.tracks());
        return this.commit(next, this.selectedBone, this.selectedKeyframeMicros, Math.min(this.playheadMicros, durationMicros));
    }

    public boolean setDisplayName(String displayName) {
        return this.commit(
            rebuild(this.clip.id(), displayName, this.clip.durationMicros(), this.clip.framesPerSecond(), this.clip.loopMode(), this.clip.tracks()),
            this.selectedBone,
            this.selectedKeyframeMicros,
            this.playheadMicros
        );
    }

    public boolean setDurationMicros(long durationMicros) {
        MinefinityAnimationClip next = rebuild(
            this.clip.id(), this.clip.displayName(), durationMicros, this.clip.framesPerSecond(), this.clip.loopMode(), this.clip.tracks()
        );
        return this.commit(next, this.selectedBone, this.selectedKeyframeMicros, Math.min(this.playheadMicros, durationMicros));
    }

    public boolean setFramesPerSecond(int framesPerSecond) {
        return this.commit(
            rebuild(this.clip.id(), this.clip.displayName(), this.clip.durationMicros(), framesPerSecond, this.clip.loopMode(), this.clip.tracks()),
            this.selectedBone,
            this.selectedKeyframeMicros,
            this.playheadMicros
        );
    }

    public boolean setLoopMode(MinefinityAnimationLoopMode loopMode) {
        return this.commit(
            rebuild(this.clip.id(), this.clip.displayName(), this.clip.durationMicros(), this.clip.framesPerSecond(), loopMode, this.clip.tracks()),
            this.selectedBone,
            this.selectedKeyframeMicros,
            this.playheadMicros
        );
    }

    public boolean putKeyframe(ResourceLocation boneId, MinefinityAnimationKeyframe keyframe) {
        ResourceLocation checkedBone = requireKnownBone(boneId);
        Objects.requireNonNull(keyframe, "keyframe");
        if (keyframe.timeMicros() > this.clip.durationMicros()) {
            throw new IllegalArgumentException("Editor keyframe is after the animation duration");
        }

        List<MinefinityAnimationKeyframe> keyframes = new ArrayList<>(this.keyframes(checkedBone));
        int existingIndex = indexOfTime(keyframes, keyframe.timeMicros());
        if (existingIndex >= 0) {
            if (keyframes.get(existingIndex).equals(keyframe)) {
                this.selectKeyframe(checkedBone, keyframe.timeMicros());
                return false;
            }

            keyframes.set(existingIndex, keyframe);
        } else {
            keyframes.add(keyframe);
        }

        MinefinityAnimationClip next = this.withTrack(checkedBone, new MinefinityAnimationTrack(checkedBone, keyframes));
        return this.commit(next, checkedBone, keyframe.timeMicros(), keyframe.timeMicros());
    }

    public boolean putKeyframes(Map<ResourceLocation, MinefinityAnimationKeyframe> replacements, ResourceLocation selectedBone) {
        Objects.requireNonNull(replacements, "replacements");
        ResourceLocation checkedSelection = requireKnownBone(selectedBone);
        if (replacements.isEmpty()) {
            return false;
        }

        Map<ResourceLocation, MinefinityAnimationKeyframe> checked = new LinkedHashMap<>();

        for (Entry<ResourceLocation, MinefinityAnimationKeyframe> entry : replacements.entrySet()) {
            ResourceLocation bone = requireKnownBone(entry.getKey());
            MinefinityAnimationKeyframe keyframe = Objects.requireNonNull(entry.getValue(), "replacements cannot contain null keyframes");
            if (keyframe.timeMicros() > this.clip.durationMicros()) {
                throw new IllegalArgumentException("Editor keyframe is after the animation duration");
            }

            checked.put(bone, keyframe);
        }

        if (!checked.containsKey(checkedSelection)) {
            throw new IllegalArgumentException("Selected bone must be one of the replacement keys");
        }

        List<MinefinityAnimationTrack> tracks = new ArrayList<>(this.clip.tracks());

        for (Entry<ResourceLocation, MinefinityAnimationKeyframe> entry : checked.entrySet()) {
            ResourceLocation bone = entry.getKey();
            List<MinefinityAnimationKeyframe> keyframes = new ArrayList<>(this.keyframes(bone));
            int existingIndex = indexOfTime(keyframes, entry.getValue().timeMicros());
            if (existingIndex >= 0) {
                keyframes.set(existingIndex, entry.getValue());
            } else {
                keyframes.add(entry.getValue());
            }

            tracks.removeIf(track -> track.boneId().equals(bone));
            tracks.add(new MinefinityAnimationTrack(bone, keyframes));
        }

        tracks.sort(TRACK_ORDER);
        MinefinityAnimationKeyframe selected = checked.get(checkedSelection);
        MinefinityAnimationClip next = rebuild(
            this.clip.id(), this.clip.displayName(), this.clip.durationMicros(), this.clip.framesPerSecond(), this.clip.loopMode(), tracks
        );
        return this.commit(next, checkedSelection, selected.timeMicros(), selected.timeMicros());
    }

    public boolean setKeyframeTransform(ResourceLocation boneId, long timeMicros, MinefinityAnimationTransform transform) {
        MinefinityAnimationKeyframe current = this.requireKeyframe(boneId, timeMicros);
        return this.putKeyframe(boneId, new MinefinityAnimationKeyframe(timeMicros, Objects.requireNonNull(transform, "transform"), current.easing()));
    }

    public boolean setKeyframeEasing(ResourceLocation boneId, long timeMicros, MinefinityAnimationEasing easing) {
        MinefinityAnimationKeyframe current = this.requireKeyframe(boneId, timeMicros);
        return this.putKeyframe(boneId, new MinefinityAnimationKeyframe(timeMicros, current.transform(), Objects.requireNonNull(easing, "easing")));
    }

    public boolean moveKeyframe(ResourceLocation boneId, long fromMicros, long toMicros) {
        ResourceLocation checkedBone = requireKnownBone(boneId);
        if (toMicros >= 0L && toMicros <= this.clip.durationMicros()) {
            MinefinityAnimationKeyframe current = this.requireKeyframe(checkedBone, fromMicros);
            if (fromMicros == toMicros) {
                this.selectKeyframe(checkedBone, fromMicros);
                return false;
            }

            List<MinefinityAnimationKeyframe> keyframes = new ArrayList<>(this.keyframes(checkedBone));
            if (indexOfTime(keyframes, toMicros) >= 0) {
                throw new IllegalArgumentException("A keyframe already exists at " + toMicros + " microseconds");
            }

            keyframes.remove(indexOfTime(keyframes, fromMicros));
            keyframes.add(new MinefinityAnimationKeyframe(toMicros, current.transform(), current.easing()));
            MinefinityAnimationClip next = this.withTrack(checkedBone, new MinefinityAnimationTrack(checkedBone, keyframes));
            return this.commit(next, checkedBone, toMicros, toMicros);
        } else {
            throw new IllegalArgumentException("Moved keyframe must remain within the clip duration");
        }
    }

    public boolean removeKeyframe(ResourceLocation boneId, long timeMicros) {
        ResourceLocation checkedBone = requireKnownBone(boneId);
        List<MinefinityAnimationKeyframe> keyframes = new ArrayList<>(this.keyframes(checkedBone));
        int index = indexOfTime(keyframes, timeMicros);
        if (index < 0) {
            return false;
        }

        keyframes.remove(index);
        MinefinityAnimationClip next = keyframes.isEmpty()
            ? this.withoutTrack(checkedBone)
            : this.withTrack(checkedBone, new MinefinityAnimationTrack(checkedBone, keyframes));
        return this.commit(next, checkedBone, null, this.playheadMicros);
    }

    public void beginCoalescedEdit() {
        if (this.coalescedBaseline != null) {
            throw new IllegalStateException("A coalesced editor operation is already active");
        }

        this.coalescedBaseline = this.capture();
    }

    public boolean endCoalescedEdit() {
        if (this.coalescedBaseline == null) {
            return false;
        }

        MinefinityAnimationEditorDocument.DocumentState baseline = this.coalescedBaseline;
        this.coalescedBaseline = null;
        if (baseline.clip().equals(this.clip)) {
            return false;
        }

        pushBounded(this.undoHistory, baseline);
        this.redoHistory.clear();
        return true;
    }

    public boolean cancelCoalescedEdit() {
        if (this.coalescedBaseline == null) {
            return false;
        }

        MinefinityAnimationEditorDocument.DocumentState baseline = this.coalescedBaseline;
        this.coalescedBaseline = null;
        this.restore(baseline);
        this.advanceRevision();
        return true;
    }

    public boolean isCoalescingEdit() {
        return this.coalescedBaseline != null;
    }

    public boolean undo() {
        this.requireNoCoalescedEdit();
        if (this.undoHistory.isEmpty()) {
            return false;
        }

        pushBounded(this.redoHistory, this.capture());
        this.restore(this.undoHistory.removeLast());
        this.advanceRevision();
        return true;
    }

    public boolean redo() {
        this.requireNoCoalescedEdit();
        if (this.redoHistory.isEmpty()) {
            return false;
        }

        pushBounded(this.undoHistory, this.capture());
        this.restore(this.redoHistory.removeLast());
        this.advanceRevision();
        return true;
    }

    private boolean commit(MinefinityAnimationClip nextClip, ResourceLocation nextSelectedBone, Long nextSelectedKeyframeMicros, long nextPlayheadMicros) {
        nextClip = requireEditableClip(nextClip);
        if (this.clip.equals(nextClip)) {
            return false;
        }

        MinefinityAnimationEditorDocument.DocumentState before = this.capture();
        this.clip = nextClip;
        this.selectedBone = requireKnownBone(nextSelectedBone);
        this.selectedKeyframeMicros = existingSelection(nextClip, this.selectedBone, nextSelectedKeyframeMicros);
        this.playheadMicros = Math.max(0L, Math.min(nextPlayheadMicros, nextClip.durationMicros()));
        if (this.coalescedBaseline == null) {
            pushBounded(this.undoHistory, before);
            this.redoHistory.clear();
        }

        this.advanceRevision();
        return true;
    }

    private MinefinityAnimationClip withTrack(ResourceLocation boneId, MinefinityAnimationTrack replacement) {
        List<MinefinityAnimationTrack> tracks = new ArrayList<>(this.clip.tracks());
        tracks.removeIf(track -> track.boneId().equals(boneId));
        tracks.add(replacement);
        tracks.sort(TRACK_ORDER);
        return rebuild(this.clip.id(), this.clip.displayName(), this.clip.durationMicros(), this.clip.framesPerSecond(), this.clip.loopMode(), tracks);
    }

    private MinefinityAnimationClip withoutTrack(ResourceLocation boneId) {
        List<MinefinityAnimationTrack> tracks = this.clip.tracks().stream().filter(track -> !track.boneId().equals(boneId)).toList();
        return rebuild(this.clip.id(), this.clip.displayName(), this.clip.durationMicros(), this.clip.framesPerSecond(), this.clip.loopMode(), tracks);
    }

    private MinefinityAnimationKeyframe requireKeyframe(ResourceLocation boneId, long timeMicros) {
        return this.keyframe(boneId, timeMicros)
            .orElseThrow(() -> new IllegalArgumentException("No keyframe for " + boneId + " at " + timeMicros + " microseconds"));
    }

    private MinefinityAnimationEditorDocument.DocumentState capture() {
        return new MinefinityAnimationEditorDocument.DocumentState(this.clip, this.selectedBone, this.selectedKeyframeMicros, this.playheadMicros);
    }

    private void restore(MinefinityAnimationEditorDocument.DocumentState state) {
        this.clip = state.clip();
        this.selectedBone = state.selectedBone();
        this.selectedKeyframeMicros = state.selectedKeyframeMicros();
        this.playheadMicros = state.playheadMicros();
    }

    private void advanceRevision() {
        this.contentRevision = this.contentRevision == Long.MAX_VALUE ? 0L : this.contentRevision + 1L;
    }

    private void requireNoCoalescedEdit() {
        if (this.coalescedBaseline != null) {
            throw new IllegalStateException("Finish the active coalesced editor operation first");
        }
    }

    private static void pushBounded(Deque<MinefinityAnimationEditorDocument.DocumentState> history, MinefinityAnimationEditorDocument.DocumentState state) {
        if (history.size() == 128) {
            history.removeFirst();
        }

        history.addLast(state);
    }

    private static MinefinityAnimationClip rebuild(
        ResourceLocation id,
        String displayName,
        long durationMicros,
        int framesPerSecond,
        MinefinityAnimationLoopMode loopMode,
        List<MinefinityAnimationTrack> tracks
    ) {
        return new MinefinityAnimationClip(id, MinefinityAnimationBones.PLAYER_BIPED_RIG, displayName, durationMicros, framesPerSecond, loopMode, tracks);
    }

    private static MinefinityAnimationClip requireEditableClip(MinefinityAnimationClip clip) {
        Objects.requireNonNull(clip, "clip");
        if (!MinefinityAnimationBones.PLAYER_BIPED_RIG.equals(clip.rigId())) {
            throw new IllegalArgumentException("Editor requires the standard player-biped rig");
        }

        for (MinefinityAnimationTrack track : clip.tracks()) {
            requireKnownBone(track.boneId());
        }

        return clip;
    }

    private static ResourceLocation requireKnownBone(ResourceLocation boneId) {
        Objects.requireNonNull(boneId, "boneId");
        if (!MinefinityAnimationBones.PLAYER_BIPED_BONES.contains(boneId)) {
            throw new IllegalArgumentException("Unknown player-biped bone: " + boneId);
        } else {
            return boneId;
        }
    }

    private static int boneIndex(ResourceLocation boneId) {
        int index = MinefinityAnimationBones.PLAYER_BIPED_BONES.indexOf(boneId);
        if (index < 0) {
            throw new IllegalArgumentException("Unknown player-biped bone: " + boneId);
        } else {
            return index;
        }
    }

    private static ResourceLocation initialBone(MinefinityAnimationClip clip) {
        return clip.tracks().isEmpty() ? MinefinityAnimationBones.HEAD : clip.tracks().getFirst().boneId();
    }

    private static Optional<Long> firstKeyframeTime(MinefinityAnimationClip clip, ResourceLocation boneId) {
        return clip.track(boneId).map(track -> track.keyframes().getFirst().timeMicros());
    }

    private static Long existingSelection(MinefinityAnimationClip clip, ResourceLocation boneId, Long selectedTime) {
        return selectedTime == null
            ? null
            : clip.track(boneId)
                .flatMap(track -> track.keyframes().stream().filter(keyframe -> keyframe.timeMicros() == selectedTime).findFirst())
                .map(MinefinityAnimationKeyframe::timeMicros)
                .orElse(null);
    }

    private static int indexOfTime(List<MinefinityAnimationKeyframe> keyframes, long timeMicros) {
        for (int index = 0; index < keyframes.size(); index++) {
            if (keyframes.get(index).timeMicros() == timeMicros) {
                return index;
            }
        }

        return -1;
    }

    private record DocumentState(MinefinityAnimationClip clip, ResourceLocation selectedBone, Long selectedKeyframeMicros, long playheadMicros) {
    }
}
