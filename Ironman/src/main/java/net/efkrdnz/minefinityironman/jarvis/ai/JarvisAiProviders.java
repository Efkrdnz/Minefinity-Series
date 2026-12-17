package net.efkrdnz.minefinityironman.jarvis.ai;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class JarvisAiProviders {
    private static final Set<JarvisAiRole> ALL_ROLES = EnumSet.allOf(JarvisAiRole.class);
    private static final Set<JarvisAiRole> CHAT_ONLY = EnumSet.of(JarvisAiRole.CHAT);
    public static final String GROQ = "groq";
    public static final String GEMINI = "gemini";
    public static final String OPENROUTER = "openrouter";
    public static final String CEREBRAS = "cerebras";
    public static final String OPENAI = "openai";
    public static final String CUSTOM = "openai_compatible";
    private static final Map<String, JarvisAiProvider> BY_ID = new LinkedHashMap<>();

    private JarvisAiProviders() {
    }

    private static void register(JarvisAiProvider provider) {
        BY_ID.put(provider.id(), provider);
    }

    public static Optional<JarvisAiProvider> find(String id) {
        return Optional.ofNullable(id == null ? null : BY_ID.get(id));
    }

    public static List<JarvisAiProvider> all() {
        return List.copyOf(BY_ID.values());
    }

    public static List<JarvisAiProvider> forRole(JarvisAiRole role) {
        return BY_ID.values().stream().filter(provider -> provider.supports(role)).toList();
    }

    public static JarvisAiProvider defaultFor(JarvisAiRole role) {
        JarvisAiProvider groq = BY_ID.get("groq");
        return groq != null && groq.supports(role) ? groq : forRole(role).getFirst();
    }

    static {
        register(
            new JarvisAiProvider(
                "groq",
                "Groq",
                JarvisAiDialect.OPENAI_COMPATIBLE,
                "https://api.groq.com/openai/v1",
                ALL_ROLES,
                true,
                false,
                "https://console.groq.com/keys",
                "Sign in, open API Keys, then Create API Key",
                JarvisAiProvider.Tier.FREE
            )
        );
        register(
            new JarvisAiProvider(
                "gemini",
                "Google Gemini",
                JarvisAiDialect.GEMINI,
                "https://generativelanguage.googleapis.com/v1beta",
                ALL_ROLES,
                true,
                false,
                "https://aistudio.google.com/apikey",
                "Sign in to AI Studio, then Get API key",
                JarvisAiProvider.Tier.FREE
            )
        );
        register(
            new JarvisAiProvider(
                "openrouter",
                "OpenRouter",
                JarvisAiDialect.OPENAI_COMPATIBLE,
                "https://openrouter.ai/api/v1",
                CHAT_ONLY,
                true,
                false,
                "https://openrouter.ai/settings/keys",
                "Create a key, then pick any model ending in :free",
                JarvisAiProvider.Tier.FREE
            )
        );
        register(
            new JarvisAiProvider(
                "cerebras",
                "Cerebras",
                JarvisAiDialect.OPENAI_COMPATIBLE,
                "https://api.cerebras.ai/v1",
                CHAT_ONLY,
                true,
                false,
                "https://cloud.cerebras.ai",
                "Sign in, open API Keys, then Generate key",
                JarvisAiProvider.Tier.FREE
            )
        );
        register(
            new JarvisAiProvider(
                "openai",
                "OpenAI",
                JarvisAiDialect.OPENAI_COMPATIBLE,
                "https://api.openai.com/v1",
                ALL_ROLES,
                true,
                false,
                "https://platform.openai.com/api-keys",
                "Sign in, open API keys, then Create new secret key",
                JarvisAiProvider.Tier.PAID
            )
        );
        register(
            new JarvisAiProvider(
                "openai_compatible",
                "OpenAI-compatible (custom URL)",
                JarvisAiDialect.OPENAI_COMPATIBLE,
                "http://localhost:11434/v1",
                ALL_ROLES,
                false,
                true,
                "https://ollama.com/download",
                "Ollama, LM Studio, llama.cpp, or any OpenAI-shaped endpoint",
                JarvisAiProvider.Tier.LOCAL
            )
        );
    }
}
