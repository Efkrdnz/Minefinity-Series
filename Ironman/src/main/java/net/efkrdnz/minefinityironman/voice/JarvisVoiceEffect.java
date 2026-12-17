package net.efkrdnz.minefinityironman.voice;

import java.util.Arrays;

public final class JarvisVoiceEffect {
    private JarvisVoiceEffect() {
    }

    public static short[] apply(short[] input, int sampleRate) {
        if (input != null && input.length != 0) {
            short[] output = Arrays.copyOf(input, input.length);
            double previousInput = 0.0;
            double previousHighPass = 0.0;
            int echoDelay = Math.max(1, sampleRate * 45 / 1000);

            for (int index = 0; index < output.length; index++) {
                double normalized = output[index] / 32768.0;
                double highPass = normalized - previousInput + 0.965 * previousHighPass;
                previousInput = normalized;
                previousHighPass = highPass;
                double compressed = Math.tanh(highPass * 1.35) * 0.82;
                if (index >= echoDelay) {
                    compressed += output[index - echoDelay] / 32768.0 * 0.055;
                }

                output[index] = clampToShort(compressed * 32767.0);
            }

            return output;
        } else {
            return new short[0];
        }
    }

    private static short clampToShort(double value) {
        return (short)Math.max(-32768L, Math.min(32767L, Math.round(value)));
    }
}
