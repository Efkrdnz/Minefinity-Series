package net.efkrdnz.minefinityironman.voice;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class JarvisMicrophoneCapture {
    public static final int SAMPLE_RATE = 48000;
    public static final int MAX_SECONDS = 15;
    private static final int MAX_SAMPLES = 720000;
    private static final AtomicBoolean ARMED = new AtomicBoolean();
    private static final AtomicReference<JarvisMicrophoneCapture.CapturedAudio> COMPLETED = new AtomicReference<>();
    private static final Object BUFFER_LOCK = new Object();
    private static final short[] BUFFER = new short[720000];
    private static int sampleCount;
    private static boolean receiving;
    private static boolean truncated;

    private JarvisMicrophoneCapture() {
    }

    public static void arm() {
        synchronized (BUFFER_LOCK) {
            sampleCount = 0;
            receiving = false;
            truncated = false;
        }

        COMPLETED.set(null);
        ARMED.set(true);
    }

    public static void disarm() {
        ARMED.set(false);
        synchronized (BUFFER_LOCK) {
            if (receiving && sampleCount != 0) {
                COMPLETED.set(new JarvisMicrophoneCapture.CapturedAudio(Arrays.copyOf(BUFFER, sampleCount), 48000, truncated));
                receiving = false;
                sampleCount = 0;
                truncated = false;
            }
        }
    }

    public static boolean isArmed() {
        return ARMED.get();
    }

    public static boolean isReceiving() {
        synchronized (BUFFER_LOCK) {
            return receiving;
        }
    }

    public static void accept(short[] samples) {
        if (ARMED.get() && samples != null && samples.length != 0) {
            synchronized (BUFFER_LOCK) {
                receiving = true;
                int writable = Math.min(samples.length, 720000 - sampleCount);
                if (writable > 0) {
                    System.arraycopy(samples, 0, BUFFER, sampleCount, writable);
                    sampleCount += writable;
                }

                if (writable < samples.length) {
                    truncated = true;
                }
            }
        }
    }

    public static JarvisMicrophoneCapture.CapturedAudio pollCompleted() {
        return COMPLETED.getAndSet(null);
    }

    public record CapturedAudio(short[] samples, int sampleRate, boolean truncated) {
        public double durationSeconds() {
            return (double)this.samples.length / this.sampleRate;
        }
    }
}
