package net.efkrdnz.minefinityironman.jarvis.ai;

import java.util.List;
import java.util.Map;

public final class JarvisModelCatalog {
    private static final Map<String, List<String>> DEFAULTS = Map.ofEntries(
        Map.entry(key("groq", JarvisAiRole.SPEECH_TO_TEXT), List.of("whisper-large-v3-turbo", "whisper-large-v3")),
        Map.entry(key("groq", JarvisAiRole.CHAT), List.of("openai/gpt-oss-120b", "openai/gpt-oss-20b", "llama-3.3-70b-versatile", "llama-3.1-8b-instant")),
        Map.entry(key("groq", JarvisAiRole.TEXT_TO_SPEECH), List.of("canopylabs/orpheus-v1-english", "playai-tts")),
        Map.entry(key("gemini", JarvisAiRole.SPEECH_TO_TEXT), List.of("gemini-2.5-flash", "gemini-2.0-flash")),
        Map.entry(key("gemini", JarvisAiRole.CHAT), List.of("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash")),
        Map.entry(key("gemini", JarvisAiRole.TEXT_TO_SPEECH), List.of("gemini-2.5-flash-preview-tts", "gemini-2.5-pro-preview-tts")),
        Map.entry(
            key("openrouter", JarvisAiRole.CHAT),
            List.of("meta-llama/llama-3.3-70b-instruct:free", "google/gemini-2.0-flash-exp:free", "deepseek/deepseek-chat-v3-0324:free")
        ),
        Map.entry(key("cerebras", JarvisAiRole.CHAT), List.of("llama-3.3-70b", "llama3.1-8b")),
        Map.entry(key("openai", JarvisAiRole.SPEECH_TO_TEXT), List.of("gpt-4o-mini-transcribe", "whisper-1")),
        Map.entry(key("openai", JarvisAiRole.CHAT), List.of("gpt-4o-mini", "gpt-4o")),
        Map.entry(key("openai", JarvisAiRole.TEXT_TO_SPEECH), List.of("gpt-4o-mini-tts", "tts-1")),
        Map.entry(key("openai_compatible", JarvisAiRole.SPEECH_TO_TEXT), List.of("whisper-1")),
        Map.entry(key("openai_compatible", JarvisAiRole.CHAT), List.of("llama3.2", "qwen2.5", "mistral")),
        Map.entry(key("openai_compatible", JarvisAiRole.TEXT_TO_SPEECH), List.of("tts-1"))
    );

    private JarvisModelCatalog() {
    }

    public static List<String> defaults(String providerId, JarvisAiRole role) {
        return DEFAULTS.getOrDefault(key(providerId, role), List.of());
    }

    public static String firstDefault(String providerId, JarvisAiRole role) {
        List<String> models = defaults(providerId, role);
        return models.isEmpty() ? "" : models.getFirst();
    }

    private static String key(String providerId, JarvisAiRole role) {
        return providerId + "/" + role.configKey();
    }
}
