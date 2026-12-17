package net.efkrdnz.minefinityironman.jarvis.ai;

public enum JarvisAiRole {
    SPEECH_TO_TEXT("stt", "Speech → Text"),
    CHAT("chat", "Conversation"),
    TEXT_TO_SPEECH("tts", "Voice");

    private final String configKey;
    private final String displayName;

    JarvisAiRole(String configKey, String displayName) {
        this.configKey = configKey;
        this.displayName = displayName;
    }

    public String configKey() {
        return this.configKey;
    }

    public String displayName() {
        return this.displayName;
    }

    public static JarvisAiRole byConfigKey(String key) {
        for (JarvisAiRole role : values()) {
            if (role.configKey.equals(key)) {
                return role;
            }
        }

        return null;
    }
}
