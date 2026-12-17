package net.efkrdnz.minefinityironman.jarvis.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.efkrdnz.minefinityironman.MinefinityIronmanMod;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiProvider;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisKeyScrubber;

public final class JarvisKeyStore {
    private static final String FILE_NAME = "jarvis-keys.json";
    private static final String WARNING_FIELD = "_comment";
    private static final String WARNING = "Private API keys. Do not share this file or paste it into a bug report, screenshot, or modpack.";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, String> KEYS = new ConcurrentHashMap<>();
    private static volatile boolean loaded;

    private JarvisKeyStore() {
    }

    public static String get(JarvisAiProvider provider) {
        if (provider != null && provider.requiresKey()) {
            ensureLoaded();
            String stored = KEYS.get(provider.id());
            return stored != null && !stored.isBlank() ? stored : environmentKey(provider.id());
        } else {
            return "";
        }
    }

    public static boolean has(JarvisAiProvider provider) {
        return !get(provider).isBlank();
    }

    public static boolean fromEnvironment(JarvisAiProvider provider) {
        if (provider != null && provider.requiresKey()) {
            ensureLoaded();
            String stored = KEYS.get(provider.id());
            return (stored == null || stored.isBlank()) && !environmentKey(provider.id()).isBlank();
        } else {
            return false;
        }
    }

    public static String masked(JarvisAiProvider provider) {
        return JarvisKeyScrubber.mask(get(provider));
    }

    public static void set(String providerId, String key) {
        ensureLoaded();
        if (key != null && !key.isBlank()) {
            KEYS.put(providerId, key.trim());
        } else {
            KEYS.remove(providerId);
        }

        save();
    }

    public static void clear(String providerId) {
        set(providerId, null);
    }

    private static String environmentKey(String providerId) {
        String variable = providerId.toUpperCase(Locale.ROOT) + "_API_KEY";
        String value = System.getenv(variable);
        return value == null ? "" : value.trim();
    }

    private static Path file() {
        return JarvisConfigPaths.directory().resolve("jarvis-keys.json");
    }

    private static synchronized void ensureLoaded() {
        if (!loaded) {
            loaded = true;
            Path path = file();
            if (Files.isRegularFile(path)) {
                try {
                    JsonElement parsed = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
                    if (!parsed.isJsonObject()) {
                        return;
                    }

                    JsonObject json = parsed.getAsJsonObject();

                    for (Entry<String, JsonElement> entry : json.entrySet()) {
                        if (!"_comment".equals(entry.getKey()) && entry.getValue().isJsonPrimitive()) {
                            String value = entry.getValue().getAsString();
                            if (!value.isBlank()) {
                                KEYS.put(entry.getKey(), value.trim());
                            }
                        }
                    }
                } catch (IOException | RuntimeException exception) {
                    MinefinityIronmanMod.LOGGER.warn("Could not read JARVIS key file; starting with no stored keys");
                }
            }
        }
    }

    private static synchronized void save() {
        Path path = file();

        try {
            JarvisConfigPaths.ensureDirectory();
            JsonObject json = new JsonObject();
            json.addProperty("_comment", "Private API keys. Do not share this file or paste it into a bug report, screenshot, or modpack.");

            for (Entry<String, String> entry : new TreeMap<>(KEYS).entrySet()) {
                json.addProperty(entry.getKey(), entry.getValue());
            }

            Files.writeString(path, GSON.toJson(json), StandardCharsets.UTF_8);
            restrictPermissions(path);
        } catch (IOException | RuntimeException exception) {
            MinefinityIronmanMod.LOGGER.warn("Could not write JARVIS key file to {}", path.toAbsolutePath());
        }
    }

    private static void restrictPermissions(Path path) {
        try {
            if (!Files.getFileStore(path).supportsFileAttributeView("posix")) {
                return;
            }

            Set<PosixFilePermission> ownerOnly = PosixFilePermissions.fromString("rw-------");
            Files.setPosixFilePermissions(path, ownerOnly);
        } catch (IOException | RuntimeException var2) {
        }
    }
}
