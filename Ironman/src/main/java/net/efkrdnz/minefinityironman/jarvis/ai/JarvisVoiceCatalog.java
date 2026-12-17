package net.efkrdnz.minefinityironman.jarvis.ai;

import java.util.List;
import java.util.Locale;

public final class JarvisVoiceCatalog {
    public static final String DEFAULT_STYLE = "Speak as a composed British butler: refined RP accent, calm and unhurried, understated and precise, with dry warmth and no theatrics.";
    private static final List<JarvisVoiceCatalog.Voice> GEMINI = List.of(
        new JarvisVoiceCatalog.Voice("Charon", "informative", true),
        new JarvisVoiceCatalog.Voice("Rasalgethi", "informative", true),
        new JarvisVoiceCatalog.Voice("Sadaltager", "knowledgeable", true),
        new JarvisVoiceCatalog.Voice("Iapetus", "clear", true),
        new JarvisVoiceCatalog.Voice("Schedar", "even", true),
        new JarvisVoiceCatalog.Voice("Gacrux", "mature", true),
        new JarvisVoiceCatalog.Voice("Algenib", "gravelly", false),
        new JarvisVoiceCatalog.Voice("Alnilam", "firm", false),
        new JarvisVoiceCatalog.Voice("Orus", "firm", false),
        new JarvisVoiceCatalog.Voice("Enceladus", "breathy", false),
        new JarvisVoiceCatalog.Voice("Achird", "friendly", false),
        new JarvisVoiceCatalog.Voice("Umbriel", "easy-going", false),
        new JarvisVoiceCatalog.Voice("Algieba", "smooth", false),
        new JarvisVoiceCatalog.Voice("Zephyr", "bright", false),
        new JarvisVoiceCatalog.Voice("Puck", "upbeat", false),
        new JarvisVoiceCatalog.Voice("Fenrir", "excitable", false),
        new JarvisVoiceCatalog.Voice("Kore", "firm", false),
        new JarvisVoiceCatalog.Voice("Aoede", "breezy", false),
        new JarvisVoiceCatalog.Voice("Leda", "youthful", false),
        new JarvisVoiceCatalog.Voice("Sulafat", "warm", false)
    );
    private static final List<JarvisVoiceCatalog.Voice> OPENAI = List.of(
        new JarvisVoiceCatalog.Voice("onyx", "deep, measured", true),
        new JarvisVoiceCatalog.Voice("ash", "clear, steady", true),
        new JarvisVoiceCatalog.Voice("sage", "calm, considered", true),
        new JarvisVoiceCatalog.Voice("echo", "even", false),
        new JarvisVoiceCatalog.Voice("alloy", "neutral", false),
        new JarvisVoiceCatalog.Voice("fable", "expressive", false),
        new JarvisVoiceCatalog.Voice("ballad", "lyrical", false),
        new JarvisVoiceCatalog.Voice("coral", "warm", false),
        new JarvisVoiceCatalog.Voice("verse", "varied", false),
        new JarvisVoiceCatalog.Voice("nova", "bright", false),
        new JarvisVoiceCatalog.Voice("shimmer", "light", false)
    );
    private static final List<JarvisVoiceCatalog.Voice> ORPHEUS = List.of(
        new JarvisVoiceCatalog.Voice("daniel", "measured male", true),
        new JarvisVoiceCatalog.Voice("leo", "warm male", false),
        new JarvisVoiceCatalog.Voice("zac", "casual male", false),
        new JarvisVoiceCatalog.Voice("tara", "clear female", false),
        new JarvisVoiceCatalog.Voice("leah", "soft female", false)
    );
    private static final List<JarvisVoiceCatalog.Voice> PLAYAI = List.of(
        new JarvisVoiceCatalog.Voice("Fritz-PlayAI", "measured male", true),
        new JarvisVoiceCatalog.Voice("Atlas-PlayAI", "deep male", true),
        new JarvisVoiceCatalog.Voice("Basil-PlayAI", "British male", true),
        new JarvisVoiceCatalog.Voice("Arista-PlayAI", "clear female", false),
        new JarvisVoiceCatalog.Voice("Celeste-PlayAI", "warm female", false)
    );

    private JarvisVoiceCatalog() {
    }

    public static List<JarvisVoiceCatalog.Voice> voices(String providerId, String model) {
        String modelId = model == null ? "" : model.toLowerCase(Locale.ROOT);
        if ("gemini".equals(providerId)) {
            return GEMINI;
        } else if (modelId.contains("orpheus")) {
            return ORPHEUS;
        } else {
            return modelId.contains("playai") ? PLAYAI : OPENAI;
        }
    }

    public static String firstVoice(String providerId, String model) {
        List<JarvisVoiceCatalog.Voice> voices = voices(providerId, model);
        return voices.isEmpty() ? "" : voices.getFirst().id();
    }

    public static boolean supportsStyle(String providerId, String model) {
        String modelId = model == null ? "" : model.toLowerCase(Locale.ROOT);
        return "gemini".equals(providerId) || modelId.contains("orpheus") || modelId.contains("gpt-4o");
    }

    public record Voice(String id, String character, boolean assistantFit) {
        public String label() {
            return this.id + "  ·  " + this.character + (this.assistantFit ? "  ★" : "");
        }
    }
}
