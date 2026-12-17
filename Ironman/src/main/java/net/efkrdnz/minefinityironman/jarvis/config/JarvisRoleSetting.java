package net.efkrdnz.minefinityironman.jarvis.config;

import java.util.Objects;
import java.util.Optional;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiProvider;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiProviders;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisAiRole;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisModelCatalog;
import net.efkrdnz.minefinityironman.jarvis.ai.JarvisVoiceCatalog;

public record JarvisRoleSetting(
    String providerId, String model, String baseUrl, String fallbackProviderId, String fallbackModel, String voice, String voiceStyle
) {
    public JarvisRoleSetting {
        providerId = providerId == null ? "" : providerId.trim();
        model = model == null ? "" : model.trim();
        baseUrl = baseUrl == null ? "" : baseUrl.trim();
        fallbackProviderId = fallbackProviderId == null ? "" : fallbackProviderId.trim();
        fallbackModel = fallbackModel == null ? "" : fallbackModel.trim();
        voice = voice == null ? "" : voice.trim();
        voiceStyle = voiceStyle == null ? "" : voiceStyle.trim();
    }

    public JarvisRoleSetting(String providerId, String model, String baseUrl, String fallbackProviderId, String fallbackModel) {
        this(providerId, model, baseUrl, fallbackProviderId, fallbackModel, "", "");
    }

    public static JarvisRoleSetting defaultFor(JarvisAiRole role) {
        Objects.requireNonNull(role, "role");
        JarvisAiProvider provider = JarvisAiProviders.defaultFor(role);
        String model = JarvisModelCatalog.firstDefault(provider.id(), role);
        return role != JarvisAiRole.TEXT_TO_SPEECH
            ? new JarvisRoleSetting(provider.id(), model, "", "", "")
            : new JarvisRoleSetting(
                provider.id(),
                model,
                "",
                "",
                "",
                JarvisVoiceCatalog.firstVoice(provider.id(), model),
                "Speak as a composed British butler: refined RP accent, calm and unhurried, understated and precise, with dry warmth and no theatrics."
            );
    }

    public Optional<JarvisAiProvider> provider() {
        return JarvisAiProviders.find(this.providerId);
    }

    public Optional<JarvisAiProvider> fallbackProvider() {
        return this.fallbackProviderId.isEmpty() ? Optional.empty() : JarvisAiProviders.find(this.fallbackProviderId);
    }

    public JarvisRoleSetting withProvider(String newProviderId, JarvisAiRole role) {
        String nextModel = JarvisModelCatalog.firstDefault(newProviderId, role);
        String nextBaseUrl = JarvisAiProviders.find(newProviderId).filter(JarvisAiProvider::editableBaseUrl).map(JarvisAiProvider::defaultBaseUrl).orElse("");
        String nextVoice = role == JarvisAiRole.TEXT_TO_SPEECH ? JarvisVoiceCatalog.firstVoice(newProviderId, nextModel) : "";
        return new JarvisRoleSetting(newProviderId, nextModel, nextBaseUrl, this.fallbackProviderId, this.fallbackModel, nextVoice, this.voiceStyle);
    }

    public JarvisRoleSetting withModel(String newModel) {
        return new JarvisRoleSetting(this.providerId, newModel, this.baseUrl, this.fallbackProviderId, this.fallbackModel, this.voice, this.voiceStyle);
    }

    public JarvisRoleSetting withBaseUrl(String newBaseUrl) {
        return new JarvisRoleSetting(this.providerId, this.model, newBaseUrl, this.fallbackProviderId, this.fallbackModel, this.voice, this.voiceStyle);
    }

    public JarvisRoleSetting withVoice(String newVoice) {
        return new JarvisRoleSetting(this.providerId, this.model, this.baseUrl, this.fallbackProviderId, this.fallbackModel, newVoice, this.voiceStyle);
    }

    public JarvisRoleSetting withVoiceStyle(String newVoiceStyle) {
        return new JarvisRoleSetting(this.providerId, this.model, this.baseUrl, this.fallbackProviderId, this.fallbackModel, this.voice, newVoiceStyle);
    }

    public JarvisRoleSetting withFallback(String newFallbackProviderId, JarvisAiRole role) {
        return newFallbackProviderId != null && !newFallbackProviderId.isBlank()
            ? new JarvisRoleSetting(
                this.providerId,
                this.model,
                this.baseUrl,
                newFallbackProviderId,
                JarvisModelCatalog.firstDefault(newFallbackProviderId, role),
                this.voice,
                this.voiceStyle
            )
            : new JarvisRoleSetting(this.providerId, this.model, this.baseUrl, "", "", this.voice, this.voiceStyle);
    }
}
