package net.efkrdnz.minefinityironman.jarvis.ai;

import java.util.Objects;

public record JarvisSynthesizedAudio(short[] pcm, int sampleRate) {
    public JarvisSynthesizedAudio {
        Objects.requireNonNull(pcm, "pcm");
        if (sampleRate <= 0) {
            throw new IllegalArgumentException("sampleRate must be positive");
        }
    }

    public double durationSeconds() {
        return (double)this.pcm.length / this.sampleRate;
    }
}
