package net.efkrdnz.minefinityironman.jarvis.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import net.neoforged.fml.loading.FMLPaths;

public final class JarvisConfigPaths {
    private static volatile Path directory;

    private JarvisConfigPaths() {
    }

    public static Path directory() {
        Path current = directory;
        if (current != null) {
            return current;
        }

        synchronized (JarvisConfigPaths.class) {
            if (directory == null) {
                directory = resolveDirectory();
            }

            return directory;
        }
    }

    public static void ensureDirectory() throws IOException {
        Files.createDirectories(directory());
    }

    private static Path resolveDirectory() {
        try {
            return FMLPaths.CONFIGDIR.get().resolve("minefinity_ironman");
        } catch (RuntimeException exception) {
            return Paths.get("config", "minefinity_ironman");
        }
    }
}
