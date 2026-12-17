package net.efkrdnz.minefinityironman.voice;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public final class JarvisWavCodec {
    private static final int CHANNELS = 1;
    private static final int BITS_PER_SAMPLE = 16;
    private static final int WAV_HEADER_SIZE = 44;
    private static final int FILTER_TAPS = 63;
    private static final double ANTI_ALIAS_CUTOFF_RATIO = 0.45;

    private JarvisWavCodec() {
    }

    public static byte[] encode(short[] samples, int sampleRate) throws IOException {
        if (samples != null && sampleRate > 0) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(44 + samples.length * 2);

            try (DataOutputStream data = new DataOutputStream(bytes)) {
                int dataSize = samples.length * 2;
                int byteRate = sampleRate * 1 * 16 / 8;
                int blockAlign = 2;
                writeAscii(data, "RIFF");
                writeLittleEndianInt(data, 36 + dataSize);
                writeAscii(data, "WAVE");
                writeAscii(data, "fmt ");
                writeLittleEndianInt(data, 16);
                writeLittleEndianShort(data, 1);
                writeLittleEndianShort(data, 1);
                writeLittleEndianInt(data, sampleRate);
                writeLittleEndianInt(data, byteRate);
                writeLittleEndianShort(data, blockAlign);
                writeLittleEndianShort(data, 16);
                writeAscii(data, "data");
                writeLittleEndianInt(data, dataSize);

                for (short sample : samples) {
                    writeLittleEndianShort(data, sample);
                }
            }

            return bytes.toByteArray();
        } else {
            throw new IllegalArgumentException("Invalid PCM audio");
        }
    }

    public static JarvisWavCodec.DecodedAudio decode(byte[] wav) throws IOException {
        if (wav != null && wav.length >= 44 && hasAscii(wav, 0, "RIFF") && hasAscii(wav, 8, "WAVE")) {
            int audioFormat = -1;
            int channels = -1;
            int sampleRate = -1;
            int bitsPerSample = -1;
            int dataOffset = -1;
            int dataLength = -1;
            int offset = 12;

            while (offset + 8 <= wav.length) {
                String chunkId = new String(wav, offset, 4, StandardCharsets.US_ASCII);
                long unsignedLength = Integer.toUnsignedLong(readLittleEndianInt(wav, offset + 4));
                int chunkData = offset + 8;
                boolean streamingData = "data".equals(chunkId) && unsignedLength == 4294967295L;
                if (unsignedLength > 2147483647L && !streamingData) {
                    throw new IOException("WAV chunk is too large");
                }

                int chunkLength = streamingData ? wav.length - chunkData : (int)unsignedLength;
                if (chunkData > wav.length || chunkLength > wav.length - chunkData) {
                    throw new IOException("Truncated WAV chunk");
                }

                if ("fmt ".equals(chunkId)) {
                    if (chunkLength < 16) {
                        throw new IOException("Invalid WAV format chunk");
                    }

                    audioFormat = readLittleEndianShort(wav, chunkData);
                    channels = readLittleEndianShort(wav, chunkData + 2);
                    sampleRate = readLittleEndianInt(wav, chunkData + 4);
                    bitsPerSample = readLittleEndianShort(wav, chunkData + 14);
                } else if ("data".equals(chunkId)) {
                    dataOffset = chunkData;
                    dataLength = chunkLength;
                }

                if (!streamingData) {
                    long nextOffset = (long)chunkData + chunkLength + (chunkLength & 1);
                    if (nextOffset <= wav.length) {
                        offset = (int)nextOffset;
                        continue;
                    }
                }
                break;
            }

            if (audioFormat == 1 && channels >= 1 && channels <= 8 && sampleRate > 0 && bitsPerSample == 16 && dataOffset >= 0 && dataLength >= 0) {
                int frameBytes = channels * 2;
                int frameCount = dataLength / frameBytes;
                short[] samples = new short[frameCount];

                for (int frame = 0; frame < frameCount; frame++) {
                    int sum = 0;
                    int frameOffset = dataOffset + frame * frameBytes;

                    for (int channel = 0; channel < channels; channel++) {
                        sum += (short)readLittleEndianShort(wav, frameOffset + channel * 2);
                    }

                    samples[frame] = (short)(sum / channels);
                }

                return new JarvisWavCodec.DecodedAudio(samples, sampleRate);
            } else {
                throw new IOException("Only 16-bit PCM WAV audio is supported");
            }
        } else {
            throw new IOException("Invalid WAV header");
        }
    }

    public static short[] resample(short[] samples, int sourceRate, int targetRate) {
        if (samples == null || sourceRate <= 0 || targetRate <= 0) {
            throw new IllegalArgumentException("Invalid resampling input");
        }

        if (samples.length != 0 && sourceRate != targetRate) {
            short[] source = targetRate < sourceRate ? lowPass(samples, sourceRate, targetRate * 0.45) : samples;
            int targetLength = Math.max(1, (int)Math.round((double)source.length * targetRate / sourceRate));
            short[] result = new short[targetLength];

            for (int index = 0; index < targetLength; index++) {
                double sourcePosition = (double)index * sourceRate / targetRate;
                int lower = Math.min((int)sourcePosition, source.length - 1);
                int upper = Math.min(lower + 1, source.length - 1);
                double fraction = sourcePosition - lower;
                result[index] = (short)Math.round(source[lower] * (1.0 - fraction) + source[upper] * fraction);
            }

            return result;
        } else {
            return Arrays.copyOf(samples, samples.length);
        }
    }

    private static short[] lowPass(short[] samples, int sampleRate, double cutoffHz) {
        double normalizedCutoff = Math.min(cutoffHz / sampleRate, 0.5);
        if (normalizedCutoff <= 0.0) {
            return Arrays.copyOf(samples, samples.length);
        }

        int center = 31;
        double[] kernel = new double[63];
        double gain = 0.0;

        for (int tap = 0; tap < 63; tap++) {
            int offset = tap - center;
            double sinc = offset == 0 ? 2.0 * normalizedCutoff : Math.sin((Math.PI * 2) * normalizedCutoff * offset) / (Math.PI * offset);
            double window = 0.54 - 0.46 * Math.cos((Math.PI * 2) * tap / 62.0);
            kernel[tap] = sinc * window;
            gain += kernel[tap];
        }

        for (int tap = 0; tap < 63; tap++) {
            kernel[tap] /= gain;
        }

        short[] filtered = new short[samples.length];

        for (int index = 0; index < samples.length; index++) {
            double total = 0.0;

            for (int tap = 0; tap < 63; tap++) {
                int position = Math.clamp(index + tap - center, 0, samples.length - 1);
                total += samples[position] * kernel[tap];
            }

            filtered[index] = (short)Math.clamp(Math.round(total), -32768, 32767);
        }

        return filtered;
    }

    private static boolean hasAscii(byte[] bytes, int offset, String value) {
        if (offset >= 0 && offset + value.length() <= bytes.length) {
            for (int index = 0; index < value.length(); index++) {
                if (bytes[offset + index] != (byte)value.charAt(index)) {
                    return false;
                }
            }

            return true;
        } else {
            return false;
        }
    }

    private static int readLittleEndianInt(byte[] bytes, int offset) {
        return Byte.toUnsignedInt(bytes[offset])
            | Byte.toUnsignedInt(bytes[offset + 1]) << 8
            | Byte.toUnsignedInt(bytes[offset + 2]) << 16
            | Byte.toUnsignedInt(bytes[offset + 3]) << 24;
    }

    private static int readLittleEndianShort(byte[] bytes, int offset) {
        return Byte.toUnsignedInt(bytes[offset]) | Byte.toUnsignedInt(bytes[offset + 1]) << 8;
    }

    private static void writeAscii(DataOutputStream data, String value) throws IOException {
        data.writeBytes(value);
    }

    private static void writeLittleEndianInt(DataOutputStream data, int value) throws IOException {
        data.writeByte(value & 0xFF);
        data.writeByte(value >>> 8 & 0xFF);
        data.writeByte(value >>> 16 & 0xFF);
        data.writeByte(value >>> 24 & 0xFF);
    }

    private static void writeLittleEndianShort(DataOutputStream data, int value) throws IOException {
        data.writeByte(value & 0xFF);
        data.writeByte(value >>> 8 & 0xFF);
    }

    public record DecodedAudio(short[] samples, int sampleRate) {
    }
}
