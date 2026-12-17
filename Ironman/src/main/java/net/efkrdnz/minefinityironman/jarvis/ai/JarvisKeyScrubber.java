package net.efkrdnz.minefinityironman.jarvis.ai;

import java.util.regex.Pattern;

public final class JarvisKeyScrubber {
    private static final String REDACTED = "[redacted]";
    private static final String BULLET = "•";
    private static final Pattern KEY_SHAPED = Pattern.compile("(?:sk-or-v1-|sk-ant-|gsk_|sk-|sk_|AIza|xai-|csk-|hf_|r8_)[A-Za-z0-9_-]{12,}");
    private static final Pattern BEARER = Pattern.compile("(?i)bearer\\s+[A-Za-z0-9_.-]{12,}");

    private JarvisKeyScrubber() {
    }

    public static String scrub(String value) {
        if (value != null && !value.isEmpty()) {
            String scrubbed = BEARER.matcher(value).replaceAll("Bearer [redacted]");
            return KEY_SHAPED.matcher(scrubbed).replaceAll("[redacted]");
        } else {
            return value;
        }
    }

    public static String mask(String key) {
        if (key != null && !key.isBlank()) {
            String trimmed = key.trim();
            return trimmed.length() <= 8 ? "•".repeat(trimmed.length()) : trimmed.substring(0, 4) + "•".repeat(8) + trimmed.substring(trimmed.length() - 4);
        } else {
            return "";
        }
    }
}
