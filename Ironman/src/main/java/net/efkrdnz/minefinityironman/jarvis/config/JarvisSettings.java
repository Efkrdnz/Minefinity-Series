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
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import net.efkrdnz.minefinityironman.MinefinityIronmanMod;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiBinding;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiProvider;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiRole;

public final class JarvisSettings {
    private static final String FILE_NAME = "jarvis.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<JarvisAiRole, JarvisRoleSetting> ROLES = new EnumMap<>(JarvisAiRole.class);
    private static volatile boolean voiceEnabled = true;
    private static volatile boolean loaded;

    private JarvisSettings() {
    }

    public static JarvisRoleSetting role(JarvisAiRole role) {
        ensureLoaded();
        synchronized (ROLES) {
            return ROLES.computeIfAbsent(role, JarvisRoleSetting::defaultFor);
        }
    }

    public static void setRole(JarvisAiRole role, JarvisRoleSetting setting) {
        ensureLoaded();
        synchronized (ROLES) {
            ROLES.put(role, setting);
        }

        save();
    }

    public static boolean voiceEnabled() {
        ensureLoaded();
        return voiceEnabled;
    }

    public static void setVoiceEnabled(boolean enabled) {
        ensureLoaded();
        voiceEnabled = enabled;
        save();
    }

    public static Optional<JarvisAiBinding> binding(JarvisAiRole role) {
        JarvisRoleSetting setting = role(role);
        return setting.provider()
            .map(
                provider -> new JarvisAiBinding(
                    provider,
                    role,
                    setting.model(),
                    JarvisKeyStore.get(provider),
                    provider.editableBaseUrl() ? setting.baseUrl() : provider.defaultBaseUrl(),
                    setting.voice(),
                    setting.voiceStyle()
                )
            );
    }

    public static Optional<JarvisAiBinding> fallbackBinding(JarvisAiRole role) {
        JarvisRoleSetting setting = role(role);
        return setting.fallbackProvider()
            .map(
                provider -> new JarvisAiBinding(
                    provider, role, setting.fallbackModel(), JarvisKeyStore.get(provider), provider.defaultBaseUrl(), "", setting.voiceStyle()
                )
            );
    }

    public static JarvisAiBinding toBinding(JarvisAiProvider provider, JarvisAiRole role, String model, String baseUrl) {
        String effectiveBaseUrl = provider.editableBaseUrl() ? baseUrl : provider.defaultBaseUrl();
        return new JarvisAiBinding(provider, role, model, JarvisKeyStore.get(provider), effectiveBaseUrl);
    }

    public static boolean ready() {
        boolean speech = binding(JarvisAiRole.SPEECH_TO_TEXT).filter(JarvisAiBinding::usable).isPresent();
        boolean chat = binding(JarvisAiRole.CHAT).filter(JarvisAiBinding::usable).isPresent();
        return speech && chat;
    }

    private static Path file() {
        return JarvisConfigPaths.directory().resolve("jarvis.json");
    }

    private static synchronized void ensureLoaded() {
        if (!loaded) {
            loaded = true;

            for (JarvisAiRole role : JarvisAiRole.values()) {
                ROLES.put(role, JarvisRoleSetting.defaultFor(role));
            }

            Path path = file();
            if (Files.isRegularFile(path)) {
                try {
                    JsonElement parsed = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
                    if (!parsed.isJsonObject()) {
                        return;
                    }

                    JsonObject json = parsed.getAsJsonObject();
                    if (json.has("voiceEnabled") && json.get("voiceEnabled").isJsonPrimitive()) {
                        voiceEnabled = json.get("voiceEnabled").getAsBoolean();
                    }

                    JsonObject roles = json.getAsJsonObject("roles");
                    if (roles == null) {
                        return;
                    }

                    for (JarvisAiRole role : JarvisAiRole.values()) {
                        JsonObject entry = roles.getAsJsonObject(role.configKey());
                        if (entry != null) {
                            ROLES.put(
                                role,
                                new JarvisRoleSetting(
                                    string(entry, "provider"),
                                    string(entry, "model"),
                                    string(entry, "baseUrl"),
                                    string(entry, "fallbackProvider"),
                                    string(entry, "fallbackModel"),
                                    string(entry, "voice"),
                                    string(entry, "voiceStyle")
                                )
                            );
                        }
                    }
                } catch (IOException | RuntimeException exception) {
                    MinefinityIronmanMod.LOGGER.warn("Could not read JARVIS settings; using defaults", exception);
                }
            }
        }
    }

    private static synchronized void save() {
        Path path = file();

        try {
            JarvisConfigPaths.ensureDirectory();
            JsonObject roles = new JsonObject();

            for (JarvisAiRole role : JarvisAiRole.values()) {
                JarvisRoleSetting setting = ROLES.get(role);
                if (setting != null) {
                    JsonObject entry = new JsonObject();
                    entry.addProperty("provider", setting.providerId());
                    entry.addProperty("model", setting.model());
                    if (!setting.baseUrl().isEmpty()) {
                        entry.addProperty("baseUrl", setting.baseUrl());
                    }

                    if (!setting.fallbackProviderId().isEmpty()) {
                        entry.addProperty("fallbackProvider", setting.fallbackProviderId());
                        entry.addProperty("fallbackModel", setting.fallbackModel());
                    }

                    if (!setting.voice().isEmpty()) {
                        entry.addProperty("voice", setting.voice());
                    }

                    if (!setting.voiceStyle().isEmpty()) {
                        entry.addProperty("voiceStyle", setting.voiceStyle());
                    }

                    roles.add(role.configKey(), entry);
                }
            }

            JsonObject json = new JsonObject();
            json.addProperty("_comment", "JARVIS provider settings. Safe to share; API keys live in jarvis-keys.json.");
            json.addProperty("voiceEnabled", voiceEnabled);
            json.add("roles", roles);
            Files.writeString(path, GSON.toJson(json), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException exception) {
            MinefinityIronmanMod.LOGGER.warn("Could not write JARVIS settings to {}", path.toAbsolutePath(), exception);
        }
    }

    private static String string(JsonObject object, String field) {
        return object != null && object.has(field) && object.get(field).isJsonPrimitive() ? object.get(field).getAsString() : "";
    }
}
