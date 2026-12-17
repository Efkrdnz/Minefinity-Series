package net.efkrdnz.minefinity.api.client.animation.editor;

import java.util.Objects;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationClip;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPlaybackCursor;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPlaybackState;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPose;
import net.efkrdnz.minefinity.api.client.animation.MinefinityAnimationFrameTime;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public final class MinefinityAnimationLoadPreview {
    private final MinefinityAnimationPlaybackCursor cursor;
    private long lastAdvancedFrame = -1L;

    public MinefinityAnimationLoadPreview(MinefinityAnimationClip clip) {
        this.cursor = new MinefinityAnimationPlaybackCursor(Objects.requireNonNull(clip, "clip"));
        this.cursor.playFromStart();
    }

    public MinefinityAnimationClip clip() {
        return this.cursor.clip();
    }

    public MinefinityAnimationPlaybackState togglePlayback() {
        return switch (this.cursor.state()) {
            case PLAYING -> {
                this.cursor.pause();
                yield MinefinityAnimationPlaybackState.PAUSED;
            }
            case PAUSED -> {
                this.cursor.resume();
                yield MinefinityAnimationPlaybackState.PLAYING;
            }
            case FINISHED, HOLDING, STOPPED -> {
                this.cursor.playFromStart();
                yield MinefinityAnimationPlaybackState.PLAYING;
            }
        };
    }

    public void restart() {
        this.cursor.playFromStart();
        this.lastAdvancedFrame = -1L;
    }

    public MinefinityAnimationPose pose(MinefinityAnimationFrameTime frameTime) {
        this.advance(frameTime);
        return this.cursor.samplePose();
    }

    public MinefinityAnimationLoadPreview.PreviewStatus status(MinefinityAnimationFrameTime frameTime) {
        this.advance(frameTime);
        return new MinefinityAnimationLoadPreview.PreviewStatus(this.cursor.state(), this.cursor.playheadMicros(), this.cursor.clip().durationMicros());
    }

    private void advance(MinefinityAnimationFrameTime frameTime) {
        Objects.requireNonNull(frameTime, "frameTime");
        if (this.lastAdvancedFrame != frameTime.frameIndex()) {
            this.cursor.advance(frameTime.deltaMicros());
            this.lastAdvancedFrame = frameTime.frameIndex();
        }
    }

    public record PreviewStatus(MinefinityAnimationPlaybackState state, long playheadMicros, long durationMicros) {
    }
}
