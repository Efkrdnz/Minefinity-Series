package net.efkrdnz.minefinityironman.jarvis.ai;

import java.util.Objects;

public record JarvisAiBinding(JarvisAiProvider provider, JarvisAiRole role, String model, String apiKey, String baseUrl, String voice, String voiceStyle) {
    public JarvisAiBinding(JarvisAiProvider provider, JarvisAiRole role, String model, String apiKey, String baseUrl) {
        this(provider, role, model, apiKey, baseUrl, "", "");
    }

    public JarvisAiBinding {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(role, "role");
        model = model == null ? "" : model.trim();
        apiKey = apiKey == null ? "" : apiKey.trim();
        baseUrl = baseUrl != null && !baseUrl.isBlank() ? stripTrailingSlash(baseUrl.trim()) : provider.defaultBaseUrl();
        voice = voice == null ? "" : voice.trim();
        voiceStyle = voiceStyle == null ? "" : voiceStyle.trim();
    }

    public String resolvedVoice() {
        return this.voice.isEmpty() ? JarvisVoiceCatalog.firstVoice(this.provider.id(), this.model) : this.voice;
    }

    public String resolvedStyle() {
        return JarvisVoiceCatalog.supportsStyle(this.provider.id(), this.model) ? this.voiceStyle : "";
    }

    public boolean usable() {
        return !this.model.isEmpty() && (!this.provider.requiresKey() || !this.apiKey.isEmpty());
    }

    public String unusableReason() {
        if (this.provider.requiresKey() && this.apiKey.isEmpty()) {
            return "No API key set for " + this.provider.displayName();
        } else {
            return this.model.isEmpty() ? "No model selected for " + this.role.displayName() : "";
        }
    }

    public String endpoint(String path) {
        return this.baseUrl + (path.startsWith("/") ? path : "/" + path);
    }

    private static String stripTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
