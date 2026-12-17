package net.efkrdnz.minefinityironman.jarvis.ai;

import java.util.Objects;

public record JarvisChatMessage(JarvisChatMessage.Role role, String content) {
    public JarvisChatMessage {
        Objects.requireNonNull(role, "role");
        content = content == null ? "" : content;
    }

    public static JarvisChatMessage system(String content) {
        return new JarvisChatMessage(JarvisChatMessage.Role.SYSTEM, content);
    }

    public static JarvisChatMessage user(String content) {
        return new JarvisChatMessage(JarvisChatMessage.Role.USER, content);
    }

    public static JarvisChatMessage assistant(String content) {
        return new JarvisChatMessage(JarvisChatMessage.Role.ASSISTANT, content);
    }

    public enum Role {
        SYSTEM("system"),
        USER("user"),
        ASSISTANT("assistant");

        private final String wireId;

        Role(String wireId) {
            this.wireId = wireId;
        }

        public String wireId() {
            return this.wireId;
        }
    }
}
