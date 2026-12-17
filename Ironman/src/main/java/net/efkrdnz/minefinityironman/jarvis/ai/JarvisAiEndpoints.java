package net.efkrdnz.minefinityironman.jarvis.ai;

import net.efkrdnz.minefinityironman.jarvis.ai.adapter.GeminiEndpoint;
import net.efkrdnz.minefinityironman.jarvis.ai.adapter.OpenAiCompatibleEndpoint;

public final class JarvisAiEndpoints {
    private JarvisAiEndpoints() {
    }

    public static JarvisAiEndpoint create(JarvisAiBinding binding) {
        return switch (binding.provider().dialect()) {
            case OPENAI_COMPATIBLE -> new OpenAiCompatibleEndpoint(binding);
            case GEMINI -> new GeminiEndpoint(binding);
        };
    }
}
