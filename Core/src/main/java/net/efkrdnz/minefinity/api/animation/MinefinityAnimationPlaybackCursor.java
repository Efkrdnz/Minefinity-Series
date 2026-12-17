package net.efkrdnz.minefinity.api.animation;

import java.util.Objects;

public final class MinefinityAnimationPlaybackCursor {
    public static final double MIN_SPEED = 0.05;
    public static final double MAX_SPEED = 8.0;
    private final MinefinityAnimationClip clip;
    private MinefinityAnimationPlaybackState state = MinefinityAnimationPlaybackState.STOPPED;
    private long playheadMicros;
    private double fractionalMicros;
    private double speed = 1.0;

    public MinefinityAnimationPlaybackCursor(MinefinityAnimationClip clip) {
        this.clip = Objects.requireNonNull(clip, "clip");
    }

    public MinefinityAnimationClip clip() {
        return this.clip;
    }

    public MinefinityAnimationPlaybackState state() {
        return this.state;
    }

    public long playheadMicros() {
        return this.playheadMicros;
    }

    public double playheadSeconds() {
        return MinefinityAnimationTime.toSeconds(this.playheadMicros);
    }

    public double speed() {
        return this.speed;
    }

    public void setSpeed(double speed) {
        if (Double.isFinite(speed) && !(speed < 0.05) && !(speed > 8.0)) {
            this.speed = speed;
        } else {
            throw new IllegalArgumentException("Animation speed must be between 0.05 and 8.0");
        }
    }

    public void playFromStart() {
        this.playheadMicros = 0L;
        this.fractionalMicros = 0.0;
        this.state = MinefinityAnimationPlaybackState.PLAYING;
    }

    public void resume() {
        if (this.state == MinefinityAnimationPlaybackState.PAUSED) {
            this.state = MinefinityAnimationPlaybackState.PLAYING;
        }
    }

    public void pause() {
        if (this.state == MinefinityAnimationPlaybackState.PLAYING) {
            this.state = MinefinityAnimationPlaybackState.PAUSED;
        }
    }

    public void stop() {
        this.playheadMicros = 0L;
        this.fractionalMicros = 0.0;
        this.state = MinefinityAnimationPlaybackState.STOPPED;
    }

    public void seek(long timeMicros) {
        this.playheadMicros = Math.max(0L, Math.min(timeMicros, this.clip.durationMicros()));
        this.fractionalMicros = 0.0;
        if ((this.state == MinefinityAnimationPlaybackState.FINISHED || this.state == MinefinityAnimationPlaybackState.HOLDING)
            && this.playheadMicros < this.clip.durationMicros()) {
            this.state = MinefinityAnimationPlaybackState.PAUSED;
        }
    }

    public void advance(long realtimeDeltaMicros) {
        if (realtimeDeltaMicros < 0L) {
            throw new IllegalArgumentException("Realtime animation delta cannot be negative");
        }

        if (this.state == MinefinityAnimationPlaybackState.PLAYING && realtimeDeltaMicros != 0L) {
            long scaledDelta = this.scaleDelta(realtimeDeltaMicros);
            if (scaledDelta != 0L) {
                long target = saturatingAdd(this.playheadMicros, scaledDelta);
                switch (this.clip.loopMode()) {
                    case LOOP:
                        this.playheadMicros = target % this.clip.durationMicros();
                        break;
                    case ONCE:
                        if (target >= this.clip.durationMicros()) {
                            this.playheadMicros = this.clip.durationMicros();
                            this.fractionalMicros = 0.0;
                            this.state = MinefinityAnimationPlaybackState.FINISHED;
                        } else {
                            this.playheadMicros = target;
                        }
                        break;
                    case HOLD:
                        if (target >= this.clip.durationMicros()) {
                            this.playheadMicros = this.clip.durationMicros();
                            this.fractionalMicros = 0.0;
                            this.state = MinefinityAnimationPlaybackState.HOLDING;
                        } else {
                            this.playheadMicros = target;
                        }
                }
            }
        }
    }

    public MinefinityAnimationPose samplePose() {
        return MinefinityAnimationSampler.sample(this.clip, this.playheadMicros);
    }

    public boolean hasActivePose() {
        return this.state != MinefinityAnimationPlaybackState.STOPPED;
    }

    private long scaleDelta(long realtimeDeltaMicros) {
        double exactDelta = realtimeDeltaMicros * this.speed + this.fractionalMicros;
        if (exactDelta >= 9.223372E18F) {
            this.fractionalMicros = 0.0;
            return Long.MAX_VALUE;
        } else {
            long wholeMicros = (long)Math.floor(exactDelta);
            this.fractionalMicros = exactDelta - wholeMicros;
            return wholeMicros;
        }
    }

    private static long saturatingAdd(long first, long second) {
        return second > Long.MAX_VALUE - first ? Long.MAX_VALUE : first + second;
    }
}
