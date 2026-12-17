package net.efkrdnz.minefinityironman.voice;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class JarvisWavWriter {
    private JarvisWavWriter() {
    }

    public static void write(Path path, JarvisMicrophoneCapture.CapturedAudio audio) throws IOException {
        Files.createDirectories(path.getParent());
        Files.write(path, JarvisWavCodec.encode(audio.samples(), audio.sampleRate()));
    }
}
