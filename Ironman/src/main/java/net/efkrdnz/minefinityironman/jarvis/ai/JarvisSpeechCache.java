package net.efkrdnz.minefinityironman.jarvis.ai;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import net.efkrdnz.minefinityironman.MinefinityIronmanMod;
import net.efkrdnz.minefinityironman.voice.JarvisWavCodec;
import net.neoforged.fml.loading.FMLPaths;

public final class JarvisSpeechCache {
    private static final String DIRECTORY = "jarvis-voice-cache";
    private static final int MAX_ENTRIES = 512;
    private static final long MAX_BYTES = 100663296L;
    private static final AtomicInteger HITS = new AtomicInteger();
    private static final AtomicInteger MISSES = new AtomicInteger();
    private static volatile Path directory;

    private JarvisSpeechCache() {
    }

    public static String key(String text, JarvisAiBinding binding) {
        String composite = String.join("\u0000", text.trim(), binding.provider().id(), binding.model(), binding.resolvedVoice(), binding.resolvedStyle());
        return sha256(composite);
    }

    public static Optional<JarvisSynthesizedAudio> get(String cacheKey) {
        Path file = fileFor(cacheKey);
        if (file != null && Files.isRegularFile(file)) {
            try {
                JarvisWavCodec.DecodedAudio decoded = JarvisWavCodec.decode(Files.readAllBytes(file));
                touch(file);
                HITS.incrementAndGet();
                return Optional.of(new JarvisSynthesizedAudio(decoded.samples(), decoded.sampleRate()));
            } catch (IOException | RuntimeException exception) {
                deleteQuietly(file);
                MISSES.incrementAndGet();
                return Optional.empty();
            }
        } else {
            MISSES.incrementAndGet();
            return Optional.empty();
        }
    }

    public static void put(String cacheKey, JarvisSynthesizedAudio audio) {
        Path file = fileFor(cacheKey);
        if (file != null && audio.pcm().length != 0) {
            try {
                Files.createDirectories(file.getParent());
                byte[] wav = JarvisWavCodec.encode(audio.pcm(), audio.sampleRate());
                Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
                Files.write(temporary, wav);
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
                prune();
            } catch (IOException | RuntimeException exception) {
                MinefinityIronmanMod.LOGGER.debug("Could not cache JARVIS speech", exception);
            }
        }
    }

    public static int hits() {
        return HITS.get();
    }

    public static int misses() {
        return MISSES.get();
    }

    public static int entryCount() {
        Path root = directory();
        if (root != null && Files.isDirectory(root)) {
            try (Stream<Path> files = Files.list(root)) {
                return (int)files.filter(path -> path.toString().endsWith(".wav")).count();
            } catch (IOException exception) {
                return -1;
            }
        } else {
            return 0;
        }
    }

    public static void clear() {
        Path root = directory();
        if (root != null && Files.isDirectory(root)) {
            try (Stream<Path> files = Files.list(root)) {
                files.forEach(JarvisSpeechCache::deleteQuietly);
            } catch (IOException exception) {
                MinefinityIronmanMod.LOGGER.warn("Could not clear the JARVIS speech cache");
            }

            HITS.set(0);
            MISSES.set(0);
        }
    }

    private static synchronized void prune() {
        Path root = directory();
        if (root != null && Files.isDirectory(root)) {
            List<Path> entries = new ArrayList<>();
            long total = 0L;

            try (Stream<Path> files = Files.list(root)) {
                for (Path path : files.filter(candidate -> candidate.toString().endsWith(".wav")).toList()) {
                    entries.add(path);
                    total += Files.size(path);
                }
            } catch (IOException exception) {
                return;
            }

            if (entries.size() > 512 || total > 100663296L) {
                entries.sort(Comparator.comparing(JarvisSpeechCache::lastModified));
                int index = 0;

                while (index < entries.size() && (entries.size() - index > 512 || total > 100663296L)) {
                    Path victim = entries.get(index++);

                    try {
                        total -= Files.size(victim);
                    } catch (IOException var8) {
                    }

                    deleteQuietly(victim);
                }
            }
        }
    }

    private static FileTime lastModified(Path path) {
        try {
            return Files.getLastModifiedTime(path);
        } catch (IOException exception) {
            return FileTime.fromMillis(0L);
        }
    }

    private static void touch(Path path) {
        try {
            Files.setLastModifiedTime(path, FileTime.fromMillis(System.currentTimeMillis()));
        } catch (IOException var2) {
        }
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException var2) {
        }
    }

    static void directoryForTesting(Path path) {
        directory = path;
        HITS.set(0);
        MISSES.set(0);
    }

    private static Path fileFor(String cacheKey) {
        Path root = directory();
        return root == null ? null : root.resolve(cacheKey + ".wav");
    }

    private static Path directory() {
        Path current = directory;
        if (current != null) {
            return current;
        }

        synchronized (JarvisSpeechCache.class) {
            if (directory == null) {
                try {
                    directory = FMLPaths.GAMEDIR.get().resolve("minefinity").resolve("jarvis-voice-cache");
                } catch (RuntimeException exception) {
                    directory = Paths.get("minefinity", "jarvis-voice-cache");
                }
            }

            return directory;
        }
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);

            for (byte b : hash) {
                hex.append(Character.forDigit(b >> 4 & 15, 16)).append(Character.forDigit(b & 15, 16));
            }

            return hex.substring(0, 40);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required but unavailable", exception);
        }
    }
}
