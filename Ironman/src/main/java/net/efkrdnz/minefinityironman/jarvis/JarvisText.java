package net.efkrdnz.minefinityironman.jarvis;

public final class JarvisText {
    public static final int MAX_TRANSCRIPT_CHARS = 700;
    public static final int MAX_SPOKEN_RESPONSE_CHARS = 175;

    private JarvisText() {
    }

    public static String normalize(String value, int maximumLength) {
        if (value == null) {
            return "";
        }

        String normalized = value.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= maximumLength) {
            return normalized;
        }

        int sentenceEnd = Math.max(
            normalized.lastIndexOf(46, maximumLength - 1),
            Math.max(normalized.lastIndexOf(33, maximumLength - 1), normalized.lastIndexOf(63, maximumLength - 1))
        );
        if (sentenceEnd >= maximumLength / 2) {
            return normalized.substring(0, sentenceEnd + 1);
        }

        int prefixLength = Math.min(normalized.length(), Math.max(1, maximumLength - 1));
        if (prefixLength > 0 && Character.isHighSurrogate(normalized.charAt(prefixLength - 1))) {
            prefixLength--;
        }

        return normalized.substring(0, prefixLength).stripTrailing() + "…";
    }

    public static String spoken(String response, boolean telemetryRequested) {
        String filtered = telemetryRequested ? response : JarvisResponsePolicy.removeTelemetrySentences(response);
        String normalized = normalize(filtered, 175).replace('[', '(').replace(']', ')').replace("`", "").replace("*", "");
        return normalized.length() <= 175 ? normalized : normalized.substring(0, 175).trim();
    }
}
