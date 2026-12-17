package net.efkrdnz.minefinity.api.client.animation.editor;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.efkrdnz.minefinity.api.animation.MinefinityAnimationPlaybackState;
import net.efkrdnz.minefinity.api.client.animation.MinefinityClientAnimationPlayer;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public final class MinefinityAnimationEditorPreview implements AutoCloseable {
    private final UUID playerId;
    private final MinefinityAnimationEditorDocument document;
    private final Object ownerToken = new Object();
    private double speed = 1.0;
    private long synchronizedRevision = -1L;
    private boolean ownsPose;
    private boolean closed;

    public MinefinityAnimationEditorPreview(UUID playerId, MinefinityAnimationEditorDocument document) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.document = Objects.requireNonNull(document, "document");
    }

    public MinefinityAnimationEditorDocument document() {
        return this.document;
    }

    public double speed() {
        return this.speed;
    }

    public boolean ownsPose() {
        return this.ownsPose;
    }

    public MinefinityAnimationPlaybackState togglePlayback() {
        this.requireOpen();
        Optional<MinefinityClientAnimationPlayer.PlaybackStatus> status = this.synchronize();
        if (status.isEmpty()) {
            long start = this.document.playheadMicros() >= this.document.clip().durationMicros() ? 0L : this.document.playheadMicros();
            this.start(start, true);
            return MinefinityAnimationPlaybackState.PLAYING;
        }

        return switch (status.get().state()) {
            case PLAYING -> {
                MinefinityClientAnimationPlayer.pauseOwned(this.playerId, this.ownerToken);
                yield MinefinityAnimationPlaybackState.PAUSED;
            }
            case PAUSED -> {
                MinefinityClientAnimationPlayer.resumeOwned(this.playerId, this.ownerToken);
                yield MinefinityAnimationPlaybackState.PLAYING;
            }
            case FINISHED, HOLDING, STOPPED -> {
                this.start(0L, true);
                yield MinefinityAnimationPlaybackState.PLAYING;
            }
        };
    }

    public void playFromStart() {
        this.requireOpen();
        this.start(0L, true);
    }

    public void showAt(long timeMicros) {
        this.requireOpen();
        this.document.seek(timeMicros);
        this.start(this.document.playheadMicros(), false);
    }

    public void stop() {
        if (!this.closed) {
            if (this.ownsPose) {
                MinefinityClientAnimationPlayer.stopOwned(this.playerId, this.ownerToken);
            }

            this.ownsPose = false;
            this.synchronizedRevision = -1L;
            this.document.seek(0L);
        }
    }

    public void setSpeed(double speed) {
        this.requireOpen();
        if (Double.isFinite(speed) && !(speed < 0.05) && !(speed > 8.0)) {
            this.speed = speed;
            if (this.ownsPose && !MinefinityClientAnimationPlayer.setSpeedOwned(this.playerId, speed, this.ownerToken)) {
                this.ownsPose = false;
            }
        } else {
            throw new IllegalArgumentException("Editor preview speed must be between 0.05 and 8.0");
        }
    }

    public Optional<MinefinityClientAnimationPlayer.PlaybackStatus> synchronize() {
        this.requireOpen();
        if (!this.ownsPose) {
            return Optional.empty();
        }

        Optional<MinefinityClientAnimationPlayer.PlaybackStatus> status = MinefinityClientAnimationPlayer.statusOwned(this.playerId, this.ownerToken);
        if (status.isEmpty()) {
            this.ownsPose = false;
            this.synchronizedRevision = -1L;
            return Optional.empty();
        }

        MinefinityClientAnimationPlayer.PlaybackStatus current = status.get();
        if (this.synchronizedRevision != this.document.contentRevision()) {
            boolean playing = current.state() == MinefinityAnimationPlaybackState.PLAYING;
            this.start(this.document.playheadMicros(), playing);
            status = MinefinityClientAnimationPlayer.statusOwned(this.playerId, this.ownerToken);
        } else {
            this.document.seek(current.playheadMicros());
        }

        return status;
    }

    public MinefinityAnimationEditorPreview.PreviewStatus status() {
        Optional<MinefinityClientAnimationPlayer.PlaybackStatus> status = this.synchronize();
        if (status.isEmpty()) {
            return new MinefinityAnimationEditorPreview.PreviewStatus(
                MinefinityAnimationPlaybackState.STOPPED, this.document.playheadMicros(), this.document.clip().durationMicros(), this.speed
            );
        }

        MinefinityClientAnimationPlayer.PlaybackStatus playback = status.get();
        return new MinefinityAnimationEditorPreview.PreviewStatus(playback.state(), playback.playheadMicros(), playback.durationMicros(), playback.speed());
    }

    @Override
    public void close() {
        if (!this.closed) {
            this.stop();
            this.closed = true;
        }
    }

    private void start(long playheadMicros, boolean playing) {
        MinefinityClientAnimationPlayer.playOwned(this.playerId, this.document.clip(), this.speed, playheadMicros, this.ownerToken);
        this.ownsPose = true;
        this.synchronizedRevision = this.document.contentRevision();
        this.document.seek(playheadMicros);
        if (!playing) {
            MinefinityClientAnimationPlayer.pauseOwned(this.playerId, this.ownerToken);
        }
    }

    private void requireOpen() {
        if (this.closed) {
            throw new IllegalStateException("Editor preview is closed");
        }
    }

    public record PreviewStatus(MinefinityAnimationPlaybackState state, long playheadMicros, long durationMicros, double speed) {
    }
}
